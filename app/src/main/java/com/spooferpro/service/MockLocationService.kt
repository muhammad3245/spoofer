package com.spooferpro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.MainActivity
import com.spooferpro.data.ActiveSpoofSnapshot
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.TransitRepository
import com.spooferpro.data.TransitSessionHolder
import com.spooferpro.data.repository.HistoryRepository
import com.spooferpro.data.repository.RoutineRepository
import com.spooferpro.data.repository.RoutineStop
import com.spooferpro.location.MockLocationProvider
import com.spooferpro.location.MockPermissionStatus
import com.spooferpro.location.SpoofLocationSource
import com.spooferpro.model.SpoofMode
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitPlaybackState
import com.spooferpro.model.TransitTimingMode
import com.spooferpro.model.TransportMode
import com.spooferpro.usecase.SpeedSimulationUseCase
import com.spooferpro.usecase.StaticSpoofUseCase
import com.spooferpro.usecase.TransitSimulationUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@AndroidEntryPoint
class MockLocationService : Service() {
    @Inject lateinit var mockLocationProvider: MockLocationProvider

    @Inject lateinit var staticSpoofUseCase: StaticSpoofUseCase

    @Inject lateinit var speedSimulationUseCase: SpeedSimulationUseCase

    @Inject lateinit var transitSimulationUseCase: TransitSimulationUseCase

    @Inject lateinit var transitSessionHolder: TransitSessionHolder

    @Inject lateinit var transitRepo: TransitRepository

    @Inject lateinit var historyRepo: HistoryRepository

    @Inject lateinit var routineRepo: RoutineRepository

    @Inject lateinit var spoofLocationSource: SpoofLocationSource

    @Inject lateinit var prefsDataStore: PreferencesDataStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var initJob: Job? = null

    private var spoofMode: SpoofMode = SpoofMode.STATIC
    private var staticLat = 0.0
    private var staticLng = 0.0
    private var activeLabel = ""
    private var joyAngle = 0f
    private var joyMagnitude = 0f
    private var joySpeed = 0f
    private var speedMps = 0f
    private var destLat = 0.0
    private var destLng = 0.0
    private var transportMode: TransportMode = TransportMode.CAR
    private var transitMultiplier = 1f
    private var transitTimingMode: TransitTimingMode = TransitTimingMode.WAIT_FOR_SCHEDULE
    private var currentAltitudeMeters: Double = 350.0
    private var loopRoute = false
    private var floatingOverlayEnabled = false
    private var floatingJoystickWindow: FloatingJoystickWindow? = null
    private var historySessionId: Long = -1
    private var lastNotifText = ""
    private var activeRoutineStops: List<RoutineStop> = emptyList()
    private var activeRoutineIndex: Int = 0
    private var routineDwellRemainingMs: Long = 0L
    private var routineTransitioning: Boolean = false
    private val trackPoints = mutableListOf<LatLng>()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_SET_STATIC -> {
                initJob?.cancel()
                activeRoutineStops = emptyList()
                spoofMode = SpoofMode.STATIC
                staticLat = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
                staticLng = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
                activeLabel = intent.getStringExtra(EXTRA_LABEL).orEmpty()
                if (!ensureForegroundAndPermission()) return START_NOT_STICKY
                startSpoofingTicker()
            }
            ACTION_START_JOYSTICK -> {
                initJob?.cancel()
                activeRoutineStops = emptyList()
                spoofMode = SpoofMode.JOYSTICK
                staticLat = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
                staticLng = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
                activeLabel = intent.getStringExtra(EXTRA_LABEL).orEmpty()
                joySpeed = intent.getFloatExtra(EXTRA_SPEED, 1.4f)
                floatingOverlayEnabled = intent.getBooleanExtra(EXTRA_FLOATING_OVERLAY, false)
                joyAngle = 0f
                joyMagnitude = 0f
                if (!ensureForegroundAndPermission()) return START_NOT_STICKY
                if (floatingOverlayEnabled) {
                    showFloatingJoystick()
                } else {
                    floatingJoystickWindow?.dismiss()
                }
                startSpoofingTicker()
            }
            ACTION_SET_FLOATING_OVERLAY -> {
                floatingOverlayEnabled = intent.getBooleanExtra(EXTRA_FLOATING_OVERLAY, false)
                if (_isActive.value && spoofMode == SpoofMode.JOYSTICK && floatingOverlayEnabled) {
                    showFloatingJoystick()
                } else {
                    floatingJoystickWindow?.dismiss()
                }
            }
            ACTION_TOGGLE_PAUSE -> {
                if (_isActive.value) {
                    _isPaused.value = !_isPaused.value
                    updateNotification(staticLat, staticLng, force = true)
                }
            }
            ACTION_CONFIRM_KEEP_SPOOFING -> {
                _isAwaitingKeepSpoofing.value = false
                cancelArrivalNotification()
                if (_isActive.value) {
                    updateNotification(staticLat, staticLng, force = true)
                }
            }
            ACTION_UPDATE_JOYSTICK -> {
                joyAngle = intent.getFloatExtra(EXTRA_ANGLE, joyAngle)
                joyMagnitude = intent.getFloatExtra(EXTRA_MAGNITUDE, joyMagnitude)
                if (intent.hasExtra(EXTRA_SPEED)) {
                    joySpeed = intent.getFloatExtra(EXTRA_SPEED, joySpeed)
                }
            }
            ACTION_UPDATE_MOVEMENT_SPEED -> {
                if (intent.hasExtra(EXTRA_SPEED)) {
                    speedMps = intent.getFloatExtra(EXTRA_SPEED, speedMps).coerceAtLeast(0.5f)
                }
            }
            ACTION_UPDATE_TRANSIT_SPEED -> {
                transitMultiplier = intent.getFloatExtra(EXTRA_MULTIPLIER, transitMultiplier).coerceIn(1f, 20f)
                transitSimulationUseCase.updateSpeedMultiplier(transitMultiplier)
            }
            ACTION_UPDATE_TRANSIT_TIMING_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_TIMING_MODE)
                val parsed =
                    modeName?.let { n -> TransitTimingMode.entries.firstOrNull { it.name == n } }
                if (parsed != null) {
                    transitTimingMode = parsed
                    transitSimulationUseCase.updateTimingMode(parsed)
                }
            }
            ACTION_BOARD_TRANSIT_VEHICLE -> {
                transitSimulationUseCase.confirmBoardVehicle()
                updateNotification(staticLat, staticLng, force = true)
                val adaptReq = transitSimulationUseCase.consumeTransferAdaptRequest()
                if (adaptReq != null) {
                    scope.launch(Dispatchers.IO) {
                        val candidates =
                            runCatching {
                                transitRepo.getTransitRoutes(
                                    origin = adaptReq.transferPoint,
                                    destination = adaptReq.finalDestination,
                                    departureEpochSec = adaptReq.estimatedArrivalEpochSec,
                                )
                            }.getOrDefault(emptyList())
                        val nextMatch =
                            candidates.firstOrNull { cand ->
                                val firstTransit = cand.legs.firstOrNull { it.mode.isTransit }
                                firstTransit != null &&
                                    (
                                        firstTransit.startEpochSec <= 0L ||
                                            firstTransit.startEpochSec >= adaptReq.estimatedArrivalEpochSec - 30L
                                    )
                            } ?: candidates.firstOrNull()
                        if (nextMatch != null && nextMatch.legs.isNotEmpty()) {
                            transitSimulationUseCase.replaceRemainingTransitLegs(adaptReq.afterLegIndex, nextMatch.legs)
                        }
                    }
                }
            }
            ACTION_START_MOVEMENT -> {
                initJob?.cancel()
                activeRoutineStops = emptyList()
                val reqOriginLat = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
                val reqOriginLng = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
                val reqDestLat = intent.getDoubleExtra(EXTRA_DEST_LATITUDE, 0.0)
                val reqDestLng = intent.getDoubleExtra(EXTRA_DEST_LONGITUDE, 0.0)
                val reqSpeedMps = intent.getFloatExtra(EXTRA_SPEED, 4.17f).coerceAtLeast(0.5f)
                val reqLabel = intent.getStringExtra(EXTRA_LABEL).orEmpty()
                val reqLoopRoute = intent.getBooleanExtra(EXTRA_LOOP_ROUTE, false)
                val reqTransportMode =
                    intent.getStringExtra(EXTRA_TRANSPORT_MODE)
                        ?.let { name -> TransportMode.entries.firstOrNull { it.name == name } }
                        ?: TransportMode.CAR

                _isAwaitingKeepSpoofing.value = false
                cancelArrivalNotification()
                if (!_isActive.value) {
                    spoofMode = SpoofMode.DIRECTIONS
                    staticLat = reqOriginLat
                    staticLng = reqOriginLng
                }

                if (!ensureForegroundAndPermission("Loading route...")) return START_NOT_STICKY

                initJob =
                    scope.launch(Dispatchers.IO) {
                        try {
                            val stopAndGo = runCatching { prefsDataStore.stopAndGoEnabled.first() }.getOrDefault(false)
                            speedSimulationUseCase.initialize(
                                origin = LatLng(reqOriginLat, reqOriginLng),
                                destination = LatLng(reqDestLat, reqDestLng),
                                transportMode = reqTransportMode,
                                stopAndGoEnabled = stopAndGo,
                            )
                            logHistoryEnd()
                            spoofMode = SpoofMode.DIRECTIONS
                            staticLat = reqOriginLat
                            staticLng = reqOriginLng
                            destLat = reqDestLat
                            destLng = reqDestLng
                            speedMps = reqSpeedMps
                            activeLabel = reqLabel
                            loopRoute = reqLoopRoute
                            transportMode = reqTransportMode
                            _remainingDistance.value = speedSimulationUseCase.remainingDistance
                            startSpoofingTicker()
                        } catch (e: Exception) {
                            _serviceError.value = e.message ?: "Failed to load directions route"
                            if (!_isActive.value) {
                                stopSpoofing(clearError = false)
                            }
                        }
                    }
            }
            ACTION_START_CUSTOM_POLYLINE -> {
                initJob?.cancel()
                activeRoutineStops = emptyList()
                val poly = transitSessionHolder.pendingCustomPolyline
                val reqSpeedMps = intent.getFloatExtra(EXTRA_SPEED, 1.4f).coerceAtLeast(0.5f)
                val reqLabel = intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() } ?: "GPX Route"
                val reqLoopRoute = intent.getBooleanExtra(EXTRA_LOOP_ROUTE, false)
                _isAwaitingKeepSpoofing.value = false
                cancelArrivalNotification()

                if (poly.isNullOrEmpty() || poly.size < 2) {
                    _serviceError.value = "GPX route needs at least 2 points"
                    return START_NOT_STICKY
                }
                if (!_isActive.value) {
                    spoofMode = SpoofMode.DIRECTIONS
                    staticLat = poly.first().latitude
                    staticLng = poly.first().longitude
                }
                if (!ensureForegroundAndPermission("Starting GPX route...")) return START_NOT_STICKY

                scope.launch(Dispatchers.IO) {
                    val stopAndGo = runCatching { prefsDataStore.stopAndGoEnabled.first() }.getOrDefault(false)
                    speedSimulationUseCase.initializeCustomPolyline(poly, stopAndGoEnabled = stopAndGo)
                    logHistoryEnd()
                    spoofMode = SpoofMode.DIRECTIONS
                    staticLat = poly.first().latitude
                    staticLng = poly.first().longitude
                    destLat = poly.last().latitude
                    destLng = poly.last().longitude
                    speedMps = reqSpeedMps
                    activeLabel = reqLabel
                    loopRoute = reqLoopRoute
                    transportMode = TransportMode.WALK
                    _remainingDistance.value = speedSimulationUseCase.remainingDistance
                    startSpoofingTicker()
                }
            }
            ACTION_START_ROUTINE -> {
                initJob?.cancel()
                val reqRoutineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L)
                val reqLabel = intent.getStringExtra(EXTRA_LABEL).orEmpty()
                _isAwaitingKeepSpoofing.value = false
                cancelArrivalNotification()

                if (!ensureForegroundAndPermission("Starting routine...")) return START_NOT_STICKY

                initJob =
                    scope.launch(Dispatchers.IO) {
                        val stops =
                            transitSessionHolder.pendingRoutineStops?.takeIf { it.isNotEmpty() }
                                ?: if (reqRoutineId > 0L) {
                                    routineRepo.getById(reqRoutineId)?.let { entity ->
                                        routineRepo.decodeStops(entity.stopsJson)
                                    }
                                } else {
                                    null
                                }
                        transitSessionHolder.pendingRoutineStops = null
                        if (stops.isNullOrEmpty()) {
                            _serviceError.value = "Routine has no stops"
                            if (!_isActive.value) stopSpoofing(clearError = false)
                            return@launch
                        }
                        activeRoutineStops = stops
                        activeRoutineIndex = 0
                        routineDwellRemainingMs = 0L
                        routineTransitioning = false
                        activeLabel = reqLabel.ifBlank { stops.last().name }
                        if (stops.size == 1) {
                            logHistoryEnd()
                            spoofMode = SpoofMode.STATIC
                            staticLat = stops[0].latitude
                            staticLng = stops[0].longitude
                            startSpoofingTicker()
                        } else {
                            startRoutineSegment(0)
                        }
                    }
            }
            ACTION_START_TRANSIT -> {
                initJob?.cancel()
                activeRoutineStops = emptyList()
                val reqMultiplier = intent.getFloatExtra(EXTRA_MULTIPLIER, 1f).coerceIn(1f, 20f)
                val reqLoopRoute = intent.getBooleanExtra(EXTRA_LOOP_ROUTE, false)
                val reqTimingMode =
                    intent.getStringExtra(EXTRA_TIMING_MODE)
                        ?.let { n -> TransitTimingMode.entries.firstOrNull { it.name == n } }
                        ?: transitTimingMode
                val reqLabel = transitSessionHolder.pendingAddressLabel.orEmpty()
                val itinerary = transitSessionHolder.pendingItinerary

                _isAwaitingKeepSpoofing.value = false
                cancelArrivalNotification()

                val firstCoord =
                    itinerary?.legs?.firstOrNull()?.polyline?.firstOrNull()
                        ?: itinerary?.legs?.firstOrNull()?.boardingStop?.location
                if (!_isActive.value && firstCoord != null) {
                    spoofMode = SpoofMode.TRANSIT
                    staticLat = firstCoord.latitude
                    staticLng = firstCoord.longitude
                }

                if (!ensureForegroundAndPermission("Preparing transit route...")) return START_NOT_STICKY

                if (itinerary == null) {
                    _serviceError.value = "No transit route selected"
                    if (!_isActive.value) {
                        stopSpoofing(clearError = false)
                    }
                    return START_NOT_STICKY
                }

                logHistoryEnd()
                spoofMode = SpoofMode.TRANSIT
                transitMultiplier = reqMultiplier
                transitTimingMode = reqTimingMode
                loopRoute = reqLoopRoute
                activeLabel = reqLabel
                if (firstCoord != null) {
                    staticLat = firstCoord.latitude
                    staticLng = firstCoord.longitude
                }

                transitSimulationUseCase.initialize(
                    selectedItinerary = itinerary,
                    multiplier = transitMultiplier,
                    mode = transitTimingMode,
                    defaultAltitudeMeters = currentAltitudeMeters,
                )
                _remainingDistance.value = transitSimulationUseCase.remainingDistance
                startSpoofingTicker()
            }
            ACTION_STOP -> stopSpoofing()
        }

        return START_STICKY
    }

    private fun ensureForegroundAndPermission(initialSubtitle: String? = null): Boolean {
        val notification = buildNotification(staticLat, staticLng, initialSubtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (mockLocationProvider.checkMockPermission() != MockPermissionStatus.GRANTED ||
            !mockLocationProvider.addTestProvider()
        ) {
            _serviceError.value =
                mockLocationProvider.lastError
                    ?: "Please Select SpooferPro as Mock Location App in Developer Options"
            stopSpoofing(clearError = false)
            return false
        }
        _serviceError.value = null
        acquireWakeLock()
        spoofLocationSource.enterSpoofMode()
        if (staticLat != 0.0 || staticLng != 0.0) {
            mockLocationProvider.setMockLocation(staticLat, staticLng)
            spoofLocationSource.pushSpoofedLocation(staticLat, staticLng)
        }
        return true
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            val wl =
                wakeLock
                    ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SpooferPro:MockWakeLock").apply {
                        setReferenceCounted(false)
                    }
            wakeLock = wl
            if (!wl.isHeld) {
                // Hold CPU awake across long multi-hour static holds (refreshed if restarted)
                wl.acquire(8 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
            wakeLock = null
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep foreground spoofing active when swiped from recents so real location never leaks
        super.onTaskRemoved(rootIntent)
    }

    private fun startSpoofingTicker() {
        tickerJob?.cancel()
        tickerJob = null

        _isActive.value = true
        _isPaused.value = false
        _isAwaitingKeepSpoofing.value = false
        _hasReachedDestination.value = false
        cancelArrivalNotification()
        _currentMode.value = spoofMode
        _elapsedSeconds.value = 0L
        _totalDistanceTraveled.value = 0.0
        _currentHeading.value = 0f
        if (spoofMode != SpoofMode.TRANSIT) {
            _transitState.value = null
        }

        spoofLocationSource.enterSpoofMode()

        // Push an initial mock fix immediately so apps see the target right away
        mockLocationProvider.setMockLocation(staticLat, staticLng)
        spoofLocationSource.pushSpoofedLocation(staticLat, staticLng)
        _currentLocation.value = LatLng(staticLat, staticLng)

        tickerJob =
            scope.launch {
                logHistoryStart()
                val startRealTime = SystemClock.elapsedRealtime()
                var lastTickRealTime = startRealTime
                var lastSettingsCheckTime = 0L
                var lastSchedulePollRealTime = 0L
                var lastWatchdogRealTime = 0L
                var lastBatteryCheckRealTime = 0L
                var lowBatteryAlertSent = false
                var jitterEnabled = true
                var jitterIntensity = 2f
                var configuredIntervalMs = 500L
                var realisticAccuracy = true
                var lowBatteryGuard = true

                persistSnapshot()

                while (true) {
                    val nowMs = SystemClock.elapsedRealtime()
                    val deltaMs = (nowMs - lastTickRealTime).coerceIn(50L, 2000L)
                    lastTickRealTime = nowMs
                    _elapsedSeconds.value = (nowMs - startRealTime) / 1000L

                    if (nowMs - lastSettingsCheckTime >= 2000L) {
                        lastSettingsCheckTime = nowMs
                        runCatching {
                            jitterEnabled = prefsDataStore.jitterEnabled.first()
                            jitterIntensity = prefsDataStore.jitterIntensity.first()
                            configuredIntervalMs = prefsDataStore.gpsUpdateInterval.first()
                            realisticAccuracy = prefsDataStore.realisticAccuracyEnabled.first()
                            lowBatteryGuard = prefsDataStore.lowBatteryGuardEnabled.first()
                        }
                    }

                    if (nowMs - lastWatchdogRealTime >= 10_000L) {
                        lastWatchdogRealTime = nowMs
                        mockLocationProvider.ensureMockModeActive()
                        persistSnapshot()
                    }

                    if (lowBatteryGuard && !lowBatteryAlertSent && nowMs - lastBatteryCheckRealTime >= 30_000L) {
                        lastBatteryCheckRealTime = nowMs
                        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
                        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                        if (pct in 1..10 && !bm.isCharging) {
                            lowBatteryAlertSent = true
                            postLowBatteryAlert(pct)
                        }
                    }

                    var subtitleOverride: String? = null
                    val paused = _isPaused.value

                    when (spoofMode) {
                        SpoofMode.STATIC -> {
                            val point =
                                staticSpoofUseCase.getJitteredLocation(
                                    target = LatLng(staticLat, staticLng),
                                    jitterEnabled = jitterEnabled,
                                    jitterRadiusMeters = jitterIntensity,
                                )
                            mockLocationProvider.setMockLocation(
                                latitude = point.latitude,
                                longitude = point.longitude,
                                accuracy =
                                    if (!realisticAccuracy) {
                                        if (jitterEnabled) 2.5f else 1.5f
                                    } else {
                                        sampleAccuracy(isIndoors = _hasReachedDestination.value)
                                    },
                                altitude = currentAltitudeMeters,
                            )
                            spoofLocationSource.pushSpoofedLocation(
                                point.latitude,
                                point.longitude,
                                altitude = currentAltitudeMeters,
                            )
                            _currentLocation.value = point
                        }
                        SpoofMode.JOYSTICK -> {
                            if (!paused) {
                                val radians = Math.toRadians(joyAngle.toDouble())
                                val joyMetersPerTick = joySpeed * (deltaMs / 1000.0)
                                val deltaLat = joyMagnitude * joyMetersPerTick * cos(radians) * METERS_PER_DEGREE_LAT
                                val cosLat = cos(Math.toRadians(staticLat)).coerceAtLeast(0.01)
                                val deltaLng = joyMagnitude * joyMetersPerTick * sin(radians) / (111_320.0 * cosLat)

                                staticLat += deltaLat
                                staticLng += deltaLng
                                val distanceThisTick = joyMagnitude * joyMetersPerTick
                                _totalDistanceTraveled.value += distanceThisTick
                            }

                            val heading = MockLocationProvider.normalizeBearing(joyAngle)
                            _currentHeading.value = heading
                            val effectiveSpeed = if (paused) 0f else joySpeed * joyMagnitude

                            mockLocationProvider.setMockLocation(
                                latitude = staticLat,
                                longitude = staticLng,
                                altitude = currentAltitudeMeters,
                                bearing = heading,
                                speed = effectiveSpeed,
                            )
                            spoofLocationSource.pushSpoofedLocation(
                                staticLat,
                                staticLng,
                                heading,
                                effectiveSpeed,
                                altitude = currentAltitudeMeters,
                            )
                            _currentLocation.value = LatLng(staticLat, staticLng)
                        }
                        SpoofMode.DIRECTIONS -> {
                            if (paused) {
                                val point =
                                    if (jitterEnabled) {
                                        staticSpoofUseCase.getJitteredLocation(LatLng(staticLat, staticLng), true, jitterIntensity * 0.5f)
                                    } else {
                                        LatLng(staticLat, staticLng)
                                    }
                                mockLocationProvider.setMockLocation(
                                    latitude = point.latitude,
                                    longitude = point.longitude,
                                    altitude = currentAltitudeMeters,
                                    bearing = _currentHeading.value,
                                    speed = 0f,
                                )
                                spoofLocationSource.pushSpoofedLocation(
                                    point.latitude,
                                    point.longitude,
                                    _currentHeading.value,
                                    0f,
                                    altitude = currentAltitudeMeters,
                                )
                                _currentLocation.value = point
                                subtitleOverride = "Paused"
                            } else if (routineDwellRemainingMs > 0L) {
                                routineDwellRemainingMs = (routineDwellRemainingMs - deltaMs).coerceAtLeast(0L)
                                val point =
                                    if (jitterEnabled) {
                                        staticSpoofUseCase.getJitteredLocation(LatLng(staticLat, staticLng), true, jitterIntensity * 0.4f)
                                    } else {
                                        LatLng(staticLat, staticLng)
                                    }
                                mockLocationProvider.setMockLocation(
                                    latitude = point.latitude,
                                    longitude = point.longitude,
                                    altitude = currentAltitudeMeters,
                                    bearing = _currentHeading.value,
                                    speed = 0f,
                                )
                                spoofLocationSource.pushSpoofedLocation(
                                    point.latitude,
                                    point.longitude,
                                    _currentHeading.value,
                                    0f,
                                    altitude = currentAltitudeMeters,
                                )
                                _currentLocation.value = point
                                val dwellSec = ((routineDwellRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
                                val stopName = activeRoutineStops.getOrNull(activeRoutineIndex + 1)?.name ?: "Stop"
                                val dwellText =
                                    when {
                                        dwellSec >= 3600L -> "${dwellSec / 3600L}h ${(dwellSec % 3600L) / 60L}m"
                                        dwellSec >= 60L -> "${dwellSec / 60L}m ${dwellSec % 60L}s"
                                        else -> "${dwellSec}s"
                                    }
                                subtitleOverride = "Stop $stopName ($dwellText)"
                                if (routineDwellRemainingMs == 0L && !routineTransitioning) {
                                    routineTransitioning = true
                                    val nextLegIdx = activeRoutineIndex + 1
                                    scope.launch(Dispatchers.IO) {
                                        startRoutineSegment(nextLegIdx)
                                    }
                                }
                            } else {
                                val speedVariation = speedMps * (1f + (Random.nextFloat() - 0.5f) * 0.08f)
                                val metersPerTick = speedVariation * (deltaMs / 1000f)
                                val result = speedSimulationUseCase.tick(metersPerTick, deltaMs)
                                if (result != null) {
                                    val reportedSpeed = if (result.isPausedAtIntersection) 0f else speedVariation * result.speedScale
                                    val pos =
                                        if (jitterEnabled) {
                                            val microRadius = (jitterIntensity * 0.25f).coerceAtMost(0.35f)
                                            staticSpoofUseCase.getJitteredLocation(result.position, true, microRadius)
                                        } else {
                                            result.position
                                        }
                                    val smoothedBearing = lerpBearing(_currentHeading.value, result.bearing, 0.35f)
                                    currentAltitudeMeters = result.altitudeMeters
                                    mockLocationProvider.setMockLocation(
                                        latitude = pos.latitude,
                                        longitude = pos.longitude,
                                        accuracy =
                                            if (realisticAccuracy) {
                                                sampleAccuracy()
                                            } else {
                                                1.5f
                                            },
                                        altitude = currentAltitudeMeters,
                                        bearing = smoothedBearing,
                                        speed = reportedSpeed,
                                    )
                                    spoofLocationSource.pushSpoofedLocation(
                                        pos.latitude,
                                        pos.longitude,
                                        smoothedBearing,
                                        reportedSpeed,
                                        altitude = currentAltitudeMeters,
                                    )
                                    _currentLocation.value = pos
                                    recordTrackPoint(pos)
                                    _currentHeading.value = smoothedBearing
                                    staticLat = result.position.latitude
                                    staticLng = result.position.longitude
                                    _totalDistanceTraveled.value = result.totalDistance
                                    _remainingDistance.value = speedSimulationUseCase.remainingDistance
                                    if (result.stairPhase != StairPhase.NONE) {
                                        subtitleOverride = "${result.stairPhase.label} (${String.format("%.0f", currentAltitudeMeters)}m)"
                                    } else if (result.isRedLightPause) {
                                        subtitleOverride = "Red Light Pause"
                                    } else if (result.isPausedAtIntersection) {
                                        subtitleOverride = "Crosswalk / Traffic Pause"
                                    }
                                    if (result.arrived) {
                                        val nextDestIdx = activeRoutineIndex + 1
                                        if (activeRoutineStops.isNotEmpty() && nextDestIdx + 1 < activeRoutineStops.size) {
                                            val dwellSec = activeRoutineStops[nextDestIdx].dwellSeconds.coerceAtLeast(3)
                                            routineDwellRemainingMs = dwellSec * 1000L
                                            routineTransitioning = false
                                        } else if (loopRoute) {
                                            speedSimulationUseCase.reverseAndRestart()
                                        } else {
                                            activeRoutineStops = emptyList()
                                            transitionToArrivalStaticHold(result.position)
                                        }
                                    }
                                }
                            }
                        }
                        SpoofMode.TRANSIT -> {
                            if (paused) {
                                val point =
                                    if (jitterEnabled) {
                                        staticSpoofUseCase.getJitteredLocation(LatLng(staticLat, staticLng), true, jitterIntensity * 0.5f)
                                    } else {
                                        LatLng(staticLat, staticLng)
                                    }
                                mockLocationProvider.setMockLocation(
                                    latitude = point.latitude,
                                    longitude = point.longitude,
                                    altitude = currentAltitudeMeters,
                                    bearing = _currentHeading.value,
                                    speed = 0f,
                                )
                                spoofLocationSource.pushSpoofedLocation(
                                    point.latitude,
                                    point.longitude,
                                    _currentHeading.value,
                                    0f,
                                    altitude = currentAltitudeMeters,
                                )
                                _currentLocation.value = point
                                subtitleOverride = "Paused"
                            } else {
                                val tickResult = transitSimulationUseCase.tick(deltaMs)
                                if (tickResult != null) {
                                    currentAltitudeMeters = tickResult.playbackState.currentAltitudeMeters
                                    val pos =
                                        if (jitterEnabled &&
                                            !tickResult.playbackState.isDwellingAtStop &&
                                            !tickResult.playbackState.isWaitingForDeparture
                                        ) {
                                            val microRadius = (jitterIntensity * 0.2f).coerceAtMost(0.3f)
                                            staticSpoofUseCase.getJitteredLocation(tickResult.position, true, microRadius)
                                        } else if (jitterEnabled && tickResult.playbackState.isWaitingForDeparture) {
                                            staticSpoofUseCase.getJitteredLocation(tickResult.position, true, 0.4f)
                                        } else {
                                            tickResult.position
                                        }
                                    val smoothedBearing =
                                        if (tickResult.playbackState.isDwellingAtStop) {
                                            _currentHeading.value
                                        } else {
                                            lerpBearing(_currentHeading.value, tickResult.bearing, 0.35f)
                                        }
                                    val transitAcc =
                                        if (realisticAccuracy) {
                                            sampleAccuracy(
                                                isSubwayUnderground =
                                                    tickResult.playbackState.currentLegMode == TransitLegMode.SUBWAY &&
                                                        tickResult.playbackState.verticalOffsetMeters < -2.0,
                                            )
                                        } else {
                                            1.5f
                                        }
                                    mockLocationProvider.setMockLocation(
                                        latitude = pos.latitude,
                                        longitude = pos.longitude,
                                        accuracy = transitAcc,
                                        altitude = currentAltitudeMeters,
                                        bearing = smoothedBearing,
                                        speed = tickResult.speedMps,
                                    )
                                    spoofLocationSource.pushSpoofedLocation(
                                        pos.latitude,
                                        pos.longitude,
                                        smoothedBearing,
                                        tickResult.speedMps,
                                        altitude = currentAltitudeMeters,
                                    )
                                    _currentLocation.value = pos
                                    recordTrackPoint(pos)
                                    _currentHeading.value = smoothedBearing
                                    staticLat = tickResult.position.latitude
                                    staticLng = tickResult.position.longitude
                                    _totalDistanceTraveled.value = tickResult.totalDistanceTraveled
                                    _remainingDistance.value = tickResult.remainingDistance
                                    _transitState.value = tickResult.playbackState
                                    subtitleOverride = formatTransitNotification(tickResult.playbackState)

                                    if (nowMs - lastSchedulePollRealTime >= 30_000L) {
                                        val pollTarget = transitSimulationUseCase.currentWaitPollingTarget()
                                        if (pollTarget != null) {
                                            lastSchedulePollRealTime = nowMs
                                            scope.launch(Dispatchers.IO) {
                                                val update =
                                                    transitRepo.getLegLiveDepartureUpdate(
                                                        tripId = pollTarget.tripId,
                                                        stopId = pollTarget.stopIdOrCode,
                                                        lineShortName = pollTarget.lineShortName,
                                                    )
                                                if (update != null) {
                                                    transitSimulationUseCase.applyScheduleUpdate(
                                                        legIndex = pollTarget.legIndex,
                                                        updatedDepartureEpochSec = update.first,
                                                        delayMinutes = update.second,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (tickResult.arrived) {
                                        val nextDestIdx = activeRoutineIndex + 1
                                        if (activeRoutineStops.isNotEmpty() && nextDestIdx + 1 < activeRoutineStops.size) {
                                            val dwellSec = activeRoutineStops[nextDestIdx].dwellSeconds.coerceAtLeast(3)
                                            spoofMode = SpoofMode.DIRECTIONS
                                            routineDwellRemainingMs = dwellSec * 1000L
                                            routineTransitioning = false
                                        } else if (loopRoute) {
                                            transitSimulationUseCase.reverseAndRestart()
                                        } else {
                                            activeRoutineStops = emptyList()
                                            transitionToArrivalStaticHold(tickResult.position)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    updateNotification(staticLat, staticLng, subtitleOverride)

                    val delayMs =
                        when (spoofMode) {
                            SpoofMode.STATIC -> configuredIntervalMs.coerceIn(250L, 5000L)
                            SpoofMode.DIRECTIONS, SpoofMode.TRANSIT, SpoofMode.JOYSTICK ->
                                (configuredIntervalMs / 2L).coerceIn(200L, 400L)
                        }
                    delay(delayMs)
                }
            }
    }

    private fun showFloatingJoystick() {
        if (floatingJoystickWindow == null) {
            floatingJoystickWindow =
                FloatingJoystickWindow(
                    context = applicationContext,
                    onJoystickInput = { angle, mag ->
                        joyAngle = angle
                        joyMagnitude = mag
                    },
                    onStopRequested = {
                        stopSpoofing()
                    },
                )
        }
        floatingJoystickWindow?.show()
    }

    private suspend fun startRoutineSegment(legIndex: Int) {
        if (legIndex + 1 >= activeRoutineStops.size) return
        val fromStop = activeRoutineStops[legIndex]
        val toStop = activeRoutineStops[legIndex + 1]
        val fromLatLng = LatLng(fromStop.latitude, fromStop.longitude)
        val toLatLng = LatLng(toStop.latitude, toStop.longitude)

        if (toStop.transportMode == "TRANSIT") {
            val transitRoutes = runCatching { transitRepo.getTransitRoutes(fromLatLng, toLatLng) }.getOrDefault(emptyList())
            val itinerary = transitRoutes.firstOrNull()
            if (itinerary != null) {
                logHistoryEnd()
                activeRoutineIndex = legIndex
                routineDwellRemainingMs = 0L
                routineTransitioning = false
                spoofMode = SpoofMode.TRANSIT
                transitMultiplier = 1f
                loopRoute = false
                staticLat = fromStop.latitude
                staticLng = fromStop.longitude
                destLat = toStop.latitude
                destLng = toStop.longitude
                activeLabel = "${toStop.name} (Leg ${legIndex + 1}/${activeRoutineStops.size - 1})"
                transitSimulationUseCase.initialize(
                    selectedItinerary = itinerary,
                    multiplier = 1f,
                    mode = TransitTimingMode.WAIT_FOR_SCHEDULE,
                    defaultAltitudeMeters = currentAltitudeMeters,
                )
                _remainingDistance.value = transitSimulationUseCase.remainingDistance
                startSpoofingTicker()
                return
            }
        }

        val mode =
            TransportMode.entries.firstOrNull { it.name == toStop.transportMode }
                ?: TransportMode.WALK
        val legSpeed = (toStop.speedKmh / 3.6f).coerceAtLeast(0.8f)
        val stopAndGo = runCatching { prefsDataStore.stopAndGoEnabled.first() }.getOrDefault(false)
        try {
            speedSimulationUseCase.initialize(
                origin = fromLatLng,
                destination = toLatLng,
                transportMode = mode,
                stopAndGoEnabled = stopAndGo,
            )
            logHistoryEnd()
            activeRoutineIndex = legIndex
            routineDwellRemainingMs = 0L
            routineTransitioning = false
            spoofMode = SpoofMode.DIRECTIONS
            staticLat = fromStop.latitude
            staticLng = fromStop.longitude
            destLat = toStop.latitude
            destLng = toStop.longitude
            speedMps = legSpeed
            activeLabel = "${toStop.name} (Leg ${legIndex + 1}/${activeRoutineStops.size - 1})"
            transportMode = mode
            _remainingDistance.value = speedSimulationUseCase.remainingDistance
            startSpoofingTicker()
        } catch (e: Exception) {
            _serviceError.value = e.message ?: "Failed to load routine segment"
            if (!_isActive.value) {
                stopSpoofing(clearError = false)
            }
        }
    }

    private fun recordTrackPoint(point: LatLng) {
        val last = trackPoints.lastOrNull()
        if (last == null || SpeedSimulationUseCase.distanceBetween(last, point) >= 5.0) {
            if (trackPoints.size >= 2500) {
                trackPoints.removeAt(0)
            }
            trackPoints.add(point)
            _recordedTrack.value = trackPoints.toList()
        }
    }

    private fun transitionToArrivalStaticHold(arrivalPos: LatLng) {
        logHistoryEnd()
        _lastArrivedMode.value = spoofMode
        staticLat = arrivalPos.latitude
        staticLng = arrivalPos.longitude
        spoofMode = SpoofMode.STATIC
        _currentMode.value = SpoofMode.STATIC
        _transitState.value = null
        _remainingDistance.value = 0.0
        _currentHeading.value = 0f
        _currentLocation.value = arrivalPos
        _isPaused.value = false
        _hasReachedDestination.value = true
        _isAwaitingKeepSpoofing.value = true
        lastNotifText = ""
        mockLocationProvider.setMockLocation(
            latitude = arrivalPos.latitude,
            longitude = arrivalPos.longitude,
            bearing = 0f,
            speed = 0f,
            accuracy = 2.0f,
        )
        spoofLocationSource.pushSpoofedLocation(arrivalPos.latitude, arrivalPos.longitude, 0f, 0f)
        logHistoryStart()
        updateNotification(arrivalPos.latitude, arrivalPos.longitude, force = true)
        postKeepSpoofingNotification(arrivalPos.latitude, arrivalPos.longitude)
    }

    private fun stopSpoofing(clearError: Boolean = true) {
        logHistoryEnd()
        cancelArrivalNotification()
        cancelLowBatteryAlert()
        releaseWakeLock()
        scope.launch(Dispatchers.IO) {
            runCatching { prefsDataStore.clearActiveSnapshot() }
        }
        floatingJoystickWindow?.dismiss()
        floatingJoystickWindow = null
        initJob?.cancel()
        initJob = null
        tickerJob?.cancel()
        tickerJob = null
        _isActive.value = false
        _isPaused.value = false
        _isAwaitingKeepSpoofing.value = false
        _hasReachedDestination.value = false
        _lastArrivedMode.value = null
        activeRoutineStops = emptyList()
        routineDwellRemainingMs = 0L
        _currentMode.value = null
        _currentLocation.value = null
        _elapsedSeconds.value = 0L
        _totalDistanceTraveled.value = 0.0
        _remainingDistance.value = 0.0
        _currentHeading.value = 0f
        _transitState.value = null
        if (clearError) {
            _serviceError.value = null
        }
        spoofLocationSource.exitSpoofMode()
        mockLocationProvider.removeTestProvider()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        logHistoryEnd()
        releaseWakeLock()
        floatingJoystickWindow?.dismiss()
        floatingJoystickWindow = null
        initJob?.cancel()
        tickerJob?.cancel()
        scope.cancel()
        mockLocationProvider.removeTestProvider()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "Location Spoofing",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows when location spoofing is active"
                setSound(null, null)
                enableVibration(false)
            }
        val arrivalChannel =
            NotificationChannel(
                ARRIVAL_CHANNEL_ID,
                "Destination Arrival Prompts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Asks whether to keep spoofing when you arrive at a destination"
            }
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(arrivalChannel)
    }

    private fun mainActivityPendingIntent(changeDestination: Boolean = false): PendingIntent {
        val intent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (changeDestination) {
                    putExtra(EXTRA_CHANGE_DESTINATION, true)
                }
            }
        return PendingIntent.getActivity(
            this,
            if (changeDestination) 11 else 10,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun postKeepSpoofingNotification(
        lat: Double,
        lng: Double,
    ) {
        val yesIntent =
            Intent(this, MockLocationService::class.java).apply {
                action = ACTION_CONFIRM_KEEP_SPOOFING
            }
        val yesPendingIntent =
            PendingIntent.getService(
                this,
                2,
                yesIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val stopIntent =
            Intent(this, MockLocationService::class.java).apply {
                action = ACTION_STOP
            }
        val stopPendingIntent =
            PendingIntent.getService(
                this,
                3,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val changeDestPendingIntent = mainActivityPendingIntent(changeDestination = true)
        val placeText = activeLabel.takeIf { it.isNotBlank() } ?: formatCoordinate(lat, lng)

        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, ARRIVAL_CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        val notification =
            builder
                .setContentTitle("Keep Spoofing?")
                .setContentText("Arrived at $placeText. Yes to stay or change destination; No to turn off.")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(changeDestPendingIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_STATUS)
                .addAction(
                    Notification.Action.Builder(
                        null,
                        "Yes, Keep",
                        yesPendingIntent,
                    ).build(),
                )
                .addAction(
                    Notification.Action.Builder(
                        null,
                        "Change Dest",
                        changeDestPendingIntent,
                    ).build(),
                )
                .addAction(
                    Notification.Action.Builder(
                        null,
                        "No, Stop",
                        stopPendingIntent,
                    ).build(),
                )
                .build()
                .apply {
                    flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
                }

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ARRIVAL_NOTIFICATION_ID, notification)
    }

    private fun cancelArrivalNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ARRIVAL_NOTIFICATION_ID)
    }

    private fun buildNotification(
        lat: Double,
        lng: Double,
        subtitleOverride: String? = null,
    ): Notification {
        val stopIntent =
            Intent(this, MockLocationService::class.java).apply {
                action = ACTION_STOP
            }
        val stopPendingIntent =
            PendingIntent.getService(
                this,
                0,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val pauseIntent =
            Intent(this, MockLocationService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
        val pausePendingIntent =
            PendingIntent.getService(
                this,
                1,
                pauseIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val modeText =
            when (spoofMode) {
                SpoofMode.STATIC -> "Static"
                SpoofMode.DIRECTIONS -> "Directions"
                SpoofMode.TRANSIT -> "Transit"
                SpoofMode.JOYSTICK -> "Joystick"
            }

        val detailText =
            subtitleOverride
                ?: activeLabel.takeIf { it.isNotBlank() }
                ?: formatCoordinate(lat, lng)

        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        builder
            .setContentTitle(
                when {
                    _isAwaitingKeepSpoofing.value -> "Keep Spoofing?"
                    _hasReachedDestination.value -> "Holding Destination • Static"
                    _isPaused.value -> "Location Spoofing Paused"
                    else -> "Location Spoofing Active"
                },
            )
            .setContentText("$modeText • $detailText")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(mainActivityPendingIntent(changeDestination = _hasReachedDestination.value))
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)

        if (_isAwaitingKeepSpoofing.value) {
            val yesIntent =
                Intent(this, MockLocationService::class.java).apply {
                    action = ACTION_CONFIRM_KEEP_SPOOFING
                }
            val yesPendingIntent =
                PendingIntent.getService(
                    this,
                    4,
                    yesIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    "Yes, Keep",
                    yesPendingIntent,
                ).build(),
            )
        }

        if (_hasReachedDestination.value && spoofMode == SpoofMode.STATIC) {
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    "Change Dest",
                    mainActivityPendingIntent(changeDestination = true),
                ).build(),
            )
        }

        val transitPlayback = _transitState.value
        if (spoofMode == SpoofMode.TRANSIT && transitPlayback?.isAwaitingBoardTap == true) {
            val boardIntent =
                Intent(this, MockLocationService::class.java).apply {
                    action = ACTION_BOARD_TRANSIT_VEHICLE
                }
            val boardPendingIntent =
                PendingIntent.getService(
                    this,
                    5,
                    boardIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    if (transitPlayback.isHoldingAtOrigin) {
                        "Leave Now"
                    } else {
                        "Start ${transitPlayback.currentLegMode.label}"
                    },
                    boardPendingIntent,
                ).build(),
            )
        }

        if (spoofMode != SpoofMode.STATIC) {
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    if (_isPaused.value) "Resume" else "Pause",
                    pausePendingIntent,
                ).build(),
            )
        }

        return builder
            .addAction(
                Notification.Action.Builder(
                    null,
                    if (_hasReachedDestination.value) "No, Stop" else "Stop",
                    stopPendingIntent,
                ).build(),
            )
            .build()
    }

    private fun updateNotification(
        lat: Double,
        lng: Double,
        subtitleOverride: String? = null,
        force: Boolean = false,
    ) {
        val text = subtitleOverride ?: activeLabel.ifBlank { formatCoordinate(lat, lng) }
        val pauseKey = "${_isPaused.value}|$text"
        if (!force && pauseKey == lastNotifText) return
        lastNotifText = pauseKey
        val notification = buildNotification(lat, lng, subtitleOverride)
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun formatTransitNotification(state: TransitPlaybackState): String {
        if (state.stairPhase != StairPhase.NONE) {
            val offsetTag =
                String.format("%+.1fm", state.verticalOffsetMeters)
            return listOfNotNull(
                "${state.stairPhase.label} ($offsetTag)",
                state.nextStopName,
            ).joinToString(" • ")
        }
        val legDesc =
            if (state.currentLegMode == TransitLegMode.WALK) {
                "Walking"
            } else {
                listOfNotNull(state.currentLegMode.label, state.currentLine).joinToString(" ")
            }
        if (state.isHoldingAtOrigin) {
            val waitSec = state.waitRemainingSeconds
            val waitStr = if (waitSec >= 60L) "${waitSec / 60L}m ${waitSec % 60L}s" else "${waitSec}s"
            return "Holding at Origin • Leave in $waitStr"
        }
        if (state.isWaitingForDeparture) {
            val stopPart = state.nextStopName ?: "Stop / Terminal"
            if (state.waitRemainingSeconds <= 0L) {
                return "Waiting for $legDesc • $stopPart (Tap Start ${state.currentLegMode.label})"
            }
            val waitSec = state.waitRemainingSeconds
            val waitStr =
                if (waitSec >= 60L) {
                    "${waitSec / 60L}m ${waitSec % 60L}s"
                } else {
                    "${waitSec}s"
                }
            val delayTag =
                state.delayMinutes?.let { d ->
                    if (d > 0) " (+${d}m)" else ""
                }.orEmpty()
            return "Waiting at $stopPart • $legDesc in $waitStr$delayTag"
        }
        val status = if (state.isDwellingAtStop) "Boarding / Stop" else state.nextStopName
        return listOfNotNull(legDesc, status).joinToString(" • ")
    }

    private fun persistSnapshot() {
        val snap =
            ActiveSpoofSnapshot(
                mode = spoofMode.name,
                latitude = staticLat,
                longitude = staticLng,
                destLatitude = destLat.takeIf { spoofMode == SpoofMode.DIRECTIONS && it != 0.0 },
                destLongitude = destLng.takeIf { spoofMode == SpoofMode.DIRECTIONS && it != 0.0 },
                label = activeLabel,
                speedMps = speedMps,
                transportMode = transportMode.name,
            )
        scope.launch(Dispatchers.IO) {
            runCatching { prefsDataStore.saveActiveSnapshot(snap) }
        }
    }

    private fun postLowBatteryAlert(percent: Int) {
        val stopIntent = Intent(this, MockLocationService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent =
            PendingIntent.getService(this, 6, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, ARRIVAL_CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
        val notif =
            builder
                .setContentTitle("Low Battery ($percent%)")
                .setContentText("Plug in your phone or tap Stop so real location doesn't leak if battery dies.")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(Notification.Action.Builder(null, "Stop Spoofing", stopPendingIntent).build())
                .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(LOW_BATTERY_NOTIFICATION_ID, notif)
    }

    private fun cancelLowBatteryAlert() {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(LOW_BATTERY_NOTIFICATION_ID)
    }

    private fun sampleAccuracy(
        isIndoors: Boolean = false,
        isSubwayUnderground: Boolean = false,
    ): Float {
        return when {
            isSubwayUnderground -> Random.nextDouble(32.0, 56.0).toFloat()
            isIndoors -> Random.nextDouble(9.5, 21.0).toFloat()
            else -> Random.nextDouble(2.8, 6.8).toFloat()
        }
    }

    private fun lerpBearing(
        fromDeg: Float,
        toDeg: Float,
        alpha: Float,
    ): Float {
        val diff = ((toDeg - fromDeg + 540f) % 360f) - 180f
        return MockLocationProvider.normalizeBearing(fromDeg + diff * alpha)
    }

    private fun formatCoordinate(
        lat: Double,
        lng: Double,
    ): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lngDir = if (lng >= 0) "E" else "W"
        return String.format("%.4f°%s, %.4f°%s", Math.abs(lat), latDir, Math.abs(lng), lngDir)
    }

    private fun logHistoryStart() {
        scope.launch {
            historySessionId =
                historyRepo.startSession(
                    mode = spoofMode.name,
                    lat = staticLat,
                    lng = staticLng,
                    name = activeLabel.takeIf { it.isNotBlank() },
                )
        }
    }

    private fun logHistoryEnd() {
        if (historySessionId <= 0) return
        val id = historySessionId
        historySessionId = -1
        val distance =
            if (spoofMode == SpoofMode.JOYSTICK ||
                spoofMode == SpoofMode.DIRECTIONS ||
                spoofMode == SpoofMode.TRANSIT
            ) {
                _totalDistanceTraveled.value.toFloat()
            } else {
                null
            }
        scope.launch {
            historyRepo.endSession(id, distance)
        }
    }

    companion object {
        private const val CHANNEL_ID = "spoofing_channel"
        private const val ARRIVAL_CHANNEL_ID = "arrival_prompt_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ARRIVAL_NOTIFICATION_ID = 1002
        private const val LOW_BATTERY_NOTIFICATION_ID = 1003
        private const val METERS_PER_DEGREE_LAT = 1.0 / 111_320.0

        const val ACTION_SET_STATIC = "com.spooferpro.action.SET_STATIC"
        const val ACTION_START_JOYSTICK = "com.spooferpro.action.START_JOYSTICK"
        const val ACTION_UPDATE_JOYSTICK = "com.spooferpro.action.UPDATE_JOYSTICK"
        const val ACTION_SET_FLOATING_OVERLAY = "com.spooferpro.action.SET_FLOATING_OVERLAY"
        const val ACTION_START_MOVEMENT = "com.spooferpro.action.START_MOVEMENT"
        const val ACTION_UPDATE_MOVEMENT_SPEED = "com.spooferpro.action.UPDATE_MOVEMENT_SPEED"
        const val ACTION_START_TRANSIT = "com.spooferpro.action.START_TRANSIT"
        const val ACTION_UPDATE_TRANSIT_SPEED = "com.spooferpro.action.UPDATE_TRANSIT_SPEED"
        const val ACTION_UPDATE_TRANSIT_TIMING_MODE = "com.spooferpro.action.UPDATE_TRANSIT_TIMING_MODE"
        const val ACTION_BOARD_TRANSIT_VEHICLE = "com.spooferpro.action.BOARD_TRANSIT_VEHICLE"
        const val ACTION_TOGGLE_PAUSE = "com.spooferpro.action.TOGGLE_PAUSE"
        const val ACTION_CONFIRM_KEEP_SPOOFING = "com.spooferpro.action.CONFIRM_KEEP_SPOOFING"
        const val ACTION_START_CUSTOM_POLYLINE = "com.spooferpro.action.START_CUSTOM_POLYLINE"
        const val ACTION_START_ROUTINE = "com.spooferpro.action.START_ROUTINE"
        const val ACTION_STOP = "com.spooferpro.action.STOP"

        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_DEST_LATITUDE = "dest_latitude"
        const val EXTRA_DEST_LONGITUDE = "dest_longitude"
        const val EXTRA_SPEED = "speed"
        const val EXTRA_ANGLE = "angle"
        const val EXTRA_MAGNITUDE = "magnitude"
        const val EXTRA_LABEL = "label"
        const val EXTRA_TRANSPORT_MODE = "transport_mode"
        const val EXTRA_MULTIPLIER = "multiplier"
        const val EXTRA_TIMING_MODE = "timing_mode"
        const val EXTRA_LOOP_ROUTE = "loop_route"
        const val EXTRA_FLOATING_OVERLAY = "floating_overlay"
        const val EXTRA_CHANGE_DESTINATION = "change_destination"
        const val EXTRA_ROUTINE_ID = "routine_id"

        val recordedTrack: StateFlow<List<LatLng>>
            get() = _recordedTrack.asStateFlow()
        private val _recordedTrack = MutableStateFlow<List<LatLng>>(emptyList())

        val isActive: StateFlow<Boolean>
            get() = _isActive.asStateFlow()
        private val _isActive = MutableStateFlow(false)

        val isPaused: StateFlow<Boolean>
            get() = _isPaused.asStateFlow()
        private val _isPaused = MutableStateFlow(false)

        val isAwaitingKeepSpoofing: StateFlow<Boolean>
            get() = _isAwaitingKeepSpoofing.asStateFlow()
        private val _isAwaitingKeepSpoofing = MutableStateFlow(false)

        val hasReachedDestination: StateFlow<Boolean>
            get() = _hasReachedDestination.asStateFlow()
        private val _hasReachedDestination = MutableStateFlow(false)

        val lastArrivedMode: StateFlow<SpoofMode?>
            get() = _lastArrivedMode.asStateFlow()
        private val _lastArrivedMode = MutableStateFlow<SpoofMode?>(null)

        val currentLocation: StateFlow<LatLng?>
            get() = _currentLocation.asStateFlow()
        private val _currentLocation = MutableStateFlow<LatLng?>(null)

        val currentMode: StateFlow<SpoofMode?>
            get() = _currentMode.asStateFlow()
        private val _currentMode = MutableStateFlow<SpoofMode?>(null)

        val elapsedSeconds: StateFlow<Long>
            get() = _elapsedSeconds.asStateFlow()
        private val _elapsedSeconds = MutableStateFlow(0L)

        val totalDistanceTraveled: StateFlow<Double>
            get() = _totalDistanceTraveled.asStateFlow()
        private val _totalDistanceTraveled = MutableStateFlow(0.0)

        val remainingDistance: StateFlow<Double>
            get() = _remainingDistance.asStateFlow()
        private val _remainingDistance = MutableStateFlow(0.0)

        val currentHeading: StateFlow<Float>
            get() = _currentHeading.asStateFlow()
        private val _currentHeading = MutableStateFlow(0f)

        val transitState: StateFlow<TransitPlaybackState?>
            get() = _transitState.asStateFlow()
        private val _transitState = MutableStateFlow<TransitPlaybackState?>(null)

        val serviceError: StateFlow<String?>
            get() = _serviceError.asStateFlow()
        private val _serviceError = MutableStateFlow<String?>(null)
    }
}
