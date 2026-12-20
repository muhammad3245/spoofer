package com.spooferpro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.GeocodingRepository
import com.spooferpro.data.PlaceSuggestion
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.SpooferUiPreferences
import com.spooferpro.data.repository.HistoryRepository
import com.spooferpro.location.RealLocationProvider
import com.spooferpro.location.SpoofLocationSource
import com.spooferpro.model.PinnedPlace
import com.spooferpro.model.SpeedMode
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.TransitTimingMode
import com.spooferpro.model.TransportMode
import com.spooferpro.service.MockLocationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MapPinTarget {
    DESTINATION,
    ORIGIN,
}

@HiltViewModel
class MapViewModel
    @Inject
    constructor(
        private val realLocationProvider: RealLocationProvider,
        val spoofLocationSource: SpoofLocationSource,
        private val geocodingRepo: GeocodingRepository,
        private val prefsDataStore: PreferencesDataStore,
        private val historyRepo: HistoryRepository,
    ) : ViewModel() {
        private var originReverseJob: Job? = null
        private var targetReverseJob: Job? = null
        private var originResolveSeq = 0L
        private var targetResolveSeq = 0L

        val uiPreferences: StateFlow<SpooferUiPreferences> =
            prefsDataStore.uiPreferences
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpooferUiPreferences())

        private val _targetLatLng = MutableStateFlow<LatLng?>(null)
        val targetLatLng: StateFlow<LatLng?> = _targetLatLng.asStateFlow()

        private val _originLatLng = MutableStateFlow<LatLng?>(null)
        val originLatLng: StateFlow<LatLng?> = _originLatLng.asStateFlow()

        private val _originAddress = MutableStateFlow("Current Location")
        val originAddress: StateFlow<String> = _originAddress.asStateFlow()

        private val _targetAddress = MutableStateFlow("")
        val targetAddress: StateFlow<String> = _targetAddress.asStateFlow()

        private val _isResolvingOriginAddress = MutableStateFlow(false)
        val isResolvingOriginAddress: StateFlow<Boolean> = _isResolvingOriginAddress.asStateFlow()

        private val _isResolvingTargetAddress = MutableStateFlow(false)
        val isResolvingTargetAddress: StateFlow<Boolean> = _isResolvingTargetAddress.asStateFlow()

        private val _selectedMode = MutableStateFlow(SpoofMode.STATIC)
        val selectedMode: StateFlow<SpoofMode> = _selectedMode.asStateFlow()

        private val _mapPinTarget = MutableStateFlow(MapPinTarget.DESTINATION)
        val mapPinTarget: StateFlow<MapPinTarget> = _mapPinTarget.asStateFlow()

        private val _cameraPosition = MutableStateFlow<LatLng?>(null)
        val cameraPosition: StateFlow<LatLng?> = _cameraPosition.asStateFlow()

        private val _hasRealLocation = MutableStateFlow(false)
        val hasRealLocation: StateFlow<Boolean> = _hasRealLocation.asStateFlow()

        private val _speedKmh = MutableStateFlow(15f)
        val speedKmh: StateFlow<Float> = _speedKmh.asStateFlow()

        private val _transportMode = MutableStateFlow(TransportMode.BIKE)
        val transportMode: StateFlow<TransportMode> = _transportMode.asStateFlow()

        private val _speedMode = MutableStateFlow(SpeedMode.MANUAL)
        val speedMode: StateFlow<SpeedMode> = _speedMode.asStateFlow()

        private val _joySpeedKmh = MutableStateFlow(5f)
        val joySpeedKmh: StateFlow<Float> = _joySpeedKmh.asStateFlow()

        private val _transitSpeedMultiplier = MutableStateFlow(1f)
        val transitSpeedMultiplier: StateFlow<Float> = _transitSpeedMultiplier.asStateFlow()

        private val _transitTimingMode = MutableStateFlow(TransitTimingMode.WAIT_FOR_SCHEDULE)
        val transitTimingMode: StateFlow<TransitTimingMode> = _transitTimingMode.asStateFlow()

        private val _arriveByEpochSec = MutableStateFlow<Long?>(null)
        val arriveByEpochSec: StateFlow<Long?> = _arriveByEpochSec.asStateFlow()

        val homePlace: StateFlow<PinnedPlace?> =
            prefsDataStore.homePlace
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        val workPlace: StateFlow<PinnedPlace?> =
            prefsDataStore.workPlace
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        private val _loopRoute = MutableStateFlow(false)
        val loopRoute: StateFlow<Boolean> = _loopRoute.asStateFlow()

        private val _floatingJoystickEnabled = MutableStateFlow(false)
        val floatingJoystickEnabled: StateFlow<Boolean> = _floatingJoystickEnabled.asStateFlow()

        val currentSpeedKmh: StateFlow<Float> = spoofLocationSource.currentSpeedKmh

        val isSpoofing = MockLocationService.isActive
        val isPaused = MockLocationService.isPaused
        val currentSpoofedLocation = MockLocationService.currentLocation
        val spoofMode = MockLocationService.currentMode
        val elapsedSeconds = MockLocationService.elapsedSeconds
        val totalDistanceTraveled = MockLocationService.totalDistanceTraveled
        val currentHeading = MockLocationService.currentHeading

        init {
            viewModelScope.launch {
                val savedModeName =
                    try {
                        prefsDataStore.defaultTransportMode.first()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        "BIKE"
                    }
                val mode =
                    TransportMode.entries.firstOrNull { it.name == savedModeName }
                        ?: TransportMode.BIKE
                _transportMode.value = mode
                _speedKmh.value = mode.defaultSpeedKmh
            }
        }

        suspend fun searchPlaces(query: String): List<PlaceSuggestion> {
            val bias = _cameraPosition.value ?: _originLatLng.value
            return geocodingRepo.search(
                query = query,
                biasLat = bias?.latitude,
                biasLon = bias?.longitude,
            )
        }

        fun setTarget(
            latLng: LatLng,
            addressHint: String? = null,
        ) {
            _targetLatLng.value = latLng
            if (!addressHint.isNullOrBlank()) {
                targetReverseJob?.cancel()
                _targetAddress.value = addressHint
                _isResolvingTargetAddress.value = false
            } else {
                resolveTargetAddress(latLng)
            }
        }

        fun setOrigin(
            latLng: LatLng,
            addressHint: String? = null,
        ) {
            _originLatLng.value = latLng
            if (!addressHint.isNullOrBlank()) {
                originReverseJob?.cancel()
                _originAddress.value = addressHint
                _isResolvingOriginAddress.value = false
            } else {
                resolveOriginAddress(latLng)
            }
        }

        fun setOriginText(text: String) {
            _originAddress.value = text
        }

        fun setTargetText(text: String) {
            _targetAddress.value = text
        }

        fun setMapPinTarget(target: MapPinTarget) {
            _mapPinTarget.value = target
        }

        fun updateCameraCenter(latLng: LatLng) {
            _cameraPosition.value = latLng
        }

        fun swapOriginAndDestination() {
            val orig = _originLatLng.value
            val dest = _targetLatLng.value
            val origAddr = _originAddress.value
            val destAddr = _targetAddress.value
            _originLatLng.value = dest
            _targetLatLng.value = orig
            _originAddress.value = destAddr
            _targetAddress.value = origAddr
        }

        fun setMode(mode: SpoofMode) {
            _selectedMode.value = mode
            if (mode == SpoofMode.STATIC) {
                _mapPinTarget.value = MapPinTarget.DESTINATION
            }
        }

        fun setSpeedKmh(kmh: Float) {
            if (kmh.isFinite() && kmh > 0f) {
                _speedKmh.value = kmh
            }
        }

        fun setTransportMode(mode: TransportMode) {
            _transportMode.value = mode
            _speedKmh.value = mode.defaultSpeedKmh
        }

        fun setSpeedMode(mode: SpeedMode) {
            _speedMode.value = mode
        }

        fun setJoySpeedKmh(kmh: Float) {
            if (kmh.isFinite() && kmh > 0f) {
                _joySpeedKmh.value = kmh
            }
        }

        fun setTransitSpeedMultiplier(multiplier: Float) {
            if (multiplier.isFinite()) {
                _transitSpeedMultiplier.value = multiplier.coerceIn(1f, 20f)
            }
        }

        fun setMapFollowMode(enabled: Boolean) {
            viewModelScope.launch { prefsDataStore.setMapFollowMode(enabled) }
        }

        fun setMaskCoordinates(enabled: Boolean) {
            viewModelScope.launch { prefsDataStore.setMaskCoordinates(enabled) }
        }

        fun setCompactPostSpoofHud(enabled: Boolean) {
            viewModelScope.launch { prefsDataStore.setCompactPostSpoofHud(enabled) }
        }

        fun setTransitTimingMode(mode: TransitTimingMode) {
            _transitTimingMode.value = mode
        }

        fun setArriveByEpochSec(epochSec: Long?) {
            _arriveByEpochSec.value = epochSec
        }

        fun pinHome(
            latLng: LatLng,
            label: String,
        ) {
            viewModelScope.launch {
                prefsDataStore.setHomePlace(label.ifBlank { "Home" }, latLng.latitude, latLng.longitude)
            }
        }

        fun pinWork(
            latLng: LatLng,
            label: String,
        ) {
            viewModelScope.launch {
                prefsDataStore.setWorkPlace(label.ifBlank { "School / Work" }, latLng.latitude, latLng.longitude)
            }
        }

        fun setLoopRoute(enabled: Boolean) {
            _loopRoute.value = enabled
        }

        fun setFloatingJoystickEnabled(enabled: Boolean) {
            _floatingJoystickEnabled.value = enabled
        }

        fun useCurrentLocationAsOrigin() {
            viewModelScope.launch {
                val spoofed = MockLocationService.currentLocation.value
                if (MockLocationService.isActive.value && spoofed != null) {
                    _cameraPosition.value = spoofed
                    setOrigin(spoofed)
                    return@launch
                }
                val location = realLocationProvider.getLastLocation() ?: return@launch
                val latLng = LatLng(location.latitude, location.longitude)
                _hasRealLocation.value = true
                _cameraPosition.value = latLng
                setOrigin(latLng)
            }
        }

        fun loadInitialLocation(forceCenter: Boolean = false) {
            viewModelScope.launch {
                if (MockLocationService.isActive.value) {
                    MockLocationService.currentLocation.value?.let { spoofed ->
                        _cameraPosition.value = spoofed
                    }
                    return@launch
                }
                spoofLocationSource.start()
                val location = realLocationProvider.getLastLocation()
                if (location != null) {
                    val latLng = LatLng(location.latitude, location.longitude)
                    _hasRealLocation.value = true
                    _cameraPosition.value = latLng
                    if (_originLatLng.value == null || forceCenter) {
                        setOrigin(latLng)
                    }
                    if (_targetLatLng.value == null && _selectedMode.value == SpoofMode.STATIC) {
                        setTarget(latLng)
                    }
                } else if (_cameraPosition.value == null) {
                    val lastSession =
                        try {
                            historyRepo.getAll().first().firstOrNull()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            null
                        }
                    if (lastSession != null) {
                        val lastPos = LatLng(lastSession.targetLatitude, lastSession.targetLongitude)
                        _cameraPosition.value = lastPos
                        if (_originLatLng.value == null) {
                            setOrigin(lastPos, lastSession.destinationName)
                        }
                        if (_targetLatLng.value == null && _selectedMode.value == SpoofMode.STATIC) {
                            setTarget(lastPos, lastSession.destinationName)
                        }
                    }
                }
            }
        }

        private fun resolveOriginAddress(latLng: LatLng) {
            originReverseJob?.cancel()
            val token = ++originResolveSeq
            originReverseJob =
                viewModelScope.launch {
                    _isResolvingOriginAddress.value = true
                    try {
                        val address =
                            try {
                                geocodingRepo.reverseGeocode(latLng.latitude, latLng.longitude)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                null
                            }
                        if (token == originResolveSeq && !address.isNullOrBlank()) {
                            _originAddress.value = address
                        }
                    } finally {
                        if (token == originResolveSeq) {
                            _isResolvingOriginAddress.value = false
                        }
                    }
                }
        }

        private fun resolveTargetAddress(latLng: LatLng) {
            targetReverseJob?.cancel()
            val token = ++targetResolveSeq
            targetReverseJob =
                viewModelScope.launch {
                    _isResolvingTargetAddress.value = true
                    try {
                        val address =
                            try {
                                geocodingRepo.reverseGeocode(latLng.latitude, latLng.longitude)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                null
                            }
                        if (token == targetResolveSeq && !address.isNullOrBlank()) {
                            _targetAddress.value = address
                        }
                    } finally {
                        if (token == targetResolveSeq) {
                            _isResolvingTargetAddress.value = false
                        }
                    }
                }
        }
    }
