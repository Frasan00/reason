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
 * Paints the date and time into the video.
 *
 * The overlay canvas is the buffer the encoder receives. It can be larger than
 * the video and is rotated later by the use case, so the stamp is placed inside
 * the visible area, converted back to buffer coordinates, and drawn on a
 * counter-rotated canvas so the text reads upright where the viewer sees it.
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

    /**
     * @param position 0..8, row by row from the top left, as the viewer sees it.
     */
    fun draw(
        canvas: Canvas,
        size: Size,
        crop: Rect,
        videoWidth: Int,
        videoHeight: Int,
        rotationDegrees: Int,
        mirrored: Boolean,
        position: Int,
        debug: String? = null,
    ) {
        today.time = System.currentTimeMillis()
        val text = format.format(today)
        val rotation = ((rotationDegrees % 360) + 360) % 360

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
        val visibleWidth = visible.width()
        val visibleHeight = visible.height()
        val finalWidth = StampAnchor.finalWidth(visibleWidth, visibleHeight, rotation)
        val finalHeight = StampAnchor.finalHeight(visibleWidth, visibleHeight, rotation)
        val shortest = min(finalWidth, finalHeight).toFloat()

        paint.textSize = shortest * 0.045f
        val padding = shortest * 0.012f
        val margin = shortest * 0.03f
        val width = paint.measureText(text)
        val metrics = paint.fontMetrics

        val cell = position.coerceIn(0, 8)
        val row = cell / 3
        val column = if (mirrored) 2 - cell % 3 else cell % 3
        paint.textAlign = when (column) {
            0 -> Paint.Align.LEFT
            1 -> Paint.Align.CENTER
            else -> Paint.Align.RIGHT
        }
        val fx = when (column) {
            0 -> margin
            1 -> finalWidth / 2f
            else -> finalWidth - margin
        }
        val fy = when (row) {
            0 -> margin - metrics.ascent
            1 -> finalHeight / 2f - (metrics.ascent + metrics.descent) / 2f
            else -> finalHeight - margin - metrics.descent
        }

        val anchor = StampAnchor.bufferPoint(
            visible.left,
            visible.top,
            visibleWidth,
            visibleHeight,
            rotation,
            fx,
            fy,
        )
        if (anchor == null) return

        canvas.save()
        canvas.translate(anchor.first, anchor.second)
        canvas.rotate(-rotation.toFloat())
        if (mirrored) canvas.scale(-1f, 1f)

        // Local coordinates now run the way the viewer sees the video, and the
        // point we translated to is where the baseline sits.
        val left = when (column) {
            0 -> -padding
            1 -> -width / 2f - padding
            else -> -width - padding
        }
        box.set(
            left,
            metrics.ascent - padding,
            left + width + padding * 2,
            metrics.descent + padding,
        )
        canvas.drawRoundRect(box, padding, padding, boxPaint)
        canvas.drawText(text, 0f, 0f, paint)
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
