package com.spooferpro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocationLinkParserTest {
    @Test
    fun `parses catenary maps nearby link`() {
        val url = "https://maps.catenarymaps.org/?page=nearby&lat=51.1161691681923&lon=-114.20583898617474#map=17/51.116169/-114.205839"
        val res = LocationLinkParser.parse(url)
        assertNotNull(res)
        assertEquals(51.116169, res!!.latitude, 0.0001)
        assertEquals(-114.205839, res.longitude, 0.0001)
    }

    @Test
    fun `parses google maps at-coord and query-coord links`() {
        val atUrl = "https://www.google.com/maps/place/Calgary+Tower/@51.044308,-114.063091,17z"
        val res1 = LocationLinkParser.parse(atUrl)
        assertNotNull(res1)
        assertEquals(51.044308, res1!!.latitude, 0.0001)
        assertEquals(-114.063091, res1.longitude, 0.0001)

        val qUrl = "https://maps.google.com/?q=51.0447,-114.0719"
        val res2 = LocationLinkParser.parse(qUrl)
        assertNotNull(res2)
        assertEquals(51.0447, res2!!.latitude, 0.0001)
        assertEquals(-114.0719, res2.longitude, 0.0001)
    }

    @Test
    fun `parses geo uri and plain coordinates`() {
        val geo = LocationLinkParser.parse("geo:51.0447,-114.0719?q=51.0447,-114.0719(Downtown)")
        assertNotNull(geo)
        assertEquals(51.0447, geo!!.latitude, 0.0001)

        val plain = LocationLinkParser.parse("  51.1161, -114.2058 ")
        assertNotNull(plain)
        assertEquals(-114.2058, plain!!.longitude, 0.0001)

        assertNull(LocationLinkParser.parse("Calgary Tower"))
    }
}
