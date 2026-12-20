package com.spooferpro.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spooferpro.ui.theme.LocalSpooferColors
import java.util.Locale

@Composable
fun SpeedSlider(
    speedKmh: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    minKmh: Float = 1f,
    maxKmh: Float = 120f,
    useMph: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val primarySpeedText =
        if (useMph) {
            String.format(Locale.US, "%.0f mph", speedKmh * 0.621371f)
        } else {
            String.format(Locale.US, "%.0f km/h", speedKmh)
        }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Speed",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Text(
                text = primarySpeedText,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                color = colors.accent,
            )
        }

        Slider(
            value = speedKmh.coerceIn(minKmh, maxKmh),
            onValueChange = onSpeedChange,
            valueRange = minKmh..maxKmh,
            steps = 0,
            colors =
                SliderDefaults.colors(
                    thumbColor = colors.accentFill,
                    activeTrackColor = colors.accentFill,
                    inactiveTrackColor = colors.bgSubtle,
                ),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = String.format(Locale.US, "%.1f m/s", speedKmh / 3.6f),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary,
            modifier = Modifier.align(Alignment.End),
        )
    }
}
