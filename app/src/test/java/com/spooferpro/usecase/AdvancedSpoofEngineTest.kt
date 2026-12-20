package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.RouteInfo
import com.spooferpro.model.TransportMode
import com.spooferpro.viewmodel.PendingJumpAction
import com.spooferpro.viewmodel.SpoofViewModel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedSpoofEngineTest {
    @Test
    fun `indoor wander stays within clamped radius and rotates waypoint after interval`() {
        val useCase = StaticSpoofUseCase()
        val anchor = LatLng(51.0447, -114.0719)

        val initial =
            useCase.getStaticSample(
                target = anchor,
                nowElapsedMs = 1_000L,
                jitterEnabled = false,
                indoorWanderEnabled = true,
                indoorWanderRadiusMeters = 15f,
                realisticAccuracy = true,
            )
        assertTrue(initial.isWandering)
        assertTrue(initial.accuracyMeters in 5f..15f)
        val initialDist = StaticSpoofUseCase.distanceMeters(anchor, initial.position)
        assertTrue("Expected initial point within 15m radius, got $initialDist", initialDist <= 15.5)

        // Advance 25 seconds so transition completes to first waypoint
        val settled =
            useCase.getStaticSample(
                target = anchor,
                nowElapsedMs = 26_000L,
                jitterEnabled = false,
                indoorWanderEnabled = true,
                indoorWanderRadiusMeters = 15f,
                realisticAccuracy = true,
            )
        val settledDist = StaticSpoofUseCase.distanceMeters(anchor, settled.position)
        assertTrue("Expected settled waypoint inside 15m radius, got $settledDist", settledDist <= 15.5)

        // Advance past max waypoint interval (210s) to trigger rotation, then 25s for S-curve transition
        useCase.getStaticSample(
            target = anchor,
            nowElapsedMs = 250_000L,
            jitterEnabled = false,
            indoorWanderEnabled = true,
            indoorWanderRadiusMeters = 15f,
            realisticAccuracy = true,
        )
        val rotated =
            useCase.getStaticSample(
                target = anchor,
                nowElapsedMs = 275_000L,
                jitterEnabled = false,
                indoorWanderEnabled = true,
                indoorWanderRadiusMeters = 15f,
                realisticAccuracy = true,
            )
        val rotatedDist = StaticSpoofUseCase.distanceMeters(anchor, rotated.position)
        assertTrue("Expected rotated waypoint inside 15m radius, got $rotatedDist", rotatedDist <= 15.5)
        val movedBetweenWaypoints = StaticSpoofUseCase.distanceMeters(settled.position, rotated.position)
        assertTrue("Expected new organic waypoint after interval, moved=$movedBetweenWaypoints", movedBetweenWaypoints > 0.1)

        // Disabled wander resets cleanly
        val disabled =
            useCase.getStaticSample(
                target = anchor,
                nowElapsedMs = 251_000L,
                jitterEnabled = false,
                indoorWanderEnabled = false,
                realisticAccuracy = false,
            )
        assertFalse(disabled.isWandering)
        assertEquals(anchor.latitude, disabled.position.latitude, 0.000001)
    }

    @Test
    fun `adaptive road speed ramps via S-curve and boosts straight highway car cruise`() =
        runTest {
            val repo = mockk<DirectionsRepository>()
            val start = LatLng(51.0000, -114.0000)
            val mid = LatLng(51.0070, -114.0000)
            val end = LatLng(51.0150, -114.0000)
            coEvery { repo.getRoute(start, end, TransportMode.CAR) } returns
                RouteInfo(
                    polyline = listOf(start, mid, end),
                    durationSeconds = 100,
                    distanceMeters = 1668,
                )

            val adaptive = SpeedSimulationUseCase(repo)
            adaptive.initialize(start, end, TransportMode.CAR, stopAndGoEnabled = false, adaptiveRoadSpeedEnabled = true)

            val firstTick = adaptive.tick(8f, 500L)!!
            assertTrue("Expected gentle S-curve launch (< 0.65), got ${firstTick.speedScale}", firstTick.speedScale < 0.65f)

            var maxCruiseScale = 0f
            for (i in 0 until 45) {
                val res = adaptive.tick(10f, 500L) ?: break
                if (res.speedScale > maxCruiseScale) maxCruiseScale = res.speedScale
                if (res.arrived) break
            }
            assertTrue("Expected highway cruise boost (> 1.15), got $maxCruiseScale", maxCruiseScale > 1.15f)

            val fixed = SpeedSimulationUseCase(repo)
            fixed.initialize(start, end, TransportMode.CAR, stopAndGoEnabled = false, adaptiveRoadSpeedEnabled = false)
            var maxFixedScale = 0f
            for (i in 0 until 45) {
                val res = fixed.tick(10f, 500L) ?: break
                if (res.speedScale > maxFixedScale) maxFixedScale = res.speedScale
                if (res.arrived) break
            }
            assertTrue("Expected capped scale <= 1.01 when adaptive road speed disabled, got $maxFixedScale", maxFixedScale <= 1.01f)
        }

    @Test
    fun `jump guard ignores short hops and flags jumps above 2000 meters`() {
        val origin = LatLng(51.0447, -114.0719)
        // ~1.1 km north
        val nearTarget = LatLng(51.0547, -114.0719)
        assertNull(SpoofViewModel.computeJumpWarning(origin, nearTarget, "Near"))

        // ~6.6 km north -> BIKE recommended
        val mediumTarget = LatLng(51.1047, -114.0719)
        val medWarn =
            SpoofViewModel.computeJumpWarning(
                origin = origin,
                target = mediumTarget,
                label = "University",
                actionType = PendingJumpAction.STATIC,
            )
        assertNotNull(medWarn)
        assertTrue(medWarn!!.distanceMeters > 2000.0)
        assertEquals(TransportMode.BIKE, medWarn.recommendedMode)
        assertTrue(medWarn.estimatedTravelSeconds >= 60L)

        // ~22 km north -> CAR recommended
        val farTarget = LatLng(51.2447, -114.0719)
        val farWarn = SpoofViewModel.computeJumpWarning(origin, farTarget, "Airport")
        assertNotNull(farWarn)
        assertEquals(TransportMode.CAR, farWarn!!.recommendedMode)
        assertTrue(farWarn.distanceMeters > 20_000.0)
    }
}
