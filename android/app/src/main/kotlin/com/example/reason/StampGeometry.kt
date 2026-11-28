package com.example.reason

import kotlin.math.abs
import kotlin.math.roundToInt

/** Where the recorded video sits inside the buffer the overlay is drawn on. */
object StampGeometry {
    /** Returns left, top, width, height of the visible area, centred like CameraX crops. */
    fun visible(
        canvasWidth: Int,
        canvasHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
    ): IntArray {
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            return intArrayOf(0, 0, canvasWidth, canvasHeight)
        }
        if (videoWidth <= 0 || videoHeight <= 0) {
            return intArrayOf(0, 0, canvasWidth, canvasHeight)
        }
        val canvasAspect = canvasWidth.toFloat() / canvasHeight
        // The video size can be reported the other way round from the buffer;
        // compare them in the same orientation.
        val canvasPortrait = canvasHeight > canvasWidth
        val videoPortrait = videoHeight > videoWidth
        val videoAspect = if (canvasPortrait != videoPortrait) {
            videoHeight.toFloat() / videoWidth
        } else {
            videoWidth.toFloat() / videoHeight
        }
        return if (videoAspect < canvasAspect) {
            // Narrower video: the sides are cropped.
            val width = (canvasHeight * videoAspect).roundToInt().coerceIn(1, canvasWidth)
            val left = (canvasWidth - width) / 2
            intArrayOf(left, 0, width, canvasHeight)
        } else {
            val height = (canvasWidth / videoAspect).roundToInt().coerceIn(1, canvasHeight)
            val top = (canvasHeight - height) / 2
            intArrayOf(0, top, canvasWidth, height)
        }
    }
}
