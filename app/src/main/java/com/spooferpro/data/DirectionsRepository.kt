package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.spooferpro.model.TransportMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Singleton
class DirectionsRepository
    @Inject
    constructor(
        private val okHttpClient: OkHttpClient,
        private val gson: Gson,
        private val prefsDataStore: PreferencesDataStore,
        private val elevationRepository: ElevationRepository,
    ) {
        private val cache =
            object : LinkedHashMap<String, RouteInfo>(30, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RouteInfo>): Boolean {
                    return size > 30
                }
            }

        private val etaMutex = Mutex()
        private var lastCallTime = 0L

        suspend fun getRoute(
            origin: LatLng,
            destination: LatLng,
            transportMode: TransportMode = TransportMode.CAR,
        ): RouteInfo {
            if (!isValidLatLng(origin) || !isValidLatLng(destination)) {
                throw IOException("Invalid origin or destination coordinates")
            }
            val straightDist = haversineMeters(origin, destination)
            if (straightDist < 10.0) {
                throw IOException("Origin and destination are the same location")
            }

            val sidewalkSide =
                if (transportMode == TransportMode.WALK) {
                    try {
                        prefsDataStore.sidewalkSide.first()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        "RIGHT"
                    }
                } else {
                    "CENTER"
                }
            val sidewalkOffset =
                if (transportMode == TransportMode.WALK) {
                    try {
                        prefsDataStore.sidewalkOffsetMeters.first()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        3.8f
                    }
                } else {
                    0f
                }
            val effectiveSignedOffset =
                when (sidewalkSide.uppercase()) {
                    "LEFT" -> -sidewalkOffset.toDouble()
                    "CENTER" -> 0.0
                    else -> sidewalkOffset.toDouble()
                }
            val cacheKey =
                "${transportMode.name}:$effectiveSignedOffset:" +
                    "${origin.latitude},${origin.longitude}-${destination.latitude},${destination.longitude}"
            synchronized(cache) {
                cache[cacheKey]?.let { return it }
            }

            return withContext(Dispatchers.IO) {
                val coords =
                    "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}"
                val query = "?overview=full&geometries=polyline&alternatives=false"
                val urls =
                    when (transportMode) {
                        TransportMode.WALK ->
                            listOf(
                                "https://routing.openstreetmap.de/routed-foot/route/v1/driving/$coords$query",
                                "https://router.project-osrm.org/route/v1/foot/$coords$query",
                            )
                        TransportMode.BIKE ->
                            listOf(
                                "https://routing.openstreetmap.de/routed-bike/route/v1/driving/$coords$query",
                                "https://router.project-osrm.org/route/v1/cycling/$coords$query",
                            )
                        TransportMode.CAR ->
                            listOf(
                                "https://router.project-osrm.org/route/v1/driving/$coords$query",
                                "https://routing.openstreetmap.de/routed-car/route/v1/driving/$coords$query",
                            )
                    }

                var lastError: Exception? = null
                for (url in urls) {
                    try {
                        val rawRoute = fetchOsrmRoute(url, transportMode, effectiveSignedOffset)
                        val elev =
                            withTimeoutOrNull(1500L) {
                                elevationRepository.getPolylineElevations(rawRoute.polyline)
                            }.orEmpty()
                        val route = rawRoute.copy(elevations = elev)
                        synchronized(cache) { cache[cacheKey] = route }
                        return@withContext route
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastError = e
                    }
                }

                // Fallback to straight-line interpolated route if all routers fail
                if (straightDist >= 10.0) {
                    val speedMps = (transportMode.defaultSpeedKmh / 3.6).coerceAtLeast(1.0)
                    val fallbackPoly = interpolateLine(origin, destination, steps = 20)
                    val elev =
                        withTimeoutOrNull(1200L) {
                            elevationRepository.getPolylineElevations(fallbackPoly)
                        }.orEmpty()
                    val fallback =
                        RouteInfo(
                            polyline = fallbackPoly,
                            durationSeconds = (straightDist / speedMps).toInt().coerceAtLeast(1),
                            distanceMeters = straightDist.toInt(),
                            elevations = elev,
                        )
                    return@withContext fallback
                }

                throw lastError ?: IOException("Could not compute route")
            }
        }

        private fun fetchOsrmRoute(
            url: String,
            transportMode: TransportMode,
            sidewalkSignedMeters: Double,
        ): RouteInfo {
            val request =
                Request.Builder()
                    .url(url)
                    .header("User-Agent", "SpooferProAndroid/1.2")
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: throw IOException("Empty response from router")
                if (!response.isSuccessful) {
                    throw IOException("Router error ${response.code}")
                }
                val json =
                    try {
                        gson.fromJson(body, JsonObject::class.java)
                    } catch (_: Exception) {
                        throw IOException("Invalid router response")
                    } ?: throw IOException("Empty JSON from router")
                val codeElem = json.get("code")
                val code = if (codeElem != null && !codeElem.isJsonNull) codeElem.asString else null
                if (code != "Ok") {
                    throw IOException("Router error: ${code ?: "Unknown"}")
                }
                val routes = json.getAsJsonArray("routes")
                if (routes == null || routes.size() == 0 || !routes[0].isJsonObject) {
                    throw IOException("No routes returned")
                }
                val route = routes[0].asJsonObject
                val geometryElem = route.get("geometry")
                val geometry =
                    if (geometryElem != null && !geometryElem.isJsonNull) {
                        geometryElem.asString
                    } else {
                        throw IOException("Missing route geometry")
                    }
                val distElem = route.get("distance")
                val rawDistance =
                    if (distElem != null && !distElem.isJsonNull && distElem.isJsonPrimitive) {
                        distElem.asDouble.takeIf { it.isFinite() } ?: 1.0
                    } else {
                        1.0
                    }
                val distance = rawDistance.toInt().coerceAtLeast(1)
                val durElem = route.get("duration")
                val rawDuration =
                    if (durElem != null && !durElem.isJsonNull && durElem.isJsonPrimitive) {
                        durElem.asDouble.takeIf { it.isFinite() }?.toInt() ?: 0
                    } else {
                        0
                    }
                val duration =
                    if (rawDuration > 0) {
                        rawDuration
                    } else {
                        (distance / (transportMode.defaultSpeedKmh / 3.6)).toInt().coerceAtLeast(1)
                    }
                val rawPolyline = PolylineDecoder.decode(geometry, precision = 5)
                if (rawPolyline.size < 2) throw IOException("Route polyline too short")
                val rounded = PolylineSmoother.roundCorners(rawPolyline)
                val polyline =
                    if (transportMode == TransportMode.WALK && sidewalkSignedMeters != 0.0) {
                        PolylineSmoother.offsetToSidewalk(rounded, lateralMeters = sidewalkSignedMeters)
                    } else {
                        rounded
                    }
                return RouteInfo(
                    polyline = polyline,
                    durationSeconds = duration,
                    distanceMeters = distance,
                )
            }
        }

        suspend fun getETA(
            origin: LatLng,
            destination: LatLng,
            transportMode: TransportMode = TransportMode.CAR,
        ): Int {
            etaMutex.withLock {
                val now = System.currentTimeMillis()
                val elapsed = now - lastCallTime
                if (elapsed < 300L) {
                    delay(300L - elapsed)
                }
                lastCallTime = System.currentTimeMillis()
            }
            return getRoute(origin, destination, transportMode).durationSeconds
        }

        private fun interpolateLine(
            origin: LatLng,
            destination: LatLng,
            steps: Int,
        ): List<LatLng> {
            return (0..steps).map { i ->
                val f = i.toDouble() / steps
                LatLng(
                    origin.latitude + (destination.latitude - origin.latitude) * f,
                    origin.longitude + (destination.longitude - origin.longitude) * f,
                )
            }
        }

        private fun haversineMeters(
            a: LatLng,
            b: LatLng,
        ): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(b.latitude - a.latitude)
            val dLng = Math.toRadians(b.longitude - a.longitude)
            val sinLat = sin(dLat / 2)
            val sinLng = sin(dLng / 2)
            val aVal =
                (
                    sinLat * sinLat + cos(Math.toRadians(a.latitude)) *
                        cos(Math.toRadians(b.latitude)) * sinLng * sinLng
                ).coerceIn(0.0, 1.0)
            return r * 2 * atan2(sqrt(aVal), sqrt(1.0 - aVal))
        }

        private fun isValidLatLng(point: LatLng): Boolean =
            point.latitude.isFinite() &&
                point.longitude.isFinite() &&
                point.latitude in -90.0..90.0 &&
                point.longitude in -180.0..180.0
    }

data class RouteInfo(
    val polyline: List<LatLng>,
    val durationSeconds: Int,
    val distanceMeters: Int,
    val elevations: List<Double> = emptyList(),
)
