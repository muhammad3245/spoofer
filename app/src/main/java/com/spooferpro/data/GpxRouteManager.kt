package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.db.SpoofHistoryEntity
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

object GpxRouteManager {
    fun parseGpx(xmlContent: String): List<LatLng> {
        if (xmlContent.isBlank()) return emptyList()
        return runCatching {
            val factory =
                DocumentBuilderFactory.newInstance().apply {
                    isNamespaceAware = false
                    isExpandEntityReferences = false
                    runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                    runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                    runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                    runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                }
            val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8)))
            val points = mutableListOf<LatLng>()

            val tagPriority = listOf("trkpt", "rtept", "wpt")
            for (tag in tagPriority) {
                val nodes = doc.getElementsByTagName(tag)
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    val lat = el.getAttribute("lat").toDoubleOrNull()?.takeIf { it.isFinite() } ?: continue
                    val lon = el.getAttribute("lon").toDoubleOrNull()?.takeIf { it.isFinite() } ?: continue
                    if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                        points.add(LatLng(lat, lon))
                    }
                }
                if (points.isNotEmpty()) break
            }
            points
        }.getOrDefault(emptyList())
    }

    fun exportTrackToGpx(
        trackName: String,
        points: List<LatLng>,
    ): String {
        val iso =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="SpooferPro" xmlns="http://www.topografix.com/GPX/1/1">""")
        sb.appendLine("  <metadata><time>${iso.format(Date())}</time></metadata>")
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${escapeXml(trackName)}</name>")
        sb.appendLine("    <trkseg>")
        points.forEach { pt ->
            sb.appendLine(String.format(Locale.US, "      <trkpt lat=\"%.6f\" lon=\"%.6f\"/>", pt.latitude, pt.longitude))
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    fun exportHistoryToGpx(entries: List<SpoofHistoryEntity>): String {
        val iso =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="SpooferPro" xmlns="http://www.topografix.com/GPX/1/1">""")
        entries.reversed().forEach { entry ->
            val label = escapeXml(entry.destinationName ?: "${entry.mode} Session")
            val timeStr = iso.format(Date(entry.startTime))
            sb.appendLine(
                String.format(
                    Locale.US,
                    "  <wpt lat=\"%.6f\" lon=\"%.6f\"><time>%s</time><name>%s</name><desc>%s</desc></wpt>",
                    entry.targetLatitude,
                    entry.targetLongitude,
                    timeStr,
                    label,
                    escapeXml(entry.mode),
                ),
            )
        }
        sb.appendLine("  <trk><name>SpooferPro History Route</name><trkseg>")
        entries.reversed().forEach { entry ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "    <trkpt lat=\"%.6f\" lon=\"%.6f\"><time>%s</time></trkpt>",
                    entry.targetLatitude,
                    entry.targetLongitude,
                    iso.format(Date(entry.startTime)),
                ),
            )
        }
        sb.appendLine("  </trkseg></trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    private fun escapeXml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
