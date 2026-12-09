package com.BeeByte.app.core.model

/**
 * Pure-Kotlin sink for normalized live activity updates emitted by event monitors.
 */
interface ActivityEventSink {
    suspend fun upsertActivity(activity: LiveActivity)
    suspend fun removeActivity(id: ActivityId)
}

/**
 * Transport controls for the currently active media session.
 */
interface MediaTransportController {
    fun togglePlayPause()
    fun skipToNext()
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
}

/**
 * Flashlight brightness and toggle controls exposed to both the companion UI and floating island.
 */
interface FlashlightControllerContract {
    fun setBrightnessPercent(percent: Int)
    fun toggle()
    fun turnOff()
}

/**
 * Executes notification-backed actions (open app, tap action button, inline reply, dismiss, OTP copy).
 */
interface NotificationActionController {
    fun openNotification(notificationKey: String)
    fun triggerAction(notificationKey: String, actionId: String, replyText: String? = null)
    fun dismissNotification(notificationKey: String, activityId: ActivityId)
    fun copyText(label: String, text: String)
}
