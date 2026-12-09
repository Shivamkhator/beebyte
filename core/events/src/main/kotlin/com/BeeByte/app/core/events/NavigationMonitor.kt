package com.BeeByte.app.core.events

import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.LiveActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

internal object NavigationNotificationBus {
    private val activeByKey = MutableStateFlow<Map<String, RawNavigationNotification>>(emptyMap())
    val activeNotifications: StateFlow<Map<String, RawNavigationNotification>> =
        activeByKey.asStateFlow()

    fun replaceAll(items: List<RawNavigationNotification>) {
        activeByKey.value = items.associateBy { it.key }
    }

    fun upsert(item: RawNavigationNotification) {
        activeByKey.update { current -> current + (item.key to item) }
    }

    fun remove(key: String) {
        activeByKey.update { current -> current - key }
    }

    fun clear() {
        activeByKey.value = emptyMap()
    }
}

/**
 * Monitors local turn-by-turn Maps notifications via [BeeByteNotificationListenerService]
 * and publishes active [ActivitySource.NAVIGATION] Live Activities keyed by notification.
 */
@Singleton
class NavigationMonitor @Inject constructor(
    private val activitySink: ActivityEventSink
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var activeIds = emptySet<ActivityId>()

    fun start() {
        if (observerJob != null) return
        observerJob = scope.launch {
            NavigationNotificationBus.activeNotifications.collectLatest { map ->
                val now = System.currentTimeMillis()
                val nextIds = linkedSetOf<ActivityId>()

                map.values.forEach { raw ->
                    val payload = NavigationNotificationMapper.toPayload(raw) ?: return@forEach
                    val id = ActivityId("navigation:${raw.key}")
                    nextIds += id
                    activitySink.upsertActivity(
                        LiveActivity(
                            id = id,
                            source = ActivitySource.NAVIGATION,
                            priority = ActivityPriority.HIGH,
                            title = payload.instruction,
                            subtitle = payload.etaText.ifBlank { payload.appName },
                            navigation = payload,
                            updatedAtEpochMs = now
                        )
                    )
                }

                (activeIds - nextIds).forEach { activitySink.removeActivity(it) }
                activeIds = nextIds
            }
        }
    }

    fun stop() {
        observerJob?.cancel()
        observerJob = null
        val ids = activeIds
        activeIds = emptySet()
        scope.launch {
            ids.forEach { activitySink.removeActivity(it) }
        }
    }
}
