package com.example.reason

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.Executor

class CameraSession(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val mainExecutor: Executor,
    private val listener: Listener,
) {
    interface Listener {
        fun onCameraReady()
        fun onCameraError(message: String)
        fun onSegmentFinalized(part: File, errorCode: Int, hasError: Boolean)
    }

    data class Config(
        val front: Boolean,
        val resolution: String,
        val dataSaver: Boolean,
        val audio: Boolean = false,
        val stamp: Boolean = false,
        val zone: String? = null,
        val stampPosition: Int = 8,
    )

    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recorder: Recorder? = null
    private var activeRecording: Recording? = null
    private var attachedProvider: Preview.SurfaceProvider? = null
    private var binding = false
    private var pendingConfig: Config? = null
    private var boundConfig: Config? = null
    private var overlay: OverlayEffect? = null
    private var stampUnsupported = false
    private var loggedStampFrame = false

    /** Geometry of the first stamped frame, for the settings/debug line. */
    @Volatile
    var stampGeometry: String? = null
        private set
    private val paintHandler = Handler(Looper.getMainLooper())
    private var released = false

    val isBound: Boolean
        get() = preview != null && videoCapture != null

    val isRecording: Boolean
        get() = activeRecording != null

    val config: Config?
        get() = boundConfig

    fun ensureBound(config: Config, rotation: Int) {
        if (released || isRecording) return
        if (boundConfig == config && isBound) {
            listener.onCameraReady()
            return
        }
        pendingConfig = config
        if (binding) return

        val existing = provider
        if (existing != null) {
            bindInternal(existing, config, rotation)
            return
        }

        binding = true
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            binding = false
            if (released) return@addListener
            try {
                val cameraProvider = future.get()
                provider = cameraProvider
                val target = pendingConfig ?: return@addListener
                bindInternal(cameraProvider, target, rotation)
            } catch (error: Exception) {
                listener.onCameraError(
                    error.message ?: "Camera provider unavailable",
                )
            }
        }, mainExecutor)
    }

    private fun bindInternal(
        cameraProvider: ProcessCameraProvider,
        config: Config,
        rotation: Int,
    ) {
        if (released) return
        val useStamp = config.stamp && !stampUnsupported
        try {
            cameraProvider.unbindAll()
            releaseOverlay()
            val selector = if (config.front) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            val quality = when (config.resolution) {
                "1440p" -> Quality.QHD
                "1080p" -> Quality.FHD
                "720p" -> Quality.HD
                else -> Quality.SD
            }
            val newRecorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        quality,
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                    ),
                )
                .setVideoMimeType(MediaFormat.MIMETYPE_VIDEO_AVC)
                .apply {
                    if (config.dataSaver) {
                        setTargetVideoEncodingBitRate(
                            bitrateFor(config.resolution),
                        )
                    }
                }
                .build()
            val newVideoCapture = VideoCapture.withOutput(newRecorder)
            val newPreview = Preview.Builder().build().apply {
                targetRotation = rotation
            }
            val surfaceProvider = attachedProvider ?: PreviewRegistry.provider
            attachedProvider = surfaceProvider
            surfaceProvider?.let { newPreview.setSurfaceProvider(it) }
            if (useStamp) {
                val painter = TimestampPainter(config.zone)
                val effect = OverlayEffect(
                    CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE,
                    1,
                    paintHandler,
                ) { error ->
                    listener.onCameraError(
                        "Timestamp overlay failed: ${error.message}",
                    )
                }
                effect.setOnDrawListener { frame ->
                    if (!loggedStampFrame) {
                        loggedStampFrame = true
                        val v = videoCapture?.resolutionInfo?.resolution
                        val geometry = "buf=${frame.size.width}x${frame.size.height} " +
                            "video=${v?.width}x${v?.height} " +
                            "crop=${frame.cropRect.left},${frame.cropRect.top}," +
                            "${frame.cropRect.width()}x${frame.cropRect.height()} " +
                            "rot=${frame.rotationDegrees} mirror=${frame.isMirroring}"
                        stampGeometry = geometry
                        Log.i("reason", "stamp frame $geometry")
                    }
                    val video = videoCapture?.resolutionInfo?.resolution
                    painter.draw(
                        frame.overlayCanvas,
                        frame.size,
                        frame.cropRect,
                        video?.width ?: 0,
                        video?.height ?: 0,
                        frame.rotationDegrees,
                        frame.isMirroring,
                        config.stampPosition,
                        debug = if (loggedStampFrame) stampGeometry else null,
                    )
                    true
                }
                overlay = effect
            }
            // Effects only reach the pipeline through a use case group; binding the
            // use cases one by one silently drops them.
            val group = UseCaseGroup.Builder()
                .addUseCase(newPreview)
                .addUseCase(newVideoCapture)
                .apply { overlay?.let { addEffect(it) } }
                .build()
            cameraProvider.bindToLifecycle(lifecycleOwner, selector, group)
            recorder = newRecorder
            videoCapture = newVideoCapture
            preview = newPreview
            boundConfig = config
            listener.onCameraReady()
        } catch (error: Exception) {
            recorder = null
            videoCapture = null
            preview = null
            boundConfig = null
            releaseOverlay()
            if (useStamp) {
                // Some devices refuse effects. A stamp is cosmetic; recording is not.
                Log.e("reason", "Timestamp overlay rejected, recording without it", error)
                stampUnsupported = true
                bindInternal(cameraProvider, config, rotation)
                return
            }
            listener.onCameraError(error.message ?: "Camera bind failed")
        }
    }

    private fun audioGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun releaseOverlay() {
        runCatching { overlay?.close() }
        overlay = null
    }

    fun attachPreview(provider: Preview.SurfaceProvider?) {
        attachedProvider = provider
        preview?.setSurfaceProvider(provider)
    }

    fun detachPreview(provider: Preview.SurfaceProvider) {
        if (attachedProvider === provider) {
            attachedProvider = null
            preview?.setSurfaceProvider(null)
        }
    }

    fun setPreviewRotation(rotation: Int) {
        preview?.targetRotation = rotation
    }

    /** Drops the cached binding so a camera lost to another app is bound again. */
    fun forceRebind(config: Config, rotation: Int) {
        if (released || isRecording) return
        boundConfig = null
        ensureBound(config, rotation)
    }

    fun startSegment(part: File, limitMs: Long, rotation: Int): Boolean {
        if (released || activeRecording != null) return false
        val activeRecorder = recorder ?: return false
        val activeCapture = videoCapture ?: return false
        return try {
            activeCapture.targetRotation = rotation
            val options = FileOutputOptions.Builder(part)
                .setDurationLimitMillis(limitMs)
                .build()
            val pending = activeRecorder.prepareRecording(context, options)
            val audio = config?.audio == true && audioGranted()
            val withAudio = try {
                if (audio) pending.withAudioEnabled() else pending
            } catch (_: Exception) {
                // A device without an audio source still records video.
                pending
            }
            activeRecording = withAudio.start(mainExecutor) { event ->
                if (event is VideoRecordEvent.Finalize && !released) {
                    activeRecording = null
                    listener.onSegmentFinalized(
                        part,
                        event.error,
                        event.hasError(),
                    )
                }
            }
            true
        } catch (_: Exception) {
            activeRecording = null
            false
        }
    }

    fun stopSegment() {
        runCatching { activeRecording?.stop() }
    }

    /** Drops a recording that did not finalize, so a new segment can start. */
    fun abortRecording() {
        runCatching { activeRecording?.close() }
        activeRecording = null
    }

    // Roughly a third of the encoder profile bitrates, enough for a sharp
    // dash-cam picture at a much smaller size.
    private fun bitrateFor(resolution: String): Int = when (resolution) {
        "1440p" -> 8_000_000
        "1080p" -> 5_000_000
        "720p" -> 2_500_000
        else -> 1_200_000
    }

    fun release() {
        released = true
        runCatching { activeRecording?.close() }
        activeRecording = null
        // Unbind only this session's use cases: unbindAll could clear a newer session.
        val cameraProvider = provider
        val previewUseCase = preview
        val videoUseCase = videoCapture
        if (cameraProvider != null && previewUseCase != null && videoUseCase != null) {
            runCatching { cameraProvider.unbind(previewUseCase, videoUseCase) }
        }
        provider = null
        preview = null
        videoCapture = null
        recorder = null
        attachedProvider = null
        boundConfig = null
        releaseOverlay()
    }
}
