package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLeg
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitStop
import com.spooferpro.model.TransitTimingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitSimulationUseCaseTest {
    @Test
    fun `simulates walk leg then dwells and rides transit leg to arrival`() {
        val walkStart = LatLng(51.1160, -114.2058)
        val stopBoard = LatLng(51.1166, -114.2061)
        val stopAlight = LatLng(51.1225, -114.2070)

        val itinerary =
            TransitItinerary(
                id = "test-1",
                source = "Google Maps Live",
                durationSeconds = 240,
                distanceMeters = 750,
                transfers = 0,
                startEpochSec = 1000L,
                endEpochSec = 1240L,
                isRealTime = true,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.WALK,
                            durationSeconds = 60,
                            distanceMeters = 70,
                            polyline = listOf(walkStart, stopBoard),
                        ),
                        TransitLeg(
                            mode = TransitLegMode.BUS,
                            lineShortName = "40",
                            headsign = "Crowfoot Station",
                            durationSeconds = 120,
                            distanceMeters = 680,
                            isRealTime = true,
                            boardingStop = TransitStop("Stop A", "6734", stopBoard),
                            alightingStop = TransitStop("Crowfoot", "3817", stopAlight),
                            polyline = listOf(stopBoard, stopAlight),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(itinerary, multiplier = 5f)

        // First tick should be on walk leg
        val firstTick = sim.tick(1000L)
        assertNotNull(firstTick)
        assertFalse(firstTick!!.arrived)
        assertEquals(TransitLegMode.WALK, firstTick.playbackState.currentLegMode)

        // Advance through walk leg into transit dwell/ride
        var reachedTransit = false
        var arrivedTick: TransitTickResult? = null
        for (i in 0 until 60) {
            val res = sim.tick(1000L) ?: break
            if (res.playbackState.currentLegMode == TransitLegMode.BUS) {
                reachedTransit = true
            }
            if (res.arrived) {
                arrivedTick = res
                break
            }
        }

        assertTrue("Expected simulation to transition to BUS leg", reachedTransit)
        assertNotNull("Expected simulation to arrive at destination", arrivedTick)
        assertEquals(stopAlight.latitude, arrivedTick!!.position.latitude, 0.0001)
        assertEquals(0.0, arrivedTick.remainingDistance, 0.01)

        // Reverse for loop mode and confirm it moves back toward walkStart
        sim.reverseAndRestart()
        val reverseTick = sim.tick(1000L)
        assertNotNull(reverseTick)
        assertFalse(reverseTick!!.arrived)
    }

    @Test
    fun `dwells at intermediate transit stops along train leg`() {
        val board = LatLng(51.0870, -114.1320)
        val midStation = LatLng(51.0790, -114.1190)
        val alight = LatLng(51.0710, -114.1060)

        val itinerary =
            TransitItinerary(
                id = "test-stops",
                source = "Catenary",
                durationSeconds = 300,
                distanceMeters = 2500,
                transfers = 0,
                startEpochSec = 1000L,
                endEpochSec = 1300L,
                isRealTime = true,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.TRAM,
                            lineShortName = "201 Red Line",
                            headsign = "Somerset",
                            durationSeconds = 300,
                            distanceMeters = 2500,
                            isRealTime = true,
                            boardingStop = TransitStop("Brentwood Station", "B1", board),
                            alightingStop = TransitStop("SAIT Station", "S1", alight),
                            intermediateStops = listOf(TransitStop("University Station", "U1", midStation)),
                            polyline = listOf(board, midStation, alight),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(itinerary, multiplier = 4f)

        var sawMidNextStop = false
        var sawIntermediateDwell = false
        var arrivedTick: TransitTickResult? = null
        for (i in 0 until 200) {
            val res = sim.tick(500L) ?: break
            if (res.playbackState.nextStopName == "University Station") {
                sawMidNextStop = true
                if (res.playbackState.isDwellingAtStop) {
                    sawIntermediateDwell = true
                }
            }
            if (res.arrived) {
                arrivedTick = res
                break
            }
        }

        assertTrue("Expected nextStopName to track University Station", sawMidNextStop)
        assertTrue("Expected intermediate dwell pause at University Station", sawIntermediateDwell)
        assertNotNull("Expected train leg to reach SAIT Station", arrivedTick)
    }

    @Test
    fun `wait for schedule holds at terminal until departure time then boards`() {
        val walkStart = LatLng(51.0450, -114.0700)
        val terminal = LatLng(51.0452, -114.0700)
        val endStop = LatLng(51.0550, -114.0700)

        val tStart = 1_000_000L
        val scheduledDep = tStart + 120L

        val itinerary =
            TransitItinerary(
                id = "sched-wait",
                source = "Transitous GTFS-RT",
                durationSeconds = 300,
                distanceMeters = 1200,
                transfers = 0,
                startEpochSec = tStart,
                endEpochSec = tStart + 300L,
                isRealTime = true,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.WALK,
                            durationSeconds = 15,
                            distanceMeters = 22,
                            startEpochSec = tStart,
                            endEpochSec = tStart + 15L,
                            polyline = listOf(walkStart, terminal),
                        ),
                        TransitLeg(
                            mode = TransitLegMode.RAIL,
                            lineShortName = "202 Blue Line",
                            headsign = "Saddletowne",
                            durationSeconds = 120,
                            distanceMeters = 1100,
                            startEpochSec = scheduledDep,
                            endEpochSec = scheduledDep + 120L,
                            boardingStop = TransitStop("City Hall Station", "CH", terminal, departureEpochSec = scheduledDep),
                            alightingStop = TransitStop("Bridgeland", "BR", endStop, arrivalEpochSec = scheduledDep + 120L),
                            polyline = listOf(terminal, endStop),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(
            selectedItinerary = itinerary,
            multiplier = 1f,
            mode = TransitTimingMode.WAIT_FOR_SCHEDULE,
            currentEpochSec = tStart,
            defaultAltitudeMeters = 1045.0,
        )

        var sawAscendingStairs = false
        var sawWaitingState = false
        var departedAfterSchedule = false
        for (sec in 0 until 260) {
            val res = sim.tick(1000L) ?: break
            if (res.playbackState.stairPhase == StairPhase.ASCENDING) {
                sawAscendingStairs = true
            }
            if (res.playbackState.isWaitingForDeparture) {
                sawWaitingState = true
                assertEquals(0f, res.speedMps, 0.001f)
            } else if (sawWaitingState && res.playbackState.currentLegMode == TransitLegMode.RAIL && res.speedMps > 1f) {
                departedAfterSchedule = true
            }
            if (res.arrived) break
        }

        assertTrue("Expected station stairs climb for rail platform", sawAscendingStairs)
        assertTrue("Expected waiting at City Hall Station before scheduled departure", sawWaitingState)
        assertTrue("Expected train to depart once scheduled time arrived", departedAfterSchedule)
    }

    @Test
    fun `start early adapt descends stairs holds as waiting until Start tap then boards and adapts`() {
        val board = LatLng(51.0452, -114.0700)
        val transfer = LatLng(51.0550, -114.0700)
        val finalDest = LatLng(51.0650, -114.0700)
        val nowEpoch = 2_000_000L
        val futureSched = nowEpoch + 600L

        val itinerary =
            TransitItinerary(
                id = "early-adapt",
                source = "Transitous GTFS-RT",
                durationSeconds = 300,
                distanceMeters = 2200,
                transfers = 1,
                startEpochSec = futureSched,
                endEpochSec = futureSched + 300L,
                isRealTime = true,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.SUBWAY,
                            lineShortName = "Metro 1",
                            durationSeconds = 120,
                            distanceMeters = 1100,
                            startEpochSec = futureSched,
                            endEpochSec = futureSched + 120L,
                            boardingStop = TransitStop("Central Metro", "CM", board, departureEpochSec = futureSched),
                            alightingStop = TransitStop("Transfer Hub", "TH", transfer),
                            polyline = listOf(board, transfer),
                        ),
                        TransitLeg(
                            mode = TransitLegMode.BUS,
                            lineShortName = "40",
                            durationSeconds = 120,
                            distanceMeters = 1100,
                            startEpochSec = futureSched + 180L,
                            endEpochSec = futureSched + 300L,
                            boardingStop = TransitStop("Transfer Hub", "TH", transfer, departureEpochSec = futureSched + 180L),
                            alightingStop = TransitStop("Home", "HM", finalDest),
                            polyline = listOf(transfer, finalDest),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(
            selectedItinerary = itinerary,
            multiplier = 1f,
            mode = TransitTimingMode.START_EARLY_ADAPT,
            currentEpochSec = nowEpoch,
            defaultAltitudeMeters = 100.0,
        )

        var sawDescendingStairs = false
        var sawAwaitingBoardPrompt = false
        for (i in 0 until 25) {
            val res = sim.tick(1000L) ?: break
            if (res.playbackState.stairPhase == StairPhase.DESCENDING) {
                sawDescendingStairs = true
                assertTrue("Expected negative underground offset during subway descent", res.playbackState.verticalOffsetMeters < 0.0)
            }
            if (res.playbackState.isAwaitingBoardTap) {
                sawAwaitingBoardPrompt = true
                assertEquals(0f, res.speedMps, 0.001f)
                break
            }
        }

        assertTrue("Expected subway descending stairs before platform boarding", sawDescendingStairs)
        assertTrue("Expected waiting at stop with Start tap option before manual boarding", sawAwaitingBoardPrompt)

        sim.confirmBoardVehicle()
        val adaptReq = sim.consumeTransferAdaptRequest()
        assertNotNull("Expected transfer adaptation request for remaining bus connection", adaptReq)

        sim.replaceRemainingTransitLegs(
            afterLegIndex = adaptReq!!.afterLegIndex,
            newTailLegs =
                listOf(
                    TransitLeg(
                        mode = TransitLegMode.BUS,
                        lineShortName = "301",
                        durationSeconds = 90,
                        distanceMeters = 1100,
                        startEpochSec = nowEpoch + 160L,
                        endEpochSec = nowEpoch + 250L,
                        boardingStop = TransitStop("Transfer Hub", "TH", transfer, departureEpochSec = nowEpoch + 160L),
                        alightingStop = TransitStop("Home", "HM", finalDest),
                        polyline = listOf(transfer, finalDest),
                    ),
                ),
        )

        var movedAfterBoardTap = false
        for (i in 0 until 10) {
            val res = sim.tick(1000L) ?: break
            if (res.speedMps > 2f) {
                movedAfterBoardTap = true
                break
            }
        }
        assertTrue("Expected vehicle to start moving promptly once Start tap was confirmed", movedAfterBoardTap)
    }

    @Test
    fun `switching from wait for schedule to start early exposes Start Bus then boards on tap`() {
        val board = LatLng(51.0452, -114.0700)
        val endStop = LatLng(51.0550, -114.0700)
        val nowEpoch = 3_000_000L
        val futureSched = nowEpoch + 600L

        val itinerary =
            TransitItinerary(
                id = "switch-live",
                source = "Transitous",
                durationSeconds = 120,
                distanceMeters = 1100,
                transfers = 0,
                startEpochSec = futureSched,
                endEpochSec = futureSched + 120L,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.BUS,
                            lineShortName = "301",
                            durationSeconds = 120,
                            distanceMeters = 1100,
                            startEpochSec = futureSched,
                            endEpochSec = futureSched + 120L,
                            boardingStop = TransitStop("Downtown Stop", "D1", board, departureEpochSec = futureSched),
                            alightingStop = TransitStop("North Stop", "N1", endStop),
                            polyline = listOf(board, endStop),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(itinerary, multiplier = 1f, mode = TransitTimingMode.WAIT_FOR_SCHEDULE, currentEpochSec = nowEpoch)

        val waitingTick = sim.tick(1000L)!!
        assertTrue(waitingTick.playbackState.isWaitingForDeparture)
        assertTrue(waitingTick.playbackState.isAwaitingBoardTap)

        sim.updateTimingMode(TransitTimingMode.START_EARLY_ADAPT)
        val manualWaitTick = sim.tick(1000L)!!
        assertTrue(manualWaitTick.playbackState.isAwaitingBoardTap)

        sim.confirmBoardVehicle()
        var movedAfterTap = false
        for (i in 0 until 10) {
            val res = sim.tick(1000L) ?: break
            assertFalse(res.playbackState.isWaitingForDeparture)
            if (res.speedMps > 1f) {
                movedAfterTap = true
                break
            }
        }
        assertTrue("Expected tapping Start Bus to begin riding immediately", movedAfterTap)
    }

    @Test
    fun `wait at origin holds at start before walking out for future departure`() {
        val walkStart = LatLng(51.0450, -114.0700)
        val stopBoard = LatLng(51.0455, -114.0700)
        val endStop = LatLng(51.0550, -114.0700)

        val nowEpoch = 4_000_000L
        val futureLeave = nowEpoch + 60L
        val futureBusDep = nowEpoch + 120L

        val itinerary =
            TransitItinerary(
                id = "origin-hold",
                source = "Transitous",
                durationSeconds = 200,
                distanceMeters = 1200,
                transfers = 0,
                startEpochSec = futureLeave,
                endEpochSec = futureBusDep + 120L,
                legs =
                    listOf(
                        TransitLeg(
                            mode = TransitLegMode.WALK,
                            durationSeconds = 40,
                            distanceMeters = 55,
                            startEpochSec = futureLeave,
                            endEpochSec = futureBusDep,
                            polyline = listOf(walkStart, stopBoard),
                        ),
                        TransitLeg(
                            mode = TransitLegMode.BUS,
                            lineShortName = "20",
                            durationSeconds = 120,
                            distanceMeters = 1100,
                            startEpochSec = futureBusDep,
                            endEpochSec = futureBusDep + 120L,
                            boardingStop = TransitStop("Origin Stop", "S1", stopBoard, departureEpochSec = futureBusDep),
                            alightingStop = TransitStop("End Stop", "E1", endStop),
                            polyline = listOf(stopBoard, endStop),
                        ),
                    ),
            )

        val sim = TransitSimulationUseCase()
        sim.initialize(
            selectedItinerary = itinerary,
            multiplier = 1f,
            mode = TransitTimingMode.WAIT_AT_ORIGIN_UNTIL_LEAVE,
            currentEpochSec = nowEpoch,
        )

        val holdTick = sim.tick(1000L)!!
        assertTrue("Expected holding at origin before future leave time", holdTick.playbackState.isHoldingAtOrigin)
        assertEquals(0f, holdTick.speedMps, 0.001f)
        assertEquals(walkStart.latitude, holdTick.position.latitude, 0.00001)

        var beganWalkingAtLeaveTime = false
        for (sec in 0 until 80) {
            val res = sim.tick(1000L) ?: break
            if (!res.playbackState.isHoldingAtOrigin && res.playbackState.currentLegMode == TransitLegMode.WALK && res.speedMps > 0.5f) {
                beganWalkingAtLeaveTime = true
                break
            }
        }
        assertTrue("Expected walk to start automatically once leave time elapsed", beganWalkingAtLeaveTime)
    }
}
