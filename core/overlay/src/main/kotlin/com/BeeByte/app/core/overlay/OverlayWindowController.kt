package com.BeeByte.app.core.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.BeeByte.app.core.designsystem.BeeByteTheme
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.FlashlightControllerContract
import com.BeeByte.app.core.model.IslandAppearanceConfig
import com.BeeByte.app.core.model.IslandGestureAction
import com.BeeByte.app.core.model.IslandPositionOffset
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.MediaTransportController
import com.BeeByte.app.core.model.NotificationActionController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Manages the floating WindowManager overlay view hosting Jetpack Compose UI.
 *
 * Uses `TYPE_ACCESSIBILITY_OVERLAY` (highest Z-index, draws above Status Bar) whenever
 * [BeeByteAccessibilityService] is enabled, falling back cleanly to `TYPE_APPLICATION_OVERLAY`.
 * Supports camera-anchored rotation locking, independent portrait/landscape offsets, dynamic
 * IME focus switching for inline notification replies, and DisplayCutout auto-detection.
 */
@Singleton
class OverlayWindowController @Inject constructor(
    @param:ApplicationContext private val appContext: Context
) {
    private val displayManager: DisplayManager? by lazy {
        appContext.getSystemService(DisplayManager::class.java)
    }

    private val appWindowContext: Context by lazy {
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        if (defaultDisplay != null) {
            appContext.createWindowContext(
                defaultDisplay,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null
            )
        } else {
            appContext
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeWindowManager: WindowManager? = null
    private var activeWindowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var stateCollectorJob: Job? = null
    private var accessibilityWatcherJob: Job? = null

    private var lastPortraitOffset = IslandPositionOffset()
    private var lastLandscapeOffset = IslandPositionOffset()
    private var lastLockToCameraOrientation = true
    private var lastWantsFullWidth = false
    private var isImeFocusActive = false
    private val displayRotation = MutableStateFlow(Surface.ROTATION_0)
    private val visualExpandActive = MutableStateFlow(false)

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                val rot = currentDisplayRotation()
                displayRotation.value = rot
                updatePositionAndOrientation(
                    portraitOffset = lastPortraitOffset,
                    landscapeOffset = lastLandscapeOffset,
                    lockToCamera = lastLockToCameraOrientation,
                    rotation = rot
                )
            }
        }
    }

    val isAttached: Boolean
        get() = composeView != null

    @SuppressLint("ClickableViewAccessibility")
    fun attach(
        uiState: StateFlow<IslandUiState>,
        mediaArtwork: StateFlow<Bitmap?>,
        mediaController: MediaTransportController,
        flashlightController: FlashlightControllerContract,
        notificationController: NotificationActionController,
        onExpand: () -> Unit,
        onCollapse: () -> Unit,
        onCycleActivity: (Int) -> Unit,
        onDismissActivity: (ActivityId) -> Unit,
        onGestureAction: (IslandGestureAction, String?) -> Unit,
        onInteraction: () -> Unit,
        onOpenApp: () -> Unit,
        onOpenActiveApp: () -> Unit
    ): Boolean {
        if (composeView != null) return true

        val accService = AccessibilityOverlayHost.service.value
        val useAccessibility = accService != null
        if (!useAccessibility && !Settings.canDrawOverlays(appContext)) {
            Log.w(TAG, "Cannot attach overlay: neither Accessibility nor Overlay permission granted")
            return false
        }

        val hostContext: Context = accService ?: appWindowContext
        val wm = hostContext.getSystemService(WindowManager::class.java)
        val windowType = if (useAccessibility) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val initial = uiState.value
        lastPortraitOffset = initial.offset
        lastLandscapeOffset = initial.landscapeOffset
        lastLockToCameraOrientation = initial.appearanceConfig.lockToCameraOrientation
        val rot = currentDisplayRotation()
        displayRotation.value = rot

        val owner = OverlayLifecycleOwner()
        val params = createLayoutParams(
            windowType = windowType,
            portraitOffset = initial.offset,
            landscapeOffset = initial.landscapeOffset,
            lockToCamera = initial.appearanceConfig.lockToCameraOrientation,
            rotation = rot,
            hostContext = hostContext
        )

        val view = ComposeView(hostContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setOnApplyWindowInsetsListener { _, insets ->
                val statusVisible = insets.isVisible(WindowInsets.Type.statusBars())
                AccessibilityOverlayHost.updateFullscreen(!statusVisible)
                insets
            }
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE &&
                    uiState.value.presentationMode == IslandPresentationMode.EXPANDED
                ) {
                    setTextInputFocused(false)
                    onCollapse()
                }
                false
            }
            setContent {
                val state by uiState.collectAsState()
                val artwork by mediaArtwork.collectAsState()
                val activeRot by displayRotation.collectAsState()
                val expandAnim by visualExpandActive.collectAsState()
                val fullWindowActive = state.presentationMode == IslandPresentationMode.EXPANDED ||
                    state.isCalibratingExpandedPosition ||
                    state.isCalibratingPosition ||
                    expandAnim
                val cameraRotationDeg = resolveRotationDegrees(
                    rotation = activeRot,
                    lockToCamera = state.appearanceConfig.lockToCameraOrientation
                )
                val activeWidthPx = resolveActiveWidthPx(
                    hostContext = hostContext,
                    wm = wm,
                    rotation = activeRot,
                    lockToCamera = state.appearanceConfig.lockToCameraOrientation
                )
                val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
                val currentWidthDp = kotlin.math.ceil((activeWidthPx / density).toDouble())
                    .toInt()
                    .coerceAtLeast(320)
                val expandedWidthDp = kotlin.math.round(minOf(activeWidthPx, 1024) / density)
                    .toInt()
                    .coerceAtLeast(IslandAppearanceConfig.MIN_EXPANDED_WIDTH_DP)
                BeeByteTheme(darkTheme = true) {
                    Box(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val sideRotated = kotlin.math.abs(cameraRotationDeg) == 90f
                                val childConstraints = if (sideRotated) {
                                    Constraints(
                                        minWidth = 0,
                                        maxWidth = constraints.maxHeight,
                                        minHeight = 0,
                                        maxHeight = constraints.maxWidth
                                    )
                                } else {
                                    constraints
                                }
                                val placeable = measurable.measure(childConstraints)
                                val layoutW = if (sideRotated) {
                                    placeable.height
                                } else if (fullWindowActive && constraints.hasBoundedWidth) {
                                    maxOf(placeable.width, constraints.maxWidth)
                                } else {
                                    placeable.width
                                }
                                val layoutH = if (sideRotated) placeable.width else placeable.height
                                layout(layoutW, layoutH) {
                                    val xPos = (layoutW - placeable.width) / 2
                                    val yPos = (layoutH - placeable.height) / 2
                                    placeable.placeWithLayer(xPos, yPos) {
                                        rotationZ = cameraRotationDeg
                                    }
                                }
                            }
                    ) {
                        IslandOverlayContent(
                            uiState = state,
                            mediaArtwork = artwork,
                            expandedWidthDp = expandedWidthDp,
                            maxCompactWidthDp = (currentWidthDp - 16).coerceAtLeast(160),
                            onExpand = onExpand,
                            onCollapse = {
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onCycleActivity = onCycleActivity,
                            onDismissActivity = onDismissActivity,
                            onGestureAction = onGestureAction,
                            onInteraction = onInteraction,
                            onOpenApp = onOpenActiveApp,
                            onLaunchShortcut = { packageName ->
                                launchShortcutPackage(packageName)
                                onCollapse()
                            },
                            onMediaPrev = mediaController::skipToPrevious,
                            onMediaPlayPause = mediaController::togglePlayPause,
                            onMediaNext = mediaController::skipToNext,
                            onMediaSeek = mediaController::seekTo,
                            onFlashlightToggle = flashlightController::toggle,
                            onFlashlightBrightnessChange = flashlightController::setBrightnessPercent,
                            onFlashlightTurnOff = flashlightController::turnOff,
                            onNotificationOpen = { key ->
                                notificationController.openNotification(key)
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onNotificationAction = { key, actionId, reply ->
                                notificationController.triggerAction(key, actionId, reply)
                                if (!reply.isNullOrBlank()) {
                                    setTextInputFocused(false)
                                }
                            },
                            onCopyOtp = { otp ->
                                notificationController.copyText("Verification code", otp)
                            },
                            onTextInputFocusChanged = ::setTextInputFocused,
                            onOpenBatterySettings = {
                                openBatterySettings()
                                setTextInputFocused(false)
                                onCollapse()
                            },
                            onVisualExpandActiveChanged = { active ->
                                visualExpandActive.value = active
                            },
                            fillContainer = false,
                            isLiveOverlay = true,
                            showCameraCalibrationRing = state.isCalibratingCamera
                        )
                    }
                }
            }
        }

        return try {
            owner.onCreateAndResume()
            wm.addView(view, params)
            activeWindowManager = wm
            activeWindowType = windowType
            composeView = view
            lifecycleOwner = owner
            layoutParams = params

            displayManager?.registerDisplayListener(displayListener, null)
            observeWindowSizeChanges(uiState)
            watchAccessibilityUpgrade(
                uiState = uiState,
                mediaArtwork = mediaArtwork,
                mediaController = mediaController,
                flashlightController = flashlightController,
                notificationController = notificationController,
                onExpand = onExpand,
                onCollapse = onCollapse,
                onCycleActivity = onCycleActivity,
                onDismissActivity = onDismissActivity,
                onGestureAction = onGestureAction,
                onInteraction = onInteraction,
                onOpenApp = onOpenApp,
                onOpenActiveApp = onOpenActiveApp
            )
            Log.i(TAG, "Overlay attached (type=$windowType, accessibility=$useAccessibility)")
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to attach overlay window", t)
            owner.onDestroy()
            false
        }
    }

    fun updateOffsets(
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset = lastLandscapeOffset,
        lockToCameraOrientation: Boolean = lastLockToCameraOrientation
    ) {
        lastPortraitOffset = portraitOffset
        lastLandscapeOffset = landscapeOffset
        lastLockToCameraOrientation = lockToCameraOrientation
        updatePositionAndOrientation(portraitOffset, landscapeOffset, lockToCameraOrientation)
    }

    /**
     * Switches between pass-through (`FLAG_NOT_FOCUSABLE`) and keyboard-ready (`FLAG_ALT_FOCUSABLE_IM`)
     * only while an inline notification reply input field is active.
     */
    fun setTextInputFocused(focused: Boolean) {
        if (isImeFocusActive == focused) return
        val view = composeView ?: return
        val params = layoutParams ?: return
        val wm = activeWindowManager ?: return
        isImeFocusActive = focused
        if (focused) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv()
        }
        runCatching { wm.updateViewLayout(view, params) }
    }

    fun launchShortcutPackage(packageName: String) {
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launchIntent) }
    }

    fun openBatterySettings() {
        val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { appContext.startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun detach() {
        stateCollectorJob?.cancel()
        stateCollectorJob = null
        accessibilityWatcherJob?.cancel()
        accessibilityWatcherJob = null
        isImeFocusActive = false
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }

        val view = composeView ?: return
        val wm = activeWindowManager
        try {
            wm?.removeViewImmediate(view)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to remove overlay view cleanly", t)
        } finally {
            lifecycleOwner?.onDestroy()
            composeView = null
            lifecycleOwner = null
            layoutParams = null
            activeWindowManager = null
            Log.i(TAG, "Overlay detached")
        }
    }

    private fun updatePositionAndOrientation(
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int = currentDisplayRotation(),
        fullWidthWindow: Boolean = lastWantsFullWidth
    ) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        val wm = activeWindowManager ?: return
        val density = view.context.resources.displayMetrics.density.coerceAtLeast(1f)
        params.width = if (fullWidthWindow) {
            resolveActiveWidthPx(
                hostContext = view.context,
                wm = wm,
                rotation = rotation,
                lockToCamera = lockToCamera
            )
        } else {
            WindowManager.LayoutParams.WRAP_CONTENT
        }
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        applyGravityAndOffsets(params, portraitOffset, landscapeOffset, lockToCamera, rotation, density)
        try {
            wm.updateViewLayout(view, params)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update overlay layout", t)
        }
    }

    private fun currentDisplayRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    private fun resolveRotationDegrees(rotation: Int, lockToCamera: Boolean): Float {
        if (!lockToCamera) return 0f
        return when (rotation) {
            Surface.ROTATION_90 -> -90f
            Surface.ROTATION_270 -> 90f
            Surface.ROTATION_180 -> 180f
            else -> 0f
        }
    }

    private fun applyGravityAndOffsets(
        params: WindowManager.LayoutParams,
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int,
        density: Float
    ) {
        if (!lockToCamera) {
            val isLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
            val active = if (isLandscape) landscapeOffset else portraitOffset
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = (active.xDp * density).roundToInt()
            params.y = (active.yDp * density).roundToInt()
            return
        }

        when (rotation) {
            Surface.ROTATION_0 -> {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                params.x = (portraitOffset.xDp * density).roundToInt()
                params.y = (portraitOffset.yDp * density).roundToInt()
            }
            Surface.ROTATION_90 -> {
                params.gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                params.x = (portraitOffset.yDp * density).roundToInt()
                params.y = -(portraitOffset.xDp * density).roundToInt()
            }
            Surface.ROTATION_270 -> {
                params.gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                params.x = (portraitOffset.yDp * density).roundToInt()
                params.y = (portraitOffset.xDp * density).roundToInt()
            }
            else -> {
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.x = -(portraitOffset.xDp * density).roundToInt()
                params.y = (portraitOffset.yDp * density).roundToInt()
            }
        }
    }

    private fun watchAccessibilityUpgrade(
        uiState: StateFlow<IslandUiState>,
        mediaArtwork: StateFlow<Bitmap?>,
        mediaController: MediaTransportController,
        flashlightController: FlashlightControllerContract,
        notificationController: NotificationActionController,
        onExpand: () -> Unit,
        onCollapse: () -> Unit,
        onCycleActivity: (Int) -> Unit,
        onDismissActivity: (ActivityId) -> Unit,
        onGestureAction: (IslandGestureAction, String?) -> Unit,
        onInteraction: () -> Unit,
        onOpenApp: () -> Unit,
        onOpenActiveApp: () -> Unit
    ) {
        accessibilityWatcherJob?.cancel()
        accessibilityWatcherJob = scope.launch {
            AccessibilityOverlayHost.service.collectLatest { accService ->
                val desiredType = if (accService != null) {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                }
                if (composeView != null && desiredType != activeWindowType) {
                    Log.i(TAG, "Switching overlay window type to $desiredType")
                    detach()
                    attach(
                        uiState = uiState,
                        mediaArtwork = mediaArtwork,
                        mediaController = mediaController,
                        flashlightController = flashlightController,
                        notificationController = notificationController,
                        onExpand = onExpand,
                        onCollapse = onCollapse,
                        onCycleActivity = onCycleActivity,
                        onDismissActivity = onDismissActivity,
                        onGestureAction = onGestureAction,
                        onInteraction = onInteraction,
                        onOpenApp = onOpenApp,
                        onOpenActiveApp = onOpenActiveApp
                    )
                }
            }
        }
    }

    private data class WindowVisibilitySpec(
        val shouldHide: Boolean,
        val lockToCamera: Boolean,
        val rotation: Int,
        val fullWidthWindow: Boolean
    )

    private fun observeWindowSizeChanges(uiState: StateFlow<IslandUiState>) {
        stateCollectorJob?.cancel()
        stateCollectorJob = scope.launch {
            combine(uiState, displayRotation, visualExpandActive) { state, rotation, expandAnimating ->
                val shouldHide = state.isTemporarilyHidden ||
                    state.presentationMode == IslandPresentationMode.HIDDEN
                if (state.presentationMode != IslandPresentationMode.EXPANDED && isImeFocusActive) {
                    setTextInputFocused(false)
                }
                val wantsFullWidth = state.presentationMode == IslandPresentationMode.EXPANDED ||
                    state.isCalibratingExpandedPosition ||
                    state.isCalibratingPosition ||
                    expandAnimating
                WindowVisibilitySpec(
                    shouldHide = shouldHide,
                    lockToCamera = state.appearanceConfig.lockToCameraOrientation,
                    rotation = rotation,
                    fullWidthWindow = wantsFullWidth
                )
            }
                .distinctUntilChanged()
                .collectLatest { spec ->
                    val view = composeView ?: return@collectLatest
                    if (spec.shouldHide) {
                        view.visibility = View.GONE
                        return@collectLatest
                    } else if (view.visibility != View.VISIBLE) {
                        view.visibility = View.VISIBLE
                    }
                    lastLockToCameraOrientation = spec.lockToCamera
                    lastWantsFullWidth = spec.fullWidthWindow
                    updatePositionAndOrientation(
                        portraitOffset = lastPortraitOffset,
                        landscapeOffset = lastLandscapeOffset,
                        lockToCamera = spec.lockToCamera,
                        rotation = spec.rotation,
                        fullWidthWindow = spec.fullWidthWindow
                    )
                }
        }
    }

    private fun resolveActiveWidthPx(
        hostContext: Context,
        wm: WindowManager?,
        rotation: Int,
        lockToCamera: Boolean
    ): Int {
        val bounds = wm?.maximumWindowMetrics?.bounds ?: wm?.currentWindowMetrics?.bounds
        val w = bounds?.width() ?: hostContext.resources.displayMetrics.widthPixels
        val h = bounds?.height() ?: hostContext.resources.displayMetrics.heightPixels
        val sideRotated = lockToCamera && (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270)
        return (if (sideRotated) minOf(w, h) else w).coerceAtLeast(320)
    }

    private fun resolveActiveWidthDp(
        hostContext: Context,
        wm: WindowManager?,
        rotation: Int,
        lockToCamera: Boolean
    ): Int {
        val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val widthPx = resolveActiveWidthPx(hostContext, wm, rotation, lockToCamera)
        return kotlin.math.ceil((widthPx / density).toDouble()).toInt().coerceAtLeast(320)
    }

    private fun createLayoutParams(
        windowType: Int,
        portraitOffset: IslandPositionOffset,
        landscapeOffset: IslandPositionOffset,
        lockToCamera: Boolean,
        rotation: Int,
        hostContext: Context
    ): WindowManager.LayoutParams {
        val density = hostContext.resources.displayMetrics.density
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                isFitInsetsIgnoringVisibility = true
            }
            applyGravityAndOffsets(
                this,
                portraitOffset,
                landscapeOffset,
                lockToCamera,
                rotation,
                density
            )
        }
    }

    companion object {
        private const val TAG = "BeeByteOverlay"

        /**
         * Reads the hardware [android.view.DisplayCutout] bounding rect from the current window
         * metrics and maps it into calibrated [CameraCutoutConfig] dp values.
         */
        fun detectDisplayCutoutConfig(context: Context): CameraCutoutConfig? {
            val wm = context.getSystemService(WindowManager::class.java) ?: return null
            val metrics = wm.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout ?: return null
            val rect = cutout.boundingRects.firstOrNull() ?: return null
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            val screenWidthPx = metrics.bounds.width().toFloat()
            val centerXPx = rect.exactCenterX()
            val centerYPx = rect.exactCenterY()
            val diameterDp = (maxOf(rect.width(), rect.height()) / density)
                .roundToInt()
                .coerceIn(CameraCutoutConfig.MIN_DIAMETER_DP, CameraCutoutConfig.MAX_DIAMETER_DP)
            val offsetXDp = (centerXPx - screenWidthPx * 0.5f) / density
            val offsetYDp = (centerYPx / density) - (diameterDp * 0.5f)
            return CameraCutoutConfig(
                enabled = true,
                diameterDp = diameterDp,
                offsetXDp = offsetXDp,
                offsetYDp = offsetYDp
            ).clamped()
        }
    }
}
