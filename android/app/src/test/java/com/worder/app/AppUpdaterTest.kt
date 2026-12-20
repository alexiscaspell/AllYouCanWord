package com.worder.app

import com.worder.app.data.isNewerVersion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun detectsNewerSemver() {
        assertTrue(isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(isNewerVersion("1.10.0", "1.2.0"))
        assertTrue(isNewerVersion("2.0.0", "1.9.9"))
    }

    @Test
    fun ignoresSameOrOlderSemver() {
        assertFalse(isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(isNewerVersion("1.2.0", "1.10.0"))
    }
}
