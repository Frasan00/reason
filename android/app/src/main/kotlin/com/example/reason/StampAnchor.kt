package com.example.reason

/**
 * Maps a point inside the visible video, expressed the way the viewer sees it,
 * back to the buffer the overlay is drawn on.
 *
 * The stamp is drawn after rotating the canvas by -rotation, so once the canvas
 * is translated to the returned point, local coordinates run the same way as
 * the final video.
 */
object StampAnchor {
    /** Width and height of the visible area once rotation is applied. */
    fun finalWidth(visibleWidth: Int, visibleHeight: Int, rotation: Int): Int =
        if (rotation == 90 || rotation == 270) visibleHeight else visibleWidth

    fun finalHeight(visibleWidth: Int, visibleHeight: Int, rotation: Int): Int =
        if (rotation == 90 || rotation == 270) visibleWidth else visibleHeight

    /**
     * @param fx distance from the left of the visible video, in final orientation.
     * @param fy distance from the top of the visible video, in final orientation.
     * @return the buffer point to translate to, or null if the rotation is unknown.
     */
    fun bufferPoint(
        left: Int,
        top: Int,
        visibleWidth: Int,
        visibleHeight: Int,
        rotation: Int,
        fx: Float,
        fy: Float,
    ): Pair<Float, Float>? {
        return when (rotation) {
            0 -> left + fx to top + fy
            90 -> left + fy to top + visibleHeight - fx
            180 -> left + visibleWidth - fx to top + visibleHeight - fy
            270 -> left + visibleWidth - fy to top + fx
            else -> null
        }
    }
}
