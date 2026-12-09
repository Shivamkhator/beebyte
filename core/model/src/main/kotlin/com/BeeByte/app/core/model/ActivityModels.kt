package com.BeeByte.app.core.model

/**
 * Stable identifier for a live activity (e.g. `media:active`, `system:flashlight`, `charging:battery`).
 */
@JvmInline
value class ActivityId(val value: String)

/**
 * Origin category of a live activity. Used for filtering, icons, and prioritization defaults.
 */
enum class ActivitySource {
    SYSTEM,
    CHARGING,
    TIMER,
    MEDIA,
    NOTIFICATION,
    CALL,
    DOWNLOAD,
    NAVIGATION,
    PLUGIN
}

/**
 * Preemption priority ordered from lowest ([AMBIENT]) to highest ([CRITICAL]).
 */
enum class ActivityPriority {
    AMBIENT,
    LOW,
    NORMAL,
    HIGH,
    CRITICAL
}

/**
 * Visual state of the Live Activities overlay.
 */
enum class IslandPresentationMode {
    HIDDEN,
    IDLE,
    COMPACT,
    EXPANDED,
    DUAL_SPLIT
}

/**
 * Media-specific payload rendered in compact (rotating disc + wave) and expanded (controls) states.
 */
data class MediaActivityPayload(
    val title: String,
    val artist: String? = null,
    val packageName: String? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastPositionUpdateElapsedMs: Long = 0L,
    val artworkVersion: Long = 0L,
    val audioOutputLabel: String? = null,
    val canSkipPrevious: Boolean = true,
    val canSkipNext: Boolean = true,
    val canSeek: Boolean = true
)

/**
 * Flashlight-specific payload rendered in compact and expanded island states.
 * Retains [isOn] = false briefly in memory so the user can re-enable the torch from the island.
 */
data class FlashlightActivityPayload(
    val brightnessPercent: Int,
    val supportsBrightness: Boolean,
    val isOn: Boolean = true
)

/**
 * Charging-specific payload rendered with compact perimeter progress arc and rich expanded
 * electrical/thermal metrics (voltage, wattage, temperature).
 */
data class ChargingActivityPayload(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val sourceLabel: String = "Charging",
    val voltageVolts: Float? = null,
    val watts: Float? = null,
    val temperatureCelsius: Float? = null
)

/**
 * Turn-by-turn navigation maneuver icon classification parsed from map notifications.
 */
enum class NavigationManeuver {
    STRAIGHT,
    LEFT,
    RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    UTURN,
    ROUNDABOUT,
    ARRIVED
}

/**
 * Live Maps / turn-by-turn navigation payload extracted locally from ongoing notifications.
 */
data class NavigationActivityPayload(
    val instruction: String,
    val distanceText: String = "",
    val etaText: String = "",
    val destinationText: String = "",
    val maneuver: NavigationManeuver = NavigationManeuver.STRAIGHT,
    val appName: String = "Maps",
    val progressFraction: Float? = null,
    val notificationKey: String = ""
)

/**
 * Notification action button exposed on an expanded Live Activity card.
 */
data class NotificationActionSpec(
    val id: String,
    val title: String,
    val hasRemoteInput: Boolean = false
)

/**
 * Clock / Timer / Stopwatch live activity extracted from clock or chronometer notifications.
 */
data class ClockActivityPayload(
    val label: String,
    val baseElapsedRealtimeMs: Long,
    val isCountDown: Boolean,
    val isPaused: Boolean = false,
    val packageName: String = "",
    val notificationKey: String = "",
    val actions: List<NotificationActionSpec> = emptyList()
)

/**
 * Ongoing delivery (Zomato / Swiggy) or download progress live activity.
 */
data class ProgressActivityPayload(
    val appName: String,
    val title: String,
    val subtitle: String,
    val progress: Int,
    val maxProgress: Int,
    val indeterminate: Boolean = false,
    val packageName: String = "",
    val notificationKey: String = ""
)

/**
 * Incoming or ongoing voice/video call live activity.
 */
data class CallActivityPayload(
    val callerName: String,
    val statusText: String,
    val isIncoming: Boolean,
    val isOngoing: Boolean,
    val startElapsedRealtimeMs: Long = 0L,
    val packageName: String = "",
    val notificationKey: String = "",
    val actions: List<NotificationActionSpec> = emptyList()
)

/**
 * Rich notification preview live activity (messages, emails, OTP codes) with optional quick reply.
 */
data class NotificationActivityPayload(
    val appName: String,
    val packageName: String,
    val title: String,
    val text: String,
    val senderName: String? = null,
    val otpCode: String? = null,
    val notificationKey: String = "",
    val actions: List<NotificationActionSpec> = emptyList()
)

/**
 * Ongoing screen recording or screen casting indicator live activity.
 */
data class ScreenRecordActivityPayload(
    val label: String,
    val isCast: Boolean = false,
    val startElapsedRealtimeMs: Long = 0L,
    val notificationKey: String = "",
    val actions: List<NotificationActionSpec> = emptyList()
)

/**
 * Categorized system event alert types surfaced transiently on state changes.
 */
enum class SystemAlertType {
    LOW_BATTERY,
    WIFI,
    MOBILE_DATA,
    HEADPHONES,
    RINGER_MODE,
    BLUETOOTH,
    AIRPLANE_MODE,
    HOTSPOT,
    VPN,
    DO_NOT_DISTURB,
    ADAPTIVE_BRIGHTNESS,
    DARK_MODE,
    AUTO_ROTATE,
    USB_DEVICE
}

/**
 * Transient system state Live Activity banner (e.g. Wi-Fi, Bluetooth, Headphones, Low Battery).
 */
data class SystemAlertPayload(
    val eventType: SystemAlertType,
    val title: String,
    val subtitle: String,
    val isPositive: Boolean,
    val deviceName: String? = null,
    val batteryPercent: Int? = null
)

/**
 * Hardware state of the device torch / flashlight.
 */
data class FlashlightState(
    val isAvailable: Boolean = false,
    val supportsBrightness: Boolean = false,
    val maxStrengthLevel: Int = 1,
    val isOn: Boolean = false,
    val brightnessPercent: Int = 0
)

/**
 * Immutable domain model representing a single live activity rendered by BeeByte.
 */
data class LiveActivity(
    val id: ActivityId,
    val source: ActivitySource,
    val priority: ActivityPriority,
    val title: String,
    val subtitle: String? = null,
    val media: MediaActivityPayload? = null,
    val flashlight: FlashlightActivityPayload? = null,
    val charging: ChargingActivityPayload? = null,
    val navigation: NavigationActivityPayload? = null,
    val clock: ClockActivityPayload? = null,
    val progress: ProgressActivityPayload? = null,
    val call: CallActivityPayload? = null,
    val notification: NotificationActivityPayload? = null,
    val screenRecord: ScreenRecordActivityPayload? = null,
    val systemAlert: SystemAlertPayload? = null,
    val updatedAtEpochMs: Long,
    val expiresAtEpochMs: Long? = null
)
