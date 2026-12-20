package com.spooferpro.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.GpxRouteManager
import com.spooferpro.model.PinnedPlace
import com.spooferpro.model.SpeedMode
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitTimingMode
import com.spooferpro.model.TransportMode
import com.spooferpro.ui.component.CupertinoFloatingBanner
import com.spooferpro.ui.component.CupertinoGroupedCard
import com.spooferpro.ui.component.CupertinoIconOrb
import com.spooferpro.ui.component.CupertinoLiquidGlassSurface
import com.spooferpro.ui.component.CupertinoPillButton
import com.spooferpro.ui.component.CupertinoSegmentedControl
import com.spooferpro.ui.component.CupertinoSheetGrabber
import com.spooferpro.ui.component.JoystickOverlay
import com.spooferpro.ui.component.LocationInputField
import com.spooferpro.ui.component.LocationSearchBar
import com.spooferpro.ui.component.MockLocationSetupDialog
import com.spooferpro.ui.component.PillButtonStyle
import com.spooferpro.ui.component.SpooferMapView
import com.spooferpro.ui.component.StatusChip
import com.spooferpro.ui.theme.LocalHapticsEnabled
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalReducedMotion
import com.spooferpro.ui.theme.LocalSpooferColors
import com.spooferpro.usecase.SpeedSimulationUseCase
import com.spooferpro.viewmodel.FavoritesViewModel
import com.spooferpro.viewmodel.MapPinTarget
import com.spooferpro.viewmodel.MapViewModel
import com.spooferpro.viewmodel.SpoofViewModel
import java.util.Locale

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
    val pendingJumpWarning by spoofViewModel.pendingJumpWarning.collectAsState()
    val dayTripStatus by spoofViewModel.dayTripStatus.collectAsState()

    val favorites by favoriteViewModel.favorites.collectAsState()
    val uiPrefs by mapViewModel.uiPreferences.collectAsState()

    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scaffoldState = rememberBottomSheetScaffoldState()

    var showFavoritesSheet by remember { mutableStateOf(false) }
    var showNearbySheet by remember { mutableStateOf(false) }
    var showRoutinesSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showConfirmStopDialog by remember { mutableStateOf(false) }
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
                    if (isSpoofing && uiPrefs.jumpGuardEnabled && distM > 2000.0) {
                        mapViewModel.setTarget(target, targetAddress.takeIf { it.isNotBlank() })
                        spoofViewModel.startStaticSpoof(target, targetAddress)
                    } else if (distM > 500.0) {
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

    val requestStopSpoofing: () -> Unit = {
        if (uiPrefs.confirmStopSpoofing) {
            showConfirmStopDialog = true
        } else {
            spoofViewModel.stopSpoofing()
        }
    }

    val onStartStop: () -> Unit = {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!isSpoofing || hasChainableTarget) {
            startSelectedSpoof()
        } else {
            requestStopSpoofing()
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

    var wasSpoofing by remember { mutableStateOf(false) }
    LaunchedEffect(isSpoofing) {
        if (isSpoofing && !wasSpoofing && uiPrefs.autoCollapseSheetOnStart) {
            runCatching { scaffoldState.bottomSheetState.partialExpand() }
        }
        wasSpoofing = isSpoofing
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

    var lastFollowedLocation by remember { mutableStateOf<LatLng?>(null) }
    LaunchedEffect(isSpoofing, currentSpoofedLocation, uiPrefs.mapFollowMode) {
        val loc = currentSpoofedLocation ?: return@LaunchedEffect
        if (!isSpoofing || !uiPrefs.mapFollowMode) {
            lastFollowedLocation = null
            return@LaunchedEffect
        }
        val prev = lastFollowedLocation
        val movedEnough =
            prev == null ||
                SpeedSimulationUseCase.distanceBetween(prev, loc) >= 25.0
        if (movedEnough) {
            lastFollowedLocation = loc
            cameraTarget = loc
            cameraNonce++
        }
    }

    LaunchedEffect(isJoystickActive, joySpeedKmh) {
        if (isJoystickActive) spoofViewModel.updateJoystickSpeed(joySpeedKmh / 3.6f)
    }

    val isDarkMap = colors.isDark

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 84.dp,
        sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        sheetContainerColor = if (iosFeel) colors.bg else colors.card,
        sheetDragHandle = { CupertinoSheetGrabber() },
        containerColor = colors.bg,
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
                speedUnitMph = uiPrefs.speedUnitMph,
                maskCoordinates = uiPrefs.maskCoordinates,
                onClearRouteError = { spoofViewModel.clearRouteError() },
                onClearTransitError = { spoofViewModel.clearTransitError() },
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
                primaryColor = colors.accent,
                onMapClick = { latLng ->
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        homePlace?.let { home ->
                            val homeLl = LatLng(home.latitude, home.longitude)
                            QuickPlaceGlassPill(
                                label = "Transit Home",
                                icon = Icons.Default.Home,
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val orig = currentSpoofedLocation ?: originLatLng
                                    if (orig != null) mapViewModel.setOrigin(orig)
                                    mapViewModel.setTarget(homeLl, home.label)
                                    mapViewModel.setMode(SpoofMode.TRANSIT)
                                    cameraTarget = homeLl
                                    cameraZoom = 14.5f
                                    cameraNonce++
                                },
                            )
                        }
                        workPlace?.let { work ->
                            val workLl = LatLng(work.latitude, work.longitude)
                            QuickPlaceGlassPill(
                                label = "Transit ${work.label.substringBefore(",")}",
                                icon = Icons.Default.Work,
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val orig = currentSpoofedLocation ?: originLatLng
                                    if (orig != null) mapViewModel.setOrigin(orig)
                                    mapViewModel.setTarget(workLl, work.label)
                                    mapViewModel.setMode(SpoofMode.TRANSIT)
                                    cameraTarget = workLl
                                    cameraZoom = 14.5f
                                    cameraNonce++
                                },
                            )
                        }
                    }
                }

                if (!hasMockPermission || serviceError != null) {
                    Spacer(Modifier.height(8.dp))
                    CupertinoFloatingBanner(
                        message = serviceError ?: "Enable SpooferPro as Mock Location App in Developer Options",
                        icon = Icons.Default.Warning,
                        isError = true,
                        actionLabel = if (!hasMockPermission) "Setup" else "Dismiss",
                        onAction = {
                            if (!hasMockPermission) {
                                spoofViewModel.openSetupDialog()
                            } else {
                                spoofViewModel.clearServiceError()
                            }
                        },
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    lastKnownSpoofMode?.let { mode ->
                        StatusChip(
                            mode = mode,
                            elapsedSeconds = elapsedSeconds,
                            isActive = isSpoofing,
                            isPaused = isPaused,
                            onClick = {
                                currentSpoofedLocation?.let { loc ->
                                    cameraTarget = loc
                                    cameraZoom = 16.5f
                                    cameraNonce++
                                }
                            },
                        )
                    }
                    if (uiPrefs.showDiagnosticsOverlay && (isSpoofing || currentSpoofedLocation != null)) {
                        DiagnosticsHudPill(
                            location = currentSpoofedLocation,
                            speedKmh = currentSpeedKmh,
                            heading = currentHeading,
                            speedUnitMph = uiPrefs.speedUnitMph,
                            maskCoordinates = uiPrefs.maskCoordinates,
                            followEnabled = uiPrefs.mapFollowMode,
                            onToggleFollow = { mapViewModel.setMapFollowMode(!uiPrefs.mapFollowMode) },
                        )
                    }
                }

                dayTripStatus?.let { tripText ->
                    Spacer(Modifier.height(8.dp))
                    CupertinoFloatingBanner(
                        message = tripText,
                        icon = Icons.Default.Route,
                        isError = false,
                        actionLabel = "Cancel",
                        onAction = { spoofViewModel.cancelDayTrip() },
                    )
                }

                val activeTransitState = transitPlaybackState
                if (isSpoofing && spoofMode == SpoofMode.TRANSIT && activeTransitState?.isAwaitingBoardTap == true) {
                    Spacer(Modifier.height(8.dp))
                    val title =
                        if (activeTransitState.isHoldingAtOrigin) {
                            "Holding at Origin"
                        } else {
                            "Waiting for ${activeTransitState.currentLegMode.label} " +
                                activeTransitState.currentLine.orEmpty()
                        }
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
                    CupertinoFloatingBanner(
                        message = "$title — $waitDetail",
                        icon = Icons.Default.Navigation,
                        isError = false,
                        actionLabel =
                            if (activeTransitState.isHoldingAtOrigin) {
                                "Walk Now"
                            } else {
                                "Board"
                            },
                        onAction = { spoofViewModel.confirmBoardTransitVehicle() },
                    )
                }
            }

            JoystickOverlay(
                isActive = isJoystickActive,
                isPreview = isJoystickPreview,
                onInput = { spoofViewModel.updateJoystick(it.angle, it.magnitude, joySpeedKmh / 3.6f) },
            )

            // Bottom Thumb Zone: Sleek Arrival Decision Dock OR Map Action Orbs + Start/Stop Pill
            AnimatedVisibility(
                visible = isSpoofing && hasReachedDestination,
                enter =
                    if (reducedMotion) {
                        fadeIn(tween(0))
                    } else {
                        slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))
                    },
                exit =
                    if (reducedMotion) {
                        fadeOut(tween(0))
                    } else {
                        slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160))
                    },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 96.dp),
            ) {
                PostSpoofDecisionDock(
                    isAwaitingKeepSpoofing = isAwaitingKeepSpoofing,
                    compactByDefault = uiPrefs.compactPostSpoofHud,
                    maskCoordinates = uiPrefs.maskCoordinates,
                    lastArrivedMode = lastArrivedMode,
                    currentLocation = currentSpoofedLocation ?: originLatLng,
                    currentLocationLabel = originAddress,
                    homePlace = homePlace,
                    workPlace = workPlace,
                    transportMode = transportMode,
                    transitItineraries = transitItineraries,
                    selectedTransitIndex = selectedTransitIndex,
                    isLoadingTransit = isLoadingTransit,
                    transitError = transitError,
                    transitTimingMode = transitTimingMode,
                    changeDestinationRequested = changeDestinationRequested,
                    onConsumeChangeRequest = { spoofViewModel.consumeChangeDestinationRequest() },
                    onSearchPlace = { mapViewModel.searchPlaces(it) },
                    onSelectTimingMode = { mapViewModel.setTransitTimingMode(it) },
                    onPreviewNextRoute = { origin, dest, mode ->
                        mapViewModel.setOrigin(origin)
                        mapViewModel.setTarget(dest, null)
                        mapViewModel.setMode(mode)
                        if (mode == SpoofMode.TRANSIT) {
                            spoofViewModel.fetchTransitRoutes(origin, dest)
                        } else if (mode == SpoofMode.DIRECTIONS) {
                            spoofViewModel.fetchRoutePreview(origin, dest, transportMode)
                        }
                        cameraTarget = dest
                        cameraZoom = 14.5f
                        cameraNonce++
                    },
                    onKeepSpoofing = { spoofViewModel.confirmKeepSpoofing() },
                    onStopSpoofing = requestStopSpoofing,
                    onReverseRoute = { spoofViewModel.reverseActiveRoute() },
                    onQuickWalkTo = { place ->
                        val origin = currentSpoofedLocation ?: originLatLng ?: return@PostSpoofDecisionDock
                        val dest = LatLng(place.latitude, place.longitude)
                        mapViewModel.setOrigin(origin)
                        mapViewModel.setTarget(dest, place.label)
                        mapViewModel.setMode(SpoofMode.DIRECTIONS)
                        mapViewModel.setTransportMode(TransportMode.WALK)
                        spoofViewModel.startDirectionsSpoof(
                            origin = origin,
                            destination = dest,
                            speedMps = 5f / 3.6f,
                            transportMode = TransportMode.WALK,
                            destinationLabel = place.label,
                            loopRoute = false,
                        )
                    },
                    onGoNext = { dest, label, mode ->
                        val origin = currentSpoofedLocation ?: originLatLng ?: return@PostSpoofDecisionDock
                        mapViewModel.setOrigin(origin)
                        mapViewModel.setTarget(dest, label)
                        mapViewModel.setMode(mode)
                        when (mode) {
                            SpoofMode.TRANSIT -> {
                                val itinerary = transitItineraries.getOrNull(selectedTransitIndex)
                                if (itinerary != null) {
                                    spoofViewModel.startTransitSpoof(
                                        itinerary = itinerary,
                                        multiplier = transitMultiplier,
                                        destinationLabel = label,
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
                                    destinationLabel = label,
                                    loopRoute = loopRoute,
                                )
                            }
                            else -> {
                                spoofViewModel.startStaticSpoof(dest, label)
                            }
                        }
                    },
                )
            }

            if (!(isSpoofing && hasReachedDestination)) {
                val fabInteraction = remember { MutableInteractionSource() }
                val fabPressed by fabInteraction.collectIsPressedAsState()
                val fabScale by animateFloatAsState(
                    targetValue = if (fabPressed && !reducedMotion) 0.96f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 750f),
                    label = "fab_scale",
                )

                CupertinoIconOrb(
                    icon = Icons.Default.MyLocation,
                    contentDescription = "My Location",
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
                    tint = colors.accent,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 16.dp, bottom = 104.dp),
                )

                if (isSpoofing && spoofMode != SpoofMode.STATIC) {
                    CupertinoIconOrb(
                        icon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        onClick = { spoofViewModel.togglePause() },
                        tint = colors.accent,
                        modifier =
                            Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, bottom = 104.dp),
                    )
                } else if (hasChainableTarget) {
                    CupertinoIconOrb(
                        icon = Icons.Default.Stop,
                        contentDescription = "Stop spoofing",
                        onClick = requestStopSpoofing,
                        tint = colors.negative,
                        modifier =
                            Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, bottom = 104.dp),
                    )
                }

                val fabIsStop = isSpoofing && !hasChainableTarget
                val fabLabel =
                    when {
                        fabIsStop -> "Stop spoofing"
                        hasChainableTarget && selectedMode == SpoofMode.TRANSIT && selectedTransitItinerary != null ->
                            "Spoof new transit"
                        hasChainableTarget && selectedMode == SpoofMode.TRANSIT -> "Find new transit"
                        hasChainableTarget -> "Go to new destination"
                        selectedMode == SpoofMode.TRANSIT && selectedTransitItinerary != null -> "Spoof transit"
                        selectedMode == SpoofMode.TRANSIT -> "Find transit"
                        else -> "Start spoofing"
                    }

                CupertinoLiquidGlassSurface(
                    shape = CircleShape,
                    tintColor = if (fabIsStop) colors.negative else colors.accentFill,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 96.dp)
                            .scale(fabScale)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = fabInteraction,
                                indication = null,
                                onClick = onStartStop,
                            ),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .heightIn(min = 50.dp)
                                .padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (fabIsStop) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (fabIsStop) "Stop" else "Start",
                            tint = colors.onAccent,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = fabLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onAccent,
                            maxLines = 1,
                        )
                    }
                }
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
            maskCoordinates = uiPrefs.maskCoordinates,
        )
    }

    if (showSaveDialog && targetLatLng != null) {
        AlertDialog(
            onDismissRequest = {
                showSaveDialog = false
                saveDialogName = ""
            },
            containerColor = colors.cardElevated,
            title = { Text("Save Location", color = colors.textPrimary) },
            text = {
                Column {
                    if (targetAddress.isNotBlank()) {
                        Text(
                            targetAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = saveDialogName,
                        onValueChange = { saveDialogName = it },
                        label = { Text("Label", color = colors.textSecondary) },
                        placeholder = { Text("e.g. Home, Work, Station", color = colors.textMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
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
                }) { Text("Save", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    saveDialogName = ""
                }) { Text("Cancel", color = colors.textSecondary) }
            },
        )
    }

    if (showConfirmStopDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmStopDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Stop Spoofing?", color = colors.textPrimary) },
            text = {
                Text(
                    "Your device will return to its real GPS location.",
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmStopDialog = false
                    spoofViewModel.stopSpoofing()
                }) {
                    Text("Stop Spoofing", color = colors.negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStopDialog = false }) {
                    Text("Keep Spoofing", color = colors.accent)
                }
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
            homePlace = homePlace,
            dayTripStatus = dayTripStatus,
            onStartDayTrip = { dest, destLabel, outMode, dwellMin, retMode ->
                val origin = currentSpoofedLocation ?: originLatLng ?: dest
                mapViewModel.setOrigin(origin)
                mapViewModel.setTarget(dest, destLabel)
                mapViewModel.setMode(SpoofMode.DIRECTIONS)
                spoofViewModel.startDayTrip(
                    origin = origin,
                    destination = dest,
                    destinationLabel = destLabel,
                    outgoingMode = outMode,
                    dwellMinutes = dwellMin,
                    returnMode = retMode,
                )
            },
            onCancelDayTrip = { spoofViewModel.cancelDayTrip() },
        )
    }

    if (showSetupDialog) {
        MockLocationSetupDialog(onDismiss = { spoofViewModel.dismissSetupDialog() })
    }

    pendingJumpWarning?.let { warning ->
        val distKm = warning.distanceMeters / 1000.0
        val estMin = (warning.estimatedTravelSeconds / 60L).coerceAtLeast(1L)
        val destDesc =
            warning.label?.takeIf { it.isNotBlank() }
                ?: if (uiPrefs.maskCoordinates) {
                    "Pinned Location (••.••••, ••.••••)"
                } else {
                    String.format(Locale.US, "%.4f, %.4f", warning.target.latitude, warning.target.longitude)
                }

        Dialog(onDismissRequest = { spoofViewModel.dismissJumpWarning() }) {
            CupertinoLiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Impossible-Jump Guard",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text =
                            String.format(
                                Locale.US,
                                "Jumping %.1f km to %s takes ~%d min by %s. Instant teleporting can trigger cooldown or velocity checks.",
                                distKm,
                                destDesc,
                                estMin,
                                warning.recommendedMode.label.lowercase(Locale.US),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    CupertinoPillButton(
                        text = "Simulate ${warning.recommendedMode.label} (~${estMin}m)",
                        icon = Icons.Default.Navigation,
                        onClick = {
                            mapViewModel.setOrigin(warning.origin)
                            mapViewModel.setTarget(warning.target, warning.label)
                            mapViewModel.setMode(SpoofMode.DIRECTIONS)
                            mapViewModel.setTransportMode(warning.recommendedMode)
                            spoofViewModel.simulateJumpInstead(warning.recommendedMode)
                        },
                        style = PillButtonStyle.PRIMARY,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CupertinoPillButton(
                            text = "Cancel",
                            onClick = { spoofViewModel.dismissJumpWarning() },
                            style = PillButtonStyle.SECONDARY,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                        CupertinoPillButton(
                            text = "Teleport Anyway",
                            onClick = { spoofViewModel.confirmJumpAnyway() },
                            style = PillButtonStyle.DESTRUCTIVE,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    pendingTeleportGuard?.let { (guardTarget, guardLabel, distMeters) ->
        val distKm = distMeters / 1000.0
        val driveMin = ((distKm / 45.0) * 60.0).toInt().coerceAtLeast(1)
        val walkMin = ((distKm / 5.0) * 60.0).toInt().coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = { pendingTeleportGuard = null },
            containerColor = colors.cardElevated,
            icon = { Icon(Icons.Default.Warning, null, tint = colors.negative) },
            title = {
                Text(
                    String.format(Locale.US, "Velocity Check: %.1f km Jump", distKm),
                    color = colors.textPrimary,
                )
            },
            text = {
                Text(
                    String.format(
                        Locale.US,
                        "Instant teleporting %.1f km in 1 second can flag velocity checks " +
                            "(realistic drive ~%d min, walk ~%d min). Choose how to travel:",
                        distKm,
                        driveMin,
                        walkMin,
                    ),
                    color = colors.textSecondary,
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
                    Text("Switch to Transit", color = colors.accent)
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
                        Text("Use Route", color = colors.accent)
                    }
                    TextButton(onClick = {
                        mapViewModel.setTarget(guardTarget, guardLabel.takeIf { it.isNotBlank() })
                        spoofViewModel.startStaticSpoof(guardTarget, guardLabel)
                        pendingTeleportGuard = null
                    }) {
                        Text("Jump Anyway", color = colors.negative)
                    }
                }
            },
        )
    }
}

@Composable
private fun QuickPlaceGlassPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = LocalSpooferColors.current
    CupertinoLiquidGlassSurface(
        shape = CircleShape,
        isClear = true,
        modifier =
            Modifier
                .heightIn(min = 36.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiagnosticsHudPill(
    location: LatLng?,
    speedKmh: Float,
    heading: Float,
    speedUnitMph: Boolean,
    maskCoordinates: Boolean,
    followEnabled: Boolean,
    onToggleFollow: () -> Unit,
) {
    val colors = LocalSpooferColors.current
    val speedStr =
        if (speedUnitMph) {
            String.format(Locale.US, "%.0f mph", speedKmh * 0.621371f)
        } else {
            String.format(Locale.US, "%.0f km/h", speedKmh)
        }
    val coordStr =
        when {
            location == null -> "--"
            maskCoordinates -> "••.•••, ••.•••"
            else -> String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
        }
    val followTag = if (followEnabled) "Follow" else "Free"

    CupertinoLiquidGlassSurface(
        shape = CircleShape,
        isClear = true,
        modifier =
            Modifier
                .heightIn(min = 34.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleFollow),
    ) {
        Text(
            text = "$coordStr · $speedStr · ${heading.toInt()}° · $followTag",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun PostSpoofDecisionDock(
    isAwaitingKeepSpoofing: Boolean,
    compactByDefault: Boolean,
    maskCoordinates: Boolean,
    lastArrivedMode: SpoofMode?,
    currentLocation: LatLng?,
    currentLocationLabel: String,
    homePlace: PinnedPlace?,
    workPlace: PinnedPlace?,
    transportMode: TransportMode,
    transitItineraries: List<TransitItinerary>,
    selectedTransitIndex: Int,
    isLoadingTransit: Boolean,
    transitError: String?,
    transitTimingMode: TransitTimingMode,
    changeDestinationRequested: Boolean,
    onConsumeChangeRequest: () -> Unit,
    onSearchPlace: suspend (String) -> List<com.spooferpro.data.PlaceSuggestion>,
    onSelectTimingMode: (TransitTimingMode) -> Unit,
    onPreviewNextRoute: (LatLng, LatLng, SpoofMode) -> Unit,
    onKeepSpoofing: () -> Unit,
    onStopSpoofing: () -> Unit,
    onReverseRoute: () -> Unit,
    onQuickWalkTo: (PinnedPlace) -> Unit,
    onGoNext: (LatLng, String, SpoofMode) -> Unit,
) {
    val colors = LocalSpooferColors.current
    val reducedMotion = LocalReducedMotion.current
    var showNextDrawer by remember(compactByDefault) { mutableStateOf(!compactByDefault) }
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
            showNextDrawer = true
            onConsumeChangeRequest()
        }
    }

    val locationSummary =
        currentLocationLabel.ifBlank {
            currentLocation?.let {
                if (maskCoordinates) {
                    "Pinned Location (••.••••, ••.••••)"
                } else {
                    String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)
                }
            } ?: "Arrived Location"
        }

    CupertinoLiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isAwaitingKeepSpoofing) colors.warning else colors.positive),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            if (isAwaitingKeepSpoofing) {
                                "Arrived — Hold Position?"
                            } else {
                                "Holding at Destination"
                            },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = locationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                CupertinoPillButton(
                    text = if (showNextDrawer) "Hide" else "Next…",
                    icon = if (showNextDrawer) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    onClick = { showNextDrawer = !showNextDrawer },
                    style = PillButtonStyle.TINTED,
                    compact = true,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isAwaitingKeepSpoofing) {
                    CupertinoPillButton(
                        text = "Keep",
                        icon = Icons.Default.Check,
                        onClick = onKeepSpoofing,
                        style = PillButtonStyle.PRIMARY,
                        compact = true,
                    )
                }
                if (lastArrivedMode == SpoofMode.DIRECTIONS || lastArrivedMode == SpoofMode.TRANSIT) {
                    CupertinoPillButton(
                        text = "Reverse",
                        icon = Icons.Default.Repeat,
                        onClick = onReverseRoute,
                        style = PillButtonStyle.SECONDARY,
                        compact = true,
                    )
                }
                homePlace?.let { home ->
                    CupertinoPillButton(
                        text = "Walk Home",
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        onClick = { onQuickWalkTo(home) },
                        style = PillButtonStyle.SECONDARY,
                        compact = true,
                    )
                }
                workPlace?.let { work ->
                    CupertinoPillButton(
                        text = work.label.substringBefore(",").take(12),
                        icon = Icons.Default.Work,
                        onClick = { onQuickWalkTo(work) },
                        style = PillButtonStyle.SECONDARY,
                        compact = true,
                    )
                }
                CupertinoPillButton(
                    text = "Stop",
                    icon = Icons.Default.Stop,
                    onClick = onStopSpoofing,
                    style = PillButtonStyle.DESTRUCTIVE,
                    compact = true,
                )
            }

            AnimatedVisibility(
                visible = showNextDrawer,
                enter =
                    if (reducedMotion) {
                        fadeIn(tween(0))
                    } else {
                        expandVertically(tween(220)) + fadeIn(tween(180))
                    },
                exit =
                    if (reducedMotion) {
                        fadeOut(tween(0))
                    } else {
                        shrinkVertically(tween(180)) + fadeOut(tween(140))
                    },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    CupertinoGroupedCard {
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
                                currentLocation?.let { origin ->
                                    onPreviewNextRoute(origin, latLng, nextTravelMode)
                                }
                            },
                            placeholder = "Where next?",
                            onSearch = onSearchPlace,
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Place,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    val nextModes = listOf(SpoofMode.TRANSIT, SpoofMode.DIRECTIONS, SpoofMode.STATIC)
                    CupertinoSegmentedControl(
                        options = nextModes,
                        selected = nextTravelMode,
                        onSelect = { modeOption ->
                            nextTravelMode = modeOption
                            val origin = currentLocation
                            val dest = nextDestLatLng
                            if (origin != null && dest != null) {
                                onPreviewNextRoute(origin, dest, modeOption)
                            }
                        },
                        label = { m ->
                            when (m) {
                                SpoofMode.TRANSIT -> "Transit"
                                SpoofMode.DIRECTIONS -> "Route ($transportMode)"
                                else -> "Static"
                            }
                        },
                    )

                    if (nextTravelMode == SpoofMode.TRANSIT) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TransitTimingMode.entries.forEach { timingOption ->
                                FilterChip(
                                    selected = transitTimingMode == timingOption,
                                    onClick = { onSelectTimingMode(timingOption) },
                                    label = { Text(timingOption.label, style = MaterialTheme.typography.labelSmall) },
                                    colors =
                                        FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.accentSoft,
                                            selectedLabelColor = colors.accent,
                                        ),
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
                                    color = colors.accent,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Finding transit routes...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                        } else {
                            val previewItin = transitItineraries.getOrNull(selectedTransitIndex)
                            if (previewItin != null) {
                                val mins = (previewItin.durationSeconds / 60).coerceAtLeast(1)
                                Text(
                                    "Ready: $mins min (${previewItin.source})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.positive,
                                )
                            } else if (transitError != null) {
                                Text(
                                    transitError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.negative,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    val canGoNext =
                        nextDestLatLng != null &&
                            (nextTravelMode != SpoofMode.TRANSIT || transitItineraries.isNotEmpty())
                    CupertinoPillButton(
                        text = "Go to Destination",
                        icon = Icons.Default.Navigation,
                        enabled = canGoNext,
                        onClick = {
                            val dest = nextDestLatLng ?: return@CupertinoPillButton
                            onGoNext(dest, nextDestLabel, nextTravelMode)
                        },
                        style = PillButtonStyle.PRIMARY,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
