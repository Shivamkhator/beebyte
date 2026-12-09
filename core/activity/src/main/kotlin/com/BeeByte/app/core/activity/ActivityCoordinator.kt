package com.BeeByte.app.core.activity

import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.GestureConfig
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandPositionOffset
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.OverlayServiceStatus
import com.BeeByte.app.core.model.normalizePriorityOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Coordinates simultaneous [LiveActivity] items, horizontal swiping between active compact pills,
 * multi-card expanded stacks, and configuration streams.
 */
class ActivityCoordinator : ActivityEventSink {

    private val mutex = Mutex()
    private val activeActivities = linkedMapOf<ActivityId, LiveActivity>()
    private var selectedPrimaryId: ActivityId? = null
    private var blankSlotSelected: Boolean = false

    private val _uiState = MutableStateFlow(IslandUiState())
    val uiState: StateFlow<IslandUiState> = _uiState.asStateFlow()

    suspend fun setServiceStatus(status: OverlayServiceStatus) {
        mutex.withLock {
            _uiState.update { it.copy(serviceStatus = status) }
        }
    }

    suspend fun setPresentationMode(mode: IslandPresentationMode) {
        mutex.withLock {
            _uiState.update { it.copy(presentationMode = mode) }
        }
    }

    suspend fun updateOffset(offset: IslandPositionOffset) {
        mutex.withLock {
            _uiState.update { it.copy(offset = offset) }
        }
    }

    suspend fun updateLandscapeOffset(offset: IslandPositionOffset) {
        mutex.withLock {
            _uiState.update { it.copy(landscapeOffset = offset) }
        }
    }

    suspend fun updateExpandedOffset(offset: IslandPositionOffset) {
        mutex.withLock {
            _uiState.update { it.copy(expandedOffset = offset) }
        }
    }

    suspend fun updateBatteryPercent(percent: Int) {
        val safe = percent.coerceIn(0, 100)
        mutex.withLock {
            _uiState.update { it.copy(batteryPercent = safe) }
        }
    }

    suspend fun setTemporarilyHidden(hidden: Boolean) {
        mutex.withLock {
            _uiState.update { it.copy(isTemporarilyHidden = hidden) }
        }
    }

    suspend fun updateAppearanceConfig(config: IslandAppearanceConfig) {
        val safe = config.clamped()
        mutex.withLock {
            _uiState.update { it.copy(appearanceConfig = safe) }
            recomputePrimaryLocked()
        }
    }

    suspend fun updateCameraCutout(config: CameraCutoutConfig) {
        val safe = config.clamped()
        mutex.withLock {
            _uiState.update { it.copy(cameraCutout = safe) }
        }
    }

    suspend fun updateGestureConfig(config: GestureConfig) {
        mutex.withLock {
            _uiState.update { it.copy(gestures = config) }
        }
    }

    suspend fun updateEventToggles(toggles: EventTogglesConfig) {
        mutex.withLock {
            _uiState.update { it.copy(eventToggles = toggles) }
        }
    }

    suspend fun updatePriorityOrder(order: List<ActivitySource>) {
        val clean = normalizePriorityOrder(order)
        mutex.withLock {
            _uiState.update { it.copy(priorityOrder = clean) }
            selectedPrimaryId = null
            recomputePrimaryLocked()
        }
    }

    suspend fun updatePetShortcuts(packages: List<String>) {
        val clean = packages
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(IslandAppearanceConfig.MAX_PET_SHORTCUTS)
        mutex.withLock {
            _uiState.update { it.copy(petShortcuts = clean) }
        }
    }

    suspend fun setCalibratingCamera(calibrating: Boolean) {
        mutex.withLock {
            _uiState.update { it.copy(isCalibratingCamera = calibrating) }
        }
    }

    suspend fun setCalibratingPosition(calibrating: Boolean, expandedMode: Boolean = false) {
        mutex.withLock {
            _uiState.update {
                it.copy(
                    isCalibratingPosition = calibrating,
                    isCalibratingExpandedPosition = if (calibrating) expandedMode else false
                )
            }
        }
    }

    /**
     * Cycles the featured compact view left/right across all active activities plus the
     * Blank (default idle) slot so users can still keep media/events running quietly.
     */
    suspend fun cyclePrimaryActivity(delta: Int) {
        mutex.withLock {
            val ordered = sortedActivitiesLocked()
            if (ordered.isEmpty()) {
                blankSlotSelected = false
                return
            }
            val totalSlots = ordered.size + 1 // extra slot is Blank/Default
            val currentIdx = if (blankSlotSelected) {
                ordered.size
            } else {
                ordered.indexOfFirst { it.id == selectedPrimaryId }.takeIf { it >= 0 } ?: 0
            }
            val nextIdx = Math.floorMod(currentIdx + delta, totalSlots)
            if (nextIdx == ordered.size) {
                blankSlotSelected = true
            } else {
                blankSlotSelected = false
                selectedPrimaryId = ordered[nextIdx].id
            }
            recomputePrimaryLocked()
        }
    }

    override suspend fun upsertActivity(activity: LiveActivity) {
        mutex.withLock {
            val isNew = !activeActivities.containsKey(activity.id)
            activeActivities[activity.id] = activity
            if (!blankSlotSelected && (isNew || selectedPrimaryId == null)) {
                selectedPrimaryId = activity.id
            }
            recomputePrimaryLocked()
        }
    }

    override suspend fun removeActivity(id: ActivityId) {
        mutex.withLock {
            activeActivities.remove(id)
            if (selectedPrimaryId == id) {
                selectedPrimaryId = null
                blankSlotSelected = false
            }
            recomputePrimaryLocked()
        }
    }

    suspend fun clearAll() {
        mutex.withLock {
            activeActivities.clear()
            selectedPrimaryId = null
            blankSlotSelected = false
            _uiState.update { current ->
                current.copy(
                    primaryActivity = null,
                    secondaryActivity = null,
                    activeActivities = emptyList(),
                    isBlankMode = false,
                    presentationMode = IslandPresentationMode.IDLE
                )
            }
        }
    }

    private fun sortedActivitiesLocked(): List<LiveActivity> {
        val order = _uiState.value.priorityOrder
        return activeActivities.values.sortedWith(
            compareBy<LiveActivity> { activity ->
                val idx = order.indexOf(activity.source)
                if (idx >= 0) idx else Int.MAX_VALUE
            }
                .thenByDescending { it.priority }
                .thenByDescending { it.updatedAtEpochMs }
        )
    }

    private fun recomputePrimaryLocked() {
        val ordered = sortedActivitiesLocked()
        if (ordered.isEmpty()) {
            blankSlotSelected = false
            _uiState.update { current ->
                current.copy(
                    primaryActivity = null,
                    secondaryActivity = null,
                    activeActivities = emptyList(),
                    isBlankMode = false,
                    presentationMode = IslandPresentationMode.IDLE
                )
            }
            return
        }

        if (blankSlotSelected) {
            _uiState.update { current ->
                val nextMode = if (current.presentationMode == IslandPresentationMode.EXPANDED) {
                    IslandPresentationMode.EXPANDED
                } else {
                    IslandPresentationMode.COMPACT
                }
                current.copy(
                    primaryActivity = null,
                    secondaryActivity = ordered.first(),
                    activeActivities = ordered,
                    isBlankMode = true,
                    presentationMode = nextMode
                )
            }
            return
        }

        val chosenPrimary = ordered.firstOrNull { it.id == selectedPrimaryId }
            ?: ordered.firstOrNull().also { selectedPrimaryId = it?.id }

        val orderedWithPrimaryFirst = if (chosenPrimary != null) {
            listOf(chosenPrimary) + ordered.filter { it.id != chosenPrimary.id }
        } else {
            ordered
        }

        _uiState.update { current ->
            val splitSecondary = if (current.appearanceConfig.dualSplitEnabled) {
                orderedWithPrimaryFirst.getOrNull(1)
            } else {
                null
            }
            val nextMode = when {
                chosenPrimary == null -> IslandPresentationMode.IDLE
                current.presentationMode == IslandPresentationMode.EXPANDED -> IslandPresentationMode.EXPANDED
                splitSecondary != null -> IslandPresentationMode.DUAL_SPLIT
                else -> IslandPresentationMode.COMPACT
            }
            current.copy(
                primaryActivity = chosenPrimary,
                secondaryActivity = splitSecondary,
                activeActivities = orderedWithPrimaryFirst,
                isBlankMode = false,
                presentationMode = nextMode
            )
        }
    }
}
