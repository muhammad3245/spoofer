package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxRouteManagerTest {
    @Test
    fun `export and re-parse track preserves GPX coordinates cleanly`() {
        val original =
            listOf(
                LatLng(51.11078, -114.20983),
                LatLng(51.09850, -114.17500),
                LatLng(51.08682, -114.13774),
            )

        val gpx = GpxRouteManager.exportTrackToGpx("School to Fusion", original)
        assertTrue(gpx.contains("<trkpt"))
        assertTrue(gpx.contains("School to Fusion"))

        val parsed = GpxRouteManager.parseGpx(gpx)
        assertEquals(original.size, parsed.size)
        for (i in original.indices) {
            assertEquals(original[i].latitude, parsed[i].latitude, 0.0001)
            assertEquals(original[i].longitude, parsed[i].longitude, 0.0001)
        }
    }
}
