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
    fun `a video reported the other way round is compared in the buffer orientation`() {
        // The case seen on the phone: a portrait buffer and a landscape report.
        assertArrayEquals(
            intArrayOf(0, 240, 1080, 1440),
            StampGeometry.visible(1080, 1920, 1440, 1080),
        )
    }

    @Test
    fun `a square buffer with a portrait video crops the top and bottom`() {
        assertArrayEquals(
            intArrayOf(0, 180, 1080, 720),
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
