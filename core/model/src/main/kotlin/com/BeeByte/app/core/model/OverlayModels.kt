package com.BeeByte.app.core.model

/**
 * User-calibrated offset from the anchor position (top-center / cutout) in density-independent pixels.
 */
data class IslandPositionOffset(
    val xDp: Float = 0f,
    val yDp: Float = 4f
)

/**
 * Circular dead-zone marking the physical front camera punch-hole so Live Activities never
 * place text, icons, or percentages inside the obstructed area.
 */
data class CameraCutoutConfig(
    val enabled: Boolean = true,
    val diameterDp: Int = DEFAULT_DIAMETER_DP,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = DEFAULT_OFFSET_Y_DP
) {
    fun clamped(): CameraCutoutConfig = CameraCutoutConfig(
        enabled = enabled,
        diameterDp = diameterDp.coerceIn(MIN_DIAMETER_DP, MAX_DIAMETER_DP),
        offsetXDp = offsetXDp.coerceIn(MIN_OFFSET_X_DP, MAX_OFFSET_X_DP),
        offsetYDp = offsetYDp.coerceIn(MIN_OFFSET_Y_DP, MAX_OFFSET_Y_DP)
    )

    companion object {
        const val MIN_DIAMETER_DP = 14
        const val MAX_DIAMETER_DP = 48
        const val DEFAULT_DIAMETER_DP = 28

        const val MIN_OFFSET_X_DP = -80f
        const val MAX_OFFSET_X_DP = 80f

        const val MIN_OFFSET_Y_DP = -12f
        const val MAX_OFFSET_Y_DP = 40f
        const val DEFAULT_OFFSET_Y_DP = 8f
    }
}

/**
 * Actions assignable to Single Tap, Double Tap, or Long Press on an active Live Activities capsule.
 */
enum class IslandGestureAction {
    EXPAND_OR_COLLAPSE,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREVIOUS,
    OPEN_ACTIVE_APP,
    DISMISS_ACTIVITY,
    TOGGLE_FLASHLIGHT,
    TAKE_SCREENSHOT,
    LAUNCH_APP,
    NONE
}

/**
 * User-configured gesture shortcuts and haptic feedback preferences.
 */
data class GestureConfig(
    val singleTap: IslandGestureAction = IslandGestureAction.EXPAND_OR_COLLAPSE,
    val singleTapAppPackage: String? = null,
    val doubleTap: IslandGestureAction = IslandGestureAction.NONE,
    val doubleTapAppPackage: String? = null,
    val longPress: IslandGestureAction = IslandGestureAction.OPEN_ACTIVE_APP,
    val longPressAppPackage: String? = null,
    val hapticFeedbackEnabled: Boolean = true
)

enum class ChargingDisplayMode {
    BRIEF_5S,
    ALWAYS_WHILE_CHARGING
}

enum class DualIslandSide {
    LEFT,
    RIGHT
}

/**
 * Fine-grained switches for every supported Live Activity and System Event source.
 */
data class EventTogglesConfig(
    val mediaEnabled: Boolean = true,
    val callsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val navigationEnabled: Boolean = true,
    val progressEnabled: Boolean = true,
    val timerEnabled: Boolean = true,
    val screenRecordingEnabled: Boolean = true,
    val chargingEnabled: Boolean = true,
    val lowBatteryEnabled: Boolean = true,
    val flashlightEnabled: Boolean = true,
    val wifiAlertsEnabled: Boolean = true,
    val mobileDataAlertsEnabled: Boolean = true,
    val headphoneAlertsEnabled: Boolean = true,
    val ringerModeAlertsEnabled: Boolean = true,
    val bluetoothAlertsEnabled: Boolean = true,
    val airplaneAlertsEnabled: Boolean = true,
    val hotspotAlertsEnabled: Boolean = true,
    val vpnAlertsEnabled: Boolean = true,
    val dndAlertsEnabled: Boolean = true,
    val adaptiveBrightnessAlertsEnabled: Boolean = true,
    val darkModeAlertsEnabled: Boolean = true,
    val autoRotateAlertsEnabled: Boolean = true,
    val usbAlertsEnabled: Boolean = true,
    val notificationAllowlistMode: Boolean = false,
    val filteredNotificationPackages: Set<String> = emptySet(),
    val hiddenOverlayPackages: Set<String> = emptySet()
) {
    fun isPackageAllowedForNotifications(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return if (notificationAllowlistMode) {
            packageName in filteredNotificationPackages
        } else {
            packageName !in filteredNotificationPackages
        }
    }

    fun isSystemAlertEnabled(type: SystemAlertType): Boolean = when (type) {
        SystemAlertType.LOW_BATTERY -> lowBatteryEnabled
        SystemAlertType.WIFI -> wifiAlertsEnabled
        SystemAlertType.MOBILE_DATA -> mobileDataAlertsEnabled
        SystemAlertType.HEADPHONES -> headphoneAlertsEnabled
        SystemAlertType.RINGER_MODE -> ringerModeAlertsEnabled
        SystemAlertType.BLUETOOTH -> bluetoothAlertsEnabled
        SystemAlertType.AIRPLANE_MODE -> airplaneAlertsEnabled
        SystemAlertType.HOTSPOT -> hotspotAlertsEnabled
        SystemAlertType.VPN -> vpnAlertsEnabled
        SystemAlertType.DO_NOT_DISTURB -> dndAlertsEnabled
        SystemAlertType.ADAPTIVE_BRIGHTNESS -> adaptiveBrightnessAlertsEnabled
        SystemAlertType.DARK_MODE -> darkModeAlertsEnabled
        SystemAlertType.AUTO_ROTATE -> autoRotateAlertsEnabled
        SystemAlertType.USB_DEVICE -> usbAlertsEnabled
    }
}

/**
 * User-calibrated compact capsule & expanded card dimensions, camera-anchored orientation lock,
 * memory retention, and auto-collapse timing.
 */
data class IslandAppearanceConfig(
    val widthPercent: Int = DEFAULT_WIDTH_PERCENT,
    val compactHeightDp: Int = DEFAULT_COMPACT_HEIGHT_DP,
    val expandedWidthDp: Int = DEFAULT_EXPANDED_WIDTH_DP,
    val expandedHeightDp: Int = DEFAULT_EXPANDED_HEIGHT_DP,
    val autoCollapseSeconds: Int = DEFAULT_AUTO_COLLAPSE_SECONDS,
    val memoryDurationSeconds: Int = DEFAULT_MEMORY_DURATION_SECONDS,
    val lockToCameraOrientation: Boolean = true,
    val chargingDisplayMode: ChargingDisplayMode = ChargingDisplayMode.BRIEF_5S,
    val dualSplitEnabled: Boolean = true,
    val dualIslandSide: DualIslandSide = DualIslandSide.LEFT,
    val hideInFullscreen: Boolean = false,
    val hideOnLockScreen: Boolean = false,
    val isAppearanceLocked: Boolean = false
) {
    fun clamped(): IslandAppearanceConfig = copy(
        widthPercent = widthPercent.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT),
        compactHeightDp = compactHeightDp.coerceIn(MIN_COMPACT_HEIGHT_DP, MAX_COMPACT_HEIGHT_DP),
        expandedWidthDp = expandedWidthDp.coerceIn(
            MIN_EXPANDED_WIDTH_DP,
            MAX_EXPANDED_WIDTH_DP
        ),
        expandedHeightDp = expandedHeightDp.coerceIn(
            MIN_EXPANDED_HEIGHT_DP,
            MAX_EXPANDED_HEIGHT_DP
        ),
        autoCollapseSeconds = autoCollapseSeconds.coerceIn(0, MAX_AUTO_COLLAPSE_SECONDS),
        memoryDurationSeconds = memoryDurationSeconds.coerceIn(
            MIN_MEMORY_DURATION_SECONDS,
            MAX_MEMORY_DURATION_SECONDS
        ),
        dualSplitEnabled = true
    )

    companion object {
        const val MIN_WIDTH_PERCENT = 50
        const val MAX_WIDTH_PERCENT = 150
        const val DEFAULT_WIDTH_PERCENT = 100

        const val MIN_COMPACT_HEIGHT_DP = 30
        const val MAX_COMPACT_HEIGHT_DP = 48
        const val DEFAULT_COMPACT_HEIGHT_DP = 34

        const val MIN_EXPANDED_WIDTH_DP = 220
        const val MAX_EXPANDED_WIDTH_DP = 720
        const val DEFAULT_EXPANDED_WIDTH_DP = 340

        const val MIN_EXPANDED_HEIGHT_DP = 148
        const val MAX_EXPANDED_HEIGHT_DP = 260
        const val DEFAULT_EXPANDED_HEIGHT_DP = 192

        const val MAX_AUTO_COLLAPSE_SECONDS = 20
        const val DEFAULT_AUTO_COLLAPSE_SECONDS = 0

        const val MIN_MEMORY_DURATION_SECONDS = 5
        const val MAX_MEMORY_DURATION_SECONDS = 5
        const val DEFAULT_MEMORY_DURATION_SECONDS = 5

        const val MAX_PET_SHORTCUTS = 4
    }
}

/**
 * Snapshot of OS permissions relevant to BeeByte overlay, media, maps, and background resilience.
 */
data class OverlayPermissionState(
    val canDrawOverlays: Boolean,
    val notificationListenerEnabled: Boolean = false,
    val accessibilityOverlayEnabled: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
) {
    val isCoreReady: Boolean
        get() = canDrawOverlays || accessibilityOverlayEnabled

    val isEssentialReady: Boolean
        get() = isCoreReady && notificationListenerEnabled
}

/**
 * Lifecycle status of the Live Activities foreground service.
 */
enum class OverlayServiceStatus {
    STOPPED,
    RUNNING,
    PERMISSION_MISSING,
    ERROR
}

val DEFAULT_ACTIVITY_PRIORITY_ORDER: List<ActivitySource> = listOf(
    ActivitySource.CALL,
    ActivitySource.TIMER,
    ActivitySource.NAVIGATION,
    ActivitySource.DOWNLOAD,
    ActivitySource.NOTIFICATION,
    ActivitySource.CHARGING,
    ActivitySource.MEDIA,
    ActivitySource.SYSTEM
)

fun normalizePriorityOrder(order: List<ActivitySource>): List<ActivitySource> {
    val allowed = DEFAULT_ACTIVITY_PRIORITY_ORDER.toSet()
    val filtered = order.filter { it in allowed }.distinct()
    return filtered + DEFAULT_ACTIVITY_PRIORITY_ORDER.filterNot { it in filtered }
}

/**
 * Top-level UI state observed by the Live Activities overlay and companion dashboard.
 */
data class IslandUiState(
    val serviceStatus: OverlayServiceStatus = OverlayServiceStatus.STOPPED,
    val presentationMode: IslandPresentationMode = IslandPresentationMode.IDLE,
    val primaryActivity: LiveActivity? = null,
    val secondaryActivity: LiveActivity? = null,
    val activeActivities: List<LiveActivity> = emptyList(),
    val priorityOrder: List<ActivitySource> = DEFAULT_ACTIVITY_PRIORITY_ORDER,
    val offset: IslandPositionOffset = IslandPositionOffset(),
    val landscapeOffset: IslandPositionOffset = IslandPositionOffset(),
    val expandedOffset: IslandPositionOffset = IslandPositionOffset(xDp = 0f, yDp = 6f),
    val appearanceConfig: IslandAppearanceConfig = IslandAppearanceConfig(),
    val cameraCutout: CameraCutoutConfig = CameraCutoutConfig(),
    val gestures: GestureConfig = GestureConfig(),
    val eventToggles: EventTogglesConfig = EventTogglesConfig(),
    val petShortcuts: List<String> = emptyList(),
    val batteryPercent: Int = 0,
    val isCalibratingCamera: Boolean = false,
    val isCalibratingPosition: Boolean = false,
    val isCalibratingExpandedPosition: Boolean = false,
    val isTemporarilyHidden: Boolean = false,
    val isBlankMode: Boolean = false
)
