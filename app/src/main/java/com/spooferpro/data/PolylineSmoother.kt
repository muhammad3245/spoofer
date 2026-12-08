package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sqrt

object PolylineSmoother {
    private const val METERS_PER_DEG_LAT = 111_320.0

    /**
     * Rounds sharp intersections (> ~18 deg turn) with a smooth quadratic Bezier curve
     * so simulated movement glides naturally around corners instead of snapping.
     */
    fun roundCorners(
        points: List<LatLng>,
        cornerCutFraction: Double = 0.28,
        maxCutMeters: Double = 7.0,
    ): List<LatLng> {
        if (points.size < 3) return points
        val out = ArrayList<LatLng>(points.size * 2)
        out.add(points.first())

        for (i in 1 until points.lastIndex) {
            val prev = points[i - 1]
            val curr = points[i]
            val next = points[i + 1]

            val cosLat = cos(Math.toRadians(curr.latitude)).coerceAtLeast(0.1)
            val mPerDegLng = METERS_PER_DEG_LAT * cosLat

            val ax = (prev.longitude - curr.longitude) * mPerDegLng
            val ay = (prev.latitude - curr.latitude) * METERS_PER_DEG_LAT
            val lenA = sqrt(ax * ax + ay * ay)

            val cx = (next.longitude - curr.longitude) * mPerDegLng
            val cy = (next.latitude - curr.latitude) * METERS_PER_DEG_LAT
            val lenC = sqrt(cx * cx + cy * cy)

            if (lenA < 4.0 || lenC < 4.0) {
                out.add(curr)
                continue
            }

            // Cosine of angle between incoming direction (curr - prev) and outgoing (next - curr)
            val dot = ((-ax / lenA) * (cx / lenC)) + ((-ay / lenA) * (cy / lenC))
            if (dot > 0.95) {
                // Nearly straight (< ~18 degrees); keep vertex as-is
                out.add(curr)
                continue
            }

            val cutDistA = min(lenA * cornerCutFraction, maxCutMeters)
            val cutDistC = min(lenC * cornerCutFraction, maxCutMeters)
            val fracA = (cutDistA / lenA).coerceIn(0.05, 0.45)
            val fracC = (cutDistC / lenC).coerceIn(0.05, 0.45)

            val pBefore =
                LatLng(
                    curr.latitude + (prev.latitude - curr.latitude) * fracA,
                    curr.longitude + (prev.longitude - curr.longitude) * fracA,
                )
            val pAfter =
                LatLng(
                    curr.latitude + (next.latitude - curr.latitude) * fracC,
                    curr.longitude + (next.longitude - curr.longitude) * fracC,
                )
            val bezierMid =
                LatLng(
                    0.25 * pBefore.latitude + 0.5 * curr.latitude + 0.25 * pAfter.latitude,
                    0.25 * pBefore.longitude + 0.5 * curr.longitude + 0.25 * pAfter.longitude,
                )

            out.add(pBefore)
            out.add(bezierMid)
            out.add(pAfter)
        }

        out.add(points.last())
        return out
    }

    /**
     * Offsets walking routes laterally to the right-hand curb/sidewalk edge (~3.8 m)
     * with a smooth taper back to exact endpoints at the start and destination.
     */
    fun offsetToSidewalk(
        points: List<LatLng>,
        lateralMeters: Double = 3.8,
        taperMeters: Double = 12.0,
    ): List<LatLng> {
        if (points.size < 3 || lateralMeters == 0.0) return points

        val cumDist = DoubleArray(points.size)
        for (i in 1 until points.size) {
            cumDist[i] = cumDist[i - 1] + approxMeters(points[i - 1], points[i])
        }
        val totalLen = cumDist.last()
        if (totalLen < 20.0) return points

        val result = ArrayList<LatLng>(points.size)
        result.add(points.first())

        for (i in 1 until points.lastIndex) {
            val prev = points[i - 1]
            val curr = points[i]
            val next = points[i + 1]

            val cosLat = cos(Math.toRadians(curr.latitude)).coerceAtLeast(0.1)
            val mPerDegLng = METERS_PER_DEG_LAT * cosLat

            val tx = (next.longitude - prev.longitude) * mPerDegLng
            val ty = (next.latitude - prev.latitude) * METERS_PER_DEG_LAT
            val len = sqrt(tx * tx + ty * ty)
            if (len < 0.5) {
                result.add(curr)
                continue
            }

            // Right-hand perpendicular in (east, north) plane: (ty, -tx) / len
            val nx = ty / len
            val ny = -tx / len

            val rampIn = (cumDist[i] / taperMeters).coerceIn(0.0, 1.0)
            val rampOut = ((totalLen - cumDist[i]) / taperMeters).coerceIn(0.0, 1.0)
            val offset = lateralMeters * min(rampIn, rampOut)

            val newLat = curr.latitude + (ny * offset) / METERS_PER_DEG_LAT
            val newLng = curr.longitude + (nx * offset) / mPerDegLng
            result.add(LatLng(newLat, newLng))
        }

        result.add(points.last())
        return result
    }

    private fun approxMeters(
        a: LatLng,
        b: LatLng,
    ): Double {
        val midLat = Math.toRadians((a.latitude + b.latitude) * 0.5)
        val dx = (b.longitude - a.longitude) * METERS_PER_DEG_LAT * cos(midLat).coerceAtLeast(0.1)
        val dy = (b.latitude - a.latitude) * METERS_PER_DEG_LAT
        return sqrt(dx * dx + dy * dy)
    }
}
