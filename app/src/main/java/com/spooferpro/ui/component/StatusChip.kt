package com.spooferpro.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spooferpro.model.SpoofMode
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalReducedMotion
import com.spooferpro.ui.theme.LocalSpooferColors
import java.util.Locale

@Composable
fun StatusChip(
    mode: SpoofMode,
    elapsedSeconds: Long,
    isActive: Boolean,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val dur = if (reducedMotion) 0 else 260

    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(animationSpec = tween(dur)) + slideInVertically(animationSpec = tween(dur)),
        exit = fadeOut(animationSpec = tween(dur)) + slideOutVertically(animationSpec = tween(dur)),
        modifier = modifier,
    ) {
        val statusPrefix = if (isPaused) "${modeLabel(mode)} • Hold" else modeLabel(mode)
        val labelText = "$statusPrefix • ${formatElapsed(elapsedSeconds)}"

        if (iosFeel) {
            CupertinoLiquidGlassSurface(
                shape = CircleShape,
                isClear = true,
                modifier =
                    Modifier
                        .heightIn(min = 34.dp)
                        .clip(CircleShape)
                        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PulsingDot(isPaused = isPaused, reducedMotion = reducedMotion)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = labelText,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        } else {
            AssistChip(
                onClick = { onClick?.invoke() },
                label = {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    )
                },
                leadingIcon = {
                    PulsingDot(isPaused = isPaused, reducedMotion = reducedMotion)
                },
                colors =
                    AssistChipDefaults.assistChipColors(
                        containerColor = colors.accentSoft,
                        labelColor = colors.textPrimary,
                        leadingIconContentColor = colors.accent,
                    ),
                shape = CircleShape,
                border = null,
                modifier = Modifier.heightIn(min = 34.dp),
            )
        }
    }
}

@Composable
private fun PulsingDot(
    isPaused: Boolean = false,
    reducedMotion: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val scale =
        if (isPaused || reducedMotion) {
            1.0f
        } else {
            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
            val animated by infiniteTransition.animateFloat(
                initialValue = 0.82f,
                targetValue = 1.22f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(800),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "pulse_scale",
            )
            animated
        }
    val dotColor = if (isPaused) colors.warning else colors.positive

    Canvas(modifier = Modifier.size(8.dp)) {
        drawCircle(color = dotColor, radius = size.minDimension / 2 * scale)
    }
}

private fun modeLabel(mode: SpoofMode): String =
    when (mode) {
        SpoofMode.STATIC -> "Static"
        SpoofMode.DIRECTIONS -> "Route"
        SpoofMode.TRANSIT -> "Transit"
        SpoofMode.JOYSTICK -> "Joystick"
    }

private fun formatElapsed(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
