package com.BeeByte.app.core.overlay

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.BeeByte.app.core.designsystem.BeeByteColors
import com.BeeByte.app.core.model.ClockActivityPayload
import com.BeeByte.app.core.model.MediaActivityPayload
import com.BeeByte.app.core.model.NavigationManeuver
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val TealLogoBg = Color(0xFF78C6CE)
internal val IosMutedGray = Color(0xFF9CA3AF)
internal val WarmEqualizerOrange = Color(0xFFFF9F0A)
internal val CircularButtonSurface = Color(0xFF1C1C1E)

internal fun chargingAccentColor(percent: Int): Color = when {
    percent <= 20 -> BeeByteColors.Coral
    percent >= 100 -> Color.White
    else -> BeeByteColors.Mint
}

/**
 * Single breathing white dot that smoothly expands and shrinks while idle,
 * blooming briefly when tapped or nudged.
 */
@Composable
internal fun BreathingStarDots(
    size: Dp,
    modifier: Modifier = Modifier,
    excited: Boolean = false,
    color: Color = Color.White
) {
    val infinite = rememberInfiniteTransition(label = "dotBreath")
    val breath by infinite.animateFloat(
        initialValue = 0.58f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotRadiusBreath"
    )
    val pulse by animateFloatAsState(
        targetValue = if (excited) 1.20f else 1.0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "dotPulse"
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val radius = (this.size.minDimension * 0.24f * breath * pulse)
            .coerceAtMost(this.size.minDimension * 0.42f)
        drawCircle(
            color = color.copy(alpha = 0.16f),
            radius = radius * 1.45f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = color.copy(alpha = 0.96f),
            radius = radius,
            center = Offset(cx, cy)
        )
    }
}

@Composable
internal fun rememberTickingClockText(clock: ClockActivityPayload): String =
    rememberElapsedText(
        baseElapsedRealtimeMs = clock.baseElapsedRealtimeMs,
        isCountDown = clock.isCountDown,
        isPaused = clock.isPaused
    )

@Composable
internal fun rememberElapsedText(
    baseElapsedRealtimeMs: Long,
    isCountDown: Boolean,
    isPaused: Boolean
): String {
    var nowMs by remember(baseElapsedRealtimeMs) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(baseElapsedRealtimeMs, isPaused) {
        if (!isPaused) {
            while (true) {
                nowMs = SystemClock.elapsedRealtime()
                delay(500L)
            }
        }
    }
    val deltaMs = if (isCountDown) {
        (baseElapsedRealtimeMs - nowMs).coerceAtLeast(0L)
    } else {
        (nowMs - baseElapsedRealtimeMs).coerceAtLeast(0L)
    }
    val totalSec = (deltaMs / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        "${hrs.toString().padStart(2, '0')}:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    }
}

internal fun computeCurrentPositionMs(media: MediaActivityPayload): Long {
    if (!media.isPlaying || media.lastPositionUpdateElapsedMs <= 0L) return media.positionMs
    val deltaMs = (SystemClock.elapsedRealtime() - media.lastPositionUpdateElapsedMs).coerceAtLeast(0L)
    val advanced = media.positionMs + (deltaMs * media.playbackSpeed).toLong()
    return if (media.durationMs > 0L) advanced.coerceIn(0L, media.durationMs) else advanced
}

internal fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    return "${totalSeconds / 60L}:${(totalSeconds % 60L).toString().padStart(2, '0')}"
}

internal fun extractArtworkGlowColor(bitmap: Bitmap?): Color? {
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    return runCatching {
        val stepX = (bitmap.width / 6).coerceAtLeast(1)
        val stepY = (bitmap.height / 6).coerceAtLeast(1)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (r + g + b > 70) {
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
                x += stepX
            }
            y += stepY
        }
        if (count == 0L) return null
        Color(
            red = ((rSum / count) / 255f).coerceIn(0.25f, 1f),
            green = ((gSum / count) / 255f).coerceIn(0.25f, 1f),
            blue = ((bSum / count) / 255f).coerceIn(0.25f, 1f),
            alpha = 1f
        )
    }.getOrNull()
}

@Composable
internal fun SwipeGrabberHandle() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(30.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(Color(0x40FFFFFF))
        )
    }
}

@Composable
internal fun ExpandedAlbumArt(artwork: Bitmap?, isPlaying: Boolean) {
    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = "Album Art",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(13.dp))
                .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(13.dp))
        )
    } else {
        RotatingVinylDisc(artwork = null, isPlaying = isPlaying, size = 48.dp)
    }
}

@Composable
internal fun RotatingVinylDisc(artwork: Bitmap?, isPlaying: Boolean, size: Dp) {
    val rotation = remember { Animatable(0f) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                val start = rotation.value % 360f
                rotation.snapTo(start)
                rotation.animateTo(
                    targetValue = start + 360f,
                    animationSpec = tween(durationMillis = 6500, easing = LinearEasing)
                )
            }
        }
    }

    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }

    Box(
        modifier = Modifier
            .size(size)
            .rotate(rotation.value)
            .clip(CircleShape)
            .background(Color(0xFF16181F))
            .border(1.dp, Color(0x33FFFFFF), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Album Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(size * 0.24f)
                    .clip(CircleShape)
                    .background(BeeByteColors.IslandSurface)
                    .border(0.75.dp, Color(0x55FFFFFF), CircleShape)
            )
        } else {
            Canvas(modifier = Modifier.size(size)) {
                val radius = this.size.minDimension / 2f
                drawCircle(color = Color(0xFF1A1C24))
                drawCircle(
                    color = Color(0x33FFFFFF),
                    radius = radius * 0.72f,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawArc(
                    color = BeeByteColors.Honey,
                    startAngle = -35f,
                    sweepAngle = 95f,
                    useCenter = false,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(color = BeeByteColors.Honey, radius = radius * 0.28f)
                drawCircle(color = Color.Black, radius = radius * 0.1f)
            }
        }
    }
}

@Composable
internal fun MusicNoteGlyph(color: Color, size: Dp = 18.dp) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = "Music",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun MediaWaveform(
    isPlaying: Boolean,
    color: Color,
    barCount: Int = 5,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        value
    } else 0f

    Canvas(modifier = modifier.size(width = if (barCount > 5) 26.dp else 22.dp, height = 16.dp)) {
        val barWidth = size.width / (barCount * 2f - 1f)
        val gap = barWidth
        val offsets = floatArrayOf(0.0f, 1.1f, 2.2f, 3.1f, 0.6f, 1.8f)
        val envelopes = floatArrayOf(0.58f, 0.92f, 1.0f, 0.88f, 0.72f, 0.54f)

        for (i in 0 until barCount) {
            val idx = i % offsets.size
            val fraction = if (isPlaying) {
                (0.26f + 0.74f * ((sin(phase + offsets[idx]) + 1f) * 0.5f)) * envelopes[idx]
            } else 0.24f
            val barHeight = (size.height * fraction).coerceAtLeast(3.dp.toPx())
            val top = (size.height - barHeight) * 0.5f
            val left = i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
internal fun NavigationManeuverGlyph(maneuver: NavigationManeuver, color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (maneuver) {
            NavigationManeuver.RIGHT, NavigationManeuver.SLIGHT_RIGHT -> {
                val p = Path().apply { moveTo(w * 0.30f, h * 0.84f); lineTo(w * 0.30f, h * 0.38f); lineTo(w * 0.76f, h * 0.38f) }
                drawPath(p, color = color, style = stroke)
                val head = Path().apply { moveTo(w * 0.60f, h * 0.22f); lineTo(w * 0.80f, h * 0.38f); lineTo(w * 0.60f, h * 0.54f) }
                drawPath(head, color = color, style = stroke)
            }
            NavigationManeuver.LEFT, NavigationManeuver.SLIGHT_LEFT -> {
                val p = Path().apply { moveTo(w * 0.70f, h * 0.84f); lineTo(w * 0.70f, h * 0.38f); lineTo(w * 0.24f, h * 0.38f) }
                drawPath(p, color = color, style = stroke)
                val head = Path().apply { moveTo(w * 0.40f, h * 0.22f); lineTo(w * 0.20f, h * 0.38f); lineTo(w * 0.40f, h * 0.54f) }
                drawPath(head, color = color, style = stroke)
            }
            NavigationManeuver.UTURN -> {
                val p = Path().apply {
                    moveTo(w * 0.70f, h * 0.84f); lineTo(w * 0.70f, h * 0.36f)
                    cubicTo(w * 0.70f, h * 0.14f, w * 0.30f, h * 0.14f, w * 0.30f, h * 0.36f)
                    lineTo(w * 0.30f, h * 0.72f)
                }
                drawPath(p, color = color, style = stroke)
                val head = Path().apply { moveTo(w * 0.16f, h * 0.56f); lineTo(w * 0.30f, h * 0.74f); lineTo(w * 0.44f, h * 0.56f) }
                drawPath(head, color = color, style = stroke)
            }
            NavigationManeuver.ROUNDABOUT -> {
                drawCircle(color = color, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.45f), style = stroke)
                drawLine(color, Offset(w * 0.5f, h * 0.67f), Offset(w * 0.5f, h * 0.88f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.23f), Offset(w * 0.5f, h * 0.12f), stroke.width, StrokeCap.Round)
            }
            NavigationManeuver.ARRIVED -> {
                drawCircle(color = color, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.42f), style = stroke)
                drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.42f))
                drawLine(color, Offset(w * 0.5f, h * 0.64f), Offset(w * 0.5f, h * 0.88f), stroke.width, StrokeCap.Round)
            }
            NavigationManeuver.STRAIGHT -> {
                drawLine(color, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.18f), stroke.width, StrokeCap.Round)
                val head = Path().apply { moveTo(w * 0.30f, h * 0.38f); lineTo(w * 0.50f, h * 0.16f); lineTo(w * 0.70f, h * 0.38f) }
                drawPath(head, color = color, style = stroke)
            }
        }
    }
}

/**
 * Filled pie-chart progress indicator used on delivery/order and download compact pills.
 */
@Composable
internal fun ProgressPieGlyph(progress: Float, color: Color, size: Dp = 16.dp) {
    Canvas(modifier = Modifier.size(size)) {
        drawCircle(color = color.copy(alpha = 0.24f))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0.06f, 1f),
            useCenter = true
        )
    }
}

@Composable
internal fun PowerWaveGlyph(color: Color, size: Dp) {
    Icon(
        imageVector = Icons.Rounded.ElectricBolt,
        contentDescription = "Power",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ThermometerGlyph(color: Color, size: Dp) {
    Icon(
        imageVector = Icons.Rounded.Thermostat,
        contentDescription = "Temperature",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ChevronNextSmallGlyph(color: Color) {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Battery Settings",
        tint = color,
        modifier = Modifier.size(16.dp)
    )
}

@Composable
internal fun MediaIconButton(
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.28f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun PlayIcon(color: Color, size: Dp = 22.dp) {
    Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = "Play",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun PauseIcon(color: Color, size: Dp = 22.dp) {
    Icon(
        imageVector = Icons.Rounded.Pause,
        contentDescription = "Pause",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun PreviousIcon(color: Color) {
    Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = "Previous",
        tint = color,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
internal fun NextIcon(color: Color) {
    Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = "Next",
        tint = color,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
internal fun CollapseChevronIcon(color: Color) {
    Icon(
        imageVector = Icons.Rounded.KeyboardArrowUp,
        contentDescription = "Collapse",
        tint = color,
        modifier = Modifier.size(18.dp)
    )
}

@Composable
internal fun CallPhoneGlyph(color: Color, size: Dp = 16.dp) {
    Icon(
        imageVector = Icons.Rounded.Call,
        contentDescription = "Call",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ScreenRecordGlyph(color: Color, size: Dp = 16.dp, isCast: Boolean = false) {
    Icon(
        imageVector = if (isCast) Icons.Rounded.Cast else Icons.Rounded.FiberManualRecord,
        contentDescription = if (isCast) "Cast" else "Screen Recording",
        tint = color,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun NotificationBubbleGlyph(color: Color, size: Dp = 16.dp) {
    Icon(
        imageVector = Icons.Rounded.Notifications,
        contentDescription = "Notification",
        tint = color,
        modifier = Modifier.size(size)
    )
}
