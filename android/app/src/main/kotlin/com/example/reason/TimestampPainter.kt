package com.example.reason

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Size
import java.util.Date
import kotlin.math.min

/**
 * Paints the date and time into the bottom right of the video.
 *
 * The overlay canvas is in sensor buffer coordinates, while the player shows the
 * buffer rotated by the use case target rotation. The anchor and the counter
 * rotation below put the text in the same corner of what the viewer sees.
 */
class TimestampPainter(zoneId: String?) {
    private val format = StampFormat.formatter(zoneId)
    private val today = Date()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 0, 0, 0)
    }
    private val box = RectF()

    fun draw(
        canvas: Canvas,
        size: Size,
        crop: Rect,
        videoWidth: Int,
        videoHeight: Int,
        rotationDegrees: Int,
        mirrored: Boolean,
        debug: String? = null,
    ) {
        today.time = System.currentTimeMillis()
        val text = format.format(today)
        val rotation = ((rotationDegrees % 360) + 360) % 360
        val upright = rotation == 90 || rotation == 270
        // The buffer is larger than the video and has a different shape, so the
        // recorded area is a centred crop of it. Use the video size when it is
        // known, then the frame crop, then the whole buffer.
        val visible = when {
            videoWidth > 0 && videoHeight > 0 -> {
                val area = StampGeometry.visible(
                    size.width,
                    size.height,
                    videoWidth,
                    videoHeight,
                )
                Rect(area[0], area[1], area[0] + area[2], area[1] + area[3])
            }

            crop.width() > 0 && crop.height() > 0 -> crop
            else -> Rect(0, 0, size.width, size.height)
        }
        val frameWidth = if (upright) visible.height() else visible.width()
        val frameHeight = if (upright) visible.width() else visible.height()
        val shortest = min(frameWidth, frameHeight).toFloat()

        paint.textSize = shortest * 0.045f
        paint.textAlign = if (mirrored) Paint.Align.LEFT else Paint.Align.RIGHT
        val padding = shortest * 0.015f
        val margin = shortest * 0.03f
        val width = paint.measureText(text)
        val metrics = paint.fontMetrics
        val boxWidth = width + padding * 2
        val boxHeight = (metrics.descent - metrics.ascent) + padding * 2

        val anchorX: Float
        val anchorY: Float
        when (rotation) {
            90 -> {
                // Bottom right of the rotated video is the top right of the crop.
                anchorX = visible.right.toFloat()
                anchorY = visible.top.toFloat()
            }

            180 -> {
                anchorX = visible.left.toFloat()
                anchorY = visible.top.toFloat()
            }

            270 -> {
                anchorX = visible.left.toFloat()
                anchorY = visible.bottom.toFloat()
            }

            else -> {
                anchorX = visible.right.toFloat()
                anchorY = visible.bottom.toFloat()
            }
        }

        canvas.save()
        canvas.translate(anchorX, anchorY)
        canvas.rotate(-rotation.toFloat())
        if (mirrored) canvas.scale(-1f, 1f)
        // In this frame the visible bottom right corner sits at the origin and the
        // content of the video extends towards negative x and y.
        val textX = if (mirrored) margin else -margin
        val baseline = -margin - metrics.descent
        box.set(
            if (mirrored) textX - padding else textX - boxWidth + padding,
            baseline + metrics.ascent - padding,
            if (mirrored) textX + boxWidth - padding else textX + padding,
            baseline + metrics.descent + padding,
        )
        canvas.drawRoundRect(box, padding, padding, boxPaint)
        canvas.drawText(text, textX, baseline, paint)
        canvas.restore()

        if (debug != null) {
            val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.YELLOW
                textSize = min(size.width, size.height) * 0.022f
            }
            canvas.drawRect(
                visible.left.toFloat(),
                visible.top.toFloat(),
                visible.right.toFloat(),
                visible.bottom.toFloat(),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.RED
                    style = Paint.Style.STROKE
                    strokeWidth = debugPaint.textSize / 4f
                },
            )
            canvas.drawText(debug, 8f, debugPaint.textSize * 1.4f, debugPaint)
        }
    }
}
