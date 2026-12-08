package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLeg
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitStop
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
}
