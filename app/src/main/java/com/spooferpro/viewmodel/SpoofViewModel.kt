package com.spooferpro.viewmodel

import android.app.Application
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.RouteInfo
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
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitPlaybackState
import com.spooferpro.model.TransportMode
import com.spooferpro.service.MockLocationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SpoofViewModel
    @Inject
    constructor(
        private val application: Application,
        private val dataStore: DataStore<Preferences>,
        private val directionsRepo: DirectionsRepository,
        private val transitRepo: TransitRepository,
        private val transitSessionHolder: TransitSessionHolder,
        private val mockLocationProvider: MockLocationProvider,
        private val routineRepo: RoutineRepository,
    ) : ViewModel() {
        private var routePreviewJob: Job? = null
        private var transitFetchJob: Job? = null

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
        val sharedLocation: StateFlow<LatLng?> = transitSessionHolder.pendingSharedLocation
        val changeDestinationRequested: StateFlow<Boolean> = transitSessionHolder.changeDestinationRequested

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
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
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
            application.startForegroundService(intent)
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
            application.startForegroundService(intent)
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
            application.startForegroundService(intent)
        }

        fun updateTransitTimingMode(mode: com.spooferpro.model.TransitTimingMode) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_TRANSIT_TIMING_MODE
                    putExtra(MockLocationService.EXTRA_TIMING_MODE, mode.name)
                }
            application.startService(intent)
        }

        fun confirmBoardTransitVehicle() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_BOARD_TRANSIT_VEHICLE
                }
            application.startService(intent)
        }

        fun togglePause() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_TOGGLE_PAUSE
                }
            application.startService(intent)
        }

        fun confirmKeepSpoofing() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_CONFIRM_KEEP_SPOOFING
                }
            application.startService(intent)
        }

        fun updateMovementSpeed(speedMps: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_MOVEMENT_SPEED
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                }
            application.startService(intent)
        }

        fun updateTransitSpeed(multiplier: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_TRANSIT_SPEED
                    putExtra(MockLocationService.EXTRA_MULTIPLIER, multiplier)
                }
            application.startService(intent)
        }

        fun stopSpoofing() {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_STOP
                }
            application.startService(intent)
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
            routePreviewJob =
                viewModelScope.launch {
                    _isLoadingRoute.value = true
                    _routeError.value = null
                    try {
                        val route = directionsRepo.getRoute(origin, destination, transportMode)
                        _routeInfo.value = route
                        _routePreview.value = route.polyline
                        _routeError.value = null
                    } catch (e: Exception) {
                        _routeInfo.value = null
                        _routePreview.value = emptyList()
                        _routeError.value = e.message ?: "Could not find a route. Check your addresses."
                    } finally {
                        _isLoadingRoute.value = false
                    }
                }
        }

        fun clearRoutePreview() {
            routePreviewJob?.cancel()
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
            transitFetchJob =
                viewModelScope.launch {
                    _isLoadingTransit.value = true
                    _transitError.value = null
                    try {
                        val routes = transitRepo.getTransitRoutes(origin, destination, arrivalEpochSec = arrivalEpochSec)
                        _transitItineraries.value = routes
                        _selectedTransitIndex.value = 0
                        _transitError.value = null
                    } catch (e: Exception) {
                        _transitItineraries.value = emptyList()
                        _selectedTransitIndex.value = 0
                        _transitError.value = e.message ?: "Could not fetch real-time transit routes"
                    } finally {
                        _isLoadingTransit.value = false
                    }
                }
        }

        fun selectTransitItinerary(index: Int) {
            _selectedTransitIndex.value = index
        }

        fun clearTransitRoutes() {
            transitFetchJob?.cancel()
            _transitItineraries.value = emptyList()
            _selectedTransitIndex.value = 0
            _transitError.value = null
        }

        fun startJoystick(
            origin: LatLng,
            speedMps: Float,
            addressLabel: String? = null,
            floatingOverlay: Boolean = false,
        ) {
            if (!refreshMockPermission()) {
                _showSetupDialog.value = true
                return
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
            application.startForegroundService(intent)
        }

        fun setFloatingOverlay(enabled: Boolean) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_SET_FLOATING_OVERLAY
                    putExtra(MockLocationService.EXTRA_FLOATING_OVERLAY, enabled)
                }
            application.startService(intent)
        }

        fun fetchNearbyStops(center: LatLng) {
            viewModelScope.launch {
                _selectedNearbyStop.value = null
                _nearbyDepartures.value = emptyList()
                _isLoadingNearby.value = true
                _nearbyError.value = null
                try {
                    _nearbyStops.value = transitRepo.getNearbyStops(center)
                } catch (e: Exception) {
                    _nearbyStops.value = emptyList()
                    _nearbyError.value = e.message ?: "Failed to load nearby stops"
                } finally {
                    _isLoadingNearby.value = false
                }
            }
        }

        fun selectNearbyStop(stop: NearbyTransitStop) {
            _selectedNearbyStop.value = stop
            viewModelScope.launch {
                _isLoadingNearby.value = true
                _nearbyError.value = null
                try {
                    _nearbyDepartures.value = transitRepo.getStopDepartures(stop.stopId)
                } catch (e: Exception) {
                    _nearbyDepartures.value = emptyList()
                    _nearbyError.value = e.message ?: "Could not load departures"
                } finally {
                    _isLoadingNearby.value = false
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
            application.startService(intent)
        }

        fun updateJoystickSpeed(speedMps: Float) {
            val intent =
                Intent(application, MockLocationService::class.java).apply {
                    action = MockLocationService.ACTION_UPDATE_JOYSTICK
                    putExtra(MockLocationService.EXTRA_SPEED, speedMps)
                }
            application.startService(intent)
        }

        fun toggleLiveVehicles(center: LatLng?) {
            val next = !_showLiveVehicles.value
            _showLiveVehicles.value = next
            if (next && center != null) {
                fetchLiveVehicles(center)
            } else if (!next) {
                _liveVehicles.value = emptyList()
            }
        }

        fun fetchLiveVehicles(center: LatLng) {
            viewModelScope.launch {
                _isLoadingVehicles.value = true
                runCatching { transitRepo.getLiveVehicles(center) }
                    .onSuccess { _liveVehicles.value = it }
                    .onFailure { _liveVehicles.value = emptyList() }
                _isLoadingVehicles.value = false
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
                    runCatching {
                        transitRepo.getTripAsItinerary(
                            tripId = vehicle.tripId,
                            walkOrigin = walkOrigin,
                            boardAtPosition = vehicle.currentPosition,
                        )
                    }.getOrNull()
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
                    runCatching {
                        transitRepo.getTripAsItinerary(
                            tripId = tid,
                            walkOrigin = walkOrigin,
                            boardAtPosition = stop.location,
                        )
                    }.getOrNull()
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
            application.startForegroundService(intent)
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
            application.startForegroundService(intent)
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
        }
    }
