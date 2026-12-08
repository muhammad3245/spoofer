package com.spooferpro.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.GpxRouteManager
import com.spooferpro.model.SpeedMode
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.TransitTimingMode
import com.spooferpro.ui.component.JoystickOverlay
import com.spooferpro.ui.component.LocationInputField
import com.spooferpro.ui.component.LocationSearchBar
import com.spooferpro.ui.component.MockLocationSetupDialog
import com.spooferpro.ui.component.SpooferMapView
import com.spooferpro.ui.component.StatusChip
import com.spooferpro.usecase.SpeedSimulationUseCase
import com.spooferpro.viewmodel.FavoritesViewModel
import com.spooferpro.viewmodel.MapPinTarget
import com.spooferpro.viewmodel.MapViewModel
import com.spooferpro.viewmodel.SpoofViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    mapViewModel: MapViewModel,
    spoofViewModel: SpoofViewModel,
    favoriteViewModel: FavoritesViewModel = hiltViewModel(),
    onNavigateToSettings: () -> Unit,
    onNavigateToHistory: () -> Unit,
) {
    val targetLatLng by mapViewModel.targetLatLng.collectAsState()
    val originLatLng by mapViewModel.originLatLng.collectAsState()
    val originAddress by mapViewModel.originAddress.collectAsState()
    val targetAddress by mapViewModel.targetAddress.collectAsState()
    val isResolvingOrigin by mapViewModel.isResolvingOriginAddress.collectAsState()
    val isResolvingTarget by mapViewModel.isResolvingTargetAddress.collectAsState()
    val selectedMode by mapViewModel.selectedMode.collectAsState()
    val mapPinTarget by mapViewModel.mapPinTarget.collectAsState()
    val cameraPosition by mapViewModel.cameraPosition.collectAsState()
    val isSpoofing by mapViewModel.isSpoofing.collectAsState()
    val isPaused by mapViewModel.isPaused.collectAsState()
    val loopRoute by mapViewModel.loopRoute.collectAsState()
    val floatingJoystickEnabled by mapViewModel.floatingJoystickEnabled.collectAsState()
    val currentSpoofedLocation by mapViewModel.currentSpoofedLocation.collectAsState()
    val spoofMode by mapViewModel.spoofMode.collectAsState()
    val elapsedSeconds by mapViewModel.elapsedSeconds.collectAsState()
    val speedKmh by mapViewModel.speedKmh.collectAsState()
    val speedMode by mapViewModel.speedMode.collectAsState()
    val currentSpeedKmh by mapViewModel.currentSpeedKmh.collectAsState()
    val transportMode by mapViewModel.transportMode.collectAsState()
    val joySpeedKmh by mapViewModel.joySpeedKmh.collectAsState()
    val transitMultiplier by mapViewModel.transitSpeedMultiplier.collectAsState()
    val transitTimingMode by mapViewModel.transitTimingMode.collectAsState()
    val arriveByEpochSec by mapViewModel.arriveByEpochSec.collectAsState()
    val homePlace by mapViewModel.homePlace.collectAsState()
    val workPlace by mapViewModel.workPlace.collectAsState()
    val totalDistanceTraveled by mapViewModel.totalDistanceTraveled.collectAsState()
    val currentHeading by mapViewModel.currentHeading.collectAsState()

    val routeInfo by spoofViewModel.routeInfo.collectAsState()
    val routePreview by spoofViewModel.routePreview.collectAsState()
    val remainingDistance by spoofViewModel.remainingDistance.collectAsState()
    val isLoadingRoute by spoofViewModel.isLoadingRoute.collectAsState()
    val routeError by spoofViewModel.routeError.collectAsState()
    val showSetupDialog by spoofViewModel.showSetupDialog.collectAsState()
    val hasMockPermission by spoofViewModel.hasMockPermission.collectAsState()
    val serviceError by spoofViewModel.serviceError.collectAsState()

    val transitItineraries by spoofViewModel.transitItineraries.collectAsState()
    val selectedTransitIndex by spoofViewModel.selectedTransitIndex.collectAsState()
    val isLoadingTransit by spoofViewModel.isLoadingTransit.collectAsState()
    val transitError by spoofViewModel.transitError.collectAsState()
    val transitPlaybackState by spoofViewModel.transitState.collectAsState()
    val isAwaitingKeepSpoofing by spoofViewModel.isAwaitingKeepSpoofing.collectAsState()
    val hasReachedDestination by spoofViewModel.hasReachedDestination.collectAsState()
    val lastArrivedMode by spoofViewModel.lastArrivedMode.collectAsState()
    val changeDestinationRequested by spoofViewModel.changeDestinationRequested.collectAsState()
    val sharedLocation by spoofViewModel.sharedLocation.collectAsState()

    val nearbyStops by spoofViewModel.nearbyStops.collectAsState()
    val selectedNearbyStop by spoofViewModel.selectedNearbyStop.collectAsState()
    val nearbyDepartures by spoofViewModel.nearbyDepartures.collectAsState()
    val isLoadingNearby by spoofViewModel.isLoadingNearby.collectAsState()
    val nearbyError by spoofViewModel.nearbyError.collectAsState()
    val liveVehicles by spoofViewModel.liveVehicles.collectAsState()
    val showLiveVehicles by spoofViewModel.showLiveVehicles.collectAsState()
    val isLoadingLiveVehicles by spoofViewModel.isLoadingVehicles.collectAsState()
    val routines by spoofViewModel.routines.collectAsState()

    val favorites by favoriteViewModel.favorites.collectAsState()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scaffoldState = rememberBottomSheetScaffoldState()

    var showFavoritesSheet by remember { mutableStateOf(false) }
    var showNearbySheet by remember { mutableStateOf(false) }
    var showRoutinesSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveDialogName by remember { mutableStateOf("") }
    var pendingTeleportGuard by remember { mutableStateOf<Triple<LatLng, String, Double>?>(null) }
    val favoritesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nearbySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val routinesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val importGpxLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val xml =
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull().orEmpty()
                val pts = GpxRouteManager.parseGpx(xml)
                if (pts.size >= 2) {
                    mapViewModel.setOrigin(pts.first())
                    mapViewModel.setTarget(pts.last(), "GPX Destination")
                    mapViewModel.setMode(SpoofMode.DIRECTIONS)
                    val effectiveSpeed =
                        if (speedMode == SpeedMode.CURRENT && currentSpeedKmh > 1f) {
                            currentSpeedKmh / 3.6f
                        } else {
                            speedKmh / 3.6f
                        }
                    spoofViewModel.startGpxSpoof(pts, effectiveSpeed, "GPX Route", loopRoute)
                    Toast.makeText(context, "Loaded GPX route (${pts.size} points)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not find track points in GPX file", Toast.LENGTH_SHORT).show()
                }
            }
        }

    var cameraTarget by remember { mutableStateOf<LatLng?>(null) }
    var cameraZoom by remember { mutableFloatStateOf(15.5f) }
    var cameraNonce by remember { mutableIntStateOf(0) }

    var lastKnownSpoofMode by remember { mutableStateOf<SpoofMode?>(null) }
    LaunchedEffect(spoofMode) { if (spoofMode != null) lastKnownSpoofMode = spoofMode }

    val fineLocationGranted =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    val coarseLocationGranted =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    val anyLocationGranted = fineLocationGranted || coarseLocationGranted

    // Refresh mock permission whenever user returns from Developer Options
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    spoofViewModel.refreshMockPermission()
                    if (anyLocationGranted) {
                        mapViewModel.loadInitialLocation()
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(anyLocationGranted) {
        mapViewModel.loadInitialLocation()
    }

    LaunchedEffect(Unit) {
        spoofViewModel.checkMockLocationProvider()
    }

    LaunchedEffect(sharedLocation) {
        sharedLocation?.let { loc ->
            mapViewModel.setTarget(loc)
            cameraTarget = loc
            cameraZoom = 16f
            cameraNonce++
            spoofViewModel.consumeSharedLocation()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "spoof_pulse")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 14f,
        targetValue = 22f,
        animationSpec = infiniteRepeatable(animation = tween(1000), repeatMode = RepeatMode.Reverse),
        label = "pulse_radius",
    )

    val isJoystickActive = isSpoofing && spoofMode == SpoofMode.JOYSTICK
    val isJoystickPreview = !isSpoofing && selectedMode == SpoofMode.JOYSTICK

    val selectedTransitItinerary =
        if (selectedMode == SpoofMode.TRANSIT || (isSpoofing && spoofMode == SpoofMode.TRANSIT)) {
            transitItineraries.getOrNull(selectedTransitIndex)
        } else {
            null
        }

    val startSelectedSpoof: () -> Unit = {
        when (selectedMode) {
            SpoofMode.STATIC -> {
                val target = targetLatLng ?: originLatLng ?: cameraPosition
                if (target != null) {
                    val baseline = currentSpoofedLocation ?: originLatLng
                    val distM =
                        if (baseline != null) {
                            SpeedSimulationUseCase.distanceBetween(baseline, target)
                        } else {
                            0.0
                        }
                    if (distM > 500.0) {
                        pendingTeleportGuard = Triple(target, targetAddress, distM)
                    } else {
                        mapViewModel.setTarget(target, targetAddress.takeIf { it.isNotBlank() })
                        spoofViewModel.startStaticSpoof(target, targetAddress)
                    }
                }
            }
            SpoofMode.DIRECTIONS -> {
                val origin = originLatLng ?: currentSpoofedLocation ?: cameraPosition
                val dest = targetLatLng
                if (origin != null && dest != null) {
                    val effectiveSpeed =
                        if (speedMode == SpeedMode.CURRENT && currentSpeedKmh > 1f) {
                            currentSpeedKmh / 3.6f
                        } else {
                            speedKmh / 3.6f
                        }
                    spoofViewModel.startDirectionsSpoof(
                        origin = origin,
                        destination = dest,
                        speedMps = effectiveSpeed,
                        transportMode = transportMode,
                        destinationLabel = targetAddress,
                        loopRoute = loopRoute,
                    )
                }
            }
            SpoofMode.TRANSIT -> {
                val origin = originLatLng ?: currentSpoofedLocation ?: cameraPosition
                val itinerary = transitItineraries.getOrNull(selectedTransitIndex)
                if (itinerary != null) {
                    spoofViewModel.startTransitSpoof(
                        itinerary = itinerary,
                        multiplier = transitMultiplier,
                        destinationLabel = targetAddress,
                        loopRoute = loopRoute,
                        timingMode = transitTimingMode,
                    )
                } else if (origin != null && targetLatLng != null) {
                    mapViewModel.setOrigin(origin)
                    spoofViewModel.fetchTransitRoutes(origin, targetLatLng!!)
                }
            }
            SpoofMode.JOYSTICK -> {
                val origin = targetLatLng ?: currentSpoofedLocation ?: originLatLng ?: cameraPosition
                if (origin != null) {
                    val canOverlay = floatingJoystickEnabled && Settings.canDrawOverlays(context)
                    spoofViewModel.startJoystick(
                        origin = origin,
                        speedMps = joySpeedKmh / 3.6f,
                        addressLabel = targetAddress.ifBlank { originAddress },
                        floatingOverlay = canOverlay,
                    )
                }
            }
        }
    }

    val hasChainableTarget =
        isSpoofing &&
            spoofMode == SpoofMode.STATIC &&
            when (selectedMode) {
                SpoofMode.STATIC ->
                    targetLatLng != null &&
                        currentSpoofedLocation != null &&
                        (
                            kotlin.math.abs(targetLatLng!!.latitude - currentSpoofedLocation!!.latitude) > 0.0005 ||
                                kotlin.math.abs(targetLatLng!!.longitude - currentSpoofedLocation!!.longitude) > 0.0005
                        )
                SpoofMode.DIRECTIONS, SpoofMode.TRANSIT ->
                    (originLatLng ?: currentSpoofedLocation) != null &&
                        targetLatLng != null &&
                        currentSpoofedLocation != null &&
                        (
                            kotlin.math.abs(targetLatLng!!.latitude - currentSpoofedLocation!!.latitude) > 0.0005 ||
                                kotlin.math.abs(targetLatLng!!.longitude - currentSpoofedLocation!!.longitude) > 0.0005
                        )
                SpoofMode.JOYSTICK -> true
            }

    val onStartStop: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!isSpoofing || hasChainableTarget) {
            startSelectedSpoof()
        } else {
            spoofViewModel.stopSpoofing()
        }
    }

    LaunchedEffect(isAwaitingKeepSpoofing) {
        if (isAwaitingKeepSpoofing) {
            currentSpoofedLocation?.let { arrived ->
                mapViewModel.setOrigin(arrived, targetAddress.takeIf { it.isNotBlank() })
                cameraTarget = arrived
                cameraZoom = 16.5f
                cameraNonce++
            }
        }
    }

    LaunchedEffect(isSpoofing) {
        if (isSpoofing && currentSpoofedLocation != null) {
            cameraTarget = currentSpoofedLocation
            cameraZoom = 16.5f
            cameraNonce++
        }
    }

    LaunchedEffect(cameraPosition, isSpoofing) {
        if (!isSpoofing && cameraPosition != null && cameraTarget == null) {
            cameraTarget = cameraPosition
            cameraZoom = 15.5f
            cameraNonce++
        }
    }

    LaunchedEffect(selectedMode, originLatLng, targetLatLng, transportMode) {
        if (selectedMode == SpoofMode.DIRECTIONS && originLatLng != null && targetLatLng != null) {
            spoofViewModel.fetchRoutePreview(originLatLng!!, targetLatLng!!, transportMode)
        } else if (selectedMode != SpoofMode.DIRECTIONS) {
            spoofViewModel.clearRoutePreview()
        }
    }

    LaunchedEffect(selectedMode, originLatLng, targetLatLng, arriveByEpochSec) {
        if (selectedMode == SpoofMode.TRANSIT && originLatLng != null && targetLatLng != null) {
            spoofViewModel.fetchTransitRoutes(originLatLng!!, targetLatLng!!, arriveByEpochSec)
        }
    }

    LaunchedEffect(isSpoofing, spoofMode, speedMode, currentSpeedKmh) {
        if (isSpoofing && spoofMode == SpoofMode.DIRECTIONS && speedMode == SpeedMode.CURRENT) {
            val mps = (currentSpeedKmh / 3.6f).coerceAtLeast(1.0f)
            spoofViewModel.updateMovementSpeed(mps)
        }
    }

    LaunchedEffect(isJoystickActive, currentSpoofedLocation) {
        if (isJoystickActive && currentSpoofedLocation != null) {
            cameraTarget = currentSpoofedLocation
            cameraNonce++
        }
    }

    LaunchedEffect(isJoystickActive, joySpeedKmh) {
        if (isJoystickActive) spoofViewModel.updateJoystickSpeed(joySpeedKmh / 3.6f)
    }

    val isDarkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 84.dp,
        sheetShape = MaterialTheme.shapes.extraLarge,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        containerColor = MaterialTheme.colorScheme.background,
        sheetContent = {
            BottomSheetContent(
                selectedMode = selectedMode,
                onModeSelected = { mapViewModel.setMode(it) },
                targetLatLng = targetLatLng,
                isSpoofing = isSpoofing,
                onSaveFavorite = { showSaveDialog = true },
                originText = originAddress,
                destText = targetAddress,
                isResolvingOrigin = isResolvingOrigin,
                isResolvingDest = isResolvingTarget,
                onOriginTextChange = { mapViewModel.setOriginText(it) },
                onDestTextChange = { mapViewModel.setTargetText(it) },
                onOriginSelected = { latLng, address ->
                    mapViewModel.setOrigin(latLng, address)
                    cameraTarget = latLng
                    cameraZoom = 15.5f
                    cameraNonce++
                },
                onDestSelected = { latLng, address ->
                    mapViewModel.setTarget(latLng, address)
                    cameraTarget = latLng
                    cameraZoom = 15.5f
                    cameraNonce++
                },
                onUseCurrentOrigin = { mapViewModel.useCurrentLocationAsOrigin() },
                onSwap = { mapViewModel.swapOriginAndDestination() },
                mapPinTarget = mapPinTarget,
                onMapPinTargetChange = { mapViewModel.setMapPinTarget(it) },
                speedKmh = speedKmh,
                onSpeedChange = { mapViewModel.setSpeedKmh(it) },
                speedMode = speedMode,
                onSpeedModeChange = { mapViewModel.setSpeedMode(it) },
                currentSpeedKmh = currentSpeedKmh,
                transportMode = transportMode,
                onTransportModeChange = { mapViewModel.setTransportMode(it) },
                routeInfo = routeInfo,
                remainingDistance = remainingDistance,
                isLoadingRoute = isLoadingRoute,
                routeError = routeError,
                transitItineraries = transitItineraries,
                selectedTransitIndex = selectedTransitIndex,
                onSelectTransitItinerary = { spoofViewModel.selectTransitItinerary(it) },
                onRefreshTransit = {
                    val o = originLatLng
                    val d = targetLatLng
                    if (o != null && d != null) spoofViewModel.fetchTransitRoutes(o, d)
                },
                isLoadingTransit = isLoadingTransit,
                transitError = transitError,
                transitMultiplier = transitMultiplier,
                onTransitMultiplierChange = { mult ->
                    mapViewModel.setTransitSpeedMultiplier(mult)
                    if (isSpoofing && spoofMode == SpoofMode.TRANSIT) {
                        spoofViewModel.updateTransitSpeed(mult)
                    }
                },
                transitTimingMode = transitTimingMode,
                onTransitTimingModeChange = { tMode ->
                    mapViewModel.setTransitTimingMode(tMode)
                    if (isSpoofing && spoofMode == SpoofMode.TRANSIT) {
                        spoofViewModel.updateTransitTimingMode(tMode)
                    }
                },
                transitPlaybackState = transitPlaybackState,
                loopRoute = loopRoute,
                onLoopRouteChange = { mapViewModel.setLoopRoute(it) },
                onOpenNearbyStops = {
                    val center = targetLatLng ?: originLatLng ?: cameraPosition
                    if (center != null) {
                        spoofViewModel.fetchNearbyStops(center)
                        showNearbySheet = true
                    }
                },
                floatingJoystickEnabled = floatingJoystickEnabled,
                onFloatingJoystickChange = { enabled ->
                    if (enabled && !Settings.canDrawOverlays(context)) {
                        val intent =
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                        context.startActivity(intent)
                    } else {
                        mapViewModel.setFloatingJoystickEnabled(enabled)
                        if (isSpoofing && spoofMode == SpoofMode.JOYSTICK) {
                            spoofViewModel.setFloatingOverlay(enabled)
                        }
                    }
                },
                joySpeedKmh = joySpeedKmh,
                onJoySpeedChange = { mapViewModel.setJoySpeedKmh(it) },
                totalDistanceTraveled = totalDistanceTraveled,
                currentHeading = currentHeading,
                onSearchPlace = { query -> mapViewModel.searchPlaces(query) },
                onImportGpx = { importGpxLauncher.launch(arrayOf("*/*")) },
                onOpenRoutines = { showRoutinesSheet = true },
                liveVehicles = liveVehicles,
                showLiveVehicles = showLiveVehicles,
                isLoadingLiveVehicles = isLoadingLiveVehicles,
                onToggleLiveVehicles = {
                    val center = currentSpoofedLocation ?: originLatLng ?: targetLatLng ?: cameraPosition
                    spoofViewModel.toggleLiveVehicles(center)
                },
                onBoardLiveVehicle = { vehicle ->
                    val walkOrig = currentSpoofedLocation ?: originLatLng
                    spoofViewModel.boardLiveVehicle(vehicle, walkOrig, transitMultiplier, loopRoute, transitTimingMode)
                },
                onSpoofItineraryNow = { itinerary ->
                    spoofViewModel.startTransitSpoof(
                        itinerary = itinerary,
                        multiplier = transitMultiplier,
                        destinationLabel = targetAddress,
                        loopRoute = loopRoute,
                        timingMode = transitTimingMode,
                    )
                },
                onBoardTransitVehicle = { spoofViewModel.confirmBoardTransitVehicle() },
                arriveByEpochSec = arriveByEpochSec,
                onArriveByChange = { mapViewModel.setArriveByEpochSec(it) },
                onPinHome = { ll, lbl ->
                    mapViewModel.pinHome(ll, lbl)
                    Toast.makeText(context, "Pinned Home", Toast.LENGTH_SHORT).show()
                },
                onPinWork = { ll, lbl ->
                    mapViewModel.pinWork(ll, lbl)
                    Toast.makeText(context, "Pinned School / Work", Toast.LENGTH_SHORT).show()
                },
            )
        },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            SpooferMapView(
                modifier = Modifier.fillMaxSize(),
                isDarkMap = isDarkMap,
                fineLocationGranted = fineLocationGranted,
                isSpoofing = isSpoofing,
                spoofLocationSource = mapViewModel.spoofLocationSource,
                originLatLng = originLatLng,
                targetLatLng = targetLatLng,
                currentSpoofedLocation = currentSpoofedLocation,
                routePreview = routePreview,
                selectedTransitItinerary = selectedTransitItinerary,
                liveVehicles = liveVehicles,
                cameraTarget = cameraTarget,
                cameraZoom = cameraZoom,
                cameraNonce = cameraNonce,
                pulseRadius = pulseRadius,
                primaryColor = MaterialTheme.colorScheme.primary,
                onMapClick = { latLng ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    mapViewModel.updateCameraCenter(latLng)
                    val isRoutingMode = selectedMode == SpoofMode.DIRECTIONS || selectedMode == SpoofMode.TRANSIT
                    if (isRoutingMode && mapPinTarget == MapPinTarget.ORIGIN) {
                        mapViewModel.setOrigin(latLng)
                    } else {
                        mapViewModel.setTarget(latLng)
                    }
                },
                onTargetDragged = { latLng ->
                    mapViewModel.setTarget(latLng)
                },
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 12.dp, end = 12.dp),
            ) {
                LocationSearchBar(
                    onLocationSelected = { latLng, address ->
                        mapViewModel.setTarget(latLng, address)
                        cameraTarget = latLng
                        cameraZoom = 16f
                        cameraNonce++
                    },
                    onFavoritesClick = { showFavoritesSheet = true },
                    onHistoryClick = onNavigateToHistory,
                    onSettingsClick = onNavigateToSettings,
                    onSearch = { query -> mapViewModel.searchPlaces(query) },
                )

                if (homePlace != null || workPlace != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        homePlace?.let { home ->
                            val homeLl = LatLng(home.latitude, home.longitude)
                            AssistChip(
                                onClick = {
                                    val orig = currentSpoofedLocation ?: originLatLng
                                    if (orig != null) mapViewModel.setOrigin(orig)
                                    mapViewModel.setTarget(homeLl, home.label)
                                    mapViewModel.setMode(SpoofMode.TRANSIT)
                                    cameraTarget = homeLl
                                    cameraZoom = 14.5f
                                    cameraNonce++
                                },
                                leadingIcon = { Icon(Icons.Default.Home, null, Modifier.size(16.dp)) },
                                label = { Text("Transit Home") },
                            )
                        }
                        workPlace?.let { work ->
                            val workLl = LatLng(work.latitude, work.longitude)
                            AssistChip(
                                onClick = {
                                    val orig = currentSpoofedLocation ?: originLatLng
                                    if (orig != null) mapViewModel.setOrigin(orig)
                                    mapViewModel.setTarget(workLl, work.label)
                                    mapViewModel.setMode(SpoofMode.TRANSIT)
                                    cameraTarget = workLl
                                    cameraZoom = 14.5f
                                    cameraNonce++
                                },
                                leadingIcon = { Icon(Icons.Default.Work, null, Modifier.size(16.dp)) },
                                label = { Text("Transit ${work.label.substringBefore(",")}") },
                            )
                        }
                    }
                }

                if (!hasMockPermission || serviceError != null) {
                    Spacer(Modifier.height(8.dp))
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { spoofViewModel.openSetupDialog() },
                        shape = MaterialTheme.shapes.medium,
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = serviceError ?: "Enable SpooferPro as Mock Location App in Developer Options",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            TextButton(onClick = { spoofViewModel.openSetupDialog() }) {
                                Text("Setup", color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                lastKnownSpoofMode?.let { mode ->
                    StatusChip(
                        mode = mode,
                        elapsedSeconds = elapsedSeconds,
                        isActive = isSpoofing,
                        isPaused = isPaused,
                    )
                }

                val activeTransitState = transitPlaybackState
                if (isSpoofing && spoofMode == SpoofMode.TRANSIT && activeTransitState?.isAwaitingBoardTap == true) {
                    Spacer(Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val title =
                                    if (activeTransitState.isHoldingAtOrigin) {
                                        "Holding at Origin"
                                    } else {
                                        "Waiting for ${activeTransitState.currentLegMode.label} " +
                                            activeTransitState.currentLine.orEmpty()
                                    }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                val waitDetail =
                                    if (activeTransitState.isHoldingAtOrigin) {
                                        val w = activeTransitState.waitRemainingSeconds
                                        val wStr = if (w >= 60L) "${w / 60L}m ${w % 60L}s" else "${w}s"
                                        "Walk out for ${activeTransitState.nextStopName ?: "stop"} in $wStr"
                                    } else if (activeTransitState.waitRemainingSeconds > 0L) {
                                        val w = activeTransitState.waitRemainingSeconds
                                        val wStr = if (w >= 60L) "${w / 60L}m ${w % 60L}s" else "${w}s"
                                        "${activeTransitState.nextStopName ?: "Stop"} • in $wStr"
                                    } else {
                                        "At ${activeTransitState.nextStopName ?: "Stop"} • Tap when aboard"
                                    }
                                Text(
                                    text = waitDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { spoofViewModel.confirmBoardTransitVehicle() }) {
                                Text(
                                    if (activeTransitState.isHoldingAtOrigin) {
                                        "Walk Now"
                                    } else {
                                        "Start ${activeTransitState.currentLegMode.label}"
                                    },
                                )
                            }
                        }
                    }
                }

                if (isSpoofing && hasReachedDestination) {
                    var nextDestQuery by remember { mutableStateOf("") }
                    var nextDestLatLng by remember { mutableStateOf<LatLng?>(null) }
                    var nextDestLabel by remember { mutableStateOf("") }
                    var nextTravelMode by remember(lastArrivedMode) {
                        mutableStateOf(
                            when (lastArrivedMode) {
                                SpoofMode.TRANSIT -> SpoofMode.TRANSIT
                                SpoofMode.DIRECTIONS -> SpoofMode.DIRECTIONS
                                else -> SpoofMode.DIRECTIONS
                            },
                        )
                    }

                    LaunchedEffect(changeDestinationRequested) {
                        if (changeDestinationRequested) {
                            nextDestQuery = ""
                            nextDestLatLng = null
                            nextDestLabel = ""
                            spoofViewModel.consumeChangeDestinationRequest()
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(
                                text =
                                    if (isAwaitingKeepSpoofing) {
                                        "Arrived! Keep Spoofing?"
                                    } else {
                                        "Reached Destination (Holding Static)"
                                    },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.height(4.dp))
                            val destSummary =
                                originAddress.ifBlank {
                                    currentSpoofedLocation?.let {
                                        String.format("%.4f, %.4f", it.latitude, it.longitude)
                                    } ?: "spoofed destination"
                                }
                            Text(
                                text = "Current spoofed location: $destSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )

                            if (isAwaitingKeepSpoofing) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { spoofViewModel.confirmKeepSpoofing() },
                                        colors =
                                            ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                    ) {
                                        Text("Yes, Keep Spoofing")
                                    }
                                    OutlinedButton(onClick = { spoofViewModel.stopSpoofing() }) {
                                        Text("No, Stop", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                            )
                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = "Next Destination (From Here)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.height(6.dp))

                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                LocationInputField(
                                    value = nextDestQuery,
                                    onValueChange = {
                                        nextDestQuery = it
                                        if (it != nextDestLabel) nextDestLatLng = null
                                    },
                                    onLocationSelected = { latLng, label ->
                                        nextDestQuery = label
                                        nextDestLatLng = latLng
                                        nextDestLabel = label
                                        val origin = currentSpoofedLocation ?: originLatLng
                                        if (origin != null) {
                                            mapViewModel.setOrigin(origin)
                                            mapViewModel.setTarget(latLng, label)
                                            if (nextTravelMode == SpoofMode.TRANSIT) {
                                                mapViewModel.setMode(SpoofMode.TRANSIT)
                                                spoofViewModel.fetchTransitRoutes(origin, latLng)
                                            } else if (nextTravelMode == SpoofMode.DIRECTIONS) {
                                                mapViewModel.setMode(SpoofMode.DIRECTIONS)
                                                spoofViewModel.fetchRoutePreview(origin, latLng, transportMode)
                                            }
                                        }
                                        cameraTarget = latLng
                                        cameraZoom = 14.5f
                                        cameraNonce++
                                    },
                                    placeholder = "Enter new destination address...",
                                    onSearch = { mapViewModel.searchPlaces(it) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Place,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    SpoofMode.TRANSIT to "Transit",
                                    SpoofMode.DIRECTIONS to "Route",
                                    SpoofMode.STATIC to "Static",
                                ).forEach { (modeOption, label) ->
                                    FilterChip(
                                        selected = nextTravelMode == modeOption,
                                        onClick = {
                                            nextTravelMode = modeOption
                                            val origin = currentSpoofedLocation ?: originLatLng
                                            val dest = nextDestLatLng
                                            if (origin != null && dest != null) {
                                                mapViewModel.setMode(modeOption)
                                                if (modeOption == SpoofMode.TRANSIT) {
                                                    spoofViewModel.fetchTransitRoutes(origin, dest)
                                                } else if (modeOption == SpoofMode.DIRECTIONS) {
                                                    spoofViewModel.fetchRoutePreview(origin, dest, transportMode)
                                                }
                                            }
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }

                            if (nextTravelMode == SpoofMode.TRANSIT) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TransitTimingMode.entries.forEach { timingOption ->
                                        FilterChip(
                                            selected = transitTimingMode == timingOption,
                                            onClick = { mapViewModel.setTransitTimingMode(timingOption) },
                                            label = { Text(timingOption.label, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }

                            if (nextTravelMode == SpoofMode.TRANSIT && nextDestLatLng != null) {
                                Spacer(Modifier.height(6.dp))
                                if (isLoadingTransit) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Finding transit routes from current spoofed location...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                } else {
                                    val previewItin = transitItineraries.getOrNull(selectedTransitIndex)
                                    if (previewItin != null) {
                                        val mins = (previewItin.durationSeconds / 60).coerceAtLeast(1)
                                        Text(
                                            "Ready: $mins min (${previewItin.source})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else if (transitError != null) {
                                        Text(
                                            transitError!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val canGoNext =
                                    nextDestLatLng != null &&
                                        (nextTravelMode != SpoofMode.TRANSIT || transitItineraries.isNotEmpty())
                                Button(
                                    onClick = {
                                        val dest = nextDestLatLng ?: return@Button
                                        val origin = currentSpoofedLocation ?: originLatLng ?: return@Button
                                        mapViewModel.setOrigin(origin)
                                        mapViewModel.setTarget(dest, nextDestLabel)
                                        mapViewModel.setMode(nextTravelMode)
                                        when (nextTravelMode) {
                                            SpoofMode.TRANSIT -> {
                                                val itinerary = transitItineraries.getOrNull(selectedTransitIndex)
                                                if (itinerary != null) {
                                                    spoofViewModel.startTransitSpoof(
                                                        itinerary = itinerary,
                                                        multiplier = transitMultiplier,
                                                        destinationLabel = nextDestLabel,
                                                        loopRoute = loopRoute,
                                                        timingMode = transitTimingMode,
                                                    )
                                                }
                                            }
                                            SpoofMode.DIRECTIONS -> {
                                                val effectiveSpeed =
                                                    if (speedMode == SpeedMode.CURRENT && currentSpeedKmh > 1f) {
                                                        currentSpeedKmh / 3.6f
                                                    } else {
                                                        speedKmh / 3.6f
                                                    }
                                                spoofViewModel.startDirectionsSpoof(
                                                    origin = origin,
                                                    destination = dest,
                                                    speedMps = effectiveSpeed,
                                                    transportMode = transportMode,
                                                    destinationLabel = nextDestLabel,
                                                    loopRoute = loopRoute,
                                                )
                                            }
                                            else -> {
                                                spoofViewModel.startStaticSpoof(dest, nextDestLabel)
                                            }
                                        }
                                    },
                                    enabled = canGoNext,
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                ) {
                                    Icon(
                                        Icons.Default.Navigation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Go to New Destination")
                                }
                                if (!isAwaitingKeepSpoofing) {
                                    TextButton(onClick = { spoofViewModel.stopSpoofing() }) {
                                        Text("Stop", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            JoystickOverlay(
                isActive = isJoystickActive,
                isPreview = isJoystickPreview,
                onInput = { spoofViewModel.updateJoystick(it.angle, it.magnitude, joySpeedKmh / 3.6f) },
            )

            val fabInteraction = remember { MutableInteractionSource() }
            val fabPressed by fabInteraction.collectIsPressedAsState()
            val fabScale by animateFloatAsState(
                targetValue = if (fabPressed) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
                label = "fab_scale",
            )

            SmallFloatingActionButton(
                onClick = {
                    if (isSpoofing && currentSpoofedLocation != null) {
                        cameraTarget = currentSpoofedLocation
                        cameraZoom = 16f
                        cameraNonce++
                    } else {
                        mapViewModel.loadInitialLocation(forceCenter = true)
                        originLatLng?.let {
                            cameraTarget = it
                            cameraZoom = 16f
                            cameraNonce++
                        }
                    }
                },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 104.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "My Location", modifier = Modifier.size(24.dp))
            }

            if (isSpoofing && spoofMode != SpoofMode.STATIC) {
                SmallFloatingActionButton(
                    onClick = { spoofViewModel.togglePause() },
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, bottom = 104.dp),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                ) {
                    Icon(
                        if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else if (hasChainableTarget) {
                SmallFloatingActionButton(
                    onClick = { spoofViewModel.stopSpoofing() },
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, bottom = 104.dp),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                ) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Stop spoofing",
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            val fabIsStop = isSpoofing && !hasChainableTarget

            ExtendedFloatingActionButton(
                onClick = onStartStop,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 96.dp)
                        .scale(fabScale),
                interactionSource = fabInteraction,
                shape = CircleShape,
                containerColor =
                    if (fabIsStop) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                contentColor =
                    if (fabIsStop) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                elevation =
                    FloatingActionButtonDefaults.elevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 8.dp,
                    ),
            ) {
                Icon(
                    if (fabIsStop) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (fabIsStop) "Stop" else "Start",
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text =
                        when {
                            fabIsStop -> "Stop spoofing"
                            hasChainableTarget && selectedMode == SpoofMode.TRANSIT && selectedTransitItinerary != null ->
                                "Spoof new transit"
                            hasChainableTarget && selectedMode == SpoofMode.TRANSIT -> "Find new transit"
                            hasChainableTarget -> "Go to new destination"
                            selectedMode == SpoofMode.TRANSIT && selectedTransitItinerary != null -> "Spoof transit"
                            selectedMode == SpoofMode.TRANSIT -> "Find transit"
                            else -> "Start spoofing"
                        },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (showFavoritesSheet) {
        FavoritesSheet(
            favorites = favorites,
            onSelect = { location ->
                val ll = LatLng(location.latitude, location.longitude)
                mapViewModel.setTarget(ll, location.address ?: location.name)
                cameraTarget = ll
                cameraZoom = 16f
                cameraNonce++
                showFavoritesSheet = false
            },
            onDelete = { favoriteViewModel.delete(it) },
            onDismiss = { showFavoritesSheet = false },
            sheetState = favoritesSheetState,
        )
    }

    if (showSaveDialog && targetLatLng != null) {
        AlertDialog(
            onDismissRequest = {
                showSaveDialog = false
                saveDialogName = ""
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Save Location") },
            text = {
                Column {
                    if (targetAddress.isNotBlank()) {
                        Text(
                            targetAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = saveDialogName,
                        onValueChange = { saveDialogName = it },
                        label = { Text("Label") },
                        placeholder = { Text("e.g. Home, Work, Station") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val label = saveDialogName.trim().ifBlank { targetAddress.ifBlank { "Saved Address" } }
                    favoriteViewModel.save(
                        name = label,
                        lat = targetLatLng!!.latitude,
                        lng = targetLatLng!!.longitude,
                        address = targetAddress.takeIf { it.isNotBlank() },
                    )
                    showSaveDialog = false
                    saveDialogName = ""
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    saveDialogName = ""
                }) { Text("Cancel") }
            },
        )
    }

    if (showNearbySheet) {
        NearbyTransitSheet(
            stops = nearbyStops,
            selectedStop = selectedNearbyStop,
            departures = nearbyDepartures,
            isLoading = isLoadingNearby,
            error = nearbyError,
            onRefresh = {
                val center = targetLatLng ?: originLatLng ?: cameraPosition
                if (center != null) spoofViewModel.fetchNearbyStops(center)
            },
            onSelectStop = { stop -> spoofViewModel.selectNearbyStop(stop) },
            onSetStaticTarget = { stop ->
                mapViewModel.setTarget(stop.location, stop.name)
                mapViewModel.setMode(SpoofMode.STATIC)
                cameraTarget = stop.location
                cameraZoom = 16.5f
                cameraNonce++
                showNearbySheet = false
            },
            onSetOrigin = { stop ->
                mapViewModel.setOrigin(stop.location, stop.name)
                showNearbySheet = false
            },
            onSetDestination = { stop ->
                mapViewModel.setTarget(stop.location, stop.name)
                showNearbySheet = false
            },
            onSpoofDepartureNow = { stop, dep ->
                val walkOrig = currentSpoofedLocation ?: originLatLng
                spoofViewModel.spoofDepartureNow(stop, dep, walkOrig, transitMultiplier, loopRoute, transitTimingMode)
            },
            onDismiss = { showNearbySheet = false },
            sheetState = nearbySheetState,
        )
    }

    if (showRoutinesSheet) {
        RoutinesSheet(
            routines = routines,
            decodeStops = { spoofViewModel.decodeRoutineStops(it) },
            currentOrigin = currentSpoofedLocation ?: originLatLng,
            currentOriginLabel = originAddress,
            currentTarget = targetLatLng,
            currentTargetLabel = targetAddress,
            onSearchPlace = { mapViewModel.searchPlaces(it) },
            onSaveRoutine = { name, stops, hr, min, loop ->
                spoofViewModel.saveRoutine(name, stops, hr, min, loop)
            },
            onRunRoutine = { routine -> spoofViewModel.runRoutine(routine) },
            onUpdateSchedule = { routine, hr, min -> spoofViewModel.updateRoutineSchedule(routine, hr, min) },
            onDeleteRoutine = { routine -> spoofViewModel.deleteRoutine(routine) },
            onDismiss = { showRoutinesSheet = false },
            sheetState = routinesSheetState,
        )
    }

    if (showSetupDialog) {
        MockLocationSetupDialog(onDismiss = { spoofViewModel.dismissSetupDialog() })
    }

    pendingTeleportGuard?.let { (guardTarget, guardLabel, distMeters) ->
        val distKm = distMeters / 1000.0
        val driveMin = ((distKm / 45.0) * 60.0).toInt().coerceAtLeast(1)
        val walkMin = ((distKm / 5.0) * 60.0).toInt().coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = { pendingTeleportGuard = null },
            icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Velocity Check: ${String.format("%.1f km", distKm)} Jump") },
            text = {
                Text(
                    "Instant teleporting ${String.format("%.1f km", distKm)} in 1 second can flag velocity checks " +
                        "(realistic drive ~$driveMin min, walk ~$walkMin min). Choose how to travel:",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val orig = currentSpoofedLocation ?: originLatLng
                    if (orig != null) mapViewModel.setOrigin(orig)
                    mapViewModel.setTarget(guardTarget, guardLabel.takeIf { it.isNotBlank() })
                    mapViewModel.setMode(SpoofMode.TRANSIT)
                    pendingTeleportGuard = null
                }) {
                    Text("Switch to Transit")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val orig = currentSpoofedLocation ?: originLatLng
                        if (orig != null) mapViewModel.setOrigin(orig)
                        mapViewModel.setTarget(guardTarget, guardLabel.takeIf { it.isNotBlank() })
                        mapViewModel.setMode(SpoofMode.DIRECTIONS)
                        pendingTeleportGuard = null
                    }) {
                        Text("Use Route")
                    }
                    TextButton(onClick = {
                        mapViewModel.setTarget(guardTarget, guardLabel.takeIf { it.isNotBlank() })
                        spoofViewModel.startStaticSpoof(guardTarget, guardLabel)
                        pendingTeleportGuard = null
                    }) {
                        Text("Jump Anyway", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }
}
