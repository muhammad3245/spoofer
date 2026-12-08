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
        private var pauseRemainingMs = 0L
        private var pausedAtVertex = mutableSetOf<Int>()
        private var intersectionVertices = emptySet<Int>()
        private var stepPhaseAccumRad = 0.0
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
        ): RouteInfo {
            val route = directionsRepo.getRoute(origin, destination, transportMode)
            activeTransportMode = transportMode
            initializePolyline(route.polyline, stopAndGoEnabled, route.elevations)
            return route
        }

        fun initializeCustomPolyline(
            polyline: List<LatLng>,
            stopAndGoEnabled: Boolean = false,
            customElevations: List<Double> = emptyList(),
        ) {
            activeTransportMode = TransportMode.WALK
            initializePolyline(polyline, stopAndGoEnabled, customElevations)
        }

        private fun initializePolyline(
            polyline: List<LatLng>,
            stopAndGoEnabled: Boolean,
            routeElevations: List<Double>,
        ) {
            polylinePoints = polyline
            elevations = if (routeElevations.size == polyline.size) routeElevations else emptyList()
            currentSegmentIndex = 0
            progressAlongSegment = 0.0
            totalDistanceTraveled = 0.0
            stepPhaseAccumRad = 0.0
            stopAndGoActive = stopAndGoEnabled
            pauseRemainingMs = 0L
            pausedAtVertex.clear()
            intersectionVertices = detectIntersections(polylinePoints)
            lastBearing =
                if (polylinePoints.size >= 2) {
                    normalizeBearing(calculateBearing(polylinePoints[0], polylinePoints[1]))
                } else {
                    0f
                }
        }

        fun tick(
            distanceThisTickMeters: Float,
            deltaMs: Long = 500L,
        ): MovementResult? {
            if (currentSegmentIndex >= polylinePoints.lastIndex) return null

            if (stopAndGoActive && pauseRemainingMs > 0L) {
                pauseRemainingMs = (pauseRemainingMs - deltaMs).coerceAtLeast(0L)
                val pos = polylinePoints[currentSegmentIndex]
                val alt = sampleElevation(currentSegmentIndex, 0.0)
                return MovementResult(
                    position = pos,
                    bearing = lastBearing,
                    totalDistance = totalDistanceTraveled,
                    arrived = false,
                    isPausedAtIntersection = true,
                    altitudeMeters = alt,
                    stairPhase = StairPhase.NONE,
                )
            }

            stepPhaseAccumRad += (deltaMs / 1000.0) * 5.8
            val (slopeScale, activeStairPhase) = currentSlopeInfo()
            var remainingMeters = (distanceThisTickMeters.toDouble() * slopeScale).coerceAtLeast(0.0)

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
                    val fraction = (progressAlongSegment / segLength).coerceIn(0.0, 1.0)
                    val position = interpolate(segStart, segEnd, fraction)
                    lastBearing = normalizeBearing(calculateBearing(segStart, segEnd))
                    val cadencedAlt = sampleElevationWithCadence(currentSegmentIndex, fraction, activeStairPhase)
                    return MovementResult(
                        position = position,
                        bearing = lastBearing,
                        totalDistance = totalDistanceTraveled,
                        arrived = false,
                        altitudeMeters = cadencedAlt,
                        stairPhase = activeStairPhase,
                    )
                } else {
                    remainingMeters -= remainingInSeg
                    totalDistanceTraveled += remainingInSeg
                    lastBearing = normalizeBearing(calculateBearing(segStart, segEnd))
                    currentSegmentIndex++
                    progressAlongSegment = 0.0
                    if (stopAndGoActive &&
                        currentSegmentIndex < polylinePoints.lastIndex &&
                        intersectionVertices.contains(currentSegmentIndex) &&
                        pausedAtVertex.add(currentSegmentIndex)
                    ) {
                        pauseRemainingMs = kotlin.random.Random.nextLong(2200L, 4800L)
                        return MovementResult(
                            position = polylinePoints[currentSegmentIndex],
                            bearing = lastBearing,
                            totalDistance = totalDistanceTraveled,
                            arrived = false,
                            isPausedAtIntersection = true,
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

        fun reverseAndRestart() {
            if (polylinePoints.size < 2) return
            polylinePoints = polylinePoints.reversed()
            if (elevations.size == polylinePoints.size) {
                elevations = elevations.reversed()
            }
            currentSegmentIndex = 0
            progressAlongSegment = 0.0
            pauseRemainingMs = 0L
            pausedAtVertex.clear()
            intersectionVertices = detectIntersections(polylinePoints)
            lastBearing = normalizeBearing(calculateBearing(polylinePoints[0], polylinePoints[1]))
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

        private fun detectIntersections(points: List<LatLng>): Set<Int> {
            if (points.size < 3) return emptySet()
            val result = mutableSetOf<Int>()
            var distSinceLastStop = 0.0
            for (i in 1 until points.lastIndex) {
                distSinceLastStop += distanceBetween(points[i - 1], points[i])
                if (distSinceLastStop < 65.0) continue
                val b1 = calculateBearing(points[i - 1], points[i])
                val b2 = calculateBearing(points[i], points[i + 1])
                val turnDeg = kotlin.math.abs(((b2 - b1 + 540f) % 360f) - 180f)
                if (turnDeg >= 38f) {
                    result.add(i)
                    distSinceLastStop = 0.0
                }
            }
            return result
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
                    sinLat * sinLat + cos(Math.toRadians(a.latitude)) *
                        cos(Math.toRadians(b.latitude)) * sinLng * sinLng
                return EARTH_RADIUS * 2 * atan2(sqrt(aVal), sqrt(1 - aVal))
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
    val altitudeMeters: Double = 350.0,
    val stairPhase: StairPhase = StairPhase.NONE,
)
