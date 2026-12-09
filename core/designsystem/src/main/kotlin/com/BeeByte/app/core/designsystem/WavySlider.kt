package com.BeeByte.app.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

internal object SliderSnapMath {
    fun clamp(v: Float, lo: Float, hi: Float): Float = v.coerceIn(lo, hi)

    fun fractionOf(value: Float, valueRange: ClosedFloatingPointRange<Float>): Float {
        val span = valueRange.endInclusive - valueRange.start
        if (span <= 0f) return 0f
        return ((value - valueRange.start) / span).coerceIn(0f, 1f)
    }

    fun snap(value: Float, min: Float, max: Float, step: Float): Float {
        if (max <= min) return min
        if (step <= 0f) return clamp(value, min, max)
        val snapped = min + round(((value - min) / step).toDouble()).toFloat() * step
        val clamped = clamp(snapped, min, max)
        return if (abs(value - max) < step * 0.25f) max else clamped
    }
}

internal fun Modifier.sliderTouchAndSemantics(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    onDragStateChange: ((Boolean) -> Unit)? = null
): Modifier = composed {
    val layoutDirection = LocalLayoutDirection.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestOnDragState by rememberUpdatedState(onDragStateChange)
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive

    fun emitFromRatio(rawRatio: Float) {
        val directionalRatio = if (layoutDirection == LayoutDirection.Rtl) {
            1f - rawRatio.coerceIn(0f, 1f)
        } else {
            rawRatio.coerceIn(0f, 1f)
        }
        val mapped = SliderSnapMath.snap(
            minVal + directionalRatio * (maxVal - minVal),
            minVal,
            maxVal,
            step
        )
        latestOnChange(mapped)
    }

    this
        .semantics(mergeDescendants = true) {
            progressBarRangeInfo = ProgressBarRangeInfo(
                current = value.coerceIn(minVal, maxVal),
                range = valueRange,
                steps = if (step > 0f && maxVal > minVal) {
                    ((maxVal - minVal) / step).roundToInt().coerceAtLeast(0)
                } else {
                    0
                }
            )
            setProgress { target ->
                if (!enabled) return@setProgress false
                latestOnChange(SliderSnapMath.snap(target, minVal, maxVal, step))
                true
            }
        }
        .pointerInput(enabled, minVal, maxVal, step, layoutDirection) {
            if (!enabled) return@pointerInput
            detectTapGestures { offset ->
                emitFromRatio((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                latestOnFinished?.invoke()
            }
        }
        .pointerInput(enabled, minVal, maxVal, step, layoutDirection) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                    latestOnDragState?.invoke(true)
                    emitFromRatio(startOffset.x / size.width.toFloat())
                },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    emitFromRatio(change.position.x / size.width.toFloat())
                },
                onDragEnd = {
                    latestOnDragState?.invoke(false)
                    latestOnFinished?.invoke()
                },
                onDragCancel = {
                    latestOnDragState?.invoke(false)
                    latestOnFinished?.invoke()
                }
            )
        }
}

/**
 * Shared curly sine-wave slider used across both the BeeByte companion settings pages and the
 * Live Activities expanded overlay cards.
 */
@Composable
fun WavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    step: Float = 1f,
    enabled: Boolean = true,
    animateWave: Boolean = false,
    wavyOnDrag: Boolean = true,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color(0xFF38383A),
    height: Dp = 32.dp,
    waveAmplitudeDp: Dp = 3.2.dp,
    wavelengthDp: Dp = 22.dp,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val layoutDirection = LocalLayoutDirection.current
    val fraction = SliderSnapMath.fractionOf(value, valueRange)

    var dragging by remember { mutableStateOf(false) }
    val shouldWave = enabled && (animateWave || (wavyOnDrag && dragging))
    val waveAmplitudeFactor by animateFloatAsState(
        targetValue = if (shouldWave) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "wavyAmp"
    )
    val phase = if (shouldWave || waveAmplitudeFactor > 0.02f) {
        val transition = rememberInfiniteTransition(label = "wavyPhase")
        val valueAnim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        valueAnim
    } else {
        0f
    }

    Box(
        modifier = modifier
            .height(height)
            .sliderTouchAndSemantics(
                value = value,
                valueRange = valueRange,
                step = step,
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                onDragStateChange = { dragging = it }
            ),
        contentAlignment = Alignment.Center
    ) {
        val displayFraction = if (layoutDirection == LayoutDirection.Rtl) 1f - fraction else fraction
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height * 0.5f
            val strokePx = 3.2.dp.toPx()
            val thumbRadius = if (dragging) 7.5.dp.toPx() else 5.5.dp.toPx()
            val pad = thumbRadius
            val trackLen = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + trackLen * displayFraction

            if (thumbX < size.width - pad) {
                drawLine(
                    color = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.5f),
                    start = Offset(thumbX, midY),
                    end = Offset(size.width - pad, midY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            val activeLen = (thumbX - pad).coerceAtLeast(0f)
            if (activeLen > 1f) {
                val amplitude = waveAmplitudeDp.toPx() * waveAmplitudeFactor
                val wavelengthPx = wavelengthDp.toPx()
                val stepPx = 2.5.dp.toPx()
                val path = Path()
                var x = pad
                var first = true
                while (x <= thumbX) {
                    val dist = x - pad
                    val edgeFade = minOf(1f, minOf(dist / 6.dp.toPx(), (thumbX - x) / 6.dp.toPx()))
                        .coerceAtLeast(0f)
                    val angle = (dist / wavelengthPx) * (2f * PI.toFloat()) - phase
                    val y = midY + sin(angle) * amplitude * edgeFade
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                    x += stepPx
                }
                path.lineTo(thumbX, midY)
                drawPath(
                    path = path,
                    color = if (enabled) activeColor else activeColor.copy(alpha = 0.45f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            drawCircle(
                color = if (enabled) activeColor else activeColor.copy(alpha = 0.55f),
                radius = thumbRadius,
                center = Offset(thumbX, midY)
            )
        }
    }
}
