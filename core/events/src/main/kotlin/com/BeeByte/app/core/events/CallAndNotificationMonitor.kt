package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.LiveActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Publishes active Calls ([ActivitySource.CALL]), Screen Recording / Cast ([ActivitySource.SYSTEM]),
 * and transient Rich Notification Previews + OTPs ([ActivitySource.NOTIFICATION]).
 */
@Singleton
class CallAndNotificationMonitor @Inject constructor(
    private val activitySink: ActivityEventSink
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeObserverJob: Job? = null
    private var postedObserverJob: Job? = null
    private var removedObserverJob: Job? = null
    private val notifExpiryJobs = linkedMapOf<String, Job>()

    private var activeCallIds = emptySet<ActivityId>()
    private var activeScreenRecordIds = emptySet<ActivityId>()

    @Volatile
    private var toggles = EventTogglesConfig()

    fun setEventToggles(config: EventTogglesConfig) {
        toggles = config
        if (!config.callsEnabled && activeCallIds.isNotEmpty()) {
            val toClear = activeCallIds
            activeCallIds = emptySet()
            scope.launch { toClear.forEach { activitySink.removeActivity(it) } }
        }
        if (!config.screenRecordingEnabled && activeScreenRecordIds.isNotEmpty()) {
            val toClear = activeScreenRecordIds
            activeScreenRecordIds = emptySet()
            scope.launch { toClear.forEach { activitySink.removeActivity(it) } }
        }
        if (!config.notificationsEnabled) {
            clearAllTransientNotifications()
        }
    }

    fun start() {
        if (activeObserverJob != null) return

        activeObserverJob = scope.launch {
            RichNotificationBus.active.collectLatest { map ->
                val now = System.currentTimeMillis()
                val nextCallIds = linkedSetOf<ActivityId>()
                val nextScreenRecordIds = linkedSetOf<ActivityId>()

                if (toggles.callsEnabled) {
                    map.values.forEach { raw ->
                        val call = LiveActivityNotificationMappers.parseCall(raw) ?: return@forEach
                        val id = ActivityId("call:${raw.key}")
                        nextCallIds += id
                        activitySink.upsertActivity(
                            LiveActivity(
                                id = id,
                                source = ActivitySource.CALL,
                                priority = ActivityPriority.CRITICAL,
                                title = call.callerName,
                                subtitle = call.statusText,
                                call = call,
                                updatedAtEpochMs = now
                            )
                        )
                    }
                }

                if (toggles.screenRecordingEnabled) {
                    map.values.forEach { raw ->
                        val rec = LiveActivityNotificationMappers.parseScreenRecord(raw)
                            ?: return@forEach
                        val id = ActivityId("screenrec:${raw.key}")
                        nextScreenRecordIds += id
                        activitySink.upsertActivity(
                            LiveActivity(
                                id = id,
                                source = ActivitySource.SYSTEM,
                                priority = ActivityPriority.HIGH,
                                title = rec.label,
                                screenRecord = rec,
                                updatedAtEpochMs = now
                            )
                        )
                    }
                }

                (activeCallIds - nextCallIds).forEach { activitySink.removeActivity(it) }
                (activeScreenRecordIds - nextScreenRecordIds).forEach { activitySink.removeActivity(it) }
                activeCallIds = nextCallIds
                activeScreenRecordIds = nextScreenRecordIds
            }
        }

        postedObserverJob = scope.launch {
            RichNotificationBus.postedEvents.collect { raw ->
                if (!toggles.notificationsEnabled) return@collect
                if (raw.packageName == OWN_PACKAGE) return@collect
                if (!toggles.isPackageAllowedForNotifications(raw.packageName)) return@collect
                if (LiveActivityNotificationMappers.parseCall(raw) != null ||
                    LiveActivityNotificationMappers.parseClock(raw) != null ||
                    LiveActivityNotificationMappers.parseProgress(raw) != null ||
                    LiveActivityNotificationMappers.parseScreenRecord(raw) != null
                ) {
                    return@collect
                }

                val notif = LiveActivityNotificationMappers.parseRichNotification(raw)
                    ?: return@collect
                val id = ActivityId("notif:${raw.key}")
                val now = System.currentTimeMillis()
                activitySink.upsertActivity(
                    LiveActivity(
                        id = id,
                        source = ActivitySource.NOTIFICATION,
                        priority = if (notif.otpCode != null) ActivityPriority.HIGH else ActivityPriority.LOW,
                        title = notif.title,
                        subtitle = notif.text,
                        notification = notif,
                        updatedAtEpochMs = now,
                        expiresAtEpochMs = now + NOTIFICATION_TTL_MS
                    )
                )
                notifExpiryJobs.remove(raw.key)?.cancel()
                notifExpiryJobs[raw.key] = scope.launch {
                    delay(NOTIFICATION_TTL_MS)
                    notifExpiryJobs.remove(raw.key)
                    activitySink.removeActivity(id)
                }
            }
        }

        removedObserverJob = scope.launch {
            RichNotificationBus.removedKeys.collect { key ->
                notifExpiryJobs.remove(key)?.cancel()
                activitySink.removeActivity(ActivityId("notif:$key"))
            }
        }
    }

    fun stop() {
        activeObserverJob?.cancel()
        activeObserverJob = null
        postedObserverJob?.cancel()
        postedObserverJob = null
        removedObserverJob?.cancel()
        removedObserverJob = null

        val calls = activeCallIds
        val recs = activeScreenRecordIds
        activeCallIds = emptySet()
        activeScreenRecordIds = emptySet()
        clearAllTransientNotifications()
        scope.launch {
            calls.forEach { activitySink.removeActivity(it) }
            recs.forEach { activitySink.removeActivity(it) }
        }
    }

    private fun clearAllTransientNotifications() {
        val keys = notifExpiryJobs.keys.toList()
        notifExpiryJobs.values.forEach { it.cancel() }
        notifExpiryJobs.clear()
        scope.launch {
            keys.forEach { activitySink.removeActivity(ActivityId("notif:$it")) }
        }
    }

    private companion object {
        const val OWN_PACKAGE = "com.BeeByte.app"
        const val NOTIFICATION_TTL_MS = 6_500L
    }
}
