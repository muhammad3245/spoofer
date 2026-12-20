package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.RouteInfo
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransportMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Singleton
class SpeedSimulationUseCase
    @Inject
    constructor(
        private val directionsRepo: DirectionsRepository,
    ) {
        private var polylinePoints: List<LatLng> = emptyList()
        private var elevations: List<Double> = emptyList()
        private var activeTransportMode: TransportMode = TransportMode.CAR
        private var currentSegmentIndex = 0
        private var progressAlongSegment = 0.0
        private var lastBearing = 0f
        private var stopAndGoActive = false
        private var adaptiveRoadSpeed = true
        private var pauseRemainingMs = 0L
        private var pausedAtVertex = mutableSetOf<Int>()
        private var intersectionVertices = emptySet<Int>()
        private var turnDegreesByVertex: Map<Int, Float> = emptyMap()
        private var smoothedSpeedScale = 0.35
        private var rampElapsedMs = 0L
        private var rampFromScale = 0.35
        private var rampTargetScale = 1.0
        private var straightCruiseMeters = 0.0
        private var pauseIsRedLight = false
        private var stepPhaseAccumRad = 0.0
        private var walkWavePhaseRad = 0.0
        private var distSinceOrganicPause = 0.0
        private var nextOrganicPauseThreshold = 220.0
        var totalDistanceTraveled = 0.0
            private set

        val totalDistance: Double get() =
            if (polylinePoints.size < 2) {
                0.0
            } else {
                var d = 0.0
                for (i in 0 until polylinePoints.lastIndex) {
                    d += distanceBetween(polylinePoints[i], polylinePoints[i + 1])
                }
                d
            }

        val remainingDistance: Double get() = (totalDistance - totalDistanceTraveled).coerceAtLeast(0.0)

        suspend fun initialize(
            origin: LatLng,
            destination: LatLng,
            transportMode: TransportMode = TransportMode.CAR,
            stopAndGoEnabled: Boolean = false,
            adaptiveRoadSpeedEnabled: Boolean = true,
        ): RouteInfo {
            val route = directionsRepo.getRoute(origin, destination, transportMode)
            activeTransportMode = transportMode
            initializePolyline(route.polyline, stopAndGoEnabled, route.elevations, adaptiveRoadSpeedEnabled)
            return route
        }

        @Synchronized
        fun initializeCustomPolyline(
            polyline: List<LatLng>,
            stopAndGoEnabled: Boolean = false,
            customElevations: List<Double> = emptyList(),
            adaptiveRoadSpeedEnabled: Boolean = true,
        ) {
            activeTransportMode = TransportMode.WALK
            initializePolyline(polyline, stopAndGoEnabled, customElevations, adaptiveRoadSpeedEnabled)
        }

        @Synchronized
        private fun initializePolyline(
            polyline: List<LatLng>,
            stopAndGoEnabled: Boolean,
            routeElevations: List<Double>,
            adaptiveRoadSpeedEnabled: Boolean = true,
        ) {
            polylinePoints = polyline
            elevations = if (routeElevations.size == polyline.size) routeElevations else emptyList()
            currentSegmentIndex = 0
            progressAlongSegment = 0.0
            totalDistanceTraveled = 0.0
            stepPhaseAccumRad = 0.0
            walkWavePhaseRad = 0.0
            distSinceOrganicPause = 0.0
            straightCruiseMeters = 0.0
            nextOrganicPauseThreshold = kotlin.random.Random.nextDouble(180.0, 320.0)
            stopAndGoActive = stopAndGoEnabled
            adaptiveRoadSpeed = adaptiveRoadSpeedEnabled
            pauseRemainingMs = 0L
            pauseIsRedLight = false
            val initialScale = if (activeTransportMode == TransportMode.WALK) 0.55 else 0.30
            smoothedSpeedScale = initialScale
            rampFromScale = initialScale
            rampTargetScale = initialScale
            rampElapsedMs = 0L
            pausedAtVertex.clear()
            turnDegreesByVertex = detectTurns(polylinePoints)
            intersectionVertices = detectIntersections(polylinePoints, turnDegreesByVertex)
            lastBearing =
                if (polylinePoints.size >= 2) {
                    normalizeBearing(calculateBearing(polylinePoints[0], polylinePoints[1]))
                } else {
                    0f
                }
        }

        @Synchronized
        fun tick(
            distanceThisTickMeters: Float,
            deltaMs: Long = 500L,
        ): MovementResult? {
            if (currentSegmentIndex >= polylinePoints.lastIndex) return null
            val safeDistanceTick = if (distanceThisTickMeters.isFinite() && distanceThisTickMeters >= 0f) distanceThisTickMeters else 0f
            val safeDeltaMs = deltaMs.coerceAtLeast(1L)

            if (stopAndGoActive && pauseRemainingMs > 0L) {
                pauseRemainingMs = (pauseRemainingMs - safeDeltaMs).coerceAtLeast(0L)
                if (pauseRemainingMs == 0L) {
                    val resumeScale = if (activeTransportMode == TransportMode.WALK) 0.45 else 0.22
                    smoothedSpeedScale = resumeScale
                    rampFromScale = resumeScale
                    rampTargetScale = resumeScale
                    rampElapsedMs = 0L
                    straightCruiseMeters = 0.0
                }
                val pos = polylinePoints[currentSegmentIndex]
                val alt = sampleElevation(currentSegmentIndex, 0.0)
                return MovementResult(
                    position = pos,
                    bearing = lastBearing,
                    totalDistance = totalDistanceTraveled,
                    arrived = false,
                    isPausedAtIntersection = true,
                    isRedLightPause = pauseIsRedLight,
                    speedScale = 0f,
                    altitudeMeters = alt,
                    stairPhase = StairPhase.NONE,
                )
            }

            stepPhaseAccumRad += (safeDeltaMs / 1000.0) * 5.8
            walkWavePhaseRad += (safeDeltaMs / 1000.0) * 0.42
            val (slopeScale, activeStairPhase) = currentSlopeInfo()
            val targetMotionScale = computeTargetMotionScale(safeDistanceTick)
            smoothedSpeedScale =
                if (safeDistanceTick >= 80f) {
                    1.0
                } else if (adaptiveRoadSpeed) {
                    updateSCurveSpeedScale(targetMotionScale, safeDeltaMs)
                } else {
                    val rampRate =
                        if (targetMotionScale < smoothedSpeedScale) {
                            (safeDeltaMs / 1200.0).coerceIn(0.18, 0.75)
                        } else {
                            val accelTimeMs = if (activeTransportMode == TransportMode.WALK) 1600.0 else 3600.0
                            (safeDeltaMs / accelTimeMs).coerceIn(0.10, 0.50)
                        }
                    smoothedSpeedScale + (targetMotionScale - smoothedSpeedScale) * rampRate
                }
            val walkWave =
                if (activeTransportMode == TransportMode.WALK && safeDistanceTick < 80f) {
                    (1.0 + 0.09 * sin(walkWavePhaseRad) + 0.04 * sin(walkWavePhaseRad * 2.3)).coerceIn(0.86, 1.14)
                } else {
                    1.0
                }
            val maxScaleCap =
                if (adaptiveRoadSpeed && activeTransportMode == TransportMode.CAR) {
                    1.35
                } else {
                    1.14
                }
            val effectiveScale = (slopeScale * smoothedSpeedScale * walkWave).coerceIn(0.22, maxScaleCap)
            var remainingMeters = (safeDistanceTick.toDouble() * effectiveScale).coerceAtLeast(0.0)

            while (remainingMeters > 0 && currentSegmentIndex < polylinePoints.lastIndex) {
                val segStart = polylinePoints[currentSegmentIndex]
                val segEnd = polylinePoints[currentSegmentIndex + 1]
                val segLength = distanceBetween(segStart, segEnd)
                if (segLength < 0.05) {
                    currentSegmentIndex++
                    progressAlongSegment = 0.0
                    continue
                }
                val remainingInSeg = segLength - progressAlongSegment

                if (remainingMeters < remainingInSeg) {
                    progressAlongSegment += remainingMeters
                    totalDistanceTraveled += remainingMeters
                    distSinceOrganicPause += remainingMeters
                    straightCruiseMeters += remainingMeters
                    val fraction = (progressAlongSegment / segLength).coerceIn(0.0, 1.0)
                    val position = interpolate(segStart, segEnd, fraction)
                    val segBearing = calculateBearing(segStart, segEnd)
                    lastBearing = easeBearing(lastBearing, segBearing)
                    if (stopAndGoActive &&
                        activeTransportMode == TransportMode.WALK &&
                        safeDistanceTick < 80f &&
                        distSinceOrganicPause >= nextOrganicPauseThreshold
                    ) {
                        distSinceOrganicPause = 0.0
                        nextOrganicPauseThreshold = kotlin.random.Random.nextDouble(180.0, 320.0)
                        pauseIsRedLight = false
                        pauseRemainingMs = kotlin.random.Random.nextLong(3_200L, 6_500L)
                    }
                    val cadencedAlt = sampleElevationWithCadence(currentSegmentIndex, fraction, activeStairPhase)
                    return MovementResult(
                        position = position,
                        bearing = lastBearing,
                        totalDistance = totalDistanceTraveled,
                        arrived = false,
                        speedScale = effectiveScale.toFloat(),
                        altitudeMeters = cadencedAlt,
                        stairPhase = activeStairPhase,
                    )
                } else {
                    remainingMeters -= remainingInSeg
                    totalDistanceTraveled += remainingInSeg
                    distSinceOrganicPause += remainingInSeg
                    straightCruiseMeters += remainingInSeg
                    lastBearing = easeBearing(lastBearing, calculateBearing(segStart, segEnd))
                    currentSegmentIndex++
                    progressAlongSegment = 0.0
                    turnDegreesByVertex[currentSegmentIndex]?.let { turnDeg ->
                        // Carry corner momentum loss right through the apex
                        val cornerFloor = cornerFactorForTurn(turnDeg)
                        smoothedSpeedScale = smoothedSpeedScale.coerceAtMost(cornerFloor)
                        rampFromScale = smoothedSpeedScale
                        rampTargetScale = smoothedSpeedScale
                        rampElapsedMs = 0L
                        if (turnDeg >= 25f) {
                            straightCruiseMeters = 0.0
                        }
                    }
                    if (stopAndGoActive &&
                        currentSegmentIndex < polylinePoints.lastIndex &&
                        intersectionVertices.contains(currentSegmentIndex) &&
                        pausedAtVertex.add(currentSegmentIndex)
                    ) {
                        val turnDeg = turnDegreesByVertex[currentSegmentIndex] ?: 45f
                        val isTrafficLight =
                            activeTransportMode != TransportMode.WALK &&
                                turnDeg >= 65f &&
                                kotlin.random.Random.nextFloat() < 0.42f
                        pauseIsRedLight = isTrafficLight
                        pauseRemainingMs =
                            when {
                                isTrafficLight -> kotlin.random.Random.nextLong(7_500L, 14_000L)
                                activeTransportMode == TransportMode.WALK -> kotlin.random.Random.nextLong(2_200L, 4_800L)
                                else -> kotlin.random.Random.nextLong(2_200L, 5_200L)
                            }
                        return MovementResult(
                            position = polylinePoints[currentSegmentIndex],
                            bearing = lastBearing,
                            totalDistance = totalDistanceTraveled,
                            arrived = false,
                            isPausedAtIntersection = true,
                            isRedLightPause = pauseIsRedLight,
                            speedScale = 0f,
                            altitudeMeters = sampleElevation(currentSegmentIndex, 0.0),
                            stairPhase = StairPhase.NONE,
                        )
                    }
                }
            }

            return MovementResult(
                position = polylinePoints.last(),
                bearing = lastBearing,
                totalDistance = totalDistanceTraveled,
                arrived = true,
                altitudeMeters = sampleElevation(polylinePoints.lastIndex, 0.0),
                stairPhase = StairPhase.NONE,
            )
        }

        @Synchronized
        fun reverseAndRestart() {
            if (polylinePoints.size < 2) return
            polylinePoints = polylinePoints.reversed()
            if (elevations.size == polylinePoints.size) {
                elevations = elevations.reversed()
            }
            currentSegmentIndex = 0
            progressAlongSegment = 0.0
            pauseRemainingMs = 0L
            pauseIsRedLight = false
            val initialScale = if (activeTransportMode == TransportMode.WALK) 0.55 else 0.30
            smoothedSpeedScale = initialScale
            rampFromScale = initialScale
            rampTargetScale = initialScale
            rampElapsedMs = 0L
            straightCruiseMeters = 0.0
            pausedAtVertex.clear()
            turnDegreesByVertex = detectTurns(polylinePoints)
            intersectionVertices = detectIntersections(polylinePoints, turnDegreesByVertex)
            lastBearing = normalizeBearing(calculateBearing(polylinePoints[0], polylinePoints[1]))
        }

        private fun updateSCurveSpeedScale(
            targetMotionScale: Double,
            deltaMs: Long,
        ): Double {
            if (kotlin.math.abs(targetMotionScale - rampTargetScale) > 0.04) {
                rampFromScale = smoothedSpeedScale
                rampTargetScale = targetMotionScale
                rampElapsedMs = 0L
            }
            val durationMs =
                if (rampTargetScale < rampFromScale) {
                    1500.0
                } else {
                    when (activeTransportMode) {
                        TransportMode.WALK -> 1800.0
                        TransportMode.BIKE -> 2800.0
                        TransportMode.CAR -> 4200.0
                    }
                }
            rampElapsedMs = (rampElapsedMs + deltaMs).coerceAtMost(durationMs.toLong())
            val t = (rampElapsedMs / durationMs).coerceIn(0.0, 1.0)
            // Quintic S-curve (6t^5 - 15t^4 + 10t^3): zero jerk at launch & arrival
            val sCurve = t * t * t * (t * (t * 6.0 - 15.0) + 10.0)
            return rampFromScale + (rampTargetScale - rampFromScale) * sCurve
        }

        private fun straightRunAheadMeters(): Double {
            if (currentSegmentIndex >= polylinePoints.lastIndex) return 0.0
            var dist =
                distanceBetween(polylinePoints[currentSegmentIndex], polylinePoints[currentSegmentIndex + 1]) - progressAlongSegment
            var vIdx = currentSegmentIndex + 1
            while (vIdx < polylinePoints.lastIndex && dist < 1200.0) {
                val turnDeg = turnDegreesByVertex[vIdx] ?: 0f
                if (turnDeg >= 25f) break
                dist += distanceBetween(polylinePoints[vIdx], polylinePoints[vIdx + 1])
                vIdx++
            }
            return dist.coerceAtLeast(0.0)
        }

        private fun computeTargetMotionScale(requestedTickMeters: Float): Double {
            if (requestedTickMeters >= 80f || currentSegmentIndex >= polylinePoints.lastIndex) return 1.0
            val lookAheadWindowM =
                when (activeTransportMode) {
                    TransportMode.CAR -> 40.0
                    TransportMode.BIKE -> 18.0
                    TransportMode.WALK -> 8.0
                }
            var distAhead =
                distanceBetween(polylinePoints[currentSegmentIndex], polylinePoints[currentSegmentIndex + 1]) - progressAlongSegment
            var vIdx = currentSegmentIndex + 1
            var targetScale =
                if (adaptiveRoadSpeed && activeTransportMode == TransportMode.CAR) {
                    val straightAhead = straightRunAheadMeters()
                    when {
                        straightAhead >= 450.0 && straightCruiseMeters >= 120.0 -> 1.30
                        straightAhead >= 320.0 -> 1.18
                        straightAhead <= 110.0 -> 0.90
                        else -> 1.0
                    }
                } else {
                    1.0
                }
            while (vIdx <= polylinePoints.lastIndex && distAhead <= lookAheadWindowM) {
                val proximity = (distAhead / lookAheadWindowM).coerceIn(0.0, 1.0)
                if (vIdx == polylinePoints.lastIndex) {
                    targetScale = minOf(targetScale, 0.35 + 0.65 * proximity)
                } else {
                    turnDegreesByVertex[vIdx]?.let { turnDeg ->
                        val floor = cornerFactorForTurn(turnDeg)
                        targetScale = minOf(targetScale, floor + (1.0 - floor) * proximity)
                    }
                }
                if (vIdx == polylinePoints.lastIndex) break
                distAhead += distanceBetween(polylinePoints[vIdx], polylinePoints[vIdx + 1])
                vIdx++
            }
            val maxCap = if (adaptiveRoadSpeed && activeTransportMode == TransportMode.CAR) 1.32 else 1.0
            return targetScale.coerceIn(0.32, maxCap)
        }

        private fun cornerFactorForTurn(turnDeg: Float): Double =
            when {
                turnDeg >= 72f ->
                    when (activeTransportMode) {
                        TransportMode.CAR -> 0.38
                        TransportMode.BIKE -> 0.55
                        TransportMode.WALK -> 0.72
                    }
                turnDeg >= 35f ->
                    when (activeTransportMode) {
                        TransportMode.CAR -> 0.65
                        TransportMode.BIKE -> 0.76
                        TransportMode.WALK -> 0.88
                    }
                else -> 1.0
            }

        private fun easeBearing(
            currentDeg: Float,
            targetDeg: Float,
        ): Float {
            val alpha =
                when (activeTransportMode) {
                    TransportMode.CAR -> 0.30f
                    TransportMode.BIKE -> 0.42f
                    TransportMode.WALK -> 0.60f
                }
            val diff = ((targetDeg - currentDeg + 540f) % 360f) - 180f
            return normalizeBearing(currentDeg + diff * alpha)
        }

        private fun detectTurns(points: List<LatLng>): Map<Int, Float> {
            if (points.size < 3) return emptyMap()
            val out = mutableMapOf<Int, Float>()
            for (i in 1 until points.lastIndex) {
                val b1 = calculateBearing(points[i - 1], points[i])
                val b2 = calculateBearing(points[i], points[i + 1])
                val turnDeg = kotlin.math.abs(((b2 - b1 + 540f) % 360f) - 180f)
                if (turnDeg >= 35f) {
                    out[i] = turnDeg
                }
            }
            return out
        }

        private fun detectIntersections(
            points: List<LatLng>,
            turns: Map<Int, Float>,
        ): Set<Int> {
            if (points.size < 3) return emptySet()
            val result = mutableSetOf<Int>()
            var distSinceLastStop = 0.0
            for (i in 1 until points.lastIndex) {
                distSinceLastStop += distanceBetween(points[i - 1], points[i])
                if (distSinceLastStop < 65.0) continue
                val turnDeg = turns[i] ?: 0f
                if (turnDeg >= 38f) {
                    result.add(i)
                    distSinceLastStop = 0.0
                }
            }
            return result
        }

        private fun currentSlopeInfo(): Pair<Double, StairPhase> {
            if (activeTransportMode != TransportMode.WALK ||
                elevations.size != polylinePoints.size ||
                currentSegmentIndex >= polylinePoints.lastIndex
            ) {
                return 1.0 to StairPhase.NONE
            }
            val segLen = distanceBetween(polylinePoints[currentSegmentIndex], polylinePoints[currentSegmentIndex + 1])
            if (segLen < 2.0) return 1.0 to StairPhase.NONE
            val elevDelta = elevations[currentSegmentIndex + 1] - elevations[currentSegmentIndex]
            val grade = elevDelta / segLen
            return when {
                grade >= 0.08 && elevDelta >= 1.0 -> 0.78 to StairPhase.ASCENDING
                grade <= -0.08 && elevDelta <= -1.0 -> 0.85 to StairPhase.DESCENDING
                else -> 1.0 to StairPhase.NONE
            }
        }

        private fun sampleElevation(
            index: Int,
            fraction: Double,
        ): Double {
            if (elevations.size != polylinePoints.size || elevations.isEmpty()) return DEFAULT_ALTITUDE_M
            val clampedIdx = index.coerceIn(0, elevations.lastIndex)
            val nextIdx = (clampedIdx + 1).coerceAtMost(elevations.lastIndex)
            return elevations[clampedIdx] + (elevations[nextIdx] - elevations[clampedIdx]) * fraction
        }

        private fun sampleElevationWithCadence(
            index: Int,
            fraction: Double,
            phase: StairPhase,
        ): Double {
            val base = sampleElevation(index, fraction)
            val bobAmp =
                when {
                    phase != StairPhase.NONE -> 0.07
                    activeTransportMode == TransportMode.WALK -> 0.025
                    else -> 0.0
                }
            return base + sin(stepPhaseAccumRad) * bobAmp
        }

        companion object {
            private const val EARTH_RADIUS = 6_371_000.0
            private const val DEFAULT_ALTITUDE_M = 350.0

            fun distanceBetween(
                a: LatLng,
                b: LatLng,
            ): Double {
                val dLat = Math.toRadians(b.latitude - a.latitude)
                val dLng = Math.toRadians(b.longitude - a.longitude)
                val sinLat = sin(dLat / 2)
                val sinLng = sin(dLng / 2)
                val aVal =
                    (
                        sinLat * sinLat + cos(Math.toRadians(a.latitude)) *
                            cos(Math.toRadians(b.latitude)) * sinLng * sinLng
                    ).coerceIn(0.0, 1.0)
                return EARTH_RADIUS * 2 * atan2(sqrt(aVal), sqrt(1.0 - aVal))
            }

            fun calculateBearing(
                from: LatLng,
                to: LatLng,
            ): Float {
                val fromLat = Math.toRadians(from.latitude)
                val toLat = Math.toRadians(to.latitude)
                val dLng = Math.toRadians(to.longitude - from.longitude)
                val x = sin(dLng) * cos(toLat)
                val y = cos(fromLat) * sin(toLat) - sin(fromLat) * cos(toLat) * cos(dLng)
                return normalizeBearing(Math.toDegrees(atan2(x, y)).toFloat())
            }

            private fun normalizeBearing(bearing: Float): Float {
                if (!bearing.isFinite()) return 0f
                val mod = bearing % 360f
                return if (mod < 0f) mod + 360f else mod
            }

            private fun interpolate(
                a: LatLng,
                b: LatLng,
                fraction: Double,
            ): LatLng {
                return LatLng(
                    a.latitude + (b.latitude - a.latitude) * fraction,
                    a.longitude + (b.longitude - a.longitude) * fraction,
                )
            }
        }
    }

data class MovementResult(
    val position: LatLng,
    val bearing: Float,
    val totalDistance: Double,
    val arrived: Boolean,
    val isPausedAtIntersection: Boolean = false,
    val isRedLightPause: Boolean = false,
    val speedScale: Float = 1f,
    val altitudeMeters: Double = 350.0,
    val stairPhase: StairPhase = StairPhase.NONE,
)
