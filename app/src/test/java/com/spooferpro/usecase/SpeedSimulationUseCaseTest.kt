package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.RouteInfo
import com.spooferpro.model.StairPhase
import com.spooferpro.model.TransportMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedSimulationUseCaseTest {
    @Test
    fun `passes transport mode to repository and advances smoothly with normalized bearing`() =
        runTest {
            val repo = mockk<DirectionsRepository>()
            val origin = LatLng(51.0447, -114.0719)
            val dest = LatLng(51.0547, -114.0719)
            coEvery { repo.getRoute(origin, dest, TransportMode.WALK) } returns
                RouteInfo(
                    polyline = listOf(origin, dest),
                    durationSeconds = 800,
                    distanceMeters = 1112,
                )

            val useCase = SpeedSimulationUseCase(repo)
            useCase.initialize(origin, dest, TransportMode.WALK)

            coVerify(exactly = 1) { repo.getRoute(origin, dest, TransportMode.WALK) }

            val step1 = useCase.tick(100f)
            assertNotNull(step1)
            assertFalse(step1!!.arrived)
            assertTrue(step1.bearing in 0f..360f)
            assertTrue(step1.position.latitude > origin.latitude)
            assertTrue(step1.position.latitude < dest.latitude)

            val stepFinish = useCase.tick(2000f)
            assertNotNull(stepFinish)
            assertTrue(stepFinish!!.arrived)
            assertEquals(dest.latitude, stepFinish.position.latitude, 0.0001)
            assertEquals(0.0, useCase.remainingDistance, 0.01)
        }

    @Test
    fun `stopAndGo pauses briefly at major intersection turn`() =
        runTest {
            val repo = mockk<DirectionsRepository>()
            val a = LatLng(51.1000, -114.2000)
            val corner = LatLng(51.1010, -114.2000)
            val b = LatLng(51.1010, -114.1985)
            coEvery { repo.getRoute(a, b, TransportMode.WALK) } returns
                RouteInfo(polyline = listOf(a, corner, b), durationSeconds = 120, distanceMeters = 215)

            val useCase = SpeedSimulationUseCase(repo)
            useCase.initialize(a, b, TransportMode.WALK, stopAndGoEnabled = true)

            var sawIntersectionPause = false
            var arrived = false
            for (i in 0 until 80) {
                val res = useCase.tick(distanceThisTickMeters = 10f, deltaMs = 500L) ?: break
                if (res.isPausedAtIntersection) {
                    sawIntersectionPause = true
                }
                if (res.arrived) {
                    arrived = true
                    break
                }
            }

            assertTrue("Expected brief crosswalk pause at 90 degree intersection", sawIntersectionPause)
            assertTrue("Expected route to resume and finish cleanly", arrived)
        }

    @Test
    fun `walk route detects ascending and descending elevation slopes`() =
        runTest {
            val repo = mockk<DirectionsRepository>()
            val a = LatLng(51.1000, -114.2000)
            val b = LatLng(51.1003, -114.2000)
            val c = LatLng(51.1006, -114.2000)
            coEvery { repo.getRoute(a, c, TransportMode.WALK) } returns
                RouteInfo(
                    polyline = listOf(a, b, c),
                    durationSeconds = 60,
                    distanceMeters = 67,
                    elevations = listOf(100.0, 108.0, 100.0),
                )

            val useCase = SpeedSimulationUseCase(repo)
            useCase.initialize(a, c, TransportMode.WALK)

            var sawUp = false
            var sawDown = false
            for (i in 0 until 40) {
                val res = useCase.tick(4f, 500L) ?: break
                if (res.stairPhase == StairPhase.ASCENDING) sawUp = true
                if (res.stairPhase == StairPhase.DESCENDING) sawDown = true
                if (res.arrived) break
            }

            assertTrue("Expected climbing slope/stair detection on uphill leg", sawUp)
            assertTrue("Expected descending slope/stair detection on downhill leg", sawDown)
        }

    @Test
    fun `driving accelerates smoothly and slows into 90 degree corners`() =
        runTest {
            val repo = mockk<DirectionsRepository>()
            val a = LatLng(51.1000, -114.2000)
            val corner = LatLng(51.1010, -114.2000)
            val b = LatLng(51.1010, -114.1985)
            coEvery { repo.getRoute(a, b, TransportMode.CAR) } returns
                RouteInfo(polyline = listOf(a, corner, b), durationSeconds = 30, distanceMeters = 215)

            val useCase = SpeedSimulationUseCase(repo)
            useCase.initialize(a, b, TransportMode.CAR, stopAndGoEnabled = false)

            val firstTick = useCase.tick(6f, 500L)!!
            assertTrue("Expected gradual initial acceleration ramp (< 0.8x)", firstTick.speedScale < 0.8f)

            var minCornerScale = 1.0f
            for (i in 0 until 30) {
                val res = useCase.tick(6f, 500L) ?: break
                if (res.speedScale < minCornerScale) {
                    minCornerScale = res.speedScale
                }
                if (res.arrived) break
            }
            assertTrue("Expected braking slowdown around 90-degree corner", minCornerScale <= 0.65f)
        }
}
