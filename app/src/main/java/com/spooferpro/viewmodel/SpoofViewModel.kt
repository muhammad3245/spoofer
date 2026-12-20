package com.spooferpro.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.MainActivity
import com.spooferpro.R
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.RouteInfo
import com.spooferpro.data.SpooferUiPreferences
import com.spooferpro.data.TransitRepository
import com.spooferpro.data.TransitSessionHolder
import com.spooferpro.data.db.SpoofRoutineEntity
import com.spooferpro.data.repository.RoutineRepository
import com.spooferpro.data.repository.RoutineStop
import com.spooferpro.location.MockLocationProvider
import com.spooferpro.location.MockPermissionStatus
import com.spooferpro.model.LiveTransitVehicle
import com.spooferpro.model.NearbyDeparture
import com.spooferpro.model.NearbyTransitStop
import com.spooferpro.model.PinnedPlace
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitPlaybackState
import com.spooferpro.model.TransportMode
import com.spooferpro.service.MockLocationService
import com.spooferpro.usecase.SpeedSimulationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import kotlin.math.roundToLong

enum class PendingJumpAction {
    STATIC,
    JOYSTICK,
}

data class JumpWarning(
    val origin: LatLng,
    val target: LatLng,
    val label: String?,
    val distanceMeters: Double,
    val estimatedTravelSeconds: Long,
    val recommendedMode: TransportMode,
    val actionType: PendingJumpAction = PendingJumpAction.STATIC,
    val joySpeedMps: Float = 1.4f,
    val floatingOverlay: Boolean = false,
)

@HiltViewModel
class SpoofViewModel
    @Inject
    constructor(
        private val application: Application,
        private val dataStore: DataStore<Preferences>,
        private val prefsDataStore: PreferencesDataStore,
        private val directionsRepo: DirectionsRepository,
        private val transitRepo: TransitRepository,
        private val transitSessionHolder: TransitSessionHolder,
        private val mockLocationProvider: MockLocationProvider,
        private val routineRepo: RoutineRepository,
    ) : ViewModel() {
        private var routePreviewJob: Job? = null
        private var transitFetchJob: Job? = null
        private var nearbyStopsJob: Job? = null
        private var stopDeparturesJob: Job? = null
        private var liveVehiclesJob: Job? = null
        private var routeRequestSeq = 0L
        private var transitRequestSeq = 0L
        private var nearbyRequestSeq = 0L

        val uiPreferences: StateFlow<SpooferUiPreferences> =
            prefsDataStore.uiPreferences
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpooferUiPreferences())

        private val _showSetupDialog = MutableStateFlow(false)
        val showSetupDialog: StateFlow<Boolean> = _showSetupDialog.asStateFlow()

        private val _hasMockPermission = MutableStateFlow(true)
        val hasMockPermission: StateFlow<Boolean> = _hasMockPermission.asStateFlow()

        private val _routeInfo = MutableStateFlow<RouteInfo?>(null)
        val routeInfo: StateFlow<RouteInfo?> = _routeInfo.asStateFlow()

        private val _routePreview = MutableStateFlow<List<LatLng>>(emptyList())
        val routePreview: StateFlow<List<LatLng>> = _routePreview.asStateFlow()

        private val _isLoadingRoute = MutableStateFlow(false)
        val isLoadingRoute: StateFlow<Boolean> = _isLoadingRoute.asStateFlow()

        private val _routeError = MutableStateFlow<String?>(null)
        val routeError: StateFlow<String?> = _routeError.asStateFlow()

        private val _transitItineraries = MutableStateFlow<List<TransitItinerary>>(emptyList())
        val transitItineraries: StateFlow<List<TransitItinerary>> = _transitItineraries.asStateFlow()

        private val _selectedTransitIndex = MutableStateFlow(0)
        val selectedTransitIndex: StateFlow<Int> = _selectedTransitIndex.asStateFlow()

        private val _isLoadingTransit = MutableStateFlow(false)
        val isLoadingTransit: StateFlow<Boolean> = _isLoadingTransit.asStateFlow()

        private val _transitError = MutableStateFlow<String?>(null)
        val transitError: StateFlow<String?> = _transitError.asStateFlow()

        private val _nearbyStops = MutableStateFlow<List<NearbyTransitStop>>(emptyList())
        val nearbyStops: StateFlow<List<NearbyTransitStop>> = _nearbyStops.asStateFlow()

        private val _selectedNearbyStop = MutableStateFlow<NearbyTransitStop?>(null)
        val selectedNearbyStop: StateFlow<NearbyTransitStop?> = _selectedNearbyStop.asStateFlow()

        private val _nearbyDepartures = MutableStateFlow<List<NearbyDeparture>>(emptyList())
        val nearbyDepartures: StateFlow<List<NearbyDeparture>> = _nearbyDepartures.asStateFlow()

        private val _isLoadingNearby = MutableStateFlow(false)
        val isLoadingNearby: StateFlow<Boolean> = _isLoadingNearby.asStateFlow()

        private val _nearbyError = MutableStateFlow<String?>(null)
        val nearbyError: StateFlow<String?> = _nearbyError.asStateFlow()

        private val _liveVehicles = MutableStateFlow<List<LiveTransitVehicle>>(emptyList())
        val liveVehicles: StateFlow<List<LiveTransitVehicle>> = _liveVehicles.asStateFlow()

        private val _showLiveVehicles = MutableStateFlow(false)
        val showLiveVehicles: StateFlow<Boolean> = _showLiveVehicles.asStateFlow()

        private val _isLoadingVehicles = MutableStateFlow(false)
        val isLoadingVehicles: StateFlow<Boolean> = _isLoadingVehicles.asStateFlow()

        private val _pendingJumpWarning = MutableStateFlow<JumpWarning?>(null)
        val pendingJumpWarning: StateFlow<JumpWarning?> = _pendingJumpWarning.asStateFlow()

        val routines: StateFlow<List<SpoofRoutineEntity>> =
            routineRepo.getAll()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val recordedTrack: StateFlow<List<LatLng>> = MockLocationService.recordedTrack

        val remainingDistance: StateFlow<Double> = MockLocationService.remainingDistance
        val transitState: StateFlow<TransitPlaybackState?> = MockLocationService.transitState
        val isAwaitingKeepSpoofing: StateFlow<Boolean> = MockLocationService.isAwaitingKeepSpoofing
        val hasReachedDestination: StateFlow<Boolean> = MockLocationService.hasReachedDestination
        val lastArrivedMode: StateFlow<SpoofMode?> = MockLocationService.lastArrivedMode
        val serviceError: StateFlow<String?> = MockLocationService.serviceError
        val dayTripStatus: StateFlow<String?> = MockLocationService.dayTripStatus
        val sharedLocation: StateFlow<LatLng?> = transitSessionHolder.pendingSharedLocation
        val changeDestinationRequested: StateFlow<Boolean> = transitSessionHolder.changeDestinationRequested

        init {
            viewModelScope.launch {
                combine(prefsDataStore.homePlace, prefsDataStore.workPlace) { home, work ->
                    home to work
                }.collectLatest { (home, work) ->
                    publishDynamicShortcuts(home, work)
                }
            }
        }

        fun consumeSharedLocation() {
            transitSessionHolder.consumeSharedLocation()
        }

        fun consumeChangeDestinationRequest() {
            transitSessionHolder.consumeChangeDestinationRequest()
        }

        fun refreshMockPermission(): Boolean {
            val granted = mockLocationProvider.checkMockPermission() == MockPermissionStatus.GRANTED
            _hasMockPermission.value = granted
            return granted
        }

        fun checkMockLocationProvider(forceShowIfMissing: Boolean = false) {
            viewModelScope.launch {
                val granted = refreshMockPermission()
                if (!granted) {
                    val dismissed = dataStore.data.first()[KEY_SETUP_DISMISSED] ?: false
                    if (!dismissed || forceShowIfMissing) {
                        _showSetupDialog.value = true
                    }
                } else {
                    _showSetupDialog.value = false
                }
            }
        }

        fun openSetupDialog() {
            _showSetupDialog.value = true
        }

        fun dismissSetupDialog() {
            _showSetupDialog.value = false
            viewModelScope.launch { dataStore.edit { it[KEY_SETUP_DISMISSED] = true } }
        }

        fun startStaticSpoof(
            target: LatLng,
            addressLabel: String? = null,
            bypassJumpGuard: Boolean = false,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            if (!bypassJumpGuard && uiPreferences.value.jumpGuardEnabled && MockLocationService.isActive.value) {
                val activePos = MockLocationService.currentLocation.value
                if (activePos != null) {
                    val warning =
                        computeJumpWarning(
                            origin = activePos,
                            target = target,
                            label = addressLabel,
                            actionType = PendingJumpAction.STATIC,
                        )
                    if (warning != null) {
                        _pendingJumpWarning.value = warning
                        return
                    }
                }
            }
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_SET_STATIC
                    putExtra(MockLocationService.EXTRA_LATITUDE, target.latitude)
                    putExtra(MockLocationService.EXTRA_LONGITUDE, target.longitude)
                    if (!addressLabel.isNullOrBlank()) {
                        putExtra(MockLocationService.EXTRA_LABEL, addressLabel)
                    }
                }
            safeStartForegroundService(intent)
        }

        fun confirmJumpAnyway() {
            val warning = _pendingJumpWarning.value ?: return
            _pendingJumpWarning.value = null
            when (warning.actionType) {
                PendingJumpAction.STATIC -> {
                    startStaticSpoof(
                        target = warning.target,
                        addressLabel = warning.label,
                        bypassJumpGuard = true,
                    )
                }
                PendingJumpAction.JOYSTICK -> {
                    startJoystick(
                        origin = warning.target,
                        speedMps = warning.joySpeedMps,
                        addressLabel = warning.label,
                        floatingOverlay = warning.floatingOverlay,
                        bypassJumpGuard = true,
                    )
                }
            }
        }

        fun dismissJumpWarning() {
            _pendingJumpWarning.value = null
        }

        fun simulateJumpInstead(mode: TransportMode) {
            val warning = _pendingJumpWarning.value ?: return
            _pendingJumpWarning.value = null
            startDirectionsSpoof(
                origin = warning.origin,
                destination = warning.target,
                speedMps = mode.defaultSpeedKmh / 3.6f,
                transportMode = mode,
                destinationLabel = warning.label,
            )
        }

        fun startDirectionsSpoof(
            origin: LatLng,
            destination: LatLng,
            speedMps: Float,
            transportMode: TransportMode,
            destinationLabel: String? = null,
            loopRoute: Boolean = false,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_START_MOVEMENT
                    putExtra(MockLocationService.EXTRA_LATITUDE, origin.latitude)
                    putExtra(MockLocationService.EXTRA_LONGITUDE, origin.longitude)
                    putExtra(MockLocationService.EXTRA_DEST_LATITUDE, destination.latitude)
                    putExtra(MockLocationService.EXTRA_DEST_LONGITUDE, destination.longitude)
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                    putExtra(MockLocationService.EXTRA_TRANSPORT_MODE, transportMode.name)
                    putExtra(MockLocationService.EXTRA_LOOP_ROUTE, loopRoute)
                    if (!destinationLabel.isNullOrBlank()) {
                        putExtra(MockLocationService.EXTRA_LABEL, destinationLabel)
                    }
                }
            safeStartForegroundService(intent)
        }

        fun startTransitSpoof(
            itinerary: TransitItinerary,
            multiplier: Float,
            destinationLabel: String? = null,
            loopRoute: Boolean = false,
            timingMode: com.spooferpro.model.TransitTimingMode = com.spooferpro.model.TransitTimingMode.WAIT_FOR_SCHEDULE,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            transitSessionHolder.pendingItinerary = itinerary
            transitSessionHolder.pendingAddressLabel = destinationLabel
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_START_TRANSIT
                    putExtra(MockLocationService.EXTRA_MULTIPLIER, multiplier)
                    putExtra(MockLocationService.EXTRA_LOOP_ROUTE, loopRoute)
                    putExtra(MockLocationService.EXTRA_TIMING_MODE, timingMode.name)
                }
            safeStartForegroundService(intent)
        }

        fun updateTransitTimingMode(mode: com.spooferpro.model.TransitTimingMode) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_TRANSIT_TIMING_MODE
                    putExtra(MockLocationService.EXTRA_TIMING_MODE, mode.name)
                }
            safeStartService(intent)
        }

        fun confirmBoardTransitVehicle() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_BOARD_TRANSIT_VEHICLE
                }
            safeStartService(intent)
        }

        fun togglePause() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_TOGGLE_PAUSE
                }
            safeStartService(intent)
        }

        fun confirmKeepSpoofing() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_CONFIRM_KEEP_SPOOFING
                }
            safeStartService(intent)
        }

        fun reverseActiveRoute() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_REVERSE_ROUTE
                }
            safeStartService(intent)
        }

        fun clearServiceError() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_CLEAR_ERROR
                }
            safeStartService(intent)
        }

        fun updateMovementSpeed(speedMps: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_MOVEMENT_SPEED
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                }
            safeStartService(intent)
        }

        fun updateTransitSpeed(multiplier: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_TRANSIT_SPEED
                    putExtra(MockLocationService.EXTRA_MULTIPLIER, multiplier)
                }
            safeStartService(intent)
        }

        fun stopSpoofing() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_STOP
                }
            safeStartService(intent)
        }

        fun clearRouteError() {
            _routeError.value = null
        }

        fun clearTransitError() {
            _transitError.value = null
        }

        fun clearNearbyError() {
            _nearbyError.value = null
        }

        fun fetchRoutePreview(
            origin: LatLng,
            destination: LatLng,
            transportMode: TransportMode,
        ) {
            routePreviewJob?.cancel()
            val dLat = origin.latitude - destination.latitude
            val dLng = origin.longitude - destination.longitude
            if (kotlin.math.abs(dLat) < 0.0001 && kotlin.math.abs(dLng) < 0.0001) {
                _routeInfo.value = null
                _routePreview.value = emptyList()
                _routeError.value = null
                _isLoadingRoute.value = false
                return
            }
            val token = ++routeRequestSeq
            routePreviewJob =
                viewModelScope.launch {
                    _isLoadingRoute.value = true
                    _routeError.value = null
                    try {
                        val route = directionsRepo.getRoute(origin, destination, transportMode)
                        if (token == routeRequestSeq) {
                            _routeInfo.value = route
                            _routePreview.value = route.polyline
                            _routeError.value = null
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (token == routeRequestSeq) {
                            _routeInfo.value = null
                            _routePreview.value = emptyList()
                            _routeError.value = friendlyError(e, "Could not find a route. Check your addresses.")
                        }
                    } finally {
                        if (token == routeRequestSeq) {
                            _isLoadingRoute.value = false
                        }
                    }
                }
        }

        fun clearRoutePreview() {
            routePreviewJob?.cancel()
            routeRequestSeq++
            _isLoadingRoute.value = false
            _routeInfo.value = null
            _routePreview.value = emptyList()
            _routeError.value = null
        }

        fun fetchTransitRoutes(
            origin: LatLng,
            destination: LatLng,
            arrivalEpochSec: Long? = null,
        ) {
            transitFetchJob?.cancel()
            val dLat = origin.latitude - destination.latitude
            val dLng = origin.longitude - destination.longitude
            if (kotlin.math.abs(dLat) < 0.0002 && kotlin.math.abs(dLng) < 0.0002) {
                _transitItineraries.value = emptyList()
                _selectedTransitIndex.value = 0
                _transitError.value = null
                _isLoadingTransit.value = false
                return
            }
            val token = ++transitRequestSeq
            transitFetchJob =
                viewModelScope.launch {
                    _isLoadingTransit.value = true
                    _transitError.value = null
                    try {
                        val routes = transitRepo.getTransitRoutes(origin, destination, arrivalEpochSec = arrivalEpochSec)
                        if (token == transitRequestSeq) {
                            _transitItineraries.value = routes
                            _selectedTransitIndex.value = 0
                            _transitError.value = null
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (token == transitRequestSeq) {
                            _transitItineraries.value = emptyList()
                            _selectedTransitIndex.value = 0
                            _transitError.value = friendlyError(e, "Could not fetch real-time transit routes")
                        }
                    } finally {
                        if (token == transitRequestSeq) {
                            _isLoadingTransit.value = false
                        }
                    }
                }
        }

        fun selectTransitItinerary(index: Int) {
            _selectedTransitIndex.value = index
        }

        fun clearTransitRoutes() {
            transitFetchJob?.cancel()
            transitRequestSeq++
            _isLoadingTransit.value = false
            _transitItineraries.value = emptyList()
            _selectedTransitIndex.value = 0
            _transitError.value = null
        }

        fun startJoystick(
            origin: LatLng,
            speedMps: Float,
            addressLabel: String? = null,
            floatingOverlay: Boolean = false,
            bypassJumpGuard: Boolean = false,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            if (!bypassJumpGuard && uiPreferences.value.jumpGuardEnabled && MockLocationService.isActive.value) {
                val activePos = MockLocationService.currentLocation.value
                if (activePos != null) {
                    val warning =
                        computeJumpWarning(
                            origin = activePos,
                            target = origin,
                            label = addressLabel,
                            actionType = PendingJumpAction.JOYSTICK,
                            joySpeedMps = speedMps,
                            floatingOverlay = floatingOverlay,
                        )
                    if (warning != null) {
                        _pendingJumpWarning.value = warning
                        return
                    }
                }
            }
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_START_JOYSTICK
                    putExtra(MockLocationService.EXTRA_LATITUDE, origin.latitude)
                    putExtra(MockLocationService.EXTRA_LONGITUDE, origin.longitude)
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                    putExtra(MockLocationService.EXTRA_FLOATING_OVERLAY, floatingOverlay)
                    if (!addressLabel.isNullOrBlank()) {
                        putExtra(MockLocationService.EXTRA_LABEL, addressLabel)
                    }
                }
            safeStartForegroundService(intent)
        }

        fun setFloatingOverlay(enabled: Boolean) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_SET_FLOATING_OVERLAY
                    putExtra(MockLocationService.EXTRA_FLOATING_OVERLAY, enabled)
                }
            safeStartService(intent)
        }

        fun fetchNearbyStops(center: LatLng) {
            nearbyStopsJob?.cancel()
            stopDeparturesJob?.cancel()
            val token = ++nearbyRequestSeq
            nearbyStopsJob =
                viewModelScope.launch {
                    _selectedNearbyStop.value = null
                    _nearbyDepartures.value = emptyList()
                    _isLoadingNearby.value = true
                    _nearbyError.value = null
                    try {
                        val stops = transitRepo.getNearbyStops(center)
                        if (token == nearbyRequestSeq) {
                            _nearbyStops.value = stops
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (token == nearbyRequestSeq) {
                            _nearbyStops.value = emptyList()
                            _nearbyError.value = friendlyError(e, "Failed to load nearby stops")
                        }
                    } finally {
                        if (token == nearbyRequestSeq) {
                            _isLoadingNearby.value = false
                        }
                    }
                }
        }

        fun selectNearbyStop(stop: NearbyTransitStop) {
            _selectedNearbyStop.value = stop
            stopDeparturesJob?.cancel()
            val token = ++nearbyRequestSeq
            stopDeparturesJob =
                viewModelScope.launch {
                    _isLoadingNearby.value = true
                    _nearbyError.value = null
                    try {
                        val deps = transitRepo.getStopDepartures(stop.stopId)
                        if (token == nearbyRequestSeq) {
                            _nearbyDepartures.value = deps
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (token == nearbyRequestSeq) {
                            _nearbyDepartures.value = emptyList()
                            _nearbyError.value = friendlyError(e, "Could not load departures")
                        }
                    } finally {
                        if (token == nearbyRequestSeq) {
                            _isLoadingNearby.value = false
                        }
                    }
                }
        }

        fun updateJoystick(
            angle: Float,
            magnitude: Float,
            speedMps: Float? = null,
        ) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_JOYSTICK
                    putExtra(MockLocationService.EXTRA_ANGLE, angle)
                    putExtra(MockLocationService.EXTRA_MAGNITUDE, magnitude)
                    if (speedMps != null) putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                }
            safeStartService(intent)
        }

        fun updateJoystickSpeed(speedMps: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_JOYSTICK
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                }
            safeStartService(intent)
        }

        fun toggleLiveVehicles(center: LatLng?) {
            val next = !_showLiveVehicles.value
            _showLiveVehicles.value = next
            if (next && center != null) {
                fetchLiveVehicles(center)
            } else if (!next) {
                liveVehiclesJob?.cancel()
                _liveVehicles.value = emptyList()
                _isLoadingVehicles.value = false
            }
        }

        fun fetchLiveVehicles(center: LatLng) {
            liveVehiclesJob?.cancel()
            liveVehiclesJob =
                viewModelScope.launch {
                    _isLoadingVehicles.value = true
                    try {
                        _liveVehicles.value = transitRepo.getLiveVehicles(center)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        _liveVehicles.value = emptyList()
                    } finally {
                        _isLoadingVehicles.value = false
                    }
                }
        }

        fun boardLiveVehicle(
            vehicle: LiveTransitVehicle,
            walkOrigin: LatLng?,
            multiplier: Float,
            loopRoute: Boolean,
            timingMode: com.spooferpro.model.TransitTimingMode = com.spooferpro.model.TransitTimingMode.START_EARLY_ADAPT,
        ) {
            viewModelScope.launch {
                _isLoadingTransit.value = true
                _transitError.value = null
                val itin =
                    try {
                        transitRepo.getTripAsItinerary(
                            tripId = vehicle.tripId,
                            walkOrigin = walkOrigin,
                            boardAtPosition = vehicle.currentPosition,
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                _isLoadingTransit.value = false
                if (itin != null) {
                    _transitItineraries.value = listOf(itin)
                    _selectedTransitIndex.value = 0
                    startTransitSpoof(
                        itinerary = itin,
                        multiplier = multiplier,
                        destinationLabel = "${vehicle.routeShortName} -> ${vehicle.toStopName}",
                        loopRoute = loopRoute,
                        timingMode = timingMode,
                    )
                } else {
                    _transitError.value = "Could not load live trip path for ${vehicle.routeShortName}"
                }
            }
        }

        fun spoofDepartureNow(
            stop: NearbyTransitStop,
            departure: NearbyDeparture,
            walkOrigin: LatLng?,
            multiplier: Float,
            loopRoute: Boolean,
            timingMode: com.spooferpro.model.TransitTimingMode = com.spooferpro.model.TransitTimingMode.WAIT_FOR_SCHEDULE,
        ) {
            val tid = departure.tripId ?: return
            viewModelScope.launch {
                _isLoadingNearby.value = true
                _nearbyError.value = null
                val itin =
                    try {
                        transitRepo.getTripAsItinerary(
                            tripId = tid,
                            walkOrigin = walkOrigin,
                            boardAtPosition = stop.location,
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                _isLoadingNearby.value = false
                if (itin != null) {
                    _transitItineraries.value = listOf(itin)
                    _selectedTransitIndex.value = 0
                    startTransitSpoof(
                        itinerary = itin,
                        multiplier = multiplier,
                        destinationLabel = "${departure.routeShortName} ${departure.headsign}",
                        loopRoute = loopRoute,
                        timingMode = timingMode,
                    )
                } else {
                    _nearbyError.value = "Could not load route for ${departure.routeShortName}"
                }
            }
        }

        fun startGpxSpoof(
            points: List<LatLng>,
            speedMps: Float,
            label: String,
            loopRoute: Boolean,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            _routePreview.value = points
            transitSessionHolder.pendingCustomPolyline = points
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_START_CUSTOM_POLYLINE
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                    putExtra(MockLocationService.EXTRA_LABEL, label)
                    putExtra(MockLocationService.EXTRA_LOOP_ROUTE, loopRoute)
                }
            safeStartForegroundService(intent)
        }

        fun decodeRoutineStops(entity: SpoofRoutineEntity): List<RoutineStop> = routineRepo.decodeStops(entity.stopsJson)

        fun saveRoutine(
            name: String,
            stops: List<RoutineStop>,
            scheduledHour: Int?,
            scheduledMinute: Int?,
            loopRoutine: Boolean,
        ) {
            viewModelScope.launch {
                routineRepo.saveRoutine(name, stops, scheduledHour, scheduledMinute, loopRoutine)
            }
        }

        fun runRoutine(routine: SpoofRoutineEntity) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            val stops = routineRepo.decodeStops(routine.stopsJson)
            if (stops.isEmpty()) return
            transitSessionHolder.pendingRoutineStops = stops
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_START_ROUTINE
                    putExtra(MockLocationService.EXTRA_ROUTINE_ID, routine.id)
                    putExtra(MockLocationService.EXTRA_LABEL, routine.name)
                }
            safeStartForegroundService(intent)
        }

        fun startDayTrip(
            origin: LatLng,
            destination: LatLng,
            destinationLabel: String,
            outgoingMode: TransportMode = TransportMode.CAR,
            dwellMinutes: Int = 30,
            returnMode: TransportMode = outgoingMode,
            returnDestination: LatLng? = null,
            returnLabel: String? = null,
            outgoingSpeedMps: Float = outgoingMode.defaultSpeedKmh / 3.6f,
            returnSpeedMps: Float = returnMode.defaultSpeedKmh / 3.6f,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
            }
            viewModelScope.launch {
                val home =
                    try {
                        prefsDataStore.homePlace.first()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                val resolvedReturn = returnDestination ?: home?.let { LatLng(it.latitude, it.longitude) } ?: origin
                val resolvedReturnLabel = returnLabel?.takeIf { it.isNotBlank() } ?: home?.label ?: "Origin"
                val intent =
                    Intent(application, MockLocationService::class.java).apply {
                        action = MockLocationService.ACTION_START_DAY_TRIP
                        putExtra(MockLocationService.EXTRA_LATITUDE, origin.latitude)
                        putExtra(MockLocationService.EXTRA_LONGITUDE, origin.longitude)
                        putExtra(MockLocationService.EXTRA_DEST_LATITUDE, destination.latitude)
                        putExtra(MockLocationService.EXTRA_DEST_LONGITUDE, destination.longitude)
                        putExtra(MockLocationService.EXTRA_LABEL, destinationLabel.ifBlank { "Destination" })
                        putExtra(MockLocationService.EXTRA_TRANSPORT_MODE, outgoingMode.name)
                        putExtra(MockLocationService.EXTRA_SPEED, outgoingSpeedMps)
                        putExtra(MockLocationService.EXTRA_DWELL_MINUTES, dwellMinutes.coerceIn(1, 720))
                        putExtra(MockLocationService.EXTRA_RETURN_LATITUDE, resolvedReturn.latitude)
                        putExtra(MockLocationService.EXTRA_RETURN_LONGITUDE, resolvedReturn.longitude)
                        putExtra(MockLocationService.EXTRA_RETURN_LABEL, resolvedReturnLabel)
                        putExtra(MockLocationService.EXTRA_RETURN_TRANSPORT_MODE, returnMode.name)
                        putExtra(MockLocationService.EXTRA_RETURN_SPEED, returnSpeedMps)
                    }
                safeStartForegroundService(intent)
            }
        }

        fun cancelDayTrip() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_CANCEL_DAY_TRIP
                }
            safeStartService(intent)
        }

        private fun publishDynamicShortcuts(
            home: PinnedPlace?,
            work: PinnedPlace?,
        ) {
            runCatching {
                val shortcuts = mutableListOf<ShortcutInfoCompat>()
                if (home != null) {
                    shortcuts.add(
                        ShortcutInfoCompat.Builder(application, SHORTCUT_ID_HOME)
                            .setShortLabel("Spoof Home")
                            .setLongLabel("Spoof to ${home.label}")
                            .setIcon(IconCompat.createWithResource(application, R.mipmap.ic_launcher_round))
                            .setIntent(
                                Intent(application, MainActivity::class.java).apply {
                                    action = MockLocationService.ACTION_SHORTCUT_HOME
                                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                },
                            )
                            .build(),
                    )
                }
                if (work != null) {
                    shortcuts.add(
                        ShortcutInfoCompat.Builder(application, SHORTCUT_ID_WORK)
                            .setShortLabel("Spoof Work")
                            .setLongLabel("Spoof to ${work.label}")
                            .setIcon(IconCompat.createWithResource(application, R.mipmap.ic_launcher_round))
                            .setIntent(
                                Intent(application, MainActivity::class.java).apply {
                                    action = MockLocationService.ACTION_SHORTCUT_WORK
                                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                },
                            )
                            .build(),
                    )
                }
                ShortcutManagerCompat.setDynamicShortcuts(application, shortcuts)
            }
        }

        private fun safeStartForegroundService(intent: Intent) {
            try {
                ContextCompat.startForegroundService(application, intent)
            } catch (_: Exception) {
                _routeError.value = "Unable to start location service. Please reopen the app."
            }
        }

        private fun safeStartService(intent: Intent) {
            if (!MockLocationService.isActive.value) return
            try {
                application.startService(intent)
            } catch (_: Exception) {
            }
        }

        private fun friendlyError(
            e: Exception,
            fallback: String,
        ): String {
            return when (e) {
                is UnknownHostException, is ConnectException -> "No internet connection. Check your network and try again."
                is SocketTimeoutException -> "Connection timed out. Please try again."
                else -> {
                    val msg = e.message?.trim().orEmpty()
                    if (msg.isBlank() || msg.contains("coroutine", ignoreCase = true)) fallback else msg
                }
            }
        }

        fun updateRoutineSchedule(
            routine: SpoofRoutineEntity,
            hour: Int?,
            minute: Int?,
        ) {
            viewModelScope.launch {
                routineRepo.updateSchedule(routine, hour, minute)
            }
        }

        fun deleteRoutine(routine: SpoofRoutineEntity) {
            viewModelScope.launch {
                routineRepo.deleteRoutine(routine)
            }
        }

        companion object {
            private val KEY_SETUP_DISMISSED = booleanPreferencesKey("setup_dismissed")
            private const val SHORTCUT_ID_HOME = "shortcut_home"
            private const val SHORTCUT_ID_WORK = "shortcut_work"
            const val JUMP_GUARD_THRESHOLD_METERS = 2000.0

            fun computeJumpWarning(
                origin: LatLng,
                target: LatLng,
                label: String? = null,
                thresholdMeters: Double = JUMP_GUARD_THRESHOLD_METERS,
                actionType: PendingJumpAction = PendingJumpAction.STATIC,
                joySpeedMps: Float = 1.4f,
                floatingOverlay: Boolean = false,
            ): JumpWarning? {
                val distMeters = SpeedSimulationUseCase.distanceBetween(origin, target)
                if (!distMeters.isFinite() || distMeters <= thresholdMeters) return null
                val recommended =
                    when {
                        distMeters <= 3_500.0 -> TransportMode.WALK
                        distMeters <= 12_000.0 -> TransportMode.BIKE
                        else -> TransportMode.CAR
                    }
                val cruiseMps = (recommended.defaultSpeedKmh / 3.6).coerceAtLeast(1.0)
                val estSec = (distMeters / cruiseMps).roundToLong().coerceAtLeast(15L)
                return JumpWarning(
                    origin = origin,
                    target = target,
                    label = label,
                    distanceMeters = distMeters,
                    estimatedTravelSeconds = estSec,
                    recommendedMode = recommended,
                    actionType = actionType,
                    joySpeedMps = joySpeedMps,
                    floatingOverlay = floatingOverlay,
                )
            }
        }
    }
