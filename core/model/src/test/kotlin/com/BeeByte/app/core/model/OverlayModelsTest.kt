package com.BeeByte.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayModelsTest {

    @Test
    fun `isCoreReady requires overlay permission`() {
        val missingOverlay = OverlayPermissionState(
            canDrawOverlays = false,
            notificationListenerEnabled = true
        )
        assertFalse(missingOverlay.isCoreReady)

        val grantedOverlay = OverlayPermissionState(
            canDrawOverlays = true,
            notificationListenerEnabled = false
        )
        assertTrue(grantedOverlay.isCoreReady)
    }

    @Test
    fun `activity priority ordering preserves expected precedence`() {
        assertTrue(ActivityPriority.CRITICAL > ActivityPriority.HIGH)
        assertTrue(ActivityPriority.HIGH > ActivityPriority.NORMAL)
        assertTrue(ActivityPriority.NORMAL > ActivityPriority.LOW)
        assertEquals(ActivityPriority.LOW > ActivityPriority.AMBIENT, true)
        assertEquals(IslandPresentationMode.IDLE, IslandUiState().presentationMode)
        val reordered = normalizePriorityOrder(listOf(ActivitySource.MEDIA, ActivitySource.CALL))
        assertEquals(ActivitySource.MEDIA, reordered.first())
        assertEquals(DEFAULT_ACTIVITY_PRIORITY_ORDER.size, reordered.size)
    }

    @Test
    fun `appearance config clamps width and durations into valid bounds`() {
        val raw = IslandAppearanceConfig(
            widthPercent = 300,
            compactHeightDp = 12,
            expandedWidthDp = 900,
            expandedHeightDp = 999,
            autoCollapseSeconds = -4,
            memoryDurationSeconds = 99
        ).clamped()

        assertEquals(IslandAppearanceConfig.MAX_WIDTH_PERCENT, raw.widthPercent)
        assertEquals(IslandAppearanceConfig.MIN_COMPACT_HEIGHT_DP, raw.compactHeightDp)
        assertEquals(IslandAppearanceConfig.MAX_EXPANDED_WIDTH_DP, raw.expandedWidthDp)
        assertEquals(IslandAppearanceConfig.MAX_EXPANDED_HEIGHT_DP, raw.expandedHeightDp)
        assertEquals(0, raw.autoCollapseSeconds)
        assertEquals(IslandAppearanceConfig.DEFAULT_MEMORY_DURATION_SECONDS, raw.memoryDurationSeconds)
        assertEquals(5, raw.memoryDurationSeconds)
    }

    @Test
    fun `camera cutout clamps circle diameter and offsets into valid bounds`() {
        val clamped = CameraCutoutConfig(
            enabled = true,
            diameterDp = 120,
            offsetXDp = -300f,
            offsetYDp = 90f
        ).clamped()

        assertEquals(CameraCutoutConfig.MAX_DIAMETER_DP, clamped.diameterDp)
        assertEquals(CameraCutoutConfig.MIN_OFFSET_X_DP, clamped.offsetXDp, 0.01f)
        assertEquals(CameraCutoutConfig.MAX_OFFSET_Y_DP, clamped.offsetYDp, 0.01f)
    }

    @Test
    fun `notification package filter supports both blocklist and allowlist modes`() {
        val blocklist = EventTogglesConfig(
            notificationAllowlistMode = false,
            filteredNotificationPackages = setOf("com.noisy.app")
        )
        assertFalse(blocklist.isPackageAllowedForNotifications("com.noisy.app"))
        assertTrue(blocklist.isPackageAllowedForNotifications("com.whatsapp"))

        val allowlist = EventTogglesConfig(
            notificationAllowlistMode = true,
            filteredNotificationPackages = setOf("com.whatsapp")
        )
        assertTrue(allowlist.isPackageAllowedForNotifications("com.whatsapp"))
        assertFalse(allowlist.isPackageAllowedForNotifications("com.noisy.app"))
    }
}
