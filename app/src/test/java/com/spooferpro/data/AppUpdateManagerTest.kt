package com.spooferpro.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {
    @Test
    fun `detects newer semantic version tags correctly`() {
        assertTrue(AppUpdateManager.isRemoteVersionNewer("1.5.0", "v1.5.1"))
        assertTrue(AppUpdateManager.isRemoteVersionNewer("1.5.1", "1.6.0"))
        assertTrue(AppUpdateManager.isRemoteVersionNewer("1.9.9", "v2.0.0"))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("1.5.1", "v1.5.1"))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("1.5.1", "1.5.0"))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("2.0.0", "v1.9.9"))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("1.5.1", "invalid"))
    }
}
