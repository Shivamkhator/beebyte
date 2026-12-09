package com.BeeByte.app.permissions

import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import com.BeeByte.app.core.events.BeeByteNotificationListenerService
import com.BeeByte.app.core.model.OverlayPermissionState
import com.BeeByte.app.core.overlay.AccessibilityOverlayHost
import com.BeeByte.app.core.overlay.BeeByteAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Inspects OS permission grants needed for BeeByte overlay, media, maps navigation,
 * and background execution resilience.
 */
@Singleton
class PermissionChecker @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun currentState(): OverlayPermissionState {
        val canDrawOverlays = Settings.canDrawOverlays(context)
        val accessibilityOverlayEnabled =
            AccessibilityOverlayHost.isConnected() || isAccessibilityServiceEnabledInSettings()
        val notificationListenerEnabled = BeeByteNotificationListenerService.isEnabled(context)
        val batteryOptimizationIgnored = context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return OverlayPermissionState(
            canDrawOverlays = canDrawOverlays,
            accessibilityOverlayEnabled = accessibilityOverlayEnabled,
            notificationListenerEnabled = notificationListenerEnabled,
            batteryOptimizationIgnored = batteryOptimizationIgnored
        )
    }

    private fun isAccessibilityServiceEnabledInSettings(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expectedComponent = ComponentName(context, BeeByteAccessibilityService::class.java)
        return enabledServices
            .split(':')
            .any { ComponentName.unflattenFromString(it.trim()) == expectedComponent }
    }
}
