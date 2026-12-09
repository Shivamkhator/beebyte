package com.BeeByte.app.core.overlay

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.IslandGestureAction
import com.BeeByte.app.core.model.IslandPresentationMode
import com.BeeByte.app.core.model.IslandUiState
import com.BeeByte.app.core.model.LiveActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class IslandVisualTarget {
    IDLE,
    CALL,
    NOTIFICATION,
    SCREEN_RECORD,
    MEDIA,
    NAVIGATION,
    CLOCK,
    PROGRESS,
    FLASHLIGHT,
    CHARGING,
    SYSTEM_ALERT
}

internal fun classifyActivity(activity: LiveActivity?): IslandVisualTarget = when {
    activity == null -> IslandVisualTarget.IDLE
    activity.call != null -> IslandVisualTarget.CALL
    activity.systemAlert != null -> IslandVisualTarget.SYSTEM_ALERT
    activity.screenRecord != null -> IslandVisualTarget.SCREEN_RECORD
    activity.charging != null -> IslandVisualTarget.CHARGING
    activity.navigation != null -> IslandVisualTarget.NAVIGATION
    activity.clock != null -> IslandVisualTarget.CLOCK
    activity.progress != null -> IslandVisualTarget.PROGRESS
    activity.notification != null -> IslandVisualTarget.NOTIFICATION
    activity.media != null -> IslandVisualTarget.MEDIA
    activity.flashlight != null -> IslandVisualTarget.FLASHLIGHT
    else -> IslandVisualTarget.IDLE
}

/**
 * Floating pure OLED black Live Activities overlay supporting:
 * - Circular Camera Cutout masking & calibration reticle
 * - 8-dot star idle emblem + Dual Islands (Left/Right with centered cutout alignment)
 * - Simultaneous stacked expanded view with swipe-to-dismiss & App Shortcuts
 */
@Composable
fun IslandOverlayContent(
    uiState: IslandUiState,
    mediaArtwork: Bitmap?,
    expandedWidthDp: Int,
    maxCompactWidthDp: Int,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onCycleActivity: (Int) -> Unit,
    onGestureAction: (IslandGestureAction, String?) -> Unit,
    onInteraction: () -> Unit,
    onOpenApp: () -> Unit,
    onLaunchShortcut: (String) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onFlashlightToggle: () -> Unit,
    onFlashlightBrightnessChange: (Int) -> Unit,
    onFlashlightTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissActivity: (ActivityId) -> Unit = {},
    onNotificationOpen: (String) -> Unit = {},
    onNotificationAction: (String, String, String?) -> Unit = { _, _, _ -> },
    onCopyOtp: (String) -> Unit = {},
    onTextInputFocusChanged: (Boolean) -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    onVisualExpandActiveChanged: (Boolean) -> Unit = {},
    fillContainer: Boolean = false,
    isLiveOverlay: Boolean = false,
    showCameraCalibrationRing: Boolean = false
) {
    if (uiState.presentationMode == IslandPresentationMode.HIDDEN) {
        LaunchedEffect(Unit) { onVisualExpandActiveChanged(false) }
        return
    }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val coroutineScope = rememberCoroutineScope()

    val config = uiState.appearanceConfig
    val cameraCutout = uiState.cameraCutout
    val gestures = uiState.gestures
    val widthScale = config.widthPercent / 100f

    val activeList = uiState.activeActivities
    val primary = if (uiState.isBlankMode) null else (uiState.primaryActivity ?: activeList.firstOrNull())
    val secondary = when {
        uiState.isBlankMode -> activeList.firstOrNull()
        config.dualSplitEnabled -> uiState.secondaryActivity ?: activeList.getOrNull(1)
        else -> null
    }
    val activeKind = classifyActivity(primary)

    val shortcuts = uiState.petShortcuts
    val canExpand = !isLiveOverlay || activeList.isNotEmpty() || shortcuts.isNotEmpty()
    val isExpanded = uiState.presentationMode == IslandPresentationMode.EXPANDED && canExpand

    var starExcited by remember { mutableStateOf(false) }
    var swipeDirection by remember { mutableIntStateOf(1) }
    LaunchedEffect(starExcited) {
        if (starExcited) {
            delay(1600L)
            starExcited = false
        }
    }

    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val morphDurationMs = if (reducedMotion) 40 else if (isExpanded) 320 else 260

    val cameraAllowanceDp = if (cameraCutout.enabled) cameraCutout.diameterDp + 10 else 0
    val compactBaseWidth = when (activeKind) {
        IslandVisualTarget.IDLE -> 90f + cameraAllowanceDp
        IslandVisualTarget.CALL -> 158f + cameraAllowanceDp
        IslandVisualTarget.NOTIFICATION -> 154f + cameraAllowanceDp
        IslandVisualTarget.SCREEN_RECORD -> 132f + cameraAllowanceDp
        IslandVisualTarget.MEDIA -> 136f + cameraAllowanceDp
        IslandVisualTarget.NAVIGATION -> 138f + cameraAllowanceDp
        IslandVisualTarget.CLOCK -> 146f + cameraAllowanceDp
        IslandVisualTarget.PROGRESS -> 132f + cameraAllowanceDp
        IslandVisualTarget.FLASHLIGHT -> 132f + cameraAllowanceDp
        IslandVisualTarget.CHARGING -> 140f + cameraAllowanceDp
        IslandVisualTarget.SYSTEM_ALERT -> 96f + cameraAllowanceDp
    }
    val compactTargetWidth = (compactBaseWidth * widthScale)
        .coerceIn(92f, maxCompactWidthDp.toFloat())
        .dp
    val compactTargetHeight = if (cameraCutout.enabled) {
        maxOf(config.compactHeightDp, cameraCutout.diameterDp + 4).toFloat().dp
    } else {
        config.compactHeightDp.toFloat().dp
    }

    val animatedCompactWidth by animateDpAsState(
        targetValue = compactTargetWidth,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 30)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 400f)
        },
        label = "compactWidth"
    )
    val animatedCompactHeight by animateDpAsState(
        targetValue = compactTargetHeight,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 30)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 400f)
        },
        label = "compactHeight"
    )

    val expandedContentTopPadding = 16.dp

    val singleCardHeight = when (activeKind) {
        IslandVisualTarget.IDLE -> 108.dp
        IslandVisualTarget.MEDIA -> config.expandedHeightDp.dp
        IslandVisualTarget.CALL -> 130.dp
        IslandVisualTarget.NAVIGATION -> 132.dp
        IslandVisualTarget.CHARGING -> 150.dp
        IslandVisualTarget.CLOCK -> 124.dp
        IslandVisualTarget.PROGRESS -> 128.dp
        IslandVisualTarget.SYSTEM_ALERT -> 118.dp
        IslandVisualTarget.NOTIFICATION -> config.expandedHeightDp.coerceIn(136, 176).dp
        IslandVisualTarget.FLASHLIGHT -> (if (primary?.flashlight?.supportsBrightness == true) 140 else 112).dp
        IslandVisualTarget.SCREEN_RECORD -> 124.dp
    }

    val expandProgress = remember { Animatable(if (isExpanded) 1f else 0f) }

    LaunchedEffect(isExpanded) {
        val target = if (isExpanded) 1f else 0f
        expandProgress.animateTo(
            targetValue = target,
            animationSpec = if (reducedMotion) {
                tween(durationMillis = 40)
            } else if (isExpanded) {
                spring(dampingRatio = 0.68f, stiffness = 310f)
            } else {
                spring(dampingRatio = 0.76f, stiffness = 350f)
            }
        )
    }

    val visualExpandActive = isExpanded || expandProgress.value > 0.002f
    LaunchedEffect(visualExpandActive) {
        onVisualExpandActiveChanged(visualExpandActive)
    }

    val verticalRubberY = remember { Animatable(0f) }
    val horizontalNudgeX = remember { Animatable(0f) }

    val clampedP = expandProgress.value.coerceIn(0f, 1f)
    val rawSpringP = expandProgress.value.coerceAtLeast(0f)
    val targetDropDp = (compactTargetHeight + uiState.expandedOffset.yDp.dp).coerceAtLeast(0.dp)
    val expandedDropY = (targetDropDp * rawSpringP).coerceAtLeast(0.dp)
    val expandedShiftX = lerp(0.dp, uiState.expandedOffset.xDp.dp, clampedP)

    val currentWidth = lerp(animatedCompactWidth, expandedWidthDp.dp, clampedP).coerceAtLeast(88.dp)
    val currentHeight = (animatedCompactHeight + (singleCardHeight - animatedCompactHeight) * rawSpringP)
        .coerceAtLeast(28.dp)
    val compactCorner = (compactTargetHeight / 2f).coerceAtLeast(15.dp)
    val currentCorner = lerp(compactCorner, 34.dp, clampedP)
    val shape = RoundedCornerShape(currentCorner)

    val compactAlpha = (1f - clampedP / 0.34f).coerceIn(0f, 1f)
    val compactScale = 0.94f + 0.06f * compactAlpha
    val expandedAlpha = ((clampedP - 0.24f) / 0.46f).coerceIn(0f, 1f)
    val expandedScale = 0.93f + 0.07f * ((rawSpringP - 0.20f) / 0.80f).coerceIn(0f, 1.04f)

    val isChargingFull = activeKind == IslandVisualTarget.CHARGING &&
        (primary?.charging?.batteryPercent ?: 0) >= 100
    val isCalibratingPos = uiState.isCalibratingPosition
    val hasWhiteBorder = isCalibratingPos || (isChargingFull && !isExpanded)
    val showPillBorder = isCalibratingPos || (!isExpanded && expandedAlpha <= 0.05f)
    val borderWidth = when {
        isCalibratingPos -> 2.dp
        hasWhiteBorder -> 1.2.dp
        else -> 0.6.dp
    }
    val pillBorderColor = when {
        hasWhiteBorder -> Color.White
        activeKind == IslandVisualTarget.CALL -> BeeByteColors.Mint.copy(alpha = 0.18f)
        activeKind == IslandVisualTarget.SCREEN_RECORD -> BeeByteColors.Coral.copy(alpha = 0.20f)
        else -> Color(0x0FFFFFFF)
    }

    fun performFeedback(type: HapticFeedbackType = HapticFeedbackType.TextHandleMove) {
        if (gestures.hapticFeedbackEnabled) {
            haptics.performHapticFeedback(type)
        }
    }

    fun toggleMediaOrFlashlight() {
        val hasFlashlight = activeKind == IslandVisualTarget.FLASHLIGHT ||
            (activeKind != IslandVisualTarget.MEDIA && activeList.any { it.flashlight != null })
        if (hasFlashlight) {
            onFlashlightToggle()
        } else {
            onMediaPlayPause()
        }
    }

    fun dispatchGesture(action: IslandGestureAction, appPackage: String?) {
        if (action == IslandGestureAction.NONE) return
        val hasActive = primary != null
        if (!hasActive) {
            if (action == IslandGestureAction.EXPAND_OR_COLLAPSE && canExpand) {
                performFeedback(HapticFeedbackType.LongPress)
                if (isExpanded) onCollapse() else onExpand()
            } else if (action == IslandGestureAction.MEDIA_PLAY_PAUSE ||
                action == IslandGestureAction.TOGGLE_FLASHLIGHT
            ) {
                performFeedback(HapticFeedbackType.LongPress)
                toggleMediaOrFlashlight()
            }
            return
        }
        performFeedback(HapticFeedbackType.LongPress)
        when (action) {
            IslandGestureAction.EXPAND_OR_COLLAPSE -> if (canExpand) {
                if (isExpanded) onCollapse() else onExpand()
            }
            IslandGestureAction.MEDIA_PLAY_PAUSE -> toggleMediaOrFlashlight()
            IslandGestureAction.MEDIA_NEXT -> onMediaNext()
            IslandGestureAction.MEDIA_PREVIOUS -> onMediaPrev()
            IslandGestureAction.NONE -> Unit
            else -> onGestureAction(action, appPackage)
        }
    }

    val rootModifier = when {
        fillContainer -> modifier.fillMaxSize().padding(top = 4.dp)
        isLiveOverlay -> modifier.wrapContentSize(Alignment.TopCenter).padding(top = 4.dp)
        else -> modifier
    }

    val gestureModifier = Modifier.pointerInput(isExpanded, canExpand, activeKind, activeList.size) {
        val slopPx = (viewConfig.touchSlop * 0.45f).coerceAtLeast(with(density) { 4.dp.toPx() })
        val collapseThresholdPx = with(density) { 14.dp.toPx() }
        val flickDyPx = with(density) { 2.0.dp.toPx() }
        val expandThresholdPx = with(density) { 14.dp.toPx() }
        val horizontalSwipePx = with(density) { 10.dp.toPx() }
        val maxRubberPx = with(density) { 10.dp.toPx() }

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteraction()

            var totalDx = 0f
            var totalDy = 0f
            var lastStepDy = 0f
            var lockMode = 0 // 0=undecided, 1=vertical, 2=horizontal

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                val delta = change.position - change.previousPosition
                lastStepDy = delta.y
                totalDx += delta.x
                totalDy += delta.y

                if (!change.pressed) {
                    val quickHorizontalFlick = !isExpanded &&
                        lockMode == 0 &&
                        abs(totalDx) >= horizontalSwipePx &&
                        abs(totalDx) > abs(totalDy)
                    if (lockMode == 2 || quickHorizontalFlick) {
                        change.consume()
                        if (abs(totalDx) >= horizontalSwipePx) {
                            performFeedback()
                            if (activeList.isNotEmpty()) {
                                swipeDirection = if (totalDx < 0f) 1 else -1
                                onCycleActivity(swipeDirection)
                            } else {
                                starExcited = true
                            }
                        }
                        coroutineScope.launch {
                            horizontalNudgeX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                            )
                        }
                    } else if (lockMode == 1) {
                        change.consume()
                        val quickUpFlick = isExpanded && totalDy < -6f && lastStepDy < -flickDyPx
                        if (isExpanded && (totalDy < -collapseThresholdPx || quickUpFlick)) {
                            performFeedback()
                            onCollapse()
                        } else if (!isExpanded && canExpand && totalDy > expandThresholdPx) {
                            performFeedback()
                            onExpand()
                        }
                        coroutineScope.launch {
                            verticalRubberY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                            )
                        }
                    }
                    break
                }

                if (lockMode == 0) {
                    val absX = abs(totalDx)
                    val absY = abs(totalDy)
                    if (!isExpanded && absX > slopPx && absX >= absY) {
                        lockMode = 2
                    } else if (absY > slopPx && absY > absX * 1.15f) {
                        if ((isExpanded && totalDy < 0f) || (!isExpanded && canExpand && totalDy > 0f)) {
                            lockMode = 1
                        }
                    }
                }

                if (lockMode == 1) {
                    change.consume()
                    val rubber = (totalDy * 0.28f).coerceIn(-maxRubberPx, maxRubberPx * 0.45f)
                    coroutineScope.launch { verticalRubberY.snapTo(rubber) }
                } else if (lockMode == 2) {
                    change.consume()
                    val nudge = (totalDx * 0.30f).coerceIn(-maxRubberPx, maxRubberPx)
                    coroutineScope.launch { horizontalNudgeX.snapTo(nudge) }
                }
            }
        }
    }

    Box(
        modifier = rootModifier.then(gestureModifier),
        contentAlignment = Alignment.TopCenter
    ) {
        val tapModifier = Modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                onInteraction()
                if (!isExpanded || gestures.singleTap == IslandGestureAction.EXPAND_OR_COLLAPSE) {
                    dispatchGesture(gestures.singleTap, gestures.singleTapAppPackage)
                }
            },
            onDoubleClick = if (gestures.doubleTap != IslandGestureAction.NONE) {
                {
                    onInteraction()
                    dispatchGesture(gestures.doubleTap, gestures.doubleTapAppPackage)
                }
            } else {
                null
            },
            onLongClick = if (gestures.longPress != IslandGestureAction.NONE) {
                {
                    onInteraction()
                    dispatchGesture(gestures.longPress, gestures.longPressAppPackage)
                }
            } else {
                null
            }
        )

        val outerContainerColor = BeeByteColors.IslandSurface
        val activeShape = shape

        val chargingAccentArc = if (activeKind == IslandVisualTarget.CHARGING && compactAlpha > 0.1f) {
            primary?.charging
        } else null

        val showSwipeArrows = activeList.isNotEmpty() && compactAlpha > 0.35f && !isExpanded

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showSwipeArrows) {
                SwipeDirectionArrow(
                    isLeft = true,
                    size = animatedCompactHeight,
                    onClick = {
                        performFeedback()
                        swipeDirection = -1
                        onCycleActivity(-1)
                    }
                )
            }

            Box(
                modifier = Modifier
                    .padding(top = expandedDropY)
                    .offset {
                        IntOffset(
                            x = horizontalNudgeX.value.roundToInt() + with(density) { expandedShiftX.roundToPx() },
                            y = verticalRubberY.value.roundToInt()
                        )
                    }
                    .size(width = currentWidth, height = currentHeight)
                    .clip(activeShape)
                    .background(outerContainerColor)
                    .then(
                        if (showPillBorder) {
                            Modifier.border(borderWidth, pillBorderColor, activeShape)
                        } else {
                            Modifier
                        }
                    )
                    .then(tapModifier),
                contentAlignment = Alignment.TopCenter
            ) {
                chargingAccentArc?.let { charging ->
                    CompactChargingPerimeterArc(
                        percent = charging.batteryPercent,
                        alpha = compactAlpha,
                        cornerRadius = compactCorner
                    )
                }

                if (compactAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = compactAlpha
                                scaleX = compactScale
                                scaleY = compactScale
                            }
                    ) {
                        CompactActivityRouter(
                            kind = activeKind,
                            activity = primary,
                            mediaArtwork = mediaArtwork,
                            cameraCutout = cameraCutout,
                            petExcited = starExcited,
                            slideDirection = swipeDirection
                        )
                    }
                }

                if (expandedAlpha > 0.01f && canExpand) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = expandedAlpha
                                scaleX = expandedScale
                                scaleY = expandedScale
                            }
                    ) {
                        if (primary == null) {
                            ExpandedShortcutsBody(
                                shortcutPackages = shortcuts,
                                topPadding = expandedContentTopPadding,
                                onLaunchShortcut = onLaunchShortcut,
                                onCollapse = onCollapse
                            )
                        } else {
                            AnimatedContent(
                                targetState = primary,
                                contentKey = { it.id },
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)))
                                },
                                label = "expandedEventSwitch"
                            ) { targetActivity ->
                                ExpandedSingleActivityRouter(
                                    activity = targetActivity,
                                    mediaArtwork = mediaArtwork,
                                    topPadding = expandedContentTopPadding,
                                    isStackedCard = false,
                                    onCollapse = onCollapse,
                                    onOpenApp = onOpenApp,
                                    onInteraction = onInteraction,
                                    onDismissActivity = onDismissActivity,
                                    onMediaPrev = onMediaPrev,
                                    onMediaPlayPause = onMediaPlayPause,
                                    onMediaNext = onMediaNext,
                                    onMediaSeek = onMediaSeek,
                                    onFlashlightToggle = onFlashlightToggle,
                                    onFlashlightBrightnessChange = onFlashlightBrightnessChange,
                                    onFlashlightTurnOff = onFlashlightTurnOff,
                                    onNotificationOpen = onNotificationOpen,
                                    onNotificationAction = onNotificationAction,
                                    onCopyOtp = onCopyOtp,
                                    onTextInputFocusChanged = onTextInputFocusChanged,
                                    onOpenBatterySettings = onOpenBatterySettings
                                )
                            }
                        }
                    }
                }
            }

            if (showSwipeArrows) {
                SwipeDirectionArrow(
                    isLeft = false,
                    size = animatedCompactHeight,
                    onClick = {
                        performFeedback()
                        swipeDirection = 1
                        onCycleActivity(1)
                    }
                )
            }
        }

        if (uiState.isCalibratingExpandedPosition && !isExpanded) {
            val previewGuideTop = (compactTargetHeight + uiState.expandedOffset.yDp.dp).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = previewGuideTop)
                    .offset(x = uiState.expandedOffset.xDp.dp)
                    .size(width = expandedWidthDp.dp, height = singleCardHeight)
                    .clip(RoundedCornerShape(34.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(2.dp, Color.White, RoundedCornerShape(34.dp))
            )
        }

        if (cameraCutout.enabled && compactAlpha > 0.05f) {
            val cameraOffsetX = (cameraCutout.offsetXDp - uiState.offset.xDp).dp
            val cameraLocalCenterY = if (isLiveOverlay || fillContainer) {
                (cameraCutout.offsetYDp - uiState.offset.yDp).coerceAtLeast(0f).dp
            } else {
                (compactTargetHeight * 0.5f) - (cameraCutout.diameterDp.dp * 0.5f)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(
                        x = cameraOffsetX + horizontalNudgeX.value.roundToInt().dp,
                        y = cameraLocalCenterY + verticalRubberY.value.roundToInt().dp
                    )
                    .size(cameraCutout.diameterDp.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .graphicsLayer { alpha = compactAlpha }
            )
        }

        if (cameraCutout.enabled && showCameraCalibrationRing) {
            val cameraOffsetX = (cameraCutout.offsetXDp - uiState.offset.xDp).dp
            val cameraLocalCenterY = if (isLiveOverlay || fillContainer) {
                (cameraCutout.offsetYDp - uiState.offset.yDp).coerceAtLeast(0f).dp
            } else {
                (compactTargetHeight * 0.5f) - (cameraCutout.diameterDp.dp * 0.5f)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(
                        x = cameraOffsetX + horizontalNudgeX.value.roundToInt().dp,
                        y = cameraLocalCenterY
                    )
                    .size(cameraCutout.diameterDp.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(2.dp, Color.White, CircleShape)
                    .padding(2.dp)
                    .border(1.5.dp, BeeByteColors.Honey, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}
