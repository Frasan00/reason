package com.example.reason

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class StampGeometryTest {
    @Test
    fun `a matching aspect uses the whole canvas`() {
        assertArrayEquals(
            intArrayOf(0, 0, 1920, 1080),
            StampGeometry.visible(1920, 1080, 1920, 1080),
        )
    }

    @Test
    fun `a narrower video is cropped at the sides`() {
        // The case seen on the phone: a square buffer, a 2:3 video.
        assertArrayEquals(
            intArrayOf(180, 0, 720, 1080),
            StampGeometry.visible(1080, 1080, 720, 1080),
        )
    }

    @Test
    fun `a wider video is cropped at the top and bottom`() {
        assertArrayEquals(
            intArrayOf(0, 236, 1080, 608),
            StampGeometry.visible(1080, 1080, 1920, 1080),
        )
    }

    @Test
    fun `a missing size falls back to the canvas`() {
        assertArrayEquals(
            intArrayOf(0, 0, 720, 1080),
            StampGeometry.visible(720, 1080, 0, 0),
        )
    }

    @Test
    fun `a rotated video size is used the right way round`() {
        assertArrayEquals(
            intArrayOf(0, 0, 1920, 1080),
            StampGeometry.visible(1920, 1080, 1080, 1920),
        )
    }
}
