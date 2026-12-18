package com.yadikhwa.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStatusTest {

    @Test
    fun `missing any of the 4 verifiable permissions triggers red banner and reports exact count`() {
        val status = PermissionStatus(
            hasOverlay = true,
            hasUsageAccess = false,
            hasNotifications = true,
            isBatteryUnrestricted = false,
            isHonorOrHuaweiDevice = false
        )
        assertTrue(status.requiresRedPermissionBanner(honorAppLaunchConfirmed = false))
        assertEquals(2, status.missingRequiredCount(honorAppLaunchConfirmed = false))
        assertFalse(status.allFourPermissionsGranted)
    }

    @Test
    fun `non Honor or Huawei device clears red banner once all 4 permissions are granted`() {
        val status = PermissionStatus(
            hasOverlay = true,
            hasUsageAccess = true,
            hasNotifications = true,
            isBatteryUnrestricted = true,
            isHonorOrHuaweiDevice = false
        )
        assertTrue(status.allFourPermissionsGranted)
        assertFalse(status.requiresRedPermissionBanner(honorAppLaunchConfirmed = false))
        assertEquals(0, status.missingRequiredCount(honorAppLaunchConfirmed = false))
    }

    @Test
    fun `Honor or Huawei device keeps red banner until App Launch is also confirmed`() {
        val status = PermissionStatus(
            hasOverlay = true,
            hasUsageAccess = true,
            hasNotifications = true,
            isBatteryUnrestricted = true,
            isHonorOrHuaweiDevice = true
        )
        assertTrue(status.allFourPermissionsGranted)
        assertTrue(status.requiresRedPermissionBanner(honorAppLaunchConfirmed = false))
        assertEquals(1, status.missingRequiredCount(honorAppLaunchConfirmed = false))

        assertFalse(status.requiresRedPermissionBanner(honorAppLaunchConfirmed = true))
        assertEquals(0, status.missingRequiredCount(honorAppLaunchConfirmed = true))
    }
}
