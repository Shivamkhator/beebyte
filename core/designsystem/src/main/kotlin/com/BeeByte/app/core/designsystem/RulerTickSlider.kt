package com.BeeByte.app.core.designsystem

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * iOS 27 Timer-inspired horizontal numbered tick dial slider used for Flashlight brightness.
 */
@Composable
fun RulerTickSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    step: Float = 1f,
    tickCount: Int = 41,
    height: Dp = 54.dp,
    activeColor: Color = Color(0xFFFF9F0A),
    inactiveColor: Color = Color(0xFF3A3A3D),
    labelColor: Color = Color(0xFF9CA3AF),
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val layoutDirection = LocalLayoutDirection.current
    val safeTicks = tickCount.coerceAtLeast(11)
    val fraction = SliderSnapMath.fractionOf(value, valueRange)

    val textPaint = remember(labelColor) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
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
                onValueChangeFinished = onValueChangeFinished
            )
    ) {
        val displayFraction = if (layoutDirection == LayoutDirection.Rtl) 1f - fraction else fraction
        Canvas(modifier = Modifier.fillMaxSize()) {
            val hPad = 8.dp.toPx()
            val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
            val labelTextSizePx = 10.sp.toPx()
            textPaint.textSize = labelTextSizePx

            val labelsTopY = labelTextSizePx
            val ticksTopY = labelTextSizePx + 6.dp.toPx()
            val triangleH = 6.dp.toPx()
            val maxTickH = (size.height - ticksTopY - triangleH - 4.dp.toPx()).coerceAtLeast(14.dp.toPx())
            val minTickH = maxTickH * 0.56f
            val tickW = 2.dp.toPx()
            val pointerX = hPad + usableW * displayFraction
            val litIndex = (displayFraction * (safeTicks - 1)).roundToInt()

            // Milestone numbers (0, 25, 50, 75, 100)
            val milestones = listOf(0f to "0", 0.25f to "25", 0.5f to "50", 0.75f to "75", 1f to "100")
            milestones.forEach { (mFrac, text) ->
                val x = hPad + usableW * mFrac
                drawContext.canvas.nativeCanvas.drawText(text, x, labelsTopY, textPaint)
            }

            // Ruler vertical tick bars (strictly one white pointer tick at litIndex)
            for (i in 0 until safeTicks) {
                val barFrac = i.toFloat() / (safeTicks - 1).toFloat()
                val x = hPad + usableW * barFrac
                val isMajor = i % 10 == 0 || i == (safeTicks - 1) / 2
                val baseH = if (isMajor) maxTickH else minTickH
                val isPointerTick = i == litIndex
                val barH = if (isPointerTick) maxTickH else baseH
                val topY = ticksTopY + (maxTickH - barH) * 0.5f

                val barColor = when {
                    isPointerTick -> Color.White
                    i < litIndex -> if (enabled) activeColor else activeColor.copy(alpha = 0.4f)
                    else -> inactiveColor
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x - tickW * 0.5f, topY),
                    size = Size(if (isPointerTick) 2.8.dp.toPx() else tickW, barH),
                    cornerRadius = CornerRadius(tickW, tickW)
                )
            }

            // Small pointer triangle below current tick mark
            val triTopY = ticksTopY + maxTickH + 2.dp.toPx()
            val triHalfW = 4.dp.toPx()
            val tri = Path().apply {
                moveTo(pointerX, triTopY)
                lineTo(pointerX - triHalfW, triTopY + triangleH)
                lineTo(pointerX + triHalfW, triTopY + triangleH)
                close()
            }
            drawPath(tri, color = if (enabled) activeColor else activeColor.copy(alpha = 0.45f))
        }
    }
}
