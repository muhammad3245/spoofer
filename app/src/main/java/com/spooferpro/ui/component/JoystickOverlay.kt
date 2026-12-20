package com.spooferpro.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.spooferpro.ui.theme.LocalHapticsEnabled
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import kotlin.math.atan2
import kotlin.math.sqrt

data class JoystickInput(
    val angle: Float,
    val magnitude: Float,
)

@Composable
fun JoystickOverlay(
    isActive: Boolean,
    isPreview: Boolean = false,
    onInput: (JoystickInput) -> Unit,
    modifier: Modifier = Modifier,
    baseRadiusDp: Float = 56f,
    thumbRadiusDp: Float = 18f,
    bottomOffsetDp: Float = 112f,
) {
    val show = isActive || isPreview
    if (!show) return

    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val baseRadiusPx = with(density) { baseRadiusDp.dp.toPx() }
    val thumbRadiusPx = with(density) { thumbRadiusDp.dp.toPx() }
    val maxOffset = (baseRadiusPx - thumbRadiusPx).coerceAtLeast(1f)

    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    val totalSizeDp = (baseRadiusDp * 2).dp

    val thumbColor = colors.accentFill.copy(alpha = if (isActive) 1f else 0.55f)
    val thumbGlow = colors.accent.copy(alpha = if (isActive) 0.28f else 0.1f)
    val crosshairColor = colors.border.copy(alpha = if (isActive) 0.9f else 0.45f)
    val thumbHighlightColor = Color.White.copy(alpha = if (isActive) 0.28f else 0.1f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val padContent: @Composable () -> Unit = {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (isActive) {
                                Modifier.pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = {
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                        },
                                        onDragEnd = {
                                            thumbOffset = Offset.Zero
                                            onInput(JoystickInput(angle = 0f, magnitude = 0f))
                                        },
                                        onDragCancel = {
                                            thumbOffset = Offset.Zero
                                            onInput(JoystickInput(angle = 0f, magnitude = 0f))
                                        },
                                    ) { change, dragAmount ->
                                        val rawOffset = thumbOffset + dragAmount
                                        val distance = sqrt(rawOffset.x * rawOffset.x + rawOffset.y * rawOffset.y)
                                        val clampedOffset =
                                            if (distance > maxOffset) {
                                                Offset(
                                                    rawOffset.x / distance * maxOffset,
                                                    rawOffset.y / distance * maxOffset,
                                                )
                                            } else {
                                                rawOffset
                                            }
                                        thumbOffset = clampedOffset

                                        val magnitude =
                                            (
                                                sqrt(
                                                    clampedOffset.x * clampedOffset.x +
                                                        clampedOffset.y * clampedOffset.y,
                                                ) / maxOffset
                                            ).coerceIn(0f, 1f)

                                        val angleDegrees =
                                            if (magnitude < 0.05f) {
                                                0f
                                            } else {
                                                val rad = atan2(clampedOffset.x.toDouble(), -clampedOffset.y.toDouble())
                                                Math.toDegrees(rad).toFloat().let { if (it < 0) it + 360f else it }
                                            }

                                        onInput(JoystickInput(angle = angleDegrees, magnitude = magnitude))
                                        change.consume()
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val thumbCenter = center + thumbOffset

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    drawLine(
                        color = crosshairColor,
                        start = Offset(center.x, 12.dp.toPx()),
                        end = Offset(center.x, size.height - 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                    drawLine(
                        color = crosshairColor,
                        start = Offset(12.dp.toPx(), center.y),
                        end = Offset(size.width - 12.dp.toPx(), center.y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )

                    drawCircle(
                        color = thumbGlow,
                        radius = thumbRadiusPx + 6.dp.toPx(),
                        center = thumbCenter,
                    )

                    drawCircle(
                        color = thumbColor,
                        radius = thumbRadiusPx,
                        center = thumbCenter,
                    )

                    drawCircle(
                        color = thumbHighlightColor,
                        radius = thumbRadiusPx * 0.4f,
                        center = thumbCenter - Offset(0f, thumbRadiusPx * 0.25f),
                    )
                }
            }
        }

        if (iosFeel) {
            CupertinoLiquidGlassSurface(
                modifier =
                    Modifier
                        .offset(y = (-bottomOffsetDp).dp)
                        .size(totalSizeDp),
                shape = CircleShape,
                isClear = true,
            ) {
                padContent()
            }
        } else {
            Surface(
                modifier =
                    Modifier
                        .offset(y = (-bottomOffsetDp).dp)
                        .size(totalSizeDp),
                shape = CircleShape,
                color = colors.cardElevated.copy(alpha = if (isActive) 0.88f else 0.58f),
                border = BorderStroke(if (isActive) 1.dp else 0.5.dp, crosshairColor),
                shadowElevation = if (isActive) 8.dp else 2.dp,
            ) {
                padContent()
            }
        }
    }
}
