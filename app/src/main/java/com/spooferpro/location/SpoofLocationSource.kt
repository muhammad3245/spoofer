package com.spooferpro.location

import android.location.Location
import android.os.Handler
import android.os.Looper
import com.google.android.gms.maps.LocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpoofLocationSource
    @Inject
    constructor(
        private val realLocationProvider: RealLocationProvider,
    ) : LocationSource {
        private val mainHandler = Handler(Looper.getMainLooper())
        private var scope: CoroutineScope? = null
        private var realRelayJob: Job? = null
        private var speedCollectionJob: Job? = null

        @Volatile
        private var listener: LocationSource.OnLocationChangedListener? = null

        @Volatile
        private var isSpoofingActive = false

        private val _currentSpeedKmh = MutableStateFlow(0f)
        val currentSpeedKmh: StateFlow<Float> = _currentSpeedKmh.asStateFlow()

        private val _realLocation = MutableStateFlow<Location?>(null)
        val realLocation: StateFlow<Location?> = _realLocation.asStateFlow()

        override fun activate(listener: LocationSource.OnLocationChangedListener) {
            this.listener = listener
            if (!isSpoofingActive) {
                startRealRelay()
            }
        }

        override fun deactivate() {
            stopRealRelay()
            listener = null
        }

        fun pushSpoofedLocation(
            latitude: Double,
            longitude: Double,
            bearing: Float = 0f,
            speed: Float = 0f,
            altitude: Double = 350.0,
        ) {
            if (!latitude.isFinite() || !longitude.isFinite() ||
                latitude !in -90.0..90.0 || longitude !in -180.0..180.0
            ) {
                return
            }
            val location =
                Location("spoof").apply {
                    this.latitude = latitude
                    this.longitude = longitude
                    this.bearing = MockLocationProvider.normalizeBearing(bearing)
                    this.speed = if (speed.isFinite() && speed >= 0f) speed else 0f
                    this.altitude = if (altitude.isFinite()) altitude else 350.0
                    this.accuracy = 2.0f
                    this.time = System.currentTimeMillis()
                }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                listener?.onLocationChanged(location)
            } else {
                mainHandler.post { listener?.onLocationChanged(location) }
            }
        }

        fun enterSpoofMode() {
            isSpoofingActive = true
            stopRealRelay()
            speedCollectionJob?.cancel()
            speedCollectionJob = null
        }

        fun exitSpoofMode() {
            isSpoofingActive = false
            startRealRelay()
        }

        fun stopRealRelay() {
            realRelayJob?.cancel()
            realRelayJob = null
        }

        fun startRealRelay() {
            stopRealRelay()
            if (isSpoofingActive || !realLocationProvider.hasLocationPermission()) return
            val currentScope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main).also { scope = it }
            realRelayJob =
                currentScope.launch {
                    realLocationProvider.getLocationUpdates(1000).collect { location ->
                        _realLocation.value = location
                        if (!isSpoofingActive) {
                            listener?.onLocationChanged(location)
                        }
                    }
                }
        }

        fun start() {
            if (isSpoofingActive || !realLocationProvider.hasLocationPermission()) return
            scope?.cancel()
            val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = newScope
            speedCollectionJob =
                newScope.launch {
                    realLocationProvider.getLocationUpdatesWithSpeed(1000).collect { result ->
                        _realLocation.value = result.location
                        val speedMs = result.speedMs
                        _currentSpeedKmh.value = if (speedMs > 0.5f) speedMs * 3.6f else 0f
                    }
                }
            startRealRelay()
        }

        fun stop() {
            stopRealRelay()
            speedCollectionJob?.cancel()
            speedCollectionJob = null
            isSpoofingActive = false
            scope?.cancel()
            scope = null
        }
    }
