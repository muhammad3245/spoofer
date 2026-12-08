package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLeg
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitPlaybackState
import javax.inject.Inject
import javax.inject.Singleton

data class TransitTickResult(
    val position: LatLng,
    val bearing: Float,
    val speedMps: Float,
    val totalDistanceTraveled: Double,
    val remainingDistance: Double,
    val arrived: Boolean,
    val playbackState: TransitPlaybackState,
)

@Singleton
class TransitSimulationUseCase
    @Inject
    constructor() {
        private var itinerary: TransitItinerary? = null
        private var legs: List<TransitLeg> = emptyList()
        private var legDistances: List<Double> = emptyList()
        private var totalRouteDistance: Double = 0.0

        private var currentLegIdx = 0
        private var currentPointIdx = 0
        private var progressInSegment = 0.0
        private var dwellRemainingMs = 0L
        private var visitedIntermediateStops = mutableSetOf<Int>()
        private var lastBearing = 0f
        private var distanceTraveled = 0.0
        private var speedMultiplier = 1f

        val totalDistance: Double get() = totalRouteDistance
        val remainingDistance: Double get() = (totalRouteDistance - distanceTraveled).coerceAtLeast(0.0)

        fun initialize(
            selectedItinerary: TransitItinerary,
            multiplier: Float = 1f,
        ) {
            itinerary = selectedItinerary
            legs = selectedItinerary.legs.filter { it.polyline.size >= 2 }
            if (legs.isEmpty()) {
                val fallbackPoints =
                    selectedItinerary.legs.flatMap { it.polyline }.ifEmpty {
                        listOfNotNull(
                            selectedItinerary.legs.firstOrNull()?.boardingStop?.location,
                            selectedItinerary.legs.lastOrNull()?.alightingStop?.location,
                        )
                    }
                if (fallbackPoints.size >= 2) {
                    legs =
                        listOf(
                            TransitLeg(
                                mode = TransitLegMode.BUS,
                                durationSeconds = selectedItinerary.durationSeconds.coerceAtLeast(60),
                                distanceMeters = selectedItinerary.distanceMeters,
                                polyline = fallbackPoints,
                            ),
                        )
                }
            }

            legDistances = legs.map { computeDistance(it.polyline) }
            totalRouteDistance = legDistances.sum()
            currentLegIdx = 0
            currentPointIdx = 0
            progressInSegment = 0.0
            dwellRemainingMs = 0L
            visitedIntermediateStops.clear()
            lastBearing = 0f
            distanceTraveled = 0.0
            speedMultiplier = multiplier.coerceIn(1f, 20f)
        }

        fun updateSpeedMultiplier(multiplier: Float) {
            speedMultiplier = multiplier.coerceIn(1f, 20f)
        }

        fun reverseAndRestart() {
            if (legs.isEmpty()) return
            legs =
                legs.reversed().map { leg ->
                    leg.copy(
                        polyline = leg.polyline.reversed(),
                        boardingStop = leg.alightingStop,
                        alightingStop = leg.boardingStop,
                    )
                }
            legDistances = legs.map { computeDistance(it.polyline) }
            currentLegIdx = 0
            currentPointIdx = 0
            progressInSegment = 0.0
            dwellRemainingMs = 0L
            visitedIntermediateStops.clear()
        }

        fun tick(deltaMs: Long): TransitTickResult? {
            if (legs.isEmpty() || currentLegIdx >= legs.size) return null

            val leg = legs[currentLegIdx]
            val pts = leg.polyline
            if (pts.size < 2) {
                advanceToNextLeg()
                return tick(deltaMs)
            }

            val currentPos =
                if (currentPointIdx < pts.lastIndex) {
                    val segLen = SpeedSimulationUseCase.distanceBetween(pts[currentPointIdx], pts[currentPointIdx + 1])
                    val frac = if (segLen > 0.01) (progressInSegment / segLen).coerceIn(0.0, 1.0) else 0.0
                    interpolate(pts[currentPointIdx], pts[currentPointIdx + 1], frac)
                } else {
                    pts.last()
                }

            // Realistic dwell pause at boarding/transfer stops
            if (dwellRemainingMs > 0L) {
                dwellRemainingMs = (dwellRemainingMs - (deltaMs * speedMultiplier).toLong()).coerceAtLeast(0L)
                return TransitTickResult(
                    position = currentPos,
                    bearing = lastBearing,
                    speedMps = 0f,
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState = buildState(leg, isDwelling = true),
                )
            }

            // Compute realistic speed from real-time leg duration & distance
            val legDist = legDistances.getOrElse(currentLegIdx) { 0.0 }
            val legDurSec = leg.durationSeconds.coerceAtLeast(15)
            val baseSpeedMps =
                if (leg.mode == TransitLegMode.WALK) {
                    (legDist / legDurSec).coerceIn(1.1, 1.8)
                } else {
                    (legDist / legDurSec).coerceIn(4.0, 32.0)
                }

            val effectiveSpeedMps = (baseSpeedMps * speedMultiplier).toFloat()
            var remainingMeters = effectiveSpeedMps * (deltaMs / 1000.0)

            while (remainingMeters > 0 && currentPointIdx < pts.lastIndex) {
                val segStart = pts[currentPointIdx]
                val segEnd = pts[currentPointIdx + 1]
                val segLen = SpeedSimulationUseCase.distanceBetween(segStart, segEnd)
                if (segLen < 0.05) {
                    currentPointIdx++
                    progressInSegment = 0.0
                    continue
                }
                val remInSeg = segLen - progressInSegment
                if (remainingMeters < remInSeg) {
                    progressInSegment += remainingMeters
                    distanceTraveled += remainingMeters
                    val frac = (progressInSegment / segLen).coerceIn(0.0, 1.0)
                    val pos = interpolate(segStart, segEnd, frac)
                    lastBearing = normalizeBearing(SpeedSimulationUseCase.calculateBearing(segStart, segEnd))
                    if (leg.mode.isTransit && leg.intermediateStops.isNotEmpty()) {
                        leg.intermediateStops.forEachIndexed { stopIdx, stop ->
                            if (!visitedIntermediateStops.contains(stopIdx) &&
                                SpeedSimulationUseCase.distanceBetween(pos, stop.location) <= 45.0
                            ) {
                                visitedIntermediateStops.add(stopIdx)
                                dwellRemainingMs = 4_000L
                                return TransitTickResult(
                                    position = stop.location,
                                    bearing = lastBearing,
                                    speedMps = 0f,
                                    totalDistanceTraveled = distanceTraveled,
                                    remainingDistance = remainingDistance,
                                    arrived = false,
                                    playbackState = buildState(leg, isDwelling = true, currentStopOverride = stop.name),
                                )
                            }
                        }
                    }
                    return TransitTickResult(
                        position = pos,
                        bearing = lastBearing,
                        speedMps = effectiveSpeedMps,
                        totalDistanceTraveled = distanceTraveled,
                        remainingDistance = remainingDistance,
                        arrived = false,
                        playbackState = buildState(leg, isDwelling = false),
                    )
                } else {
                    remainingMeters -= remInSeg
                    distanceTraveled += remInSeg
                    currentPointIdx++
                    progressInSegment = 0.0
                }
            }

            // Reached end of current leg
            val endPos = pts.last()
            val hasNextLeg = currentLegIdx < legs.lastIndex
            if (hasNextLeg) {
                advanceToNextLeg()
                val nextLeg = legs[currentLegIdx]
                // Dwell 8s simulated when boarding a transit vehicle
                if (nextLeg.mode.isTransit) {
                    dwellRemainingMs = 8_000L
                }
                return TransitTickResult(
                    position = endPos,
                    bearing = lastBearing,
                    speedMps = 0f,
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState = buildState(nextLeg, isDwelling = dwellRemainingMs > 0),
                )
            }

            return TransitTickResult(
                position = endPos,
                bearing = lastBearing,
                speedMps = 0f,
                totalDistanceTraveled = totalRouteDistance,
                remainingDistance = 0.0,
                arrived = true,
                playbackState = buildState(leg, isDwelling = false),
            )
        }

        private fun advanceToNextLeg() {
            currentLegIdx++
            currentPointIdx = 0
            progressInSegment = 0.0
            visitedIntermediateStops.clear()
        }

        private fun buildState(
            leg: TransitLeg,
            isDwelling: Boolean,
            currentStopOverride: String? = null,
        ): TransitPlaybackState {
            val routeSummary =
                itinerary?.legs
                    ?.filter { it.mode.isTransit }
                    ?.mapNotNull { it.lineShortName }
                    ?.joinToString(" -> ")
                    ?.ifBlank { "Transit Route" }
                    ?: "Transit Route"

            val upcomingIntermediate =
                leg.intermediateStops
                    .withIndex()
                    .firstOrNull { !visitedIntermediateStops.contains(it.index) }
                    ?.value
                    ?.name

            val nextStop =
                currentStopOverride
                    ?: upcomingIntermediate
                    ?: leg.alightingStop?.name
                    ?: leg.headsign
                    ?: if (leg.mode == TransitLegMode.WALK) "Next stop / Destination" else null

            return TransitPlaybackState(
                routeSummary = routeSummary,
                source = itinerary?.source.orEmpty(),
                currentLegIndex = currentLegIdx,
                totalLegs = legs.size,
                currentLegMode = leg.mode,
                currentLine = leg.lineShortName,
                currentHeadsign = leg.headsign,
                nextStopName = nextStop,
                isDwellingAtStop = isDwelling,
                isRealTime = itinerary?.isRealTime == true || leg.isRealTime,
                speedMultiplier = speedMultiplier,
            )
        }

        private fun computeDistance(points: List<LatLng>): Double {
            if (points.size < 2) return 0.0
            var total = 0.0
            for (i in 0 until points.lastIndex) {
                total += SpeedSimulationUseCase.distanceBetween(points[i], points[i + 1])
            }
            return total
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

        private fun normalizeBearing(bearing: Float): Float {
            val mod = bearing % 360f
            return if (mod < 0f) mod + 360f else mod
        }
    }
