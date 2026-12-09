package com.BeeByte.app.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.BeeByte.app.MainActivity
import com.BeeByte.app.R
import com.BeeByte.app.core.activity.ActivityCoordinator
import com.BeeByte.app.core.data.OverlayPreferencesRepository
import com.BeeByte.app.core.events.CallAndNotificationMonitor
import com.BeeByte.app.core.events.ChargingMonitor
import com.BeeByte.app.core.events.ClockAndProgressMonitor
import com.BeeByte.app.core.events.FlashlightController
import com.BeeByte.app.core.events.MediaSessionMonitor
import com.BeeByte.app.core.events.NavigationMonitor
import com.BeeByte.app.core.events.NotificationActionStore
import com.BeeByte.app.core.events.SystemEventMonitor
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.ActivityPriority
import com.BeeByte.app.core.model.ActivitySource
import com.BeeByte.app.core.model.IslandGestureAction
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.OverlayServiceStatus
import com.BeeByte.app.core.overlay.AccessibilityOverlayHost
import com.BeeByte.app.core.overlay.AppShortcutCatalog
import com.BeeByte.app.core.overlay.OverlayWindowController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps BeeByte Live Activities, monitors, visibility rules, and gesture actions active.
 */
@AndroidEntryPoint
class OverlayForegroundService : Service() {

    @Inject lateinit var activityCoordinator: ActivityCoordinator
    @Inject lateinit var overlayController: OverlayWindowController
    @Inject lateinit var preferencesRepository: OverlayPreferencesRepository
    @Inject lateinit var mediaSessionMonitor: MediaSessionMonitor
    @Inject lateinit var flashlightController: FlashlightController
    @Inject lateinit var chargingMonitor: ChargingMonitor
    @Inject lateinit var navigationMonitor: NavigationMonitor
    @Inject lateinit var clockAndProgressMonitor: ClockAndProgressMonitor
    @Inject lateinit var callAndNotificationMonitor: CallAndNotificationMonitor
    @Inject lateinit var systemEventMonitor: SystemEventMonitor
    @Inject lateinit var notificationActionStore: NotificationActionStore
    @Inject lateinit var appShortcutCatalog: AppShortcutCatalog

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observingPreferences = false
    private var autoCollapseJob: Job? = null
    private val keyguardLocked = MutableStateFlow(false)
    private var keyguardReceiverRegistered = false

    private val keyguardReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshKeyguardState()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        appShortcutCatalog.preload()
        registerKeyguardReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NOTIFICATION_ID,
            buildServiceNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )

        if (intent?.action == ACTION_STOP) {
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        val hasOverlaySurfacePermission =
            Settings.canDrawOverlays(this) || AccessibilityOverlayHost.isConnected()
        if (!hasOverlaySurfacePermission) {
            Log.w(TAG, "Overlay permission missing; stopping service")
            serviceScope.launch {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.PERMISSION_MISSING)
                preferencesRepository.setOverlayEnabled(false)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val attached = overlayController.attach(
            uiState = activityCoordinator.uiState,
            mediaArtwork = mediaSessionMonitor.artwork,
            mediaController = mediaSessionMonitor,
            flashlightController = flashlightController,
            notificationController = notificationActionStore,
            onExpand = ::expandOverlay,
            onCollapse = ::collapseOverlay,
            onCycleActivity = ::cycleActiveActivity,
            onDismissActivity = ::dismissActivityById,
            onGestureAction = ::handleGestureAction,
            onInteraction = ::resetAutoCollapseTimer,
            onOpenApp = ::openMainApp,
            onOpenActiveApp = ::openPrimaryActivityApp
        )

        serviceScope.launch {
            if (attached) {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.RUNNING)
                preferencesRepository.setOverlayEnabled(true)
                systemEventMonitor.start()
                observePreferencesOnce()
            } else {
                activityCoordinator.setServiceStatus(OverlayServiceStatus.ERROR)
                stopSelf()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        autoCollapseJob?.cancel()
        unregisterKeyguardReceiver()
        stopAllEventMonitors()
        overlayController.detach()
        val cleanupJob = serviceScope.launch {
            activityCoordinator.setServiceStatus(OverlayServiceStatus.STOPPED)
        }
        cleanupJob.invokeOnCompletion {
            serviceScope.cancel()
        }
        super.onDestroy()
    }

    private fun registerKeyguardReceiver() {
        if (keyguardReceiverRegistered) return
        refreshKeyguardState()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            registerReceiver(keyguardReceiver, filter, RECEIVER_NOT_EXPORTED)
            keyguardReceiverRegistered = true
        }
    }

    private fun unregisterKeyguardReceiver() {
        if (!keyguardReceiverRegistered) return
        keyguardReceiverRegistered = false
        runCatching { unregisterReceiver(keyguardReceiver) }
    }

    private fun refreshKeyguardState() {
        val km = getSystemService(KeyguardManager::class.java)
        keyguardLocked.value = km?.isKeyguardLocked == true
    }

    private fun stopAllEventMonitors() {
        systemEventMonitor.stop()
        callAndNotificationMonitor.stop()
        clockAndProgressMonitor.stop()
        navigationMonitor.stop()
        chargingMonitor.stop()
        flashlightController.stop()
        mediaSessionMonitor.stop()
    }

    private fun observePreferencesOnce() {
        if (observingPreferences) return
        observingPreferences = true
        serviceScope.launch {
            combine(
                preferencesRepository.positionOffset,
                preferencesRepository.landscapeOffset,
                preferencesRepository.appearanceConfig
            ) { portrait, landscape, config ->
                Triple(portrait, landscape, config)
            }.collectLatest { (portrait, landscape, config) ->
                activityCoordinator.updateOffset(portrait)
                activityCoordinator.updateLandscapeOffset(landscape)
                activityCoordinator.updateAppearanceConfig(config)
                overlayController.updateOffsets(
                    portraitOffset = portrait,
                    landscapeOffset = landscape,
                    lockToCameraOrientation = config.lockToCameraOrientation
                )
                chargingMonitor.setDisplayMode(config.chargingDisplayMode)
                flashlightController.setMemoryDurationSeconds(config.memoryDurationSeconds)
                mediaSessionMonitor.setMemoryDurationSeconds(config.memoryDurationSeconds)
                if (activityCoordinator.uiState.value.presentationMode ==
                    IslandPresentationMode.EXPANDED
                ) {
                    resetAutoCollapseTimer()
                }
            }
        }
        serviceScope.launch {
            chargingMonitor.batteryPercent.collectLatest { pct ->
                activityCoordinator.updateBatteryPercent(pct)
            }
        }
        serviceScope.launch {
            preferencesRepository.expandedOffset.collectLatest { expOffset ->
                activityCoordinator.updateExpandedOffset(expOffset)
            }
        }
        serviceScope.launch {
            preferencesRepository.cameraCutout.collectLatest { camera ->
                activityCoordinator.updateCameraCutout(camera)
            }
        }
        serviceScope.launch {
            preferencesRepository.gestureConfig.collectLatest { gestures ->
                activityCoordinator.updateGestureConfig(gestures)
            }
        }
        serviceScope.launch {
            preferencesRepository.eventToggles.collectLatest { toggles ->
                activityCoordinator.updateEventToggles(toggles)
                systemEventMonitor.setEventToggles(toggles)
                callAndNotificationMonitor.setEventToggles(toggles)
                if (toggles.callsEnabled || toggles.notificationsEnabled || toggles.screenRecordingEnabled) {
                    callAndNotificationMonitor.start()
                } else {
                    callAndNotificationMonitor.stop()
                }
                clockAndProgressMonitor.setToggles(
                    timer = toggles.timerEnabled,
                    progress = toggles.progressEnabled
                )
                if (toggles.timerEnabled || toggles.progressEnabled) {
                    clockAndProgressMonitor.start()
                } else {
                    clockAndProgressMonitor.stop()
                }
                if (toggles.mediaEnabled) mediaSessionMonitor.start() else mediaSessionMonitor.stop()
                if (toggles.navigationEnabled) navigationMonitor.start() else navigationMonitor.stop()
                if (toggles.chargingEnabled) chargingMonitor.start() else chargingMonitor.stop()
                if (toggles.flashlightEnabled) flashlightController.start() else flashlightController.stop()
            }
        }
        serviceScope.launch {
            preferencesRepository.priorityOrder.collectLatest { order ->
                activityCoordinator.updatePriorityOrder(order)
            }
        }
        serviceScope.launch {
            preferencesRepository.petShortcuts.collectLatest { shortcuts ->
                activityCoordinator.updatePetShortcuts(shortcuts)
            }
        }
        serviceScope.launch {
            combine(
                activityCoordinator.uiState,
                AccessibilityOverlayHost.isFullscreenWindow,
                AccessibilityOverlayHost.foregroundPackage,
                keyguardLocked
            ) { state, isFullscreen, fgPkg, isLocked ->
                val cfg = state.appearanceConfig
                val hiddenByFullscreen = cfg.hideInFullscreen && isFullscreen
                val hiddenByLockscreen = cfg.hideOnLockScreen && isLocked
                val hiddenByApp = fgPkg != null && fgPkg in state.eventToggles.hiddenOverlayPackages
                hiddenByFullscreen || hiddenByLockscreen || hiddenByApp
            }.collectLatest { shouldHide ->
                activityCoordinator.setTemporarilyHidden(shouldHide)
            }
        }
    }

    private fun expandOverlay() {
        serviceScope.launch {
            val current = activityCoordinator.uiState.value
            if (current.activeActivities.isEmpty() && current.petShortcuts.isEmpty()) {
                return@launch
            }
            activityCoordinator.setPresentationMode(IslandPresentationMode.EXPANDED)
            resetAutoCollapseTimer()
        }
    }

    private fun collapseOverlay() {
        autoCollapseJob?.cancel()
        autoCollapseJob = null
        serviceScope.launch {
            val current = activityCoordinator.uiState.value
            val next = when {
                current.primaryActivity == null -> IslandPresentationMode.IDLE
                current.appearanceConfig.dualSplitEnabled && current.activeActivities.size > 1 ->
                    IslandPresentationMode.DUAL_SPLIT
                else -> IslandPresentationMode.COMPACT
            }
            activityCoordinator.setPresentationMode(next)
        }
    }

    private fun cycleActiveActivity(delta: Int) {
        serviceScope.launch {
            activityCoordinator.cyclePrimaryActivity(delta)
        }
    }

    private fun dismissActivityById(id: ActivityId) {
        val target = activityCoordinator.uiState.value.activeActivities.firstOrNull { it.id == id }
        if (target?.flashlight?.isOn == true) {
            flashlightController.turnOff()
        }
        val notifKey = target?.notification?.notificationKey
        if (!notifKey.isNullOrBlank()) {
            notificationActionStore.dismissNotification(notifKey, id)
        } else {
            serviceScope.launch { activityCoordinator.removeActivity(id) }
        }
    }

    private fun handleGestureAction(action: IslandGestureAction, appPackage: String?) {
        when (action) {
            IslandGestureAction.EXPAND_OR_COLLAPSE -> {
                if (activityCoordinator.uiState.value.presentationMode == IslandPresentationMode.EXPANDED) {
                    collapseOverlay()
                } else {
                    expandOverlay()
                }
            }
            IslandGestureAction.MEDIA_PLAY_PAUSE -> mediaSessionMonitor.togglePlayPause()
            IslandGestureAction.MEDIA_NEXT -> mediaSessionMonitor.skipToNext()
            IslandGestureAction.MEDIA_PREVIOUS -> mediaSessionMonitor.skipToPrevious()
            IslandGestureAction.OPEN_ACTIVE_APP -> openPrimaryActivityApp()
            IslandGestureAction.DISMISS_ACTIVITY -> {
                val primary = activityCoordinator.uiState.value.primaryActivity
                collapseOverlay()
                if (primary != null) {
                    dismissActivityById(primary.id)
                }
            }
            IslandGestureAction.LAUNCH_APP -> {
                val target = appPackage ?: activityCoordinator.uiState.value.petShortcuts.firstOrNull()
                if (!target.isNullOrBlank()) {
                    overlayController.launchShortcutPackage(target)
                }
            }
            IslandGestureAction.TAKE_SCREENSHOT -> {
                AccessibilityOverlayHost.takeScreenshot()
            }
            IslandGestureAction.TOGGLE_FLASHLIGHT -> {
                flashlightController.toggle()
            }
            IslandGestureAction.NONE -> Unit
        }
    }

    private fun openPrimaryActivityApp() {
        val primary = activityCoordinator.uiState.value.primaryActivity
        val notifKey = primary?.notification?.notificationKey
            ?: primary?.call?.notificationKey
            ?: primary?.navigation?.notificationKey
            ?: primary?.progress?.notificationKey
            ?: primary?.clock?.notificationKey
        if (!notifKey.isNullOrBlank()) {
            notificationActionStore.openNotification(notifKey)
            collapseOverlay()
            return
        }
        val pkg = resolvePrimaryPackageName()
        if (!pkg.isNullOrBlank()) {
            overlayController.launchShortcutPackage(pkg)
            collapseOverlay()
        } else {
            openMainApp()
        }
    }

    private fun resolvePrimaryPackageName(): String? {
        val primary = activityCoordinator.uiState.value.primaryActivity ?: return null
        return primary.media?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.call?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.notification?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.progress?.packageName?.takeIf { it.isNotBlank() }
            ?: primary.clock?.packageName?.takeIf { it.isNotBlank() }
            ?: if (primary.navigation != null) "com.google.android.apps.maps" else null
    }

    private fun resetAutoCollapseTimer() {
        autoCollapseJob?.cancel()
        val timeoutSeconds = activityCoordinator.uiState.value.appearanceConfig.autoCollapseSeconds
        if (timeoutSeconds <= 0) return
        autoCollapseJob = serviceScope.launch {
            delay(timeoutSeconds * 1000L)
            if (activityCoordinator.uiState.value.presentationMode == IslandPresentationMode.EXPANDED) {
                collapseOverlay()
            }
        }
    }

    private fun openMainApp() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(launchIntent)
    }

    private fun stopOverlayAndSelf() {
        autoCollapseJob?.cancel()
        stopAllEventMonitors()
        overlayController.detach()
        serviceScope.launch {
            preferencesRepository.setOverlayEnabled(false)
            activityCoordinator.setServiceStatus(OverlayServiceStatus.STOPPED)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.overlay_channel_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildServiceNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_beebyte_notification)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openAppIntent)
            .build()
    }

    companion object {
        private const val TAG = "BeeByteService"
        private const val CHANNEL_ID = "BeeByte_overlay"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_START = "com.BeeByte.app.action.START_OVERLAY"
        private const val ACTION_STOP = "com.BeeByte.app.action.STOP_OVERLAY"

        fun createStartIntent(context: Context): Intent =
            Intent(context, OverlayForegroundService::class.java).setAction(ACTION_START)

        fun createStopIntent(context: Context): Intent =
            Intent(context, OverlayForegroundService::class.java).setAction(ACTION_STOP)
    }
}
