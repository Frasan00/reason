package com.example.reason

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdaterTest {
    @Test
    fun `release tags map to the same version code the workflow uses`() {
        assertEquals(104L, Updater.versionCode("v0.1.4"))
        assertEquals(200L, Updater.versionCode("0.2.0"))
        assertEquals(10203L, Updater.versionCode("v1.2.3"))
    }

    @Test
    fun `a pre-release tag keeps the code of its release`() {
        assertEquals(10203L, Updater.versionCode("v1.2.3-rc1"))
    }

    @Test
    fun `an unreadable tag is not newer than anything`() {
        assertEquals(0L, Updater.versionCode("nightly"))
    }
}
