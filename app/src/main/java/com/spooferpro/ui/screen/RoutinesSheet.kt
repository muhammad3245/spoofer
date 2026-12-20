package com.spooferpro.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.PlaceSuggestion
import com.spooferpro.data.db.SpoofRoutineEntity
import com.spooferpro.data.repository.RoutineStop
import com.spooferpro.model.PinnedPlace
import com.spooferpro.model.TransportMode
import com.spooferpro.ui.component.CupertinoDivider
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoPillButton
import com.spooferpro.ui.component.CupertinoSectionHeader
import com.spooferpro.ui.component.CupertinoSegmentedControl
import com.spooferpro.ui.component.CupertinoSheetGrabber
import com.spooferpro.ui.component.LocationInputField
import com.spooferpro.ui.component.PillButtonStyle
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesSheet(
    routines: List<SpoofRoutineEntity>,
    decodeStops: (SpoofRoutineEntity) -> List<RoutineStop>,
    currentOrigin: LatLng?,
    currentOriginLabel: String,
    currentTarget: LatLng?,
    currentTargetLabel: String,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSaveRoutine: (name: String, stops: List<RoutineStop>, hour: Int?, min: Int?, loop: Boolean) -> Unit,
    onRunRoutine: (SpoofRoutineEntity) -> Unit,
    onUpdateSchedule: (SpoofRoutineEntity, hour: Int?, min: Int?) -> Unit,
    onDeleteRoutine: (SpoofRoutineEntity) -> Unit,
    onDismiss: () -> Unit,
    sheetState: SheetState,
    homePlace: PinnedPlace? = null,
    dayTripStatus: String? = null,
    onStartDayTrip: (
        destination: LatLng,
        destinationLabel: String,
        outgoingMode: TransportMode,
        dwellMinutes: Int,
        returnMode: TransportMode,
    ) -> Unit = { _, _, _, _, _ -> },
    onCancelDayTrip: () -> Unit = {},
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Day Trip, 1 = Multi-Stop
    var tripDestText by remember(currentTargetLabel) { mutableStateOf(currentTargetLabel) }
    var tripDestLatLng by remember(currentTarget) { mutableStateOf(currentTarget) }
    var tripDestLabel by remember(currentTargetLabel) { mutableStateOf(currentTargetLabel) }
    var tripOutgoingMode by remember { mutableStateOf(TransportMode.CAR) }
    var tripReturnMode by remember { mutableStateOf(TransportMode.CAR) }
    var tripDwellMinutes by remember { mutableStateOf(30) }
    var routineName by remember { mutableStateOf("") }
    val draftStops =
        remember {
            mutableStateListOf<RoutineStop>().apply {
                if (currentOrigin != null) {
                    add(
                        RoutineStop(
                            name = currentOriginLabel.ifBlank { "Start" },
                            latitude = currentOrigin.latitude,
                            longitude = currentOrigin.longitude,
                            transportMode = "WALK",
                            speedKmh = 5f,
                            dwellSeconds = 10,
                        ),
                    )
                }
                if (currentTarget != null && currentTarget != currentOrigin) {
                    add(
                        RoutineStop(
                            name = currentTargetLabel.ifBlank { "Destination" },
                            latitude = currentTarget.latitude,
                            longitude = currentTarget.longitude,
                            transportMode = "WALK",
                            speedKmh = 5f,
                            dwellSeconds = 15,
                        ),
                    )
                }
            }
        }
    var addStopText by remember { mutableStateOf("") }
    var addStopMode by remember { mutableStateOf("WALK") }
    var addStopDwellSeconds by remember { mutableStateOf(15) }
    var enableSchedule by remember { mutableStateOf(false) }
    var showTimePickerFor by remember { mutableStateOf<SpoofRoutineEntity?>(null) }
    var pickDraftTime by remember { mutableStateOf(false) }
    var draftHour by remember { mutableStateOf<Int?>(null) }
    var draftMinute by remember { mutableStateOf<Int?>(null) }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Route, null, tint = colors.accent)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Day Trips & Routines",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
            }
            Spacer(Modifier.height(10.dp))

            CupertinoSegmentedControl(
                options = listOf(0, 1),
                selected = selectedTab,
                onSelect = { selectedTab = it },
                label = { if (it == 0) "2-Part Day Trip" else "Multi-Stop Routines" },
            )
            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                ) {
                    item {
                        if (dayTripStatus != null) {
                            CupertinoGroupedCard(padding = 14.dp) {
                                Text(
                                    "ACTIVE DAY TRIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.positive,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    dayTripStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Spacer(Modifier.height(10.dp))
                                CupertinoPillButton(
                                    text = "Cancel Day Trip",
                                    icon = Icons.Default.Stop,
                                    onClick = {
                                        onCancelDayTrip()
                                        onDismiss()
                                    },
                                    style = PillButtonStyle.DESTRUCTIVE,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        CupertinoGroupedCard(padding = 14.dp) {
                            Text(
                                "GO → DWELL → RETURN HOME",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Travel out, linger indoors with organic drift, get a 5-min heads-up, then return automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.inputBg,
                            ) {
                                LocationInputField(
                                    value = tripDestText,
                                    onValueChange = {
                                        tripDestText = it
                                        if (it != tripDestLabel) tripDestLatLng = null
                                    },
                                    onLocationSelected = { ll, label ->
                                        tripDestText = label
                                        tripDestLatLng = ll
                                        tripDestLabel = label
                                    },
                                    placeholder = "Destination address...",
                                    onSearch = onSearchPlace,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Place,
                                            null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                "OUTGOING MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            CupertinoSegmentedControl(
                                options = TransportMode.entries,
                                selected = tripOutgoingMode,
                                onSelect = { tripOutgoingMode = it },
                                label = { it.label },
                            )

                            Spacer(Modifier.height(10.dp))
                            Text(
                                "DWELL DURATION AT DESTINATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    15 to "15m",
                                    30 to "30m",
                                    60 to "1h",
                                    120 to "2h",
                                    180 to "3h",
                                ).forEach { (mins, lbl) ->
                                    FilterChip(
                                        selected = tripDwellMinutes == mins,
                                        onClick = { tripDwellMinutes = mins },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                        colors =
                                            FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentSoft,
                                                selectedLabelColor = colors.accent,
                                            ),
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                "RETURN MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            CupertinoSegmentedControl(
                                options = TransportMode.entries,
                                selected = tripReturnMode,
                                onSelect = { tripReturnMode = it },
                                label = { it.label },
                            )

                            Spacer(Modifier.height(10.dp))
                            val returnTargetName = homePlace?.label ?: currentOriginLabel.ifBlank { "Starting Location" }
                            Text(
                                text = "Return target: $returnTargetName",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))

                            CupertinoPillButton(
                                text = "Start 2-Part Day Trip",
                                icon = Icons.Default.PlayArrow,
                                enabled = tripDestLatLng != null,
                                onClick = {
                                    val dest = tripDestLatLng ?: return@CupertinoPillButton
                                    val lbl = tripDestLabel.ifBlank { tripDestText.ifBlank { "Destination" } }
                                    onStartDayTrip(
                                        dest,
                                        lbl,
                                        tripOutgoingMode,
                                        tripDwellMinutes,
                                        tripReturnMode,
                                    )
                                    onDismiss()
                                },
                                style = PillButtonStyle.PRIMARY,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                ) {
                    item {
                        CupertinoGroupedCard(padding = 14.dp) {
                            OutlinedTextField(
                                value = routineName,
                                onValueChange = { routineName = it },
                                label = { Text("Routine Name", color = colors.textSecondary) },
                                placeholder = { Text("e.g. Home -> Station -> Office", color = colors.textMuted) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = colors.inputBg,
                                        unfocusedContainerColor = colors.inputBg,
                                        focusedBorderColor = colors.accent,
                                        unfocusedBorderColor = colors.inputBorder,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary,
                                    ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))

                            Text(
                                text =
                                    "Stops (${draftStops.size}): " +
                                        draftStops.joinToString(" -> ") { stop ->
                                            val durTag =
                                                if (stop.dwellSeconds >= 3600) {
                                                    " (${stop.dwellSeconds / 3600}h)"
                                                } else if (stop.dwellSeconds >= 60) {
                                                    " (${stop.dwellSeconds / 60}m)"
                                                } else {
                                                    ""
                                                }
                                            "${stop.name.substringBefore(",")} [${stop.transportMode}$durTag]"
                                        },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.inputBg,
                            ) {
                                LocationInputField(
                                    value = addStopText,
                                    onValueChange = { addStopText = it },
                                    onLocationSelected = { ll, label ->
                                        val speed =
                                            when (addStopMode) {
                                                "CAR" -> 45f
                                                "BIKE" -> 18f
                                                "TRANSIT" -> 25f
                                                else -> 5f
                                            }
                                        draftStops.add(
                                            RoutineStop(
                                                name = label.substringBefore(","),
                                                latitude = ll.latitude,
                                                longitude = ll.longitude,
                                                transportMode = addStopMode,
                                                speedKmh = speed,
                                                dwellSeconds = addStopDwellSeconds,
                                            ),
                                        )
                                        addStopText = ""
                                    },
                                    placeholder = "Add next stop address...",
                                    onSearch = onSearchPlace,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Add,
                                            null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            val modes = listOf("WALK", "BIKE", "CAR", "TRANSIT")
                            CupertinoSegmentedControl(
                                options = modes,
                                selected = addStopMode,
                                onSelect = { addStopMode = it },
                                label = { m ->
                                    when (m) {
                                        "CAR" -> "Drive"
                                        "BIKE" -> "Bike"
                                        "TRANSIT" -> "Transit"
                                        else -> "Walk"
                                    }
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Hold:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                                listOf(
                                    15 to "15s",
                                    300 to "5m",
                                    1800 to "30m",
                                    3600 to "1h",
                                    10800 to "3h",
                                ).forEach { (sec, lbl) ->
                                    FilterChip(
                                        selected = addStopDwellSeconds == sec,
                                        onClick = { addStopDwellSeconds = sec },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                        colors =
                                            FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentSoft,
                                                selectedLabelColor = colors.accent,
                                            ),
                                    )
                                }
                                if (draftStops.isNotEmpty()) {
                                    TextButton(onClick = { draftStops.clear() }) {
                                        Text("Clear", color = colors.negative)
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CupertinoPillButton(
                                    text =
                                        if (draftHour != null && draftMinute != null) {
                                            String.format(Locale.US, "Start %02d:%02d", draftHour, draftMinute)
                                        } else {
                                            "Schedule"
                                        },
                                    icon = Icons.Default.Schedule,
                                    onClick = {
                                        enableSchedule = true
                                        pickDraftTime = true
                                    },
                                    style = PillButtonStyle.SECONDARY,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                CupertinoPillButton(
                                    text = "Save Routine",
                                    onClick = {
                                        val title =
                                            routineName.trim().ifBlank {
                                                draftStops.joinToString(" -> ") { it.name }.take(40).ifBlank { "Custom Routine" }
                                            }
                                        onSaveRoutine(
                                            title,
                                            draftStops.toList(),
                                            if (enableSchedule) draftHour else null,
                                            if (enableSchedule) draftMinute else null,
                                            false,
                                        )
                                        routineName = ""
                                    },
                                    enabled = draftStops.isNotEmpty(),
                                    style = PillButtonStyle.PRIMARY,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        CupertinoSectionHeader("SAVED ROUTINES (${routines.size})")
                    }

                    if (routines.isNotEmpty()) {
                        item {
                            CupertinoGroupedCard {
                                routines.forEachIndexed { idx, routine ->
                                    val stops = decodeStops(routine)
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                routine.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary,
                                            )
                                            Text(
                                                stops.joinToString(" -> ") { it.name },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (routine.scheduledHour != null && routine.scheduledMinute != null) {
                                                Text(
                                                    String.format(
                                                        Locale.US,
                                                        "Scheduled daily at %02d:%02d",
                                                        routine.scheduledHour,
                                                        routine.scheduledMinute,
                                                    ),
                                                    style =
                                                        MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                    color = colors.accent,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { showTimePickerFor = routine }) {
                                            Icon(
                                                Icons.Default.Schedule,
                                                contentDescription = "Schedule",
                                                tint = colors.textSecondary,
                                            )
                                        }
                                        IconButton(onClick = {
                                            onRunRoutine(routine)
                                            onDismiss()
                                        }) {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = "Run Routine",
                                                tint = colors.accent,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteRoutine(routine) }) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = colors.negative,
                                            )
                                        }
                                    }
                                    if (idx < routines.lastIndex) {
                                        CupertinoDivider(startIndent = 14.dp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (pickDraftTime || showTimePickerFor != null) {
        val state =
            rememberTimePickerState(
                initialHour = showTimePickerFor?.scheduledHour ?: draftHour ?: 8,
                initialMinute = showTimePickerFor?.scheduledMinute ?: draftMinute ?: 0,
            )
        AlertDialog(
            onDismissRequest = {
                pickDraftTime = false
                showTimePickerFor = null
            },
            containerColor = colors.cardElevated,
            title = { Text("Schedule Auto-Start Time", color = colors.textPrimary) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val target = showTimePickerFor
                    if (target != null) {
                        onUpdateSchedule(target, state.hour, state.minute)
                    } else {
                        draftHour = state.hour
                        draftMinute = state.minute
                        enableSchedule = true
                    }
                    pickDraftTime = false
                    showTimePickerFor = null
                }) { Text("Set", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTimePickerFor?.let { onUpdateSchedule(it, null, null) }
                    if (showTimePickerFor == null) {
                        draftHour = null
                        draftMinute = null
                        enableSchedule = false
                    }
                    pickDraftTime = false
                    showTimePickerFor = null
                }) {
                    Text(
                        if (showTimePickerFor != null) "Clear Schedule" else "Cancel",
                        color = colors.textSecondary,
                    )
                }
            },
        )
    }
}
