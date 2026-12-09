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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

internal object RichNotificationBus {
    private val snapshots = MutableStateFlow<Map<String, RawNotificationSnapshot>>(emptyMap())
    val active: StateFlow<Map<String, RawNotificationSnapshot>> = snapshots.asStateFlow()

    private val _postedEvents = MutableSharedFlow<RawNotificationSnapshot>(extraBufferCapacity = 16)
    val postedEvents: SharedFlow<RawNotificationSnapshot> = _postedEvents.asSharedFlow()

    private val _removedKeys = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val removedKeys: SharedFlow<String> = _removedKeys.asSharedFlow()

    fun replaceAll(items: List<RawNotificationSnapshot>) {
        snapshots.value = items.associateBy { it.key }
    }

    fun upsert(item: RawNotificationSnapshot, notifyNewPost: Boolean = true) {
        snapshots.update { it + (item.key to item) }
        if (notifyNewPost) {
            _postedEvents.tryEmit(item)
        }
    }

    fun remove(key: String) {
        snapshots.update { it - key }
        _removedKeys.tryEmit(key)
    }

    fun clear() {
        snapshots.value = emptyMap()
    }
}

/**
 * Publishes all active Clock/Timer/Stopwatch and Delivery/Download Progress (Zomato, Swiggy,
 * Android DownloadManager) Live Activities from [RichNotificationBus], keyed per notification.
 */
@Singleton
class ClockAndProgressMonitor @Inject constructor(
    private val activitySink: ActivityEventSink
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    private var activeClockIds = emptySet<ActivityId>()
    private var activeProgressIds = emptySet<ActivityId>()

    @Volatile
    private var timerEnabled = true

    @Volatile
    private var progressEnabled = true

    fun setToggles(timer: Boolean, progress: Boolean) {
        timerEnabled = timer
        progressEnabled = progress
        if (!timer && activeClockIds.isNotEmpty()) {
            val ids = activeClockIds
            activeClockIds = emptySet()
            scope.launch { ids.forEach { activitySink.removeActivity(it) } }
        }
        if (!progress && activeProgressIds.isNotEmpty()) {
            val ids = activeProgressIds
            activeProgressIds = emptySet()
            scope.launch { ids.forEach { activitySink.removeActivity(it) } }
        }
    }

    fun start() {
        if (observerJob != null) return
        observerJob = scope.launch {
            RichNotificationBus.active.collectLatest { map ->
                val now = System.currentTimeMillis()
                val nextClocks = linkedSetOf<ActivityId>()
                val nextProgress = linkedSetOf<ActivityId>()

                if (timerEnabled) {
                    map.values.forEach { raw ->
                        val clock = LiveActivityNotificationMappers.parseClock(raw) ?: return@forEach
                        val id = ActivityId("timer:${raw.key}")
                        nextClocks += id
                        activitySink.upsertActivity(
                            LiveActivity(
                                id = id,
                                source = ActivitySource.TIMER,
                                priority = ActivityPriority.HIGH,
                                title = clock.label,
                                clock = clock,
                                updatedAtEpochMs = now
                            )
                        )
                    }
                }

                if (progressEnabled) {
                    map.values.forEach { raw ->
                        val progress = LiveActivityNotificationMappers.parseProgress(raw)
                            ?: return@forEach
                        val id = ActivityId("progress:${raw.key}")
                        nextProgress += id
                        activitySink.upsertActivity(
                            LiveActivity(
                                id = id,
                                source = ActivitySource.DOWNLOAD,
                                priority = ActivityPriority.HIGH,
                                title = progress.title,
                                subtitle = progress.subtitle,
                                progress = progress,
                                updatedAtEpochMs = now
                            )
                        )
                    }
                }

                (activeClockIds - nextClocks).forEach { activitySink.removeActivity(it) }
                (activeProgressIds - nextProgress).forEach { activitySink.removeActivity(it) }
                activeClockIds = nextClocks
                activeProgressIds = nextProgress
            }
        }
    }

    fun stop() {
        observerJob?.cancel()
        observerJob = null
        val clocks = activeClockIds
        val progresses = activeProgressIds
        activeClockIds = emptySet()
        activeProgressIds = emptySet()
        scope.launch {
            clocks.forEach { activitySink.removeActivity(it) }
            progresses.forEach { activitySink.removeActivity(it) }
        }
    }
}
