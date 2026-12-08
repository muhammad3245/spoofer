package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineSmootherTest {
    @Test
    fun `offsetToSidewalk preserves endpoints and offsets northward walk east`() {
        val pts =
            listOf(
                LatLng(51.1000, -114.2000),
                LatLng(51.1005, -114.2000),
                LatLng(51.1010, -114.2000),
            )

        val offset = PolylineSmoother.offsetToSidewalk(pts, lateralMeters = 3.8, taperMeters = 12.0)
        assertEquals(3, offset.size)
        assertEquals(pts.first().latitude, offset.first().latitude, 1e-9)
        assertEquals(pts.first().longitude, offset.first().longitude, 1e-9)
        assertEquals(pts.last().latitude, offset.last().latitude, 1e-9)
        assertEquals(pts.last().longitude, offset.last().longitude, 1e-9)
        // Right-hand side when heading north is east (greater longitude)
        assertTrue(
            "Expected middle point shifted east to sidewalk",
            offset[1].longitude > pts[1].longitude + 0.00003,
        )
    }

    @Test
    fun `roundCorners smooths 90 degree turn while keeping endpoints exact`() {
        val corner =
            listOf(
                LatLng(51.1000, -114.2000),
                LatLng(51.1005, -114.2000),
                LatLng(51.1005, -114.1990),
            )

        val rounded = PolylineSmoother.roundCorners(corner)
        assertTrue("Expected smoothed corner to contain curve points", rounded.size > corner.size)
        assertEquals(corner.first(), rounded.first())
        assertEquals(corner.last(), rounded.last())
        // Curve midpoint should pull inside the turn (slightly south and east of sharp corner)
        val mid = rounded[2]
        assertTrue(mid.latitude < corner[1].latitude)
        assertTrue(mid.longitude > corner[1].longitude)
    }
}
