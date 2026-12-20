package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import java.net.URLDecoder

object LocationLinkParser {
    private val plainCoordRegex = Regex("""^\s*(-?\d{1,2}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)\s*$""")
    private val atCoordRegex = Regex("""@(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""")
    private val threeDFourDRegex = Regex("""!3d(-?\d{1,2}\.\d+)!4d(-?\d{1,3}\.\d+)""")
    private val queryCoordRegex = Regex("""[?&](?:q|ll|destination|origin|center)=(-?\d{1,2}\.\d+)(?:%2C|,)(-?\d{1,3}\.\d+)""")
    private val catenaryParamRegex = Regex("""lat=(-?\d{1,2}\.\d+)&lon=(-?\d{1,3}\.\d+)""")
    private val catenaryHashRegex = Regex("""#map=\d+(?:\.\d+)?/(-?\d{1,2}\.\d+)/(-?\d{1,3}\.\d+)""")
    private val geoRegex = Regex("""^geo:(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)(?:\?q=([^&]+))?""")

    fun parse(input: String): LatLng? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val decoded = runCatching { URLDecoder.decode(trimmed, "UTF-8") }.getOrDefault(trimmed)

        plainCoordRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        geoRegex.find(decoded)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lng = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && !(lat == 0.0 && lng == 0.0)) {
                return validLatLng(lat, lng)
            }
            val qPart = m.groupValues[3]
            Regex("""(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""").find(qPart)?.let { qm ->
                return validLatLng(qm.groupValues[1].toDoubleOrNull(), qm.groupValues[2].toDoubleOrNull())
            }
        }

        threeDFourDRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        catenaryParamRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        catenaryHashRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        queryCoordRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        atCoordRegex.find(decoded)?.let { m ->
            return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
        }

        // Fallback: extract any embedded lat,lng inside a URL or shared message
        if (decoded.contains("http") || decoded.contains("maps")) {
            Regex("""(-?\d{1,2}\.\d{3,}),\s*(-?\d{1,3}\.\d{3,})""").find(decoded)?.let { m ->
                return validLatLng(m.groupValues[1].toDoubleOrNull(), m.groupValues[2].toDoubleOrNull())
            }
        }

        return null
    }

    private fun validLatLng(
        lat: Double?,
        lng: Double?,
    ): LatLng? {
        if (lat == null || lng == null) return null
        if (!lat.isFinite() || !lng.isFinite()) return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return LatLng(lat, lng)
    }
}
