package com.spooferpro.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.spooferpro.data.db.SpoofHistoryEntity
import com.spooferpro.model.SpoofMode
import com.spooferpro.ui.component.CupertinoDivider
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoSectionHeader
import com.spooferpro.ui.component.CupertinoSegmentedControl
import com.spooferpro.ui.component.CupertinoTopBar
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import com.spooferpro.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilterOption(val modeKey: String?, val label: String) {
    ALL(null, "All"),
    STATIC(SpoofMode.STATIC.name, "Static"),
    DIRECTIONS(SpoofMode.DIRECTIONS.name, "Route"),
    TRANSIT(SpoofMode.TRANSIT.name, "Transit"),
    JOYSTICK(SpoofMode.JOYSTICK.name, "Joystick"),
}

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onSelectEntry: (SpoofHistoryEntity) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
    maskCoordinates: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val entries by viewModel.historyEntries.collectAsState()
    val currentFilter by viewModel.currentFilter.collectAsState()
    var showClearDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val exportGpxLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
            if (uri != null) {
                runCatching {
                    val gpxContent = viewModel.buildExportGpx()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(gpxContent.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    Toast.makeText(context, "Exported GPX file", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Failed to export GPX", Toast.LENGTH_SHORT).show()
                }
            }
        }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            CupertinoTopBar(
                title = "History",
                backLabel = "Map",
                onBack = onBack,
                trailing = {
                    if (entries.isNotEmpty()) {
                        IconButton(onClick = { exportGpxLauncher.launch("spooferpro-history.gpx") }) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = "Export GPX",
                                tint = colors.accent,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = entries.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(onClick = { showClearDialog = true }) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Clear All",
                                tint = colors.negative,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        val selectedFilterOption =
            HistoryFilterOption.entries.firstOrNull { it.modeKey == currentFilter }
                ?: HistoryFilterOption.ALL

        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                CupertinoSegmentedControl(
                    options = HistoryFilterOption.entries,
                    selected = selectedFilterOption,
                    onSelect = { viewModel.setFilter(it.modeKey) },
                    label = { it.label },
                )
            }

            if (entries.isEmpty()) {
                item {
                    CupertinoGroupedCard(padding = 32.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                                tint = colors.textMuted,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No spoofing history",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Start spoofing to see your sessions here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            } else {
                item {
                    CupertinoSectionHeader("SESSIONS (${entries.size})")
                    CupertinoGroupedCard {
                        entries.forEachIndexed { index, entry ->
                            HistoryItem(
                                entry = entry,
                                maskCoordinates = maskCoordinates,
                                onClick = { onSelectEntry(entry) },
                            )
                            if (index < entries.lastIndex) {
                                CupertinoDivider(startIndent = 64.dp)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Clear All History", color = colors.textPrimary) },
            text = {
                Text(
                    "This will permanently delete all spoofing history entries.",
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAll()
                    showClearDialog = false
                }) {
                    Text("Clear", color = colors.negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = colors.accent)
                }
            },
        )
    }
}

@Composable
private fun HistoryItem(
    entry: SpoofHistoryEntity,
    maskCoordinates: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val modeIcon =
        when (entry.mode) {
            "STATIC" -> Icons.Default.LocationOn
            "DIRECTIONS" -> Icons.AutoMirrored.Filled.DirectionsWalk
            "TRANSIT" -> Icons.Default.DirectionsTransit
            "JOYSTICK" -> Icons.Default.Gamepad
            else -> Icons.Default.LocationOn
        }
    val badgeColor =
        when (entry.mode) {
            "STATIC" -> colors.accent
            "DIRECTIONS" -> colors.positive
            "TRANSIT" -> colors.warning
            else -> colors.accent
        }
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
    val duration =
        entry.endTime?.let { end ->
            val seconds = ((end - entry.startTime) / 1000).coerceAtLeast(0L)
            if (seconds >= 3600) {
                "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            } else {
                "${seconds / 60} min"
            }
        } ?: "In progress"

    val modeLabel = entry.mode.lowercase(Locale.US).replaceFirstChar { it.uppercase(Locale.US) }
    val displayTitle =
        entry.destinationName?.takeIf { it.isNotBlank() }
            ?: if (maskCoordinates) {
                "••.••••, ••.••••"
            } else {
                String.format(Locale.US, "%.4f, %.4f", entry.targetLatitude, entry.targetLongitude)
            }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (iosFeel) badgeColor else colors.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modeIcon,
                contentDescription = null,
                tint = if (iosFeel) Color.White else badgeColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = modeLabel.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
            )
            Text(
                text = displayTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
            )
            Text(
                text = "$duration · ${dateFormat.format(Date(entry.startTime))}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        entry.distanceTraveled?.let { dist ->
            Spacer(Modifier.width(8.dp))
            Text(
                text =
                    if (dist >= 1000) {
                        String.format(Locale.US, "%.1f km", dist / 1000)
                    } else {
                        String.format(Locale.US, "%.0f m", dist)
                    },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary,
            )
        }
    }
}
