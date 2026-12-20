package com.spooferpro.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spooferpro.model.NearbyDeparture
import com.spooferpro.model.NearbyTransitStop
import com.spooferpro.ui.component.CupertinoDivider
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoPillButton
import com.spooferpro.ui.component.CupertinoSectionHeader
import com.spooferpro.ui.component.CupertinoSheetGrabber
import com.spooferpro.ui.component.PillButtonStyle
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyTransitSheet(
    stops: List<NearbyTransitStop>,
    selectedStop: NearbyTransitStop?,
    departures: List<NearbyDeparture>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onSelectStop: (NearbyTransitStop) -> Unit,
    onSetStaticTarget: (NearbyTransitStop) -> Unit,
    onSetOrigin: (NearbyTransitStop) -> Unit,
    onSetDestination: (NearbyTransitStop) -> Unit,
    onSpoofDepartureNow: (NearbyTransitStop, NearbyDeparture) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    sheetState: SheetState,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (iosFeel) colors.bg else colors.card,
        dragHandle = { CupertinoSheetGrabber() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedStop?.name ?: "Nearby Transit Stops",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = colors.accent,
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    color = colors.accent,
                    trackColor = colors.bgSubtle,
                )
                Spacer(Modifier.height(8.dp))
            }

            if (error != null) {
                CupertinoGroupedCard(padding = 12.dp, subtle = true) {
                    Text(
                        text = error,
                        color = colors.negative,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (selectedStop != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CupertinoPillButton(
                        text = "Teleport",
                        onClick = { onSetStaticTarget(selectedStop) },
                        style = PillButtonStyle.TINTED,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    CupertinoPillButton(
                        text = "Origin",
                        onClick = { onSetOrigin(selectedStop) },
                        style = PillButtonStyle.SECONDARY,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    CupertinoPillButton(
                        text = "Dest",
                        onClick = { onSetDestination(selectedStop) },
                        style = PillButtonStyle.SECONDARY,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                CupertinoSectionHeader("UPCOMING DEPARTURES")

                if (departures.isEmpty() && !isLoading) {
                    CupertinoGroupedCard(padding = 16.dp) {
                        Text(
                            text = "No upcoming departures found right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                ) {
                    if (departures.isNotEmpty()) {
                        item {
                            CupertinoGroupedCard {
                                departures.forEachIndexed { idx, dep ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 56.dp)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = colors.accentSoft,
                                            ) {
                                                Text(
                                                    text = dep.routeShortName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = dep.headsign,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (dep.isRealTime) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = colors.positiveSoft,
                                                ) {
                                                    Text(
                                                        text = "RT",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.positive,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                text = formatDepartureTime(dep.departureEpochSec),
                                                style =
                                                    MaterialTheme.typography.labelLarge.copy(
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                color = colors.accent,
                                            )
                                            if (dep.tripId != null) {
                                                Spacer(Modifier.width(8.dp))
                                                CupertinoPillButton(
                                                    text = "Board",
                                                    icon = Icons.Default.PlayArrow,
                                                    onClick = {
                                                        onSpoofDepartureNow(selectedStop, dep)
                                                        onDismiss()
                                                    },
                                                    style = PillButtonStyle.PRIMARY,
                                                    compact = true,
                                                )
                                            }
                                        }
                                    }
                                    if (idx < departures.lastIndex) {
                                        CupertinoDivider(startIndent = 14.dp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        TextButton(onClick = { onRefresh() }) {
                            Text("Back to nearby stops", color = colors.accent)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            } else {
                if (stops.isEmpty() && !isLoading && error == null) {
                    CupertinoGroupedCard(padding = 24.dp) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No transit stops found within 700m",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(stops, key = { it.stopId }) { stop ->
                        CupertinoGroupedCard(
                            padding = 12.dp,
                            onClick = { onSelectStop(stop) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (iosFeel) colors.accent else colors.accentSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = if (iosFeel) Color.White else colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stop.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${stop.distanceMeters} m away" + (stop.code?.let { " • Stop #$it" } ?: ""),
                                        style =
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

private fun formatDepartureTime(epochSec: Long): String {
    val diffMin = ((epochSec - System.currentTimeMillis() / 1000L) / 60L).toInt()
    return when {
        diffMin <= 0 -> "Now"
        diffMin < 60 -> "in ${diffMin}m"
        else -> SimpleDateFormat("h:mm a", Locale.US).format(Date(epochSec * 1000L))
    }
}
