package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.DirectionsRepository
import com.spooferpro.data.RouteInfo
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
}
