package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLeg
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitPlaybackState
import com.spooferpro.model.TransitTimingMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sin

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

        private var timingMode: TransitTimingMode = TransitTimingMode.WAIT_FOR_SCHEDULE
        private var simClockEpochSec: Double = 0.0
        private var adaptedShiftSec: Long = 0L
        private var holdingAtOriginUntilEpoch: Long? = null
        private var waitingForDepartureEpoch: Long? = null
        private var awaitingManualBoard: Boolean = false
        private var pendingTransferAdaptFromLeg: Int? = null
        private var pendingLiveDelaySec: Long = 0L
        private val adaptedDepartureByLeg = mutableMapOf<Int, Long>()
        private val adaptedDelayMinByLeg = mutableMapOf<Int, Int>()

        private var baseAltitudeMeters: Double = DEFAULT_ALTITUDE_M
        private var currentVerticalOffsetMeters: Double = 0.0
        private var stairPhase: StairPhase = StairPhase.NONE
        private var stairRemainingMs: Long = 0L
        private var stairTotalMs: Long = 0L
        private var stairStartOffsetMeters: Double = 0.0
        private var stairTargetOffsetMeters: Double = 0.0
        private var stepPhaseRad: Double = 0.0
        private var walkWavePhaseRad: Double = 0.0

        val totalDistance: Double
            @Synchronized get() = totalRouteDistance
        val remainingDistance: Double
            @Synchronized get() = (totalRouteDistance - distanceTraveled).coerceAtLeast(0.0)

        @Synchronized
        fun initialize(
            selectedItinerary: TransitItinerary,
            multiplier: Float = 1f,
            mode: TransitTimingMode = TransitTimingMode.WAIT_FOR_SCHEDULE,
            currentEpochSec: Long = System.currentTimeMillis() / 1000L,
            defaultAltitudeMeters: Double = DEFAULT_ALTITUDE_M,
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
            speedMultiplier = if (multiplier.isFinite()) multiplier.coerceIn(1f, 20f) else 1f
            timingMode = mode
            simClockEpochSec = currentEpochSec.toDouble()
            holdingAtOriginUntilEpoch = null
            waitingForDepartureEpoch = null
            awaitingManualBoard = false
            pendingTransferAdaptFromLeg = null
            pendingLiveDelaySec = 0L
            adaptedDepartureByLeg.clear()
            adaptedDelayMinByLeg.clear()

            baseAltitudeMeters =
                legs.firstOrNull()?.elevations?.firstOrNull()
                    ?: defaultAltitudeMeters
            currentVerticalOffsetMeters = 0.0
            stairPhase = StairPhase.NONE
            stairRemainingMs = 0L
            stairTotalMs = 0L
            stairStartOffsetMeters = 0.0
            stairTargetOffsetMeters = 0.0
            stepPhaseRad = 0.0
            walkWavePhaseRad = 0.0

            val firstSched = legs.firstOrNull()?.let { rawDepartureEpoch(it) } ?: selectedItinerary.startEpochSec
            adaptedShiftSec =
                if (mode == TransitTimingMode.START_EARLY_ADAPT && firstSched > currentEpochSec) {
                    firstSched - currentEpochSec
                } else {
                    0L
                }

            if (mode == TransitTimingMode.WAIT_AT_ORIGIN_UNTIL_LEAVE) {
                val firstTransitIdx = legs.indexOfFirst { it.mode.isTransit }
                val walkBeforeFirstTransitSec =
                    if (firstTransitIdx > 0) {
                        legs.take(firstTransitIdx).sumOf { it.durationSeconds.coerceAtLeast(30) }.toLong()
                    } else {
                        0L
                    }
                val firstTransitDep =
                    legs.getOrNull(firstTransitIdx)?.let { rawDepartureEpoch(it) }
                val leaveTarget =
                    selectedItinerary.startEpochSec.takeIf { it > 0L }
                        ?: firstTransitDep?.let { it - walkBeforeFirstTransitSec - 60L }
                if (leaveTarget != null && leaveTarget > currentEpochSec) {
                    holdingAtOriginUntilEpoch = leaveTarget
                }
            }

            if (holdingAtOriginUntilEpoch == null) {
                legs.firstOrNull()?.let { firstLeg ->
                    if (firstLeg.mode.isTransit) {
                        prepareLegEntry(previousLeg = null, nextLegIndex = 0)
                    }
                }
            }
        }

        @Synchronized
        fun updateSpeedMultiplier(multiplier: Float) {
            speedMultiplier = if (multiplier.isFinite()) multiplier.coerceIn(1f, 20f) else 1f
        }

        @Synchronized
        fun updateTimingMode(newMode: TransitTimingMode) {
            if (timingMode == newMode) return
            timingMode = newMode
            if (newMode != TransitTimingMode.WAIT_AT_ORIGIN_UNTIL_LEAVE) {
                holdingAtOriginUntilEpoch = null
            }
            val leg = legs.getOrNull(currentLegIdx) ?: return
            if (newMode == TransitTimingMode.START_EARLY_ADAPT) {
                val rawDep = adaptedDepartureByLeg[currentLegIdx] ?: rawDepartureEpoch(leg)
                if (rawDep != null && rawDep > simClockEpochSec.toLong()) {
                    adaptedShiftSec = rawDep - simClockEpochSec.toLong()
                }
                if (waitingForDepartureEpoch != null) {
                    waitingForDepartureEpoch = null
                    awaitingManualBoard = true
                }
            } else {
                adaptedShiftSec = 0L
                val rawDep = adaptedDepartureByLeg[currentLegIdx] ?: rawDepartureEpoch(leg)
                if (leg.mode.isTransit && currentPointIdx == 0 && progressInSegment == 0.0) {
                    awaitingManualBoard = false
                    if (rawDep != null && rawDep > simClockEpochSec.toLong()) {
                        waitingForDepartureEpoch = rawDep
                    }
                }
            }
        }

        @Synchronized
        fun confirmBoardVehicle() {
            if (holdingAtOriginUntilEpoch != null) {
                holdingAtOriginUntilEpoch = null
                return
            }
            val leg = legs.getOrNull(currentLegIdx) ?: return
            awaitingManualBoard = false
            waitingForDepartureEpoch = null
            pendingLiveDelaySec = 0L
            dwellRemainingMs = 1_500L
            val rawDep = adaptedDepartureByLeg[currentLegIdx] ?: rawDepartureEpoch(leg)
            if (rawDep != null) {
                adaptedShiftSec = rawDep - simClockEpochSec.toLong()
            }
            if (legs.drop(currentLegIdx + 1).any { it.mode.isTransit }) {
                pendingTransferAdaptFromLeg = currentLegIdx
            }
        }

        @Synchronized
        fun consumeTransferAdaptRequest(): TransferAdaptRequest? {
            val legIdx = pendingTransferAdaptFromLeg ?: return null
            pendingTransferAdaptFromLeg = null
            val currentLeg = legs.getOrNull(legIdx) ?: return null
            val remainingLegs = legs.drop(legIdx + 1)
            if (remainingLegs.none { it.mode.isTransit }) return null
            val transferLoc = currentLeg.alightingStop?.location ?: currentLeg.polyline.lastOrNull() ?: return null
            val finalDest = legs.lastOrNull()?.alightingStop?.location ?: legs.lastOrNull()?.polyline?.lastOrNull() ?: return null
            val etaAtTransfer = simClockEpochSec.toLong() + computeEffectiveDurationSeconds(currentLeg)
            return TransferAdaptRequest(
                afterLegIndex = legIdx,
                transferPoint = transferLoc,
                finalDestination = finalDest,
                estimatedArrivalEpochSec = etaAtTransfer,
            )
        }

        @Synchronized
        fun replaceRemainingTransitLegs(
            afterLegIndex: Int,
            newTailLegs: List<TransitLeg>,
        ) {
            if (afterLegIndex != currentLegIdx || newTailLegs.isEmpty()) return
            val kept = legs.take(afterLegIndex + 1)
            val validTail = newTailLegs.filter { it.polyline.size >= 2 }
            if (validTail.isEmpty()) return
            legs = kept + validTail
            legDistances = legs.map { computeDistance(it.polyline) }
            totalRouteDistance = legDistances.sum()
            adaptedDepartureByLeg.keys.filter { it > afterLegIndex }.forEach { adaptedDepartureByLeg.remove(it) }
            adaptedDelayMinByLeg.keys.filter { it > afterLegIndex }.forEach { adaptedDelayMinByLeg.remove(it) }
            itinerary =
                itinerary?.copy(
                    legs = legs,
                    distanceMeters = legs.sumOf { it.distanceMeters },
                    durationSeconds = legs.sumOf { it.durationSeconds },
                    transfers = (legs.count { it.mode.isTransit } - 1).coerceAtLeast(0),
                )
        }

        @Synchronized
        fun applyScheduleUpdate(
            legIndex: Int,
            updatedDepartureEpochSec: Long,
            delayMinutes: Int,
        ) {
            val leg = legs.getOrNull(legIndex) ?: return
            val previousDep = adaptedDepartureByLeg[legIndex] ?: rawDepartureEpoch(leg) ?: updatedDepartureEpochSec
            val delayDeltaSec = (updatedDepartureEpochSec - previousDep).coerceAtLeast(0L)
            adaptedDepartureByLeg[legIndex] = updatedDepartureEpochSec
            adaptedDelayMinByLeg[legIndex] = delayMinutes

            if (legIndex == currentLegIdx) {
                if (timingMode == TransitTimingMode.WAIT_FOR_SCHEDULE && waitingForDepartureEpoch != null) {
                    waitingForDepartureEpoch = updatedDepartureEpochSec
                } else if (timingMode == TransitTimingMode.START_EARLY_ADAPT &&
                    delayDeltaSec > 0L &&
                    currentPointIdx == 0 &&
                    progressInSegment < 1.0
                ) {
                    // Adapt current wait/hold when a live delay increases while in Start Early mode
                    pendingLiveDelaySec += delayDeltaSec.coerceAtMost(600L)
                }
            }
        }

        @Synchronized
        fun currentWaitPollingTarget(): WaitPollingTarget? {
            val leg = legs.getOrNull(currentLegIdx) ?: return null
            if (!leg.mode.isTransit) return null
            if (waitingForDepartureEpoch == null && pendingLiveDelaySec <= 0L) return null
            val stopLookup = leg.boardingStop?.stopId ?: leg.boardingStop?.code
            return WaitPollingTarget(
                legIndex = currentLegIdx,
                tripId = leg.tripId,
                stopIdOrCode = stopLookup,
                lineShortName = leg.lineShortName,
            )
        }

        @Synchronized
        fun reverseAndRestart() {
            if (legs.isEmpty()) return
            legs =
                legs.reversed().map { leg ->
                    leg.copy(
                        polyline = leg.polyline.reversed(),
                        elevations = leg.elevations.reversed(),
                        boardingStop = leg.alightingStop,
                        alightingStop = leg.boardingStop,
                    )
                }
            legDistances = legs.map { computeDistance(it.polyline) }
            currentLegIdx = 0
            currentPointIdx = 0
            progressInSegment = 0.0
            dwellRemainingMs = 0L
            waitingForDepartureEpoch = null
            awaitingManualBoard = false
            pendingTransferAdaptFromLeg = null
            pendingLiveDelaySec = 0L
            stairPhase = StairPhase.NONE
            stairRemainingMs = 0L
            currentVerticalOffsetMeters = 0.0
            visitedIntermediateStops.clear()
        }

        @Synchronized
        fun tick(deltaMs: Long): TransitTickResult? {
            val safeDeltaMs = deltaMs.coerceAtLeast(1L)
            while (currentLegIdx < legs.size && legs[currentLegIdx].polyline.size < 2) {
                advanceToNextLeg(legs[currentLegIdx])
            }
            if (legs.isEmpty() || currentLegIdx >= legs.size) return null

            val simDeltaMs = (safeDeltaMs * speedMultiplier).toLong().coerceAtLeast(safeDeltaMs)
            simClockEpochSec += (simDeltaMs / 1000.0)
            stepPhaseRad += (simDeltaMs / 1000.0) * 5.6
            walkWavePhaseRad += (simDeltaMs / 1000.0) * 0.42

            val leg = legs[currentLegIdx]
            val pts = leg.polyline

            // 0. Optional pre-walk hold at origin until itinerary leave time
            val originHoldTarget = holdingAtOriginUntilEpoch
            if (originHoldTarget != null) {
                val remHoldSec = originHoldTarget - simClockEpochSec.toLong()
                if (remHoldSec > 0L) {
                    val startAlt = sampleElevation(leg, 0, 0.0)
                    return TransitTickResult(
                        position = pts.first(),
                        bearing = lastBearing,
                        speedMps = 0f,
                        totalDistanceTraveled = distanceTraveled,
                        remainingDistance = remainingDistance,
                        arrived = false,
                        playbackState =
                            buildState(
                                leg = leg,
                                isDwelling = true,
                                waitRemainingSec = remHoldSec,
                                isHoldingAtOriginOverride = true,
                                scheduledDepEpoch = originHoldTarget,
                                altitudeMeters = startAlt,
                            ),
                    )
                } else {
                    holdingAtOriginUntilEpoch = null
                    if (leg.mode.isTransit) {
                        prepareLegEntry(previousLeg = null, nextLegIndex = currentLegIdx)
                    }
                }
            }

            val currentPos =
                if (currentPointIdx < pts.lastIndex) {
                    val segLen = SpeedSimulationUseCase.distanceBetween(pts[currentPointIdx], pts[currentPointIdx + 1])
                    val frac = if (segLen > 0.01) (progressInSegment / segLen).coerceIn(0.0, 1.0) else 0.0
                    interpolate(pts[currentPointIdx], pts[currentPointIdx + 1], frac)
                } else {
                    pts.last()
                }
            val groundAlt = sampleElevation(leg, currentPointIdx, 0.0)

            // 1. Station/terminal stair or escalator climb/descent phase
            if (stairRemainingMs > 0L) {
                stairRemainingMs = (stairRemainingMs - simDeltaMs).coerceAtLeast(0L)
                val progress =
                    if (stairTotalMs > 0L) {
                        ((stairTotalMs - stairRemainingMs).toDouble() / stairTotalMs).coerceIn(0.0, 1.0)
                    } else {
                        1.0
                    }
                val stepOscillation = if (stairRemainingMs > 0L) sin(stepPhaseRad) * 0.08 else 0.0
                currentVerticalOffsetMeters =
                    stairStartOffsetMeters + (stairTargetOffsetMeters - stairStartOffsetMeters) * progress + stepOscillation
                val stairPos = computeStairCreepPosition(currentPos, pts, progress)
                val altNow = groundAlt + currentVerticalOffsetMeters
                val activeStairPhase = stairPhase
                if (stairRemainingMs == 0L) {
                    currentVerticalOffsetMeters = stairTargetOffsetMeters
                    stairPhase = StairPhase.NONE
                }
                return TransitTickResult(
                    position = stairPos,
                    bearing = lastBearing,
                    speedMps = (0.55f * speedMultiplier),
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState =
                        buildState(
                            leg = leg,
                            isDwelling = false,
                            stairPhaseOverride = activeStairPhase,
                            altitudeMeters = altNow,
                        ),
                )
            }

            // 2. Manual Start-Bus/Train hold in Start Early mode
            if (awaitingManualBoard) {
                val altNow = groundAlt + currentVerticalOffsetMeters
                return TransitTickResult(
                    position = currentPos,
                    bearing = lastBearing,
                    speedMps = 0f,
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState =
                        buildState(
                            leg = leg,
                            isDwelling = true,
                            awaitingManualBoardOverride = true,
                            altitudeMeters = altNow,
                        ),
                )
            }

            // 3. Waiting at stop / terminal until scheduled departure (or live delay hold)
            val activeWaitTarget = waitingForDepartureEpoch
            if (activeWaitTarget != null) {
                val remWaitSec = activeWaitTarget - simClockEpochSec.toLong()
                if (remWaitSec > 0L) {
                    val altNow = groundAlt + currentVerticalOffsetMeters
                    return TransitTickResult(
                        position = currentPos,
                        bearing = lastBearing,
                        speedMps = 0f,
                        totalDistanceTraveled = distanceTraveled,
                        remainingDistance = remainingDistance,
                        arrived = false,
                        playbackState =
                            buildState(
                                leg = leg,
                                isDwelling = true,
                                waitRemainingSec = remWaitSec,
                                scheduledDepEpoch = activeWaitTarget,
                                altitudeMeters = altNow,
                            ),
                    )
                } else {
                    waitingForDepartureEpoch = null
                    dwellRemainingMs = maxOf(dwellRemainingMs, 6_000L)
                }
            }

            if (pendingLiveDelaySec > 0L) {
                val delayMs = pendingLiveDelaySec * 1000L
                val remaining = (delayMs - simDeltaMs).coerceAtLeast(0L)
                pendingLiveDelaySec = remaining / 1000L
                val altNow = groundAlt + currentVerticalOffsetMeters
                if (pendingLiveDelaySec > 0L) {
                    return TransitTickResult(
                        position = currentPos,
                        bearing = lastBearing,
                        speedMps = 0f,
                        totalDistanceTraveled = distanceTraveled,
                        remainingDistance = remainingDistance,
                        arrived = false,
                        playbackState =
                            buildState(
                                leg = leg,
                                isDwelling = true,
                                waitRemainingSec = pendingLiveDelaySec,
                                scheduledDepEpoch = simClockEpochSec.toLong() + pendingLiveDelaySec,
                                altitudeMeters = altNow,
                            ),
                    )
                }
            }

            // 3. Boarding / station stop dwell pause
            if (dwellRemainingMs > 0L) {
                dwellRemainingMs = (dwellRemainingMs - simDeltaMs).coerceAtLeast(0L)
                return TransitTickResult(
                    position = currentPos,
                    bearing = lastBearing,
                    speedMps = 0f,
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState =
                        buildState(
                            leg = leg,
                            isDwelling = true,
                            altitudeMeters = groundAlt + currentVerticalOffsetMeters,
                        ),
                )
            }

            // 4. Advance along active walk/transit polyline
            val legDist = legDistances.getOrElse(currentLegIdx) { 0.0 }
            val legDurSec = computeEffectiveDurationSeconds(leg)
            val (slopeScale, walkSlopePhase) = walkSlopeInfo(leg, currentPointIdx)
            val baseSpeedMps =
                if (leg.mode == TransitLegMode.WALK) {
                    val paceWave = 1.0 + 0.09 * sin(walkWavePhaseRad) + 0.04 * sin(walkWavePhaseRad * 2.3)
                    (legDist / legDurSec).coerceIn(1.1, 1.8) * slopeScale * paceWave
                } else {
                    (legDist / legDurSec).coerceIn(4.0, 35.0)
                }

            val effectiveSpeedMps = (baseSpeedMps * speedMultiplier).toFloat()
            var remainingMeters = effectiveSpeedMps * (safeDeltaMs / 1000.0)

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
                    val segAlt = sampleElevation(leg, currentPointIdx, frac) + currentVerticalOffsetMeters
                    val bob =
                        when {
                            walkSlopePhase != StairPhase.NONE -> sin(stepPhaseRad) * 0.07
                            leg.mode == TransitLegMode.WALK -> sin(stepPhaseRad) * 0.025
                            else -> 0.0
                        }
                    if (leg.mode.isTransit && leg.intermediateStops.isNotEmpty()) {
                        leg.intermediateStops.forEachIndexed { stopIdx, stop ->
                            if (!visitedIntermediateStops.contains(stopIdx) &&
                                SpeedSimulationUseCase.distanceBetween(pos, stop.location) <= 45.0
                            ) {
                                visitedIntermediateStops.add(stopIdx)
                                val stopDwellSec =
                                    if (stop.arrivalEpochSec != null && stop.departureEpochSec != null &&
                                        stop.departureEpochSec > stop.arrivalEpochSec
                                    ) {
                                        (stop.departureEpochSec - stop.arrivalEpochSec).coerceIn(4L, 90L)
                                    } else {
                                        if (leg.mode == TransitLegMode.RAIL || leg.mode == TransitLegMode.SUBWAY) 8L else 4L
                                    }
                                dwellRemainingMs = stopDwellSec * 1000L
                                return TransitTickResult(
                                    position = stop.location,
                                    bearing = lastBearing,
                                    speedMps = 0f,
                                    totalDistanceTraveled = distanceTraveled,
                                    remainingDistance = remainingDistance,
                                    arrived = false,
                                    playbackState =
                                        buildState(
                                            leg = leg,
                                            isDwelling = true,
                                            currentStopOverride = stop.name,
                                            altitudeMeters = segAlt,
                                        ),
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
                        playbackState =
                            buildState(
                                leg = leg,
                                isDwelling = false,
                                stairPhaseOverride = walkSlopePhase,
                                altitudeMeters = segAlt + bob,
                            ),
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
                advanceToNextLeg(leg)
                val nextLeg = legs[currentLegIdx]
                return TransitTickResult(
                    position = endPos,
                    bearing = lastBearing,
                    speedMps = 0f,
                    totalDistanceTraveled = distanceTraveled,
                    remainingDistance = remainingDistance,
                    arrived = false,
                    playbackState =
                        buildState(
                            leg = nextLeg,
                            isDwelling = dwellRemainingMs > 0L || waitingForDepartureEpoch != null,
                            waitRemainingSec =
                                waitingForDepartureEpoch?.let { (it - simClockEpochSec.toLong()).coerceAtLeast(0L) } ?: 0L,
                            scheduledDepEpoch = waitingForDepartureEpoch,
                            stairPhaseOverride = stairPhase,
                            altitudeMeters = sampleElevation(leg, pts.lastIndex, 0.0) + currentVerticalOffsetMeters,
                        ),
                )
            }

            // Final arrival: climb/descend out if still below/above street level
            if (abs(currentVerticalOffsetMeters) >= 1.0 && stairRemainingMs == 0L) {
                triggerStairTransition(targetOffset = 0.0)
                if (stairRemainingMs > 0L) {
                    return TransitTickResult(
                        position = endPos,
                        bearing = lastBearing,
                        speedMps = 0.5f,
                        totalDistanceTraveled = totalRouteDistance,
                        remainingDistance = 0.0,
                        arrived = false,
                        playbackState =
                            buildState(
                                leg = leg,
                                isDwelling = false,
                                stairPhaseOverride = stairPhase,
                                altitudeMeters = sampleElevation(leg, pts.lastIndex, 0.0) + currentVerticalOffsetMeters,
                            ),
                    )
                }
            }

            return TransitTickResult(
                position = endPos,
                bearing = lastBearing,
                speedMps = 0f,
                totalDistanceTraveled = totalRouteDistance,
                remainingDistance = 0.0,
                arrived = true,
                playbackState =
                    buildState(
                        leg = leg,
                        isDwelling = false,
                        altitudeMeters = sampleElevation(leg, pts.lastIndex, 0.0),
                    ),
            )
        }

        private fun advanceToNextLeg(previousLeg: TransitLeg) {
            currentLegIdx++
            currentPointIdx = 0
            progressInSegment = 0.0
            visitedIntermediateStops.clear()
            if (currentLegIdx < legs.size) {
                prepareLegEntry(previousLeg = previousLeg, nextLegIndex = currentLegIdx)
            }
        }

        private fun prepareLegEntry(
            previousLeg: TransitLeg?,
            nextLegIndex: Int,
        ) {
            val nextLeg = legs[nextLegIndex]
            val targetOffset = stationPlatformOffsetMeters(nextLeg)
            triggerStairTransition(targetOffset)

            if (nextLeg.mode.isTransit) {
                val rawDep = adaptedDepartureByLeg[nextLegIndex] ?: rawDepartureEpoch(nextLeg)
                if (timingMode == TransitTimingMode.START_EARLY_ADAPT) {
                    if (rawDep != null) {
                        adaptedShiftSec = (rawDep - simClockEpochSec.toLong()).coerceAtLeast(0L)
                    }
                    awaitingManualBoard = true
                    waitingForDepartureEpoch = null
                    dwellRemainingMs = 0L
                } else if (rawDep != null && rawDep > simClockEpochSec.toLong()) {
                    awaitingManualBoard = false
                    waitingForDepartureEpoch = rawDep
                    dwellRemainingMs = 6_000L
                } else {
                    awaitingManualBoard = false
                    waitingForDepartureEpoch = null
                    dwellRemainingMs = 8_000L
                }
            } else {
                awaitingManualBoard = false
                waitingForDepartureEpoch = null
                dwellRemainingMs = 0L
            }
        }

        private fun triggerStairTransition(targetOffset: Double) {
            val delta = targetOffset - currentVerticalOffsetMeters
            if (abs(delta) < 1.0) {
                currentVerticalOffsetMeters = targetOffset
                stairPhase = StairPhase.NONE
                stairRemainingMs = 0L
                return
            }
            stairStartOffsetMeters = currentVerticalOffsetMeters
            stairTargetOffsetMeters = targetOffset
            stairTotalMs = ((abs(delta) / 0.6) * 1000.0).toLong().coerceIn(5_000L, 16_000L)
            stairRemainingMs = stairTotalMs
            stairPhase = if (delta > 0) StairPhase.ASCENDING else StairPhase.DESCENDING
        }

        private fun stationPlatformOffsetMeters(leg: TransitLeg): Double {
            if (leg.mode == TransitLegMode.WALK) return 0.0
            val boardName = leg.boardingStop?.name.orEmpty().lowercase()
            return when (leg.mode) {
                TransitLegMode.SUBWAY -> -8.0
                TransitLegMode.RAIL -> 4.8
                TransitLegMode.FERRY -> -3.0
                TransitLegMode.TRAM ->
                    if ("station" in boardName || "platform" in boardName || "terminal" in boardName) 2.8 else 0.0
                TransitLegMode.BUS ->
                    if ("terminal" in boardName || "station" in boardName || "bay" in boardName || "hub" in boardName) 3.5 else 0.0
                TransitLegMode.WALK -> 0.0
            }
        }

        private fun computeStairCreepPosition(
            anchor: LatLng,
            pts: List<LatLng>,
            progress: Double,
        ): LatLng {
            if (pts.size < 2) return anchor
            val next = pts[1]
            val segLen = SpeedSimulationUseCase.distanceBetween(anchor, next)
            if (segLen < 1.0) return anchor
            val maxCreepFrac = (5.0 / segLen).coerceIn(0.0, 0.25)
            return interpolate(anchor, next, maxCreepFrac * progress)
        }

        private fun rawDepartureEpoch(leg: TransitLeg): Long? {
            val dep = leg.boardingStop?.departureEpochSec ?: leg.startEpochSec
            return dep.takeIf { it > 0L }
        }

        private fun computeEffectiveDurationSeconds(leg: TransitLeg): Int {
            val rawDep = rawDepartureEpoch(leg)
            val rawArr = leg.alightingStop?.arrivalEpochSec ?: leg.endEpochSec.takeIf { it > 0L }
            if (rawDep != null && rawArr != null && rawArr > rawDep) {
                return (rawArr - rawDep).toInt().coerceAtLeast(15)
            }
            return leg.durationSeconds.coerceAtLeast(15)
        }

        private fun walkSlopeInfo(
            leg: TransitLeg,
            pointIndex: Int,
        ): Pair<Double, StairPhase> {
            if (leg.mode != TransitLegMode.WALK ||
                leg.elevations.size != leg.polyline.size ||
                pointIndex >= leg.polyline.lastIndex
            ) {
                return 1.0 to StairPhase.NONE
            }
            val segLen = SpeedSimulationUseCase.distanceBetween(leg.polyline[pointIndex], leg.polyline[pointIndex + 1])
            if (segLen < 2.0) return 1.0 to StairPhase.NONE
            val elevDelta = leg.elevations[pointIndex + 1] - leg.elevations[pointIndex]
            val grade = elevDelta / segLen
            return when {
                grade >= 0.08 && elevDelta >= 1.0 -> 0.78 to StairPhase.ASCENDING
                grade <= -0.08 && elevDelta <= -1.0 -> 0.85 to StairPhase.DESCENDING
                else -> 1.0 to StairPhase.NONE
            }
        }

        private fun sampleElevation(
            leg: TransitLeg,
            pointIndex: Int,
            fraction: Double,
        ): Double {
            if (leg.elevations.size != leg.polyline.size || leg.elevations.isEmpty()) {
                return baseAltitudeMeters
            }
            val idx = pointIndex.coerceIn(0, leg.elevations.lastIndex)
            val nextIdx = (idx + 1).coerceAtMost(leg.elevations.lastIndex)
            return leg.elevations[idx] + (leg.elevations[nextIdx] - leg.elevations[idx]) * fraction
        }

        private fun buildState(
            leg: TransitLeg,
            isDwelling: Boolean,
            currentStopOverride: String? = null,
            waitRemainingSec: Long = 0L,
            awaitingManualBoardOverride: Boolean = false,
            isHoldingAtOriginOverride: Boolean = false,
            scheduledDepEpoch: Long? = null,
            stairPhaseOverride: StairPhase = StairPhase.NONE,
            altitudeMeters: Double = baseAltitudeMeters,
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

            val isWaitingAtStop = awaitingManualBoardOverride || (!isHoldingAtOriginOverride && waitRemainingSec > 0L)
            val nextStop =
                currentStopOverride
                    ?: if (isHoldingAtOriginOverride) {
                        legs.firstOrNull { it.mode.isTransit }?.boardingStop?.name ?: "Origin"
                    } else if (isWaitingAtStop) {
                        leg.boardingStop?.name
                    } else {
                        upcomingIntermediate
                            ?: leg.alightingStop?.name
                            ?: leg.headsign
                            ?: if (leg.mode == TransitLegMode.WALK) "Next stop / Destination" else null
                    }

            val effectiveDepForUi =
                scheduledDepEpoch
                    ?: adaptedDepartureByLeg[currentLegIdx]
                    ?: rawDepartureEpoch(leg)?.let { raw ->
                        if (timingMode == TransitTimingMode.START_EARLY_ADAPT) raw - adaptedShiftSec else raw
                    }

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
                timingMode = timingMode,
                isHoldingAtOrigin = isHoldingAtOriginOverride,
                isWaitingForDeparture = isWaitingAtStop,
                isAwaitingBoardTap =
                    isHoldingAtOriginOverride ||
                        awaitingManualBoardOverride ||
                        (leg.mode.isTransit && waitRemainingSec > 0L),
                leaveOriginEpochSec = holdingAtOriginUntilEpoch,
                scheduledDepartureEpochSec = effectiveDepForUi,
                waitRemainingSeconds = waitRemainingSec,
                delayMinutes = adaptedDelayMinByLeg[currentLegIdx] ?: leg.delayMinutes,
                stairPhase = stairPhaseOverride,
                currentAltitudeMeters = altitudeMeters,
                verticalOffsetMeters = currentVerticalOffsetMeters,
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
            if (!bearing.isFinite()) return 0f
            val mod = bearing % 360f
            return if (mod < 0f) mod + 360f else mod
        }

        companion object {
            private const val DEFAULT_ALTITUDE_M = 350.0
        }
    }

data class WaitPollingTarget(
    val legIndex: Int,
    val tripId: String?,
    val stopIdOrCode: String?,
    val lineShortName: String?,
)

data class TransferAdaptRequest(
    val afterLegIndex: Int,
    val transferPoint: LatLng,
    val finalDestination: LatLng,
    val estimatedArrivalEpochSec: Long,
)
