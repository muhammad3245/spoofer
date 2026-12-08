package com.spooferpro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineDecoderTest {
    @Test
    fun `decodes standard precision 5 polyline accurately`() {
        // Classic Google encoded polyline example: (38.5, -120.2), (40.7, -120.95), (43.252, -126.453)
        val decoded = PolylineDecoder.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertEquals(3, decoded.size)
        assertEquals(38.5, decoded[0].latitude, 0.001)
        assertEquals(-120.2, decoded[0].longitude, 0.001)
        assertEquals(40.7, decoded[1].latitude, 0.001)
        assertEquals(-120.95, decoded[1].longitude, 0.001)
        assertEquals(43.252, decoded[2].latitude, 0.001)
        assertEquals(-126.453, decoded[2].longitude, 0.001)
    }

    @Test
    fun `decodes precision 6 polyline without scaling error`() {
        val decoded = PolylineDecoder.decode("_ygo`BvtsyxEnI{W", precision = 6)
        assertTrue(decoded.size >= 2)
        assertEquals(51.116, decoded[0].latitude, 0.01)
        assertEquals(-114.205, decoded[0].longitude, 0.01)
    }

    @Test
    fun `empty polyline returns empty list`() {
        assertTrue(PolylineDecoder.decode("", precision = 5).isEmpty())
    }
}
