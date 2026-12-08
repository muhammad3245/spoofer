package com.spooferpro.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.PlaceSuggestion
import com.spooferpro.data.RouteInfo
import com.spooferpro.model.LiveTransitVehicle
import com.spooferpro.model.SpeedMode
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitPlaybackState
import com.spooferpro.model.TransitTimingMode
import com.spooferpro.model.TransportMode
import com.spooferpro.ui.component.LocationInputField
import com.spooferpro.ui.component.SpeedSlider
import com.spooferpro.viewmodel.MapPinTarget
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BottomSheetContent(
    selectedMode: SpoofMode,
    onModeSelected: (SpoofMode) -> Unit,
    targetLatLng: LatLng?,
    isSpoofing: Boolean,
    onSaveFavorite: () -> Unit = {},
    originText: String = "",
    destText: String = "",
    isResolvingOrigin: Boolean = false,
    isResolvingDest: Boolean = false,
    onOriginTextChange: (String) -> Unit = {},
    onDestTextChange: (String) -> Unit = {},
    onOriginSelected: (LatLng, String) -> Unit = { _, _ -> },
    onDestSelected: (LatLng, String) -> Unit = { _, _ -> },
    onUseCurrentOrigin: () -> Unit = {},
    onSwap: () -> Unit = {},
    mapPinTarget: MapPinTarget = MapPinTarget.DESTINATION,
    onMapPinTargetChange: (MapPinTarget) -> Unit = {},
    speedKmh: Float = 15f,
    onSpeedChange: (Float) -> Unit = {},
    speedMode: SpeedMode = SpeedMode.MANUAL,
    onSpeedModeChange: (SpeedMode) -> Unit = {},
    currentSpeedKmh: Float = 0f,
    transportMode: TransportMode = TransportMode.BIKE,
    onTransportModeChange: (TransportMode) -> Unit = {},
    routeInfo: RouteInfo? = null,
    remainingDistance: Double? = null,
    isLoadingRoute: Boolean = false,
    routeError: String? = null,
    transitItineraries: List<TransitItinerary> = emptyList(),
    selectedTransitIndex: Int = 0,
    onSelectTransitItinerary: (Int) -> Unit = {},
    onRefreshTransit: () -> Unit = {},
    isLoadingTransit: Boolean = false,
    transitError: String? = null,
    transitMultiplier: Float = 1f,
    onTransitMultiplierChange: (Float) -> Unit = {},
    transitTimingMode: TransitTimingMode = TransitTimingMode.WAIT_FOR_SCHEDULE,
    onTransitTimingModeChange: (TransitTimingMode) -> Unit = {},
    transitPlaybackState: TransitPlaybackState? = null,
    loopRoute: Boolean = false,
    onLoopRouteChange: (Boolean) -> Unit = {},
    onOpenNearbyStops: () -> Unit = {},
    floatingJoystickEnabled: Boolean = false,
    onFloatingJoystickChange: (Boolean) -> Unit = {},
    joySpeedKmh: Float = 5f,
    onJoySpeedChange: (Float) -> Unit = {},
    totalDistanceTraveled: Double = 0.0,
    currentHeading: Float = 0f,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion> = { emptyList() },
    onImportGpx: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    liveVehicles: List<LiveTransitVehicle> = emptyList(),
    showLiveVehicles: Boolean = false,
    isLoadingLiveVehicles: Boolean = false,
    onToggleLiveVehicles: () -> Unit = {},
    onBoardLiveVehicle: (LiveTransitVehicle) -> Unit = {},
    onSpoofItineraryNow: (TransitItinerary) -> Unit = {},
    onBoardTransitVehicle: () -> Unit = {},
    arriveByEpochSec: Long? = null,
    onArriveByChange: (Long?) -> Unit = {},
    onPinHome: (LatLng, String) -> Unit = { _, _ -> },
    onPinWork: (LatLng, String) -> Unit = { _, _ -> },
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedMode == SpoofMode.STATIC,
                onClick = { onModeSelected(SpoofMode.STATIC) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 4),
                icon = {},
            ) { Text("Static", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

            SegmentedButton(
                selected = selectedMode == SpoofMode.DIRECTIONS,
                onClick = { onModeSelected(SpoofMode.DIRECTIONS) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 4),
                icon = {},
            ) { Text("Route", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

            SegmentedButton(
                selected = selectedMode == SpoofMode.TRANSIT,
                onClick = { onModeSelected(SpoofMode.TRANSIT) },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 4),
                icon = {},
            ) { Text("Transit", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

            SegmentedButton(
                selected = selectedMode == SpoofMode.JOYSTICK,
                onClick = { onModeSelected(SpoofMode.JOYSTICK) },
                shape = SegmentedButtonDefaults.itemShape(index = 3, count = 4),
                icon = {},
            ) { Text("Joystick", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(
            targetState = selectedMode,
            transitionSpec = {
                val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(260)) { it * direction } + fadeIn(tween(200, delayMillis = 40)))
                    .togetherWith(slideOutHorizontally(tween(260)) { -it * direction } + fadeOut(tween(150)))
                    .using(SizeTransform(clip = false))
            },
            label = "mode_content",
        ) { mode ->
            when (mode) {
                SpoofMode.STATIC ->
                    StaticModePanel(
                        targetLatLng = targetLatLng,
                        destText = destText,
                        isResolvingDest = isResolvingDest,
                        onDestTextChange = onDestTextChange,
                        onDestSelected = onDestSelected,
                        onSearchPlace = onSearchPlace,
                        onSaveFavorite = onSaveFavorite,
                        onPinHome = onPinHome,
                        onPinWork = onPinWork,
                    )
                SpoofMode.DIRECTIONS ->
                    DirectionsModePanel(
                        originText = originText,
                        destText = destText,
                        isResolvingOrigin = isResolvingOrigin,
                        isResolvingDest = isResolvingDest,
                        onOriginTextChange = onOriginTextChange,
                        onDestTextChange = onDestTextChange,
                        onOriginSelected = onOriginSelected,
                        onDestSelected = onDestSelected,
                        onUseCurrentOrigin = onUseCurrentOrigin,
                        onSearchPlace = onSearchPlace,
                        onSwap = onSwap,
                        mapPinTarget = mapPinTarget,
                        onMapPinTargetChange = onMapPinTargetChange,
                        speedKmh = speedKmh,
                        onSpeedChange = onSpeedChange,
                        speedMode = speedMode,
                        onSpeedModeChange = onSpeedModeChange,
                        currentSpeedKmh = currentSpeedKmh,
                        transportMode = transportMode,
                        onTransportModeChange = onTransportModeChange,
                        routeInfo = routeInfo,
                        remainingDistance = remainingDistance,
                        isLoadingRoute = isLoadingRoute,
                        routeError = routeError,
                        loopRoute = loopRoute,
                        onLoopRouteChange = onLoopRouteChange,
                        onImportGpx = onImportGpx,
                        onOpenRoutines = onOpenRoutines,
                        isSpoofing = isSpoofing,
                    )
                SpoofMode.TRANSIT ->
                    TransitModePanel(
                        originText = originText,
                        destText = destText,
                        isResolvingOrigin = isResolvingOrigin,
                        isResolvingDest = isResolvingDest,
                        onOriginTextChange = onOriginTextChange,
                        onDestTextChange = onDestTextChange,
                        onOriginSelected = onOriginSelected,
                        onDestSelected = onDestSelected,
                        onUseCurrentOrigin = onUseCurrentOrigin,
                        onSearchPlace = onSearchPlace,
                        onSwap = onSwap,
                        mapPinTarget = mapPinTarget,
                        onMapPinTargetChange = onMapPinTargetChange,
                        itineraries = transitItineraries,
                        selectedIndex = selectedTransitIndex,
                        onSelectItinerary = onSelectTransitItinerary,
                        onRefresh = onRefreshTransit,
                        onOpenNearbyStops = onOpenNearbyStops,
                        onOpenRoutines = onOpenRoutines,
                        liveVehicles = liveVehicles,
                        showLiveVehicles = showLiveVehicles,
                        isLoadingLiveVehicles = isLoadingLiveVehicles,
                        onToggleLiveVehicles = onToggleLiveVehicles,
                        onBoardLiveVehicle = onBoardLiveVehicle,
                        onSpoofNow = onSpoofItineraryNow,
                        onBoardTransitVehicle = onBoardTransitVehicle,
                        arriveByEpochSec = arriveByEpochSec,
                        onArriveByChange = onArriveByChange,
                        isLoading = isLoadingTransit,
                        error = transitError,
                        speedMultiplier = transitMultiplier,
                        onSpeedMultiplierChange = onTransitMultiplierChange,
                        timingMode = transitTimingMode,
                        onTimingModeChange = onTransitTimingModeChange,
                        loopRoute = loopRoute,
                        onLoopRouteChange = onLoopRouteChange,
                        playbackState = transitPlaybackState,
                        remainingDistance = remainingDistance,
                        isSpoofing = isSpoofing,
                    )
                SpoofMode.JOYSTICK ->
                    JoystickPanel(
                        joySpeedKmh,
                        onJoySpeedChange,
                        totalDistanceTraveled,
                        currentHeading,
                        isSpoofing,
                        floatingJoystickEnabled,
                        onFloatingJoystickChange,
                    )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
        Spacer(modifier = Modifier.height(72.dp))
    }
}

@Composable
private fun StaticModePanel(
    targetLatLng: LatLng?,
    destText: String,
    isResolvingDest: Boolean,
    onDestTextChange: (String) -> Unit,
    onDestSelected: (LatLng, String) -> Unit,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSaveFavorite: () -> Unit,
    onPinHome: (LatLng, String) -> Unit,
    onPinWork: (LatLng, String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
        ) {
            LocationInputField(
                value = destText,
                onValueChange = onDestTextChange,
                onLocationSelected = onDestSelected,
                placeholder = "Enter street address or place...",
                onSearch = onSearchPlace,
                isResolving = isResolvingDest,
                leadingIcon = {
                    Icon(
                        Icons.Default.LocationOn,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }

        Spacer(Modifier.height(12.dp))

        if (targetLatLng == null) {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.TouchApp,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Type an address above or tap the map",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Selected Address",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text =
                            when {
                                isResolvingDest -> "Resolving street address..."
                                destText.isNotBlank() -> destText
                                else -> "Dropped Pin"
                            },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssistChip(
                            onClick = onSaveFavorite,
                            label = { Text("Save Favorite") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.StarBorder,
                                    null,
                                    Modifier.size(AssistChipDefaults.IconSize),
                                )
                            },
                        )
                        AssistChip(
                            onClick = { onPinHome(targetLatLng, destText.ifBlank { "Home" }) },
                            label = { Text("Pin Home") },
                            leadingIcon = {
                                Icon(Icons.Default.Home, null, Modifier.size(AssistChipDefaults.IconSize))
                            },
                        )
                        AssistChip(
                            onClick = { onPinWork(targetLatLng, destText.ifBlank { "School / Work" }) },
                            label = { Text("Pin Work") },
                            leadingIcon = {
                                Icon(Icons.Default.Work, null, Modifier.size(AssistChipDefaults.IconSize))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressPairCard(
    originText: String,
    destText: String,
    isResolvingOrigin: Boolean,
    isResolvingDest: Boolean,
    onOriginTextChange: (String) -> Unit,
    onDestTextChange: (String) -> Unit,
    onOriginSelected: (LatLng, String) -> Unit,
    onDestSelected: (LatLng, String) -> Unit,
    onUseCurrentOrigin: () -> Unit,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSwap: () -> Unit,
    mapPinTarget: MapPinTarget,
    onMapPinTargetChange: (MapPinTarget) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
        ) {
            Column {
                LocationInputField(
                    value = originText,
                    onValueChange = onOriginTextChange,
                    placeholder = "From address...",
                    onLocationSelected = onOriginSelected,
                    onSearch = onSearchPlace,
                    isResolving = isResolvingOrigin,
                    leadingIcon = {
                        Icon(
                            Icons.Default.LocationOn,
                            null,
                            tint = Color(0xFF22C55E),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onUseCurrentOrigin, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Default.MyLocation,
                                contentDescription = "Use Current Location",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = transparentFieldColors(),
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 52.dp, end = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                LocationInputField(
                    value = destText,
                    onValueChange = onDestTextChange,
                    placeholder = "To address...",
                    onLocationSelected = onDestSelected,
                    onSearch = onSearchPlace,
                    isResolving = isResolvingDest,
                    leadingIcon = {
                        Icon(
                            Icons.Default.LocationOn,
                            null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onSwap, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.SwapVert, "Swap", Modifier.size(20.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = transparentFieldColors(),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Map tap sets:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilterChip(
                selected = mapPinTarget == MapPinTarget.DESTINATION,
                onClick = { onMapPinTargetChange(MapPinTarget.DESTINATION) },
                label = { Text("Destination", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = mapPinTarget == MapPinTarget.ORIGIN,
                onClick = { onMapPinTargetChange(MapPinTarget.ORIGIN) },
                label = { Text("Origin", style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

@Composable
private fun DirectionsModePanel(
    originText: String,
    destText: String,
    isResolvingOrigin: Boolean,
    isResolvingDest: Boolean,
    onOriginTextChange: (String) -> Unit,
    onDestTextChange: (String) -> Unit,
    onOriginSelected: (LatLng, String) -> Unit,
    onDestSelected: (LatLng, String) -> Unit,
    onUseCurrentOrigin: () -> Unit,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSwap: () -> Unit,
    mapPinTarget: MapPinTarget,
    onMapPinTargetChange: (MapPinTarget) -> Unit,
    speedKmh: Float,
    onSpeedChange: (Float) -> Unit,
    speedMode: SpeedMode,
    onSpeedModeChange: (SpeedMode) -> Unit,
    currentSpeedKmh: Float,
    transportMode: TransportMode,
    onTransportModeChange: (TransportMode) -> Unit,
    routeInfo: RouteInfo?,
    remainingDistance: Double?,
    isLoadingRoute: Boolean = false,
    routeError: String? = null,
    loopRoute: Boolean = false,
    onLoopRouteChange: (Boolean) -> Unit = {},
    onImportGpx: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    isSpoofing: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        AddressPairCard(
            originText = originText,
            destText = destText,
            isResolvingOrigin = isResolvingOrigin,
            isResolvingDest = isResolvingDest,
            onOriginTextChange = onOriginTextChange,
            onDestTextChange = onDestTextChange,
            onOriginSelected = onOriginSelected,
            onDestSelected = onDestSelected,
            onUseCurrentOrigin = onUseCurrentOrigin,
            onSearchPlace = onSearchPlace,
            onSwap = onSwap,
            mapPinTarget = mapPinTarget,
            onMapPinTargetChange = onMapPinTargetChange,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Transport Mode",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TransportMode.entries.forEach { mode ->
                FilterChip(
                    selected = transportMode == mode,
                    onClick = { onTransportModeChange(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = speedMode == SpeedMode.MANUAL,
                onClick = { onSpeedModeChange(SpeedMode.MANUAL) },
                label = { Text("Manual Speed", style = MaterialTheme.typography.labelMedium) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
            FilterChip(
                selected = speedMode == SpeedMode.CURRENT,
                onClick = { onSpeedModeChange(SpeedMode.CURRENT) },
                label = { Text("Live Speed", style = MaterialTheme.typography.labelMedium) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
            FilterChip(
                selected = loopRoute,
                onClick = { onLoopRouteChange(!loopRoute) },
                leadingIcon = {
                    Icon(Icons.Default.Repeat, null, Modifier.size(16.dp))
                },
                label = { Text("Loop", style = MaterialTheme.typography.labelMedium) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onImportGpx, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.UploadFile, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import GPX")
            }
            OutlinedButton(onClick = onOpenRoutines, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Route, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Routines")
            }
        }

        Spacer(Modifier.height(8.dp))

        when (speedMode) {
            SpeedMode.MANUAL -> SpeedSlider(speedKmh, onSpeedChange)
            SpeedMode.CURRENT -> {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                ) {
                    Row(
                        Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Your Real Speed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            String.format(Locale.US, "%.1f km/h", currentSpeedKmh),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        if (isLoadingRoute) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }

        AnimatedVisibility(
            visible = routeError != null,
            enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
            exit = fadeOut(tween(150)),
        ) {
            if (routeError != null) {
                Spacer(Modifier.height(10.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                ) {
                    Text(
                        routeError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        routeInfo?.let { route ->
            Spacer(Modifier.height(10.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Row(
                    Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Route: ${formatDistance(route.distanceMeters.toDouble())}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        "ETA: ${formatDuration(route.durationSeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (isSpoofing && remainingDistance != null && routeInfo != null) {
            val progress =
                if (routeInfo.distanceMeters > 0) {
                    ((routeInfo.distanceMeters - remainingDistance) / routeInfo.distanceMeters).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small),
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${formatDistance(remainingDistance)} remaining",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val activeSpeed = if (speedMode == SpeedMode.CURRENT && currentSpeedKmh > 1f) currentSpeedKmh else speedKmh
                val etaSec = if (activeSpeed > 0f) (remainingDistance / (activeSpeed / 3.6)).toInt() else 0
                Text(
                    "ETA: ${formatDuration(etaSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TransitModePanel(
    originText: String,
    destText: String,
    isResolvingOrigin: Boolean,
    isResolvingDest: Boolean,
    onOriginTextChange: (String) -> Unit,
    onDestTextChange: (String) -> Unit,
    onOriginSelected: (LatLng, String) -> Unit,
    onDestSelected: (LatLng, String) -> Unit,
    onUseCurrentOrigin: () -> Unit,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSwap: () -> Unit,
    mapPinTarget: MapPinTarget,
    onMapPinTargetChange: (MapPinTarget) -> Unit,
    itineraries: List<TransitItinerary>,
    selectedIndex: Int,
    onSelectItinerary: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenNearbyStops: () -> Unit,
    onOpenRoutines: () -> Unit = {},
    liveVehicles: List<LiveTransitVehicle> = emptyList(),
    showLiveVehicles: Boolean = false,
    isLoadingLiveVehicles: Boolean = false,
    onToggleLiveVehicles: () -> Unit = {},
    onBoardLiveVehicle: (LiveTransitVehicle) -> Unit = {},
    onSpoofNow: (TransitItinerary) -> Unit = {},
    onBoardTransitVehicle: () -> Unit = {},
    arriveByEpochSec: Long? = null,
    onArriveByChange: (Long?) -> Unit = {},
    isLoading: Boolean,
    error: String?,
    speedMultiplier: Float,
    onSpeedMultiplierChange: (Float) -> Unit,
    timingMode: TransitTimingMode,
    onTimingModeChange: (TransitTimingMode) -> Unit,
    loopRoute: Boolean,
    onLoopRouteChange: (Boolean) -> Unit,
    playbackState: TransitPlaybackState?,
    remainingDistance: Double?,
    isSpoofing: Boolean,
) {
    var showArriveByDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        AddressPairCard(
            originText = originText,
            destText = destText,
            isResolvingOrigin = isResolvingOrigin,
            isResolvingDest = isResolvingDest,
            onOriginTextChange = onOriginTextChange,
            onDestTextChange = onDestTextChange,
            onOriginSelected = onOriginSelected,
            onDestSelected = onDestSelected,
            onUseCurrentOrigin = onUseCurrentOrigin,
            onSearchPlace = onSearchPlace,
            onSwap = onSwap,
            mapPinTarget = mapPinTarget,
            onMapPinTargetChange = onMapPinTargetChange,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Real-Time Transit",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenRoutines) {
                    Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Routines")
                }
                TextButton(onClick = onOpenNearbyStops) {
                    Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nearby")
                }
                TextButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = showLiveVehicles,
                onClick = onToggleLiveVehicles,
                leadingIcon = { Icon(Icons.Default.DirectionsBus, null, Modifier.size(15.dp)) },
                label = { Text("Live Catenary / Transitous Vehicles") },
            )
        }

        if (showLiveVehicles) {
            if (isLoadingLiveVehicles) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
            } else if (liveVehicles.isEmpty()) {
                Text(
                    "No live transit vehicles moving nearby right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            } else {
                liveVehicles.take(6).forEach { vehicle ->
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${vehicle.mode.label} ${vehicle.routeShortName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${vehicle.fromStopName} -> ${vehicle.toStopName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(onClick = { onBoardLiveVehicle(vehicle) }) {
                                Text("Board Now")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (error != null) {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (isSpoofing && playbackState != null) {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val headline =
                            when {
                                playbackState.stairPhase != StairPhase.NONE ->
                                    "${playbackState.stairPhase.label} (${String.format("%+.1fm", playbackState.verticalOffsetMeters)})"
                                playbackState.isHoldingAtOrigin ->
                                    "Holding at Origin Until Leave Time"
                                playbackState.isWaitingForDeparture ->
                                    "Waiting for ${playbackState.currentLegMode.label} ${playbackState.currentLine.orEmpty()}"
                                playbackState.currentLegMode == TransitLegMode.WALK ->
                                    "Walking to next stop"
                                else ->
                                    "Riding ${playbackState.currentLegMode.label} ${playbackState.currentLine.orEmpty()}"
                            }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "${playbackState.currentLegIndex + 1}/${playbackState.totalLegs}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (playbackState.isHoldingAtOrigin || playbackState.isWaitingForDeparture) {
                        Spacer(Modifier.height(4.dp))
                        val rem = playbackState.waitRemainingSeconds
                        val stopName = playbackState.nextStopName ?: "Stop / Terminal"
                        if (playbackState.isHoldingAtOrigin) {
                            val waitText = if (rem >= 60L) "${rem / 60L}m ${rem % 60L}s" else "${rem}s"
                            val leaveStr = playbackState.leaveOriginEpochSec?.let { formatEpochTime(it) }
                            Text(
                                text =
                                    if (leaveStr != null) {
                                        "Staying at origin • walk out at $leaveStr (in $waitText)"
                                    } else {
                                        "Staying at origin • leaving in $waitText"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else if (rem <= 0L) {
                            Text(
                                text = "Waiting at $stopName • Tap \"Start ${playbackState.currentLegMode.label}\" once you board",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            val waitText = if (rem >= 60L) "${rem / 60L}m ${rem % 60L}s" else "${rem}s"
                            val depStr = playbackState.scheduledDepartureEpochSec?.let { formatEpochTime(it) }
                            val delayTag =
                                playbackState.delayMinutes?.let { d ->
                                    if (d > 0) " (+${d}m late)" else ""
                                }.orEmpty()
                            Text(
                                text =
                                    if (depStr != null) {
                                        "Holding at $stopName • departs $depStr (in $waitText)$delayTag"
                                    } else {
                                        "Holding at $stopName • departs in $waitText$delayTag"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (playbackState.isAwaitingBoardTap) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = onBoardTransitVehicle,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (playbackState.isHoldingAtOrigin) {
                                        "Leave Origin & Walk Now"
                                    } else {
                                        "Start ${playbackState.currentLegMode.label} Now"
                                    },
                                )
                            }
                        }
                    } else {
                        playbackState.nextStopName?.let { next ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (playbackState.isDwellingAtStop) "Boarding / Dwelling: $next" else "Next: $next",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    remainingDistance?.let { rem ->
                        Spacer(Modifier.height(4.dp))
                        val altTag = String.format("%.0fm alt", playbackState.currentAltitudeMeters)
                        Text(
                            text = "${formatDistance(rem)} left • ${playbackState.speedMultiplier.toInt()}x • $altTag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Text(
            "Schedule Behavior",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransitTimingMode.entries.forEach { option ->
                FilterChip(
                    selected = timingMode == option,
                    onClick = { onTimingModeChange(option) },
                    label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Text(
            text = timingMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = arriveByEpochSec == null,
                onClick = { onArriveByChange(null) },
                label = { Text("Leave Now", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = arriveByEpochSec != null,
                onClick = { showArriveByDialog = true },
                leadingIcon = { Icon(Icons.Default.Schedule, null, Modifier.size(14.dp)) },
                label = {
                    val text =
                        if (arriveByEpochSec != null) {
                            "Arrive By ${formatEpochTime(arriveByEpochSec)}"
                        } else {
                            "Arrive By..."
                        }
                    Text(text, style = MaterialTheme.typography.labelSmall)
                },
            )
        }
        Spacer(Modifier.height(6.dp))

        Text(
            "Playback Speed",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(1f to "1x", 2f to "2x", 5f to "5x", 10f to "10x", 20f to "20x").forEach { (mult, label) ->
                FilterChip(
                    selected = speedMultiplier == mult,
                    onClick = { onSpeedMultiplierChange(mult) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
            FilterChip(
                selected = loopRoute,
                onClick = { onLoopRouteChange(!loopRoute) },
                leadingIcon = { Icon(Icons.Default.Repeat, null, Modifier.size(14.dp)) },
                label = { Text("Loop", style = MaterialTheme.typography.labelSmall) },
            )
        }
        Spacer(Modifier.height(8.dp))

        if (itineraries.isEmpty() && !isLoading && error == null) {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.DirectionsTransit,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Pick Origin & Destination addresses to load live Google Maps & Catenary transit routes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (showArriveByDialog) {
            val nowCal = Calendar.getInstance()
            val pickerState =
                rememberTimePickerState(
                    initialHour = (nowCal.get(Calendar.HOUR_OF_DAY) + 1) % 24,
                    initialMinute = nowCal.get(Calendar.MINUTE),
                )
            AlertDialog(
                onDismissRequest = { showArriveByDialog = false },
                title = { Text("Plan Target Arrival Time") },
                text = { TimePicker(state = pickerState) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val targetCal =
                                Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, pickerState.hour)
                                    set(Calendar.MINUTE, pickerState.minute)
                                    set(Calendar.SECOND, 0)
                                    if (timeInMillis <= System.currentTimeMillis()) {
                                        add(Calendar.DAY_OF_YEAR, 1)
                                    }
                                }
                            onArriveByChange(targetCal.timeInMillis / 1000L)
                            showArriveByDialog = false
                        },
                    ) {
                        Text("Find Trips")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showArriveByDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        itineraries.forEachIndexed { idx, itinerary ->
            val isSelected = idx == selectedIndex
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onSelectItinerary(idx) },
                shape = MaterialTheme.shapes.medium,
                border =
                    if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (isSelected) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                    ),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatDuration(itinerary.durationSeconds),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${formatEpochTime(itinerary.startEpochSec)} – ${formatEpochTime(itinerary.endEpochSec)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (itinerary.isRealTime) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF16A34A).copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF22C55E),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itinerary.legs.forEach { leg ->
                            if (leg.mode == TransitLegMode.WALK) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.DirectionsWalk,
                                            null,
                                            Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            "${(leg.durationSeconds / 60).coerceAtLeast(1)}m",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            } else {
                                val badgeColor = parseComposeHex(leg.colorHex) ?: MaterialTheme.colorScheme.primary
                                val rawTextColor = parseComposeHex(leg.textColorHex)
                                val textColor =
                                    when {
                                        rawTextColor != null && rawTextColor != badgeColor -> rawTextColor
                                        badgeColor.luminance() > 0.6f -> Color.Black
                                        else -> Color.White
                                    }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = badgeColor,
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            if (leg.mode == TransitLegMode.BUS) Icons.Default.DirectionsBus else Icons.Default.Train,
                                            null,
                                            Modifier.size(13.dp),
                                            tint = textColor,
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            leg.lineShortName ?: leg.mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text =
                                buildString {
                                    append(itinerary.source)
                                    if (!itinerary.fareText.isNullOrBlank()) append(" • ${itinerary.fareText}")
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${itinerary.transfers} transfer(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    onSelectItinerary(idx)
                                    onSpoofNow(itinerary)
                                },
                            ) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Spoof Now")
                            }
                        }
                    }

                    if (isSelected) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(6.dp))
                        itinerary.legs.forEach { leg ->
                            val legText =
                                if (leg.mode == TransitLegMode.WALK) {
                                    "Walk ${(leg.durationSeconds / 60).coerceAtLeast(
                                        1,
                                    )} min (${formatDistance(leg.distanceMeters.toDouble())})"
                                } else {
                                    val board = leg.boardingStop?.name ?: "Stop"
                                    val alight = leg.alightingStop?.name ?: "Stop"
                                    "${leg.mode.label} ${leg.lineShortName.orEmpty()} (${leg.headsign.orEmpty()}): $board -> $alight"
                                }
                            Text(
                                text = "• $legText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JoystickPanel(
    speedKmh: Float,
    onSpeedChange: (Float) -> Unit,
    totalDistanceTraveled: Double,
    currentHeading: Float,
    isSpoofing: Boolean,
    floatingJoystickEnabled: Boolean,
    onFloatingJoystickChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Drag the joystick on the map to move.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        SpeedSlider(speedKmh, onSpeedChange, maxKmh = 30f)
        Spacer(Modifier.height(8.dp))
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Float Over Other Apps",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "Show mini-joystick above Google Maps or games",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = floatingJoystickEnabled,
                    onCheckedChange = onFloatingJoystickChange,
                )
            }
        }
        if (isSpoofing) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Heading: ${currentHeading.toInt()}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Traveled: ${formatDistance(totalDistanceTraveled)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun transparentFieldColors() =
    TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
    )

private fun parseComposeHex(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val normalized = if (hex.startsWith("#")) hex else "#$hex"
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

private fun formatEpochTime(epochSec: Long): String {
    if (epochSec <= 0L) return "--:--"
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochSec * 1000L))
}

private fun formatDistance(meters: Double): String = if (meters >= 1000) "%.1f km".format(meters / 1000) else "%.0f m".format(meters)

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = ((seconds % 3600) / 60).coerceAtLeast(1)
    return if (h > 0) "${h}h ${m}m" else "$m min"
}
