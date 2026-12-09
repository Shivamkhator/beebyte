package com.BeeByte.app.core.overlay

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.model.CallActivityPayload
import com.BeeByte.app.core.model.CameraCutoutConfig
import com.BeeByte.app.core.model.ChargingActivityPayload
import com.BeeByte.app.core.model.ClockActivityPayload
import com.BeeByte.app.core.model.FlashlightActivityPayload
import com.BeeByte.app.core.model.LiveActivity
import com.BeeByte.app.core.model.MediaActivityPayload
import com.BeeByte.app.core.model.NavigationActivityPayload
import com.BeeByte.app.core.model.NotificationActivityPayload
import com.BeeByte.app.core.model.ProgressActivityPayload
import com.BeeByte.app.core.model.ScreenRecordActivityPayload
import com.BeeByte.app.core.model.SystemAlertPayload
import com.BeeByte.app.core.model.SystemAlertType
import kotlin.math.roundToInt

private val DELIVERY_TIME_REGEX = Regex(
    """\b(\d+\s?(?:hr|hrs|h|min|mins|m))\b""",
    RegexOption.IGNORE_CASE
)

@Composable
internal fun CompactActivityRouter(
    kind: IslandVisualTarget,
    activity: LiveActivity?,
    mediaArtwork: Bitmap?,
    cameraCutout: CameraCutoutConfig,
    petExcited: Boolean,
    slideDirection: Int = 1
) {
    AnimatedContent(
        targetState = Pair(kind, activity),
        contentKey = { Pair(it.first, it.second?.id) },
        transitionSpec = {
            val dir = if (slideDirection >= 0) 1 else -1
            val inAnim = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) { fullWidth -> dir * (fullWidth / 3) } +
                fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.92f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            val outAnim = slideOutHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f)
            ) { fullWidth -> -dir * (fullWidth / 3) } +
                fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.92f, animationSpec = tween(160))
            inAnim togetherWith outAnim
        },
        label = "compactEventSwitch"
    ) { (targetKind, targetActivity) ->
        when (targetKind) {
            IslandVisualTarget.IDLE -> CompactIdleBody(
                excited = petExcited,
                cameraCutout = cameraCutout
            )
            IslandVisualTarget.CALL -> targetActivity?.call?.let {
                CompactCallBody(call = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.NOTIFICATION -> targetActivity?.notification?.let {
                CompactNotificationBody(notif = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.SCREEN_RECORD -> targetActivity?.screenRecord?.let {
                CompactScreenRecordBody(record = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.MEDIA -> targetActivity?.media?.let {
                CompactMediaBody(media = it, artwork = mediaArtwork, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.NAVIGATION -> targetActivity?.navigation?.let {
                CompactNavigationBody(nav = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.CLOCK -> targetActivity?.clock?.let {
                CompactClockBody(clock = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.PROGRESS -> targetActivity?.progress?.let {
                CompactProgressBody(progress = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.FLASHLIGHT -> targetActivity?.flashlight?.let {
                CompactFlashlightBody(flashlight = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.CHARGING -> targetActivity?.charging?.let {
                CompactChargingBody(charging = it, cameraCutout = cameraCutout)
            }
            IslandVisualTarget.SYSTEM_ALERT -> targetActivity?.systemAlert?.let {
                CompactSystemAlertBody(alert = it, cameraCutout = cameraCutout)
            }
        }
    }
}

/**
 * Subtle directional swipe chevron rendered beside the pill when multiple events can be swiped.
 */
@Composable
internal fun SwipeDirectionArrow(
    isLeft: Boolean,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size((size * 0.72f).coerceIn(20.dp, 26.dp))
            .clip(CircleShape)
            .background(BeeByteColors.IslandSurface.copy(alpha = 0.92f))
            .border(0.6.dp, Color(0x0FFFFFFF), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isLeft) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = if (isLeft) "Previous activity" else "Next activity",
            tint = Color.White.copy(alpha = 0.80f),
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun CompactSplitRow(
    cameraCutout: CameraCutoutConfig,
    horizontalPadding: Dp = 10.dp,
    leftContent: @Composable BoxScope.() -> Unit,
    rightContent: @Composable BoxScope.() -> Unit
) {
    val gapDp = if (cameraCutout.enabled) (cameraCutout.diameterDp + 6).dp else 4.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding)
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart, content = leftContent)
        Spacer(modifier = Modifier.width(gapDp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd, content = rightContent)
    }
}

@Composable
private fun CompactIdleBody(excited: Boolean, cameraCutout: CameraCutoutConfig) {
    if (!cameraCutout.enabled) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BreathingStarDots(size = 20.dp, excited = excited)
        }
    } else {
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = { BreathingStarDots(size = 20.dp, excited = excited) },
            rightContent = {}
        )
    }
}

@Composable
private fun CompactCallBody(call: CallActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = if (call.isIncoming && !call.isOngoing) BeeByteColors.Mint else Color(0xFF34D399)
    val timerText = if (call.startElapsedRealtimeMs > 0L) {
        rememberElapsedText(
            baseElapsedRealtimeMs = call.startElapsedRealtimeMs,
            isCountDown = false,
            isPaused = false
        )
    } else {
        "Call"
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { CallPhoneGlyph(color = accent, size = 16.dp) },
        rightContent = {
            Text(
                text = timerText,
                color = accent,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactNotificationBody(notif: NotificationActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = if (notif.otpCode != null) BeeByteColors.Honey else BeeByteColors.Azure
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { NotificationBubbleGlyph(color = accent, size = 15.dp) },
        rightContent = {
            Text(
                text = notif.otpCode ?: notif.appName,
                color = accent,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

@Composable
private fun CompactScreenRecordBody(record: ScreenRecordActivityPayload, cameraCutout: CameraCutoutConfig) {
    val pulseTransition = rememberInfiniteTransition(label = "recPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "recAlpha"
    )
    val accent = if (record.isCast) BeeByteColors.Azure else BeeByteColors.Coral
    val elapsed = rememberElapsedText(
        baseElapsedRealtimeMs = record.startElapsedRealtimeMs,
        isCountDown = false,
        isPaused = false
    )
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            ScreenRecordGlyph(color = accent.copy(alpha = dotAlpha), size = 15.dp, isCast = record.isCast)
        },
        rightContent = {
            Text(
                text = if (record.isCast) "Cast" else elapsed,
                color = accent,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactMediaBody(
    media: MediaActivityPayload,
    artwork: Bitmap?,
    cameraCutout: CameraCutoutConfig
) {
    val artAccent = remember(artwork) {
        extractArtworkGlowColor(artwork) ?: WarmEqualizerOrange
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { MusicNoteGlyph(color = artAccent, size = 17.dp) },
        rightContent = { MediaWaveform(isPlaying = media.isPlaying, color = artAccent) }
    )
}

@Composable
private fun CompactNavigationBody(nav: NavigationActivityPayload, cameraCutout: CameraCutoutConfig) {
    val stepRightLabel = remember(nav.distanceText, nav.etaText, nav.instruction) {
        nav.distanceText.ifBlank {
            nav.etaText.substringBefore("•").substringBefore("·").trim()
        }.ifBlank {
            nav.instruction.split(' ').take(2).joinToString(" ").ifBlank { "Go" }
        }
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            NavigationManeuverGlyph(maneuver = nav.maneuver, color = BeeByteColors.Mint, size = 16.dp)
        },
        rightContent = {
            Text(
                text = stepRightLabel,
                color = Color.White,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

@Composable
private fun CompactClockBody(clock: ClockActivityPayload, cameraCutout: CameraCutoutConfig) {
    val clockText = rememberTickingClockText(clock)
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(BeeByteColors.Honey.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(BeeByteColors.Honey))
            }
        },
        rightContent = {
            Text(
                text = clockText,
                color = BeeByteColors.Honey,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactProgressBody(progress: ProgressActivityPayload, cameraCutout: CameraCutoutConfig) {
    val context = LocalContext.current
    val appIcon = remember(progress.packageName) {
        if (progress.packageName.isNotBlank()) {
            AppShortcutIconCache.getCachedIcon(context, progress.packageName)
        } else null
    }
    val isIndeterminate = progress.indeterminate || progress.maxProgress <= 0
    val pct = if (progress.maxProgress > 0) {
        ((progress.progress * 100f) / progress.maxProgress).roundToInt().coerceIn(0, 100)
    } else 0
    val pulseTransition = rememberInfiniteTransition(label = "indetPie")
    val pulseFrac by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "indetFrac"
    )
    val fraction = if (!isIndeterminate) (pct / 100f) else pulseFrac
    val isDelivery = remember(progress.packageName, progress.title, progress.subtitle) {
        DELIVERY_TIME_REGEX.containsMatchIn(progress.title) ||
            DELIVERY_TIME_REGEX.containsMatchIn(progress.subtitle)
    }

    if (isDelivery) {
        val timeText = remember(progress.title, progress.subtitle, pct, isIndeterminate) {
            DELIVERY_TIME_REGEX.find(progress.title)?.value
                ?: DELIVERY_TIME_REGEX.find(progress.subtitle)?.value
                ?: "$pct%"
        }
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = {
                Text(
                    text = timeText,
                    color = WarmEqualizerOrange,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            rightContent = {
                ProgressPieGlyph(progress = fraction, color = WarmEqualizerOrange, size = 16.dp)
            }
        )
    } else {
        CompactSplitRow(
            cameraCutout = cameraCutout,
            horizontalPadding = 12.dp,
            leftContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon,
                            contentDescription = progress.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Sending",
                        tint = BeeByteColors.Mint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            },
            rightContent = {
                if (!isIndeterminate) {
                    Text(
                        text = "$pct%",
                        color = BeeByteColors.Mint,
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                } else {
                    ProgressPieGlyph(progress = fraction, color = BeeByteColors.Mint, size = 16.dp)
                }
            }
        )
    }
}

@Composable
private fun CompactFlashlightBody(flashlight: FlashlightActivityPayload, cameraCutout: CameraCutoutConfig) {
    val glyphColor = if (flashlight.isOn) BeeByteColors.Honey else IosMutedGray
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { FlashlightGlyph(color = glyphColor, size = 16.dp, isOn = flashlight.isOn) },
        rightContent = {
            Text(
                text = when {
                    !flashlight.isOn -> "Off"
                    flashlight.supportsBrightness -> "${flashlight.brightnessPercent}%"
                    else -> "On"
                },
                color = glyphColor,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
private fun CompactChargingBody(charging: ChargingActivityPayload, cameraCutout: CameraCutoutConfig) {
    val accent = chargingAccentColor(charging.batteryPercent)
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = { ChargingBoltGlyph(color = accent, size = 15.dp) },
        rightContent = {
            Text(
                text = "${charging.batteryPercent}%",
                color = if (charging.batteryPercent >= 100) Color.White else accent,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
            )
        }
    )
}

@Composable
internal fun CompactChargingPerimeterArc(
    percent: Int,
    alpha: Float,
    cornerRadius: Dp
) {
    val fraction by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "chargingPerimeter"
    )
    val arcColor = chargingAccentColor(percent)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 2.dp.toPx()
        val inset = strokePx * 0.5f
        val r = cornerRadius.toPx().coerceAtMost(size.height * 0.5f)
        val rect = RoundRect(
            rect = Rect(inset, inset, size.width - inset, size.height - inset),
            cornerRadius = CornerRadius(r, r)
        )
        val fullPath = Path().apply { addRoundRect(rect) }
        val measure = PathMeasure()
        measure.setPath(fullPath, true)
        val segment = Path()
        val segLen = measure.length * fraction
        val start = measure.length * 0.04f
        measure.getSegment(start, (start + segLen).coerceAtMost(measure.length), segment, true)
        drawPath(
            path = segment,
            color = arcColor.copy(alpha = alpha),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun CompactSystemAlertBody(alert: SystemAlertPayload, cameraCutout: CameraCutoutConfig) {
    val accent = when {
        alert.eventType == SystemAlertType.LOW_BATTERY -> BeeByteColors.Coral
        alert.isPositive -> BeeByteColors.Mint
        else -> BeeByteColors.Coral
    }
    CompactSplitRow(
        cameraCutout = cameraCutout,
        horizontalPadding = 12.dp,
        leftContent = {
            SystemEventIcon(
                type = alert.eventType,
                color = accent,
                size = 16.dp,
                isPositive = alert.isPositive,
                stateHint = alert.title
            )
        },
        rightContent = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    )
}
