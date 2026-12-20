package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Fetches terrain elevation profiles along polylines (with short timeouts and
 * caching) so walking routes and transit legs report realistic GPS altitude and
 * steep climb/descent detection.
 */
@Singleton
class ElevationRepository
    @Inject
    constructor(
        private val okHttpClient: OkHttpClient,
        private val gson: Gson,
    ) {
        private val pointCache =
            object : LinkedHashMap<String, Double>(200, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Double>): Boolean = size > 200
            }

        suspend fun getSingleElevation(point: LatLng): Double? {
            val key = cacheKey(point)
            synchronized(pointCache) { pointCache[key] }?.let { return it }
            return fetchBatch(listOf(point))?.firstOrNull()?.also { elev ->
                synchronized(pointCache) { pointCache[key] = elev }
            }
        }

        suspend fun getPolylineElevations(polyline: List<LatLng>): List<Double> {
            if (polyline.isEmpty()) return emptyList()
            if (polyline.size == 1) {
                val single = getSingleElevation(polyline[0])
                return if (single != null) listOf(single) else emptyList()
            }

            // Sample up to 35 evenly spaced points to keep the HTTP query compact
            val sampleIndices = sampleIndices(polyline.size, maxSamples = 35)
            val sampledPoints = sampleIndices.map { polyline[it] }
            val sampledElevations = fetchBatch(sampledPoints) ?: return emptyList()
            if (sampledElevations.size != sampledPoints.size) return emptyList()

            sampledPoints.forEachIndexed { idx, pt ->
                synchronized(pointCache) { pointCache[cacheKey(pt)] = sampledElevations[idx] }
            }

            return interpolateFullPolyline(polyline.size, sampleIndices, sampledElevations)
        }

        private suspend fun fetchBatch(points: List<LatLng>): List<Double>? =
            withContext(Dispatchers.IO) {
                if (points.isEmpty()) return@withContext emptyList()
                try {
                    val lats = points.joinToString(",") { String.format(java.util.Locale.US, "%.5f", it.latitude) }
                    val lngs = points.joinToString(",") { String.format(java.util.Locale.US, "%.5f", it.longitude) }
                    val url = "https://api.open-meteo.com/v1/elevation?latitude=$lats&longitude=$lngs"
                    val request =
                        Request.Builder()
                            .url(url)
                            .header("User-Agent", "SpooferProAndroid/1.4")
                            .build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@withContext null
                        val body = response.body?.string() ?: return@withContext null
                        val root = gson.fromJson(body, JsonObject::class.java) ?: return@withContext null
                        val arr = root.getAsJsonArray("elevation") ?: return@withContext null
                        arr.mapNotNull { elem ->
                            if (!elem.isJsonNull && elem.isJsonPrimitive && elem.asJsonPrimitive.isNumber) {
                                elem.asDouble.takeIf { it.isFinite() }
                            } else {
                                null
                            }
                        }.takeIf { it.size == points.size }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }

        private fun sampleIndices(
            size: Int,
            maxSamples: Int,
        ): List<Int> {
            if (size <= maxSamples) return (0 until size).toList()
            val out = LinkedHashSet<Int>()
            for (i in 0 until maxSamples) {
                val idx = ((i.toDouble() / (maxSamples - 1)) * (size - 1)).roundToInt().coerceIn(0, size - 1)
                out.add(idx)
            }
            out.add(0)
            out.add(size - 1)
            return out.sorted()
        }

        private fun interpolateFullPolyline(
            totalSize: Int,
            sampleIndices: List<Int>,
            sampledElevations: List<Double>,
        ): List<Double> {
            val result = DoubleArray(totalSize)
            for (i in 0 until sampleIndices.lastIndex) {
                val startIdx = sampleIndices[i]
                val endIdx = sampleIndices[i + 1]
                val startElev = sampledElevations[i]
                val endElev = sampledElevations[i + 1]
                val span = (endIdx - startIdx).coerceAtLeast(1)
                for (j in startIdx..endIdx) {
                    val frac = (j - startIdx).toDouble() / span
                    result[j] = startElev + (endElev - startElev) * frac
                }
            }
            return result.toList()
        }

        private fun cacheKey(point: LatLng): String {
            return String.format(java.util.Locale.US, "%.4f,%.4f", point.latitude, point.longitude)
        }
    }
