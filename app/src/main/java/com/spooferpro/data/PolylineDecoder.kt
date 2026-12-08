package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import kotlin.math.pow

object PolylineDecoder {
    fun decode(
        encoded: String,
        precision: Int = 5,
    ): List<LatLng> {
        if (encoded.isEmpty()) return emptyList()
        val factor = 10.0.pow(precision)
        val poly = mutableListOf<LatLng>()
        var index = 0
        var lat = 0
        var lng = 0

        while (index < encoded.length) {
            var shift = 0
            var result = 0
            var b: Int
            do {
                if (index >= encoded.length) return poly
                b = encoded[index++].code - 63
                result = result or ((b and 0x1F) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dlat

            shift = 0
            result = 0
            do {
                if (index >= encoded.length) return poly
                b = encoded[index++].code - 63
                result = result or ((b and 0x1F) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dlng

            poly.add(LatLng(lat / factor, lng / factor))
        }
        return poly
    }
}
