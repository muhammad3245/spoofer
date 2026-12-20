package com.spooferpro.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.spooferpro.ui.component.CupertinoDivider
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoPillButton
import com.spooferpro.ui.component.CupertinoSegmentedControl
import com.spooferpro.ui.component.CupertinoSwitch
import com.spooferpro.ui.component.LocationInputField
import com.spooferpro.ui.component.PillButtonStyle
import com.spooferpro.ui.component.SpeedSlider
import com.spooferpro.ui.theme.LocalReducedMotion
import com.spooferpro.ui.theme.LocalSpooferColors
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
    speedUnitMph: Boolean = false,
    maskCoordinates: Boolean = false,
    onClearRouteError: () -> Unit = {},
    onClearTransitError: () -> Unit = {},
) {
    val reducedMotion = LocalReducedMotion.current
    val appleEase = remember { CubicBezierEasing(0.32f, 0.72f, 0f, 1f) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CupertinoSegmentedControl(
            options = SpoofMode.entries,
            selected = selectedMode,
            onSelect = onModeSelected,
            label = { mode ->
                when (mode) {
                    SpoofMode.STATIC -> "Static"
                    SpoofMode.DIRECTIONS -> "Route"
                    SpoofMode.TRANSIT -> "Transit"
                    SpoofMode.JOYSTICK -> "Joystick"
                }
            },
        )

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(
            targetState = selectedMode,
            transitionSpec = {
                val dur = if (reducedMotion) 0 else 260
                val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(dur, easing = appleEase)) { it * direction } + fadeIn(tween(dur)))
                    .togetherWith(slideOutHorizontally(tween(dur, easing = appleEase)) { -it * direction } + fadeOut(tween(dur / 2)))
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
                        maskCoordinates = maskCoordinates,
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
                        speedUnitMph = speedUnitMph,
                        transportMode = transportMode,
                        onTransportModeChange = onTransportModeChange,
                        routeInfo = routeInfo,
                        remainingDistance = remainingDistance,
                        isLoadingRoute = isLoadingRoute,
                        routeError = routeError,
                        onClearRouteError = onClearRouteError,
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
                        onClearError = onClearTransitError,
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
                        speedKmh = joySpeedKmh,
                        onSpeedChange = onJoySpeedChange,
                        totalDistanceTraveled = totalDistanceTraveled,
                        currentHeading = currentHeading,
                        isSpoofing = isSpoofing,
                        floatingJoystickEnabled = floatingJoystickEnabled,
                        onFloatingJoystickChange = onFloatingJoystickChange,
                        speedUnitMph = speedUnitMph,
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
    maskCoordinates: Boolean,
    onDestTextChange: (String) -> Unit,
    onDestSelected: (LatLng, String) -> Unit,
    onSearchPlace: suspend (String) -> List<PlaceSuggestion>,
    onSaveFavorite: () -> Unit,
    onPinHome: (LatLng, String) -> Unit,
    onPinWork: (LatLng, String) -> Unit,
) {
    val colors = LocalSpooferColors.current

    Column(Modifier.fillMaxWidth()) {
        CupertinoGroupedCard {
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
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                },
                colors = transparentFieldColors(),
            )
        }

        Spacer(Modifier.height(12.dp))

        if (targetLatLng == null) {
            CupertinoGroupedCard(padding = 16.dp, subtle = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.TouchApp,
                        null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Type an address above or tap the map",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            CupertinoGroupedCard(padding = 16.dp) {
                Text(
                    "SELECTED DESTINATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                )
                Spacer(Modifier.height(4.dp))
                val fallbackCoords =
                    if (maskCoordinates) {
                        "Pinned Location (••.••••, ••.••••)"
                    } else {
                        String.format(Locale.US, "%.5f, %.5f", targetLatLng.latitude, targetLatLng.longitude)
                    }
                Text(
                    text =
                        when {
                            isResolvingDest -> "Resolving street address..."
                            destText.isNotBlank() -> destText
                            else -> fallbackCoords
                        },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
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
    val colors = LocalSpooferColors.current

    Column(Modifier.fillMaxWidth()) {
        CupertinoGroupedCard {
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
                        tint = colors.positive,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    IconButton(onClick = onUseCurrentOrigin, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.MyLocation,
                            contentDescription = "Use Current Location",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = transparentFieldColors(),
            )

            CupertinoDivider(startIndent = 52.dp)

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
                        tint = colors.negative,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    IconButton(onClick = onSwap, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.SwapVert,
                            "Swap",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = transparentFieldColors(),
            )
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
                color = colors.textSecondary,
            )
            CupertinoSegmentedControl(
                options = MapPinTarget.entries,
                selected = mapPinTarget,
                onSelect = onMapPinTargetChange,
                label = { if (it == MapPinTarget.DESTINATION) "Destination" else "Origin" },
                modifier = Modifier.weight(1f),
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
    speedUnitMph: Boolean,
    transportMode: TransportMode,
    onTransportModeChange: (TransportMode) -> Unit,
    routeInfo: RouteInfo?,
    remainingDistance: Double?,
    isLoadingRoute: Boolean = false,
    routeError: String? = null,
    onClearRouteError: () -> Unit = {},
    loopRoute: Boolean = false,
    onLoopRouteChange: (Boolean) -> Unit = {},
    onImportGpx: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    isSpoofing: Boolean,
) {
    val colors = LocalSpooferColors.current
    val chipColors =
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.accentSoft,
            selectedLabelColor = colors.accent,
        )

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
            "TRANSPORT MODE",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(6.dp))
        CupertinoSegmentedControl(
            options = TransportMode.entries,
            selected = transportMode,
            onSelect = onTransportModeChange,
            label = { it.label },
        )

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = speedMode == SpeedMode.MANUAL,
                onClick = { onSpeedModeChange(SpeedMode.MANUAL) },
                label = { Text("Manual Speed", style = MaterialTheme.typography.labelMedium) },
                colors = chipColors,
            )
            FilterChip(
                selected = speedMode == SpeedMode.CURRENT,
                onClick = { onSpeedModeChange(SpeedMode.CURRENT) },
                label = { Text("Live Speed", style = MaterialTheme.typography.labelMedium) },
                colors = chipColors,
            )
            FilterChip(
                selected = loopRoute,
                onClick = { onLoopRouteChange(!loopRoute) },
                leadingIcon = {
                    Icon(Icons.Default.Repeat, null, Modifier.size(16.dp))
                },
                label = { Text("Loop", style = MaterialTheme.typography.labelMedium) },
                colors = chipColors,
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CupertinoPillButton(
                text = "Import GPX",
                icon = Icons.Default.UploadFile,
                onClick = onImportGpx,
                style = PillButtonStyle.SECONDARY,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            CupertinoPillButton(
                text = "Routines",
                icon = Icons.Default.Route,
                onClick = onOpenRoutines,
                style = PillButtonStyle.SECONDARY,
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        when (speedMode) {
            SpeedMode.MANUAL -> SpeedSlider(speedKmh, onSpeedChange, useMph = speedUnitMph)
            SpeedMode.CURRENT -> {
                CupertinoGroupedCard(padding = 12.dp, subtle = true) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Your Real Speed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Text(
                            text =
                                if (speedUnitMph) {
                                    String.format(Locale.US, "%.1f mph", currentSpeedKmh * 0.621371f)
                                } else {
                                    String.format(Locale.US, "%.1f km/h", currentSpeedKmh)
                                },
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                            color = colors.accent,
                        )
                    }
                }
            }
        }

        if (isLoadingRoute) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = colors.accent,
                trackColor = colors.bgSubtle,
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
                    shape = RoundedCornerShape(14.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = colors.negativeSoft,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            routeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.negative,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClearRouteError, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = colors.negative,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        routeInfo?.let { route ->
            Spacer(Modifier.height(10.dp))
            CupertinoGroupedCard(padding = 12.dp, subtle = true) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Route: ${formatDistance(route.distanceMeters.toDouble())}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textPrimary,
                    )
                    Text(
                        "ETA: ${formatDuration(route.durationSeconds)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.accent,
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
                color = colors.accent,
                trackColor = colors.bgSubtle,
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${formatDistance(remainingDistance)} remaining",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                )
                val activeSpeed = if (speedMode == SpeedMode.CURRENT && currentSpeedKmh > 1f) currentSpeedKmh else speedKmh
                val etaSec = if (activeSpeed > 0f) (remainingDistance / (activeSpeed / 3.6)).toInt() else 0
                Text(
                    "ETA: ${formatDuration(etaSec)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.accent,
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
    onClearError: () -> Unit = {},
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
    val colors = LocalSpooferColors.current
    var showArriveByDialog by remember { mutableStateOf(false) }
    val chipColors =
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.accentSoft,
            selectedLabelColor = colors.accent,
        )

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
                "REAL-TIME TRANSIT",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenRoutines) {
                    Icon(Icons.Default.Route, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Routines", color = colors.accent)
                }
                TextButton(onClick = onOpenNearbyStops) {
                    Icon(Icons.Default.Sensors, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nearby", color = colors.accent)
                }
                TextButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh", color = colors.accent)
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
                colors = chipColors,
            )
        }

        if (showLiveVehicles) {
            if (isLoadingLiveVehicles) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(CircleShape),
                    color = colors.accent,
                    trackColor = colors.bgSubtle,
                )
            } else if (liveVehicles.isEmpty()) {
                Text(
                    "No live transit vehicles moving nearby right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            } else {
                CupertinoGroupedCard {
                    val visibleVehicles = liveVehicles.take(6)
                    visibleVehicles.forEachIndexed { idx, vehicle ->
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${vehicle.mode.label} ${vehicle.routeShortName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    "${vehicle.fromStopName} -> ${vehicle.toStopName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            CupertinoPillButton(
                                text = "Board Now",
                                onClick = { onBoardLiveVehicle(vehicle) },
                                style = PillButtonStyle.TINTED,
                                compact = true,
                            )
                        }
                        if (idx < visibleVehicles.lastIndex) {
                            CupertinoDivider(startIndent = 12.dp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = colors.accent,
                trackColor = colors.bgSubtle,
            )
            Spacer(Modifier.height(8.dp))
        }

        if (error != null) {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.negativeSoft),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.negative,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearError, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = colors.negative,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (isSpoofing && playbackState != null) {
            CupertinoGroupedCard(padding = 12.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val headline =
                        when {
                            playbackState.stairPhase != StairPhase.NONE ->
                                String.format(
                                    Locale.US,
                                    "%s (%+.1fm)",
                                    playbackState.stairPhase.label,
                                    playbackState.verticalOffsetMeters,
                                )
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
                        color = colors.accent,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${playbackState.currentLegIndex + 1}/${playbackState.totalLegs}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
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
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textPrimary,
                        )
                    } else if (rem <= 0L) {
                        Text(
                            text = "Waiting at $stopName • Tap \"Start ${playbackState.currentLegMode.label}\" once you board",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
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
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textPrimary,
                        )
                    }
                    if (playbackState.isAwaitingBoardTap) {
                        Spacer(Modifier.height(8.dp))
                        CupertinoPillButton(
                            text =
                                if (playbackState.isHoldingAtOrigin) {
                                    "Leave Origin & Walk Now"
                                } else {
                                    "Start ${playbackState.currentLegMode.label} Now"
                                },
                            icon = Icons.Default.PlayArrow,
                            onClick = onBoardTransitVehicle,
                            style = PillButtonStyle.PRIMARY,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    playbackState.nextStopName?.let { next ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (playbackState.isDwellingAtStop) "Boarding / Dwelling: $next" else "Next: $next",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                        )
                    }
                }
                remainingDistance?.let { rem ->
                    Spacer(Modifier.height(4.dp))
                    val altTag = String.format(Locale.US, "%.0fm alt", playbackState.currentAltitudeMeters)
                    Text(
                        text = "${formatDistance(rem)} left • ${playbackState.speedMultiplier.toInt()}x • $altTag",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Text(
            "SCHEDULE BEHAVIOR",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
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
                    colors = chipColors,
                )
            }
        }
        Text(
            text = timingMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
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
                colors = chipColors,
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
                colors = chipColors,
            )
        }
        Spacer(Modifier.height(6.dp))

        Text(
            "PLAYBACK SPEED",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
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
                    colors = chipColors,
                )
            }
            FilterChip(
                selected = loopRoute,
                onClick = { onLoopRouteChange(!loopRoute) },
                leadingIcon = { Icon(Icons.Default.Repeat, null, Modifier.size(14.dp)) },
                label = { Text("Loop", style = MaterialTheme.typography.labelSmall) },
                colors = chipColors,
            )
        }
        Spacer(Modifier.height(8.dp))

        if (itineraries.isEmpty() && !isLoading && error == null) {
            CupertinoGroupedCard(padding = 14.dp, subtle = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.DirectionsTransit,
                        null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Pick Origin & Destination addresses to load live Google Maps & Catenary transit routes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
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
                containerColor = colors.cardElevated,
                title = { Text("Plan Target Arrival Time", color = colors.textPrimary) },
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
                        Text("Find Trips", color = colors.accent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showArriveByDialog = false }) {
                        Text("Cancel", color = colors.textSecondary)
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
                shape = RoundedCornerShape(16.dp),
                border =
                    if (isSelected) {
                        BorderStroke(1.5.dp, colors.accent)
                    } else {
                        BorderStroke(0.75.dp, colors.border)
                    },
                colors =
                    CardDefaults.cardColors(
                        containerColor = if (isSelected) colors.cardElevated else colors.card,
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
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${formatEpochTime(itinerary.startEpochSec)} – ${formatEpochTime(itinerary.endEpochSec)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary,
                            )
                        }
                        if (itinerary.isRealTime) {
                            Surface(
                                shape = CircleShape,
                                color = colors.positiveSoft,
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.positive,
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
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.bgSubtle,
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.DirectionsWalk,
                                            null,
                                            Modifier.size(13.dp),
                                            tint = colors.textSecondary,
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            "${(leg.durationSeconds / 60).coerceAtLeast(1)}m",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            } else {
                                val badgeColor = parseComposeHex(leg.colorHex) ?: colors.accent
                                val rawTextColor = parseComposeHex(leg.textColorHex)
                                val textColor =
                                    when {
                                        rawTextColor != null && rawTextColor != badgeColor -> rawTextColor
                                        badgeColor.luminance() > 0.6f -> Color.Black
                                        else -> Color.White
                                    }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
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
                            color = colors.accent,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${itinerary.transfers} transfer(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                            Spacer(Modifier.width(8.dp))
                            CupertinoPillButton(
                                text = "Spoof Now",
                                icon = Icons.Default.PlayArrow,
                                onClick = {
                                    onSelectItinerary(idx)
                                    onSpoofNow(itinerary)
                                },
                                style = PillButtonStyle.TINTED,
                                compact = true,
                            )
                        }
                    }

                    if (isSelected) {
                        Spacer(Modifier.height(8.dp))
                        CupertinoDivider(startIndent = 0.dp)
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
                                color = colors.textSecondary,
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
    speedUnitMph: Boolean,
) {
    val colors = LocalSpooferColors.current

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Drag the joystick on the map to move.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(10.dp))
        SpeedSlider(speedKmh, onSpeedChange, maxKmh = 30f, useMph = speedUnitMph)
        Spacer(Modifier.height(8.dp))
        CupertinoGroupedCard(padding = 14.dp) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Float Over Other Apps",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                    )
                    Text(
                        "Show mini-joystick above Google Maps or games",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                CupertinoSwitch(
                    checked = floatingJoystickEnabled,
                    onCheckedChange = onFloatingJoystickChange,
                )
            }
        }
        if (isSpoofing) {
            Spacer(Modifier.height(12.dp))
            CupertinoGroupedCard(padding = 12.dp, subtle = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Heading: ${currentHeading.toInt()}°",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
                    )
                    Text(
                        "Traveled: ${formatDistance(totalDistanceTraveled)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun transparentFieldColors(): androidx.compose.material3.TextFieldColors {
    val colors = LocalSpooferColors.current
    return TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.accent,
    )
}

private fun parseComposeHex(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val normalized = if (hex.startsWith("#")) hex else "#$hex"
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

private fun formatEpochTime(epochSec: Long): String {
    if (epochSec <= 0L) return "--:--"
    return SimpleDateFormat("h:mm a", Locale.US).format(Date(epochSec * 1000L))
}

private fun formatDistance(meters: Double): String =
    if (meters >= 1000) {
        String.format(Locale.US, "%.1f km", meters / 1000)
    } else {
        String.format(Locale.US, "%.0f m", meters)
    }

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = ((seconds % 3600) / 60).coerceAtLeast(1)
    return if (h > 0) "${h}h ${m}m" else "$m min"
}
