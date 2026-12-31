package com.eplico.openfit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun comparesNumberByNumber() {
        assertTrue(AppVersion.isNewer("v0.7.0", "0.6.0"))
        assertTrue(AppVersion.isNewer("0.10.0", "0.9.3")) // not a text comparison
        assertTrue(AppVersion.isNewer("1.0", "0.99.99"))
        assertTrue(AppVersion.isNewer("0.7.1", "0.7"))
        assertFalse(AppVersion.isNewer("v0.7.0", "0.7.0"))
        assertFalse(AppVersion.isNewer("0.7", "0.7.0"))
        assertFalse(AppVersion.isNewer("0.6.9", "0.7.0"))
    }

    @Test
    fun unreadableVersionsAreNeverNewer() {
        assertFalse(AppVersion.isNewer("nightly", "0.7.0"))
        assertTrue(AppVersion.isNewer("0.7.0", "unknown"))
        assertEquals(listOf(0, 7, 0), AppVersion.parts("v0.7.0-beta"))
        assertNull(AppVersion.parts(""))
    }
}
