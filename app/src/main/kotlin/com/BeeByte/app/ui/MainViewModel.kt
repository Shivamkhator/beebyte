package com.BeeByte.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.BeeByte.app.core.activity.ActivityCoordinator
import com.BeeByte.app.core.data.OverlayPreferencesRepository
import com.BeeByte.app.core.events.FlashlightController
import com.BeeByte.app.core.events.MediaSessionMonitor
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.ChargingDisplayMode
import com.BeeByte.app.core.model.DEFAULT_ACTIVITY_PRIORITY_ORDER
import com.BeeByte.app.core.model.DualIslandSide
import com.BeeByte.app.core.model.EventTogglesConfig
import com.BeeByte.app.core.model.FlashlightState
import com.BeeByte.app.core.model.GestureConfig
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandPositionOffset
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.OverlayPermissionState
import com.BeeByte.app.core.model.OverlayServiceStatus
import com.BeeByte.app.core.overlay.AccessibilityOverlayHost
import com.BeeByte.app.core.overlay.AppShortcutCatalog
import com.BeeByte.app.core.overlay.CachedShortcutApp
import com.BeeByte.app.core.overlay.OverlayWindowController
import com.BeeByte.app.permissions.PermissionChecker
import com.BeeByte.app.service.OverlayForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val permissions: OverlayPermissionState = OverlayPermissionState(
        canDrawOverlays = false,
        notificationListenerEnabled = false
    ),
    val islandState: IslandUiState = IslandUiState(),
    val isOverlayEnabledPreference: Boolean = false,
    val positionOffset: IslandPositionOffset = IslandPositionOffset(),
    val landscapeOffset: IslandPositionOffset = IslandPositionOffset(),
    val expandedOffset: IslandPositionOffset = IslandPositionOffset(xDp = 0f, yDp = 6f),
    val appearanceConfig: IslandAppearanceConfig = IslandAppearanceConfig(),
    val cameraCutout: CameraCutoutConfig = CameraCutoutConfig(),
    val gestures: GestureConfig = GestureConfig(),
    val eventToggles: EventTogglesConfig = EventTogglesConfig(),
    val priorityOrder: List<ActivitySource> = DEFAULT_ACTIVITY_PRIORITY_ORDER,
    val petShortcuts: List<String> = emptyList(),
    val flashlight: FlashlightState = FlashlightState()
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val permissionChecker: PermissionChecker,
    private val activityCoordinator: ActivityCoordinator,
    private val preferencesRepository: OverlayPreferencesRepository,
    private val mediaSessionMonitor: MediaSessionMonitor,
    private val flashlightController: FlashlightController,
    private val appShortcutCatalog: AppShortcutCatalog
) : ViewModel() {

    private val permissionState = MutableStateFlow(permissionChecker.currentState())
    private var calibrationTimerJob: Job? = null
    private var positionCalibrationTimerJob: Job? = null

    val installedApps: StateFlow<List<CachedShortcutApp>> = appShortcutCatalog.apps

    val uiState: StateFlow<HomeUiState> = combine(
        permissionState,
        activityCoordinator.uiState,
        preferencesRepository.isOverlayEnabled,
        preferencesRepository.positionOffset,
        preferencesRepository.landscapeOffset
    ) { permissions, island, enabledPref, offset, landscape ->
        HomeUiState(
            permissions = permissions,
            islandState = island,
            isOverlayEnabledPreference = enabledPref,
            positionOffset = offset,
            landscapeOffset = landscape
        )
    }.combine(flashlightController.flashlightState) { baseState, flashlight ->
        baseState.copy(flashlight = flashlight)
    }.combine(preferencesRepository.appearanceConfig) { baseState, config ->
        baseState.copy(appearanceConfig = config)
    }.combine(preferencesRepository.cameraCutout) { baseState, cutout ->
        baseState.copy(cameraCutout = cutout)
    }.combine(preferencesRepository.gestureConfig) { baseState, gestures ->
        baseState.copy(gestures = gestures)
    }.combine(preferencesRepository.eventToggles) { baseState, toggles ->
        baseState.copy(eventToggles = toggles)
    }.combine(preferencesRepository.priorityOrder) { baseState, order ->
        baseState.copy(priorityOrder = order)
    }.combine(preferencesRepository.expandedOffset) { baseState, exp ->
        baseState.copy(expandedOffset = exp)
    }.combine(preferencesRepository.petShortcuts) { baseState, shortcuts ->
        baseState.copy(petShortcuts = shortcuts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(
            permissions = permissionChecker.currentState(),
            flashlight = flashlightController.flashlightState.value
        )
    )

    init {
        flashlightController.start()
        appShortcutCatalog.preload()
        viewModelScope.launch {
            AccessibilityOverlayHost.service.collect {
                refreshPermissions()
            }
        }
        viewModelScope.launch {
            preferencesRepository.appearanceConfig.collect { config ->
                flashlightController.setMemoryDurationSeconds(config.memoryDurationSeconds)
                mediaSessionMonitor.setMemoryDurationSeconds(config.memoryDurationSeconds)
            }
        }
    }

    fun refreshPermissions() {
        val currentPerms = permissionChecker.currentState()
        permissionState.value = currentPerms

        val isRunning =
            activityCoordinator.uiState.value.serviceStatus == OverlayServiceStatus.RUNNING
        if (!currentPerms.isCoreReady && isRunning) {
            appContext.startService(OverlayForegroundService.createStopIntent(appContext))
        } else if (isRunning) {
            mediaSessionMonitor.refresh()
        }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        val currentPerms = permissionChecker.currentState()
        permissionState.value = currentPerms

        if (enabled && !currentPerms.isCoreReady) {
            return
        }

        if (enabled) {
            viewModelScope.launch {
                preferencesRepository.setOverlayEnabled(true)
            }
            runCatching {
                appContext.startForegroundService(
                    OverlayForegroundService.createStartIntent(appContext)
                )
            }
        } else {
            viewModelScope.launch {
                preferencesRepository.setOverlayEnabled(false)
                activityCoordinator.setServiceStatus(OverlayServiceStatus.STOPPED)
            }
            runCatching {
                appContext.startService(OverlayForegroundService.createStopIntent(appContext))
            }
        }
    }

    fun updateHorizontalOffset(xDp: Float) {
        val current = uiState.value.positionOffset
        viewModelScope.launch {
            preferencesRepository.setPositionOffset(current.copy(xDp = xDp))
            showPositionCalibrationMarker(expandedMode = false)
        }
    }

    fun updateVerticalOffset(yDp: Float) {
        val current = uiState.value.positionOffset
        viewModelScope.launch {
            preferencesRepository.setPositionOffset(current.copy(yDp = yDp))
            showPositionCalibrationMarker(expandedMode = false)
        }
    }

    fun resetPositionOffset() {
        viewModelScope.launch {
            preferencesRepository.setPositionOffset(IslandPositionOffset())
            preferencesRepository.setLandscapeOffset(IslandPositionOffset())
            preferencesRepository.setExpandedOffset(IslandPositionOffset(xDp = 0f, yDp = 6f))
            showPositionCalibrationMarker(expandedMode = false)
        }
    }

    fun updateLandscapeHorizontalOffset(xDp: Float) {
        val current = uiState.value.landscapeOffset
        viewModelScope.launch {
            preferencesRepository.setLandscapeOffset(current.copy(xDp = xDp))
            showPositionCalibrationMarker(expandedMode = false)
        }
    }

    fun updateLandscapeVerticalOffset(yDp: Float) {
        val current = uiState.value.landscapeOffset
        viewModelScope.launch {
            preferencesRepository.setLandscapeOffset(current.copy(yDp = yDp))
            showPositionCalibrationMarker(expandedMode = false)
        }
    }

    fun updateExpandedHorizontalOffset(xDp: Float) {
        val current = uiState.value.expandedOffset
        viewModelScope.launch {
            preferencesRepository.setExpandedOffset(current.copy(xDp = xDp))
            showPositionCalibrationMarker(expandedMode = true)
        }
    }

    fun updateExpandedVerticalOffset(yDp: Float) {
        val current = uiState.value.expandedOffset
        viewModelScope.launch {
            preferencesRepository.setExpandedOffset(current.copy(yDp = yDp))
            showPositionCalibrationMarker(expandedMode = true)
        }
    }

    private fun showPositionCalibrationMarker(expandedMode: Boolean) {
        positionCalibrationTimerJob?.cancel()
        positionCalibrationTimerJob = viewModelScope.launch {
            activityCoordinator.setCalibratingPosition(true, expandedMode = expandedMode)
            delay(2_500L)
            activityCoordinator.setCalibratingPosition(false, expandedMode = false)
        }
    }

    fun updateWidthPercent(percent: Int) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(widthPercent = percent))
        }
    }

    fun updateCompactHeightDp(heightDp: Int) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(compactHeightDp = heightDp))
        }
    }

    fun updateExpandedWidthDp(widthDp: Int) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(expandedWidthDp = widthDp))
        }
    }

    fun updateExpandedHeightDp(heightDp: Int) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(expandedHeightDp = heightDp))
        }
    }

    fun updateAutoCollapseSeconds(seconds: Int) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(autoCollapseSeconds = seconds))
        }
    }

    fun updateLockToCameraOrientation(locked: Boolean) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(lockToCameraOrientation = locked))
        }
    }

    fun updateChargingDisplayMode(mode: ChargingDisplayMode) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(chargingDisplayMode = mode))
        }
    }

    fun updateDualSplitEnabled(enabled: Boolean) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(dualSplitEnabled = enabled))
        }
    }

    fun updateDualIslandSide(side: DualIslandSide) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(dualIslandSide = side))
        }
    }

    fun updateHideInFullscreen(enabled: Boolean) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(hideInFullscreen = enabled))
        }
    }

    fun updateHideOnLockScreen(enabled: Boolean) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(hideOnLockScreen = enabled))
        }
    }

    fun movePriorityItem(source: ActivitySource, delta: Int) {
        val current = uiState.value.priorityOrder.toMutableList()
        val index = current.indexOf(source)
        if (index < 0) return
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return
        current.removeAt(index)
        current.add(targetIndex, source)
        viewModelScope.launch {
            preferencesRepository.setPriorityOrder(current)
        }
    }

    fun resetPriorityOrder() {
        viewModelScope.launch {
            preferencesRepository.setPriorityOrder(DEFAULT_ACTIVITY_PRIORITY_ORDER)
        }
    }

    fun updateAppearanceLocked(locked: Boolean) {
        val current = uiState.value.appearanceConfig
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(current.copy(isAppearanceLocked = locked))
        }
    }

    fun resetAppearanceConfig() {
        viewModelScope.launch {
            preferencesRepository.setAppearanceConfig(IslandAppearanceConfig())
        }
    }

    fun updateCameraEnabled(enabled: Boolean) {
        val current = uiState.value.cameraCutout
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(current.copy(enabled = enabled))
            if (enabled) showCameraCalibrationMarker() else hideCameraCalibrationMarker()
        }
    }

    fun updateCameraDiameterDp(diameterDp: Int) {
        val current = uiState.value.cameraCutout
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(current.copy(diameterDp = diameterDp))
            showCameraCalibrationMarker()
        }
    }

    fun updateCameraOffsetXDp(xDp: Float) {
        val current = uiState.value.cameraCutout
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(current.copy(offsetXDp = xDp))
            showCameraCalibrationMarker()
        }
    }

    fun updateCameraOffsetYDp(yDp: Float) {
        val current = uiState.value.cameraCutout
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(current.copy(offsetYDp = yDp))
            showCameraCalibrationMarker()
        }
    }

    fun autoDetectCameraCutout() {
        val detected = OverlayWindowController.detectDisplayCutoutConfig(appContext) ?: return
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(detected)
            showCameraCalibrationMarker()
        }
    }

    private fun showCameraCalibrationMarker() {
        calibrationTimerJob?.cancel()
        calibrationTimerJob = viewModelScope.launch {
            activityCoordinator.setCalibratingCamera(true)
            delay(2_800L)
            activityCoordinator.setCalibratingCamera(false)
        }
    }

    private fun hideCameraCalibrationMarker() {
        calibrationTimerJob?.cancel()
        viewModelScope.launch {
            activityCoordinator.setCalibratingCamera(false)
        }
    }

    fun resetCameraCutout() {
        viewModelScope.launch {
            preferencesRepository.setCameraCutout(CameraCutoutConfig())
        }
    }

    fun updateGestureConfig(config: GestureConfig) {
        viewModelScope.launch {
            preferencesRepository.setGestureConfig(config)
        }
    }

    fun updateEventToggles(toggles: EventTogglesConfig) {
        viewModelScope.launch {
            preferencesRepository.setEventToggles(toggles)
        }
    }

    fun setNotificationAllowlistMode(allowlistMode: Boolean) {
        val current = uiState.value.eventToggles
        viewModelScope.launch {
            preferencesRepository.setEventToggles(
                current.copy(notificationAllowlistMode = allowlistMode)
            )
        }
    }

    fun toggleFilteredNotificationPackage(packageName: String) {
        val current = uiState.value.eventToggles
        val nextSet = if (packageName in current.filteredNotificationPackages) {
            current.filteredNotificationPackages - packageName
        } else {
            current.filteredNotificationPackages + packageName
        }
        viewModelScope.launch {
            preferencesRepository.setEventToggles(current.copy(filteredNotificationPackages = nextSet))
        }
    }

    fun toggleHiddenOverlayPackage(packageName: String) {
        val current = uiState.value.eventToggles
        val nextSet = if (packageName in current.hiddenOverlayPackages) {
            current.hiddenOverlayPackages - packageName
        } else {
            current.hiddenOverlayPackages + packageName
        }
        viewModelScope.launch {
            preferencesRepository.setEventToggles(current.copy(hiddenOverlayPackages = nextSet))
        }
    }

    fun togglePetShortcut(packageName: String) {
        val current = uiState.value.petShortcuts
        val updated = if (packageName in current) {
            current - packageName
        } else if (current.size < IslandAppearanceConfig.MAX_PET_SHORTCUTS) {
            current + packageName
        } else {
            current
        }
        viewModelScope.launch {
            preferencesRepository.setPetShortcuts(updated)
        }
    }

    fun clearPetShortcuts() {
        viewModelScope.launch {
            preferencesRepository.setPetShortcuts(emptyList())
        }
    }

    fun toggleFlashlight() {
        flashlightController.toggle()
    }

    fun setFlashlightBrightness(percent: Int) {
        flashlightController.setBrightnessPercent(percent)
    }
}
