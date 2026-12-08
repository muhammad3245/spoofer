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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.spooferpro.ui.component.LocationInputField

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
) {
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
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Route, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Multi-Stop Routines & Schedules", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = routineName,
                        onValueChange = { routineName = it },
                        label = { Text("Routine Name") },
                        placeholder = { Text("e.g. School -> Brentwood -> Home") },
                        singleLine = true,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))

                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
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
                            leadingIcon = { Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("WALK" to "Walk", "BIKE" to "Bike", "CAR" to "Drive", "TRANSIT" to "Transit").forEach { (m, lbl) ->
                            FilterChip(
                                selected = addStopMode == m,
                                onClick = { addStopMode = m },
                                label = { Text(lbl) },
                            )
                        }
                        if (draftStops.isNotEmpty()) {
                            TextButton(onClick = { draftStops.clear() }) {
                                Text("Clear")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Hold:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = {
                            enableSchedule = true
                            pickDraftTime = true
                        }) {
                            Icon(Icons.Default.Schedule, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (draftHour != null && draftMinute != null) {
                                    String.format("Start %02d:%02d", draftHour, draftMinute)
                                } else {
                                    "Schedule Time"
                                },
                            )
                        }
                        Button(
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
                        ) {
                            Text("Save Routine")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Saved Routines", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
            ) {
                items(routines, key = { it.id }) { routine ->
                    val stops = decodeStops(routine)
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(routine.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        stops.joinToString(" -> ") { it.name },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (routine.scheduledHour != null && routine.scheduledMinute != null) {
                                        Text(
                                            String.format("Scheduled daily at %02d:%02d", routine.scheduledHour, routine.scheduledMinute),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(onClick = { showTimePickerFor = routine }) {
                                    Icon(Icons.Default.Schedule, contentDescription = "Schedule")
                                }
                                IconButton(onClick = {
                                    onRunRoutine(routine)
                                    onDismiss()
                                }) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Run Routine",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(onClick = { onDeleteRoutine(routine) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(24.dp))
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
            title = { Text("Schedule Auto-Start Time") },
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
                }) { Text("Set") }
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
                }) { Text(if (showTimePickerFor != null) "Clear Schedule" else "Cancel") }
            },
        )
    }
}
