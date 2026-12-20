package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.spooferpro.BuildConfig
import com.spooferpro.model.LiveTransitVehicle
import com.spooferpro.model.NearbyDeparture
import com.spooferpro.model.NearbyTransitStop
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLeg
import com.spooferpro.model.TransitLegMode
import com.spooferpro.model.TransitStop
import com.spooferpro.model.TransportMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Singleton
class TransitRepository
    @Inject
    constructor(
        private val okHttpClient: OkHttpClient,
        private val gson: Gson,
        private val directionsRepo: DirectionsRepository,
        private val prefs: PreferencesDataStore,
    ) {
        suspend fun getTransitRoutes(
            origin: LatLng,
            destination: LatLng,
            departureEpochSec: Long? = null,
            arrivalEpochSec: Long? = null,
        ): List<TransitItinerary> =
            withContext(Dispatchers.IO) {
                if (!isValidCoord(origin.latitude, origin.longitude) ||
                    !isValidCoord(destination.latitude, destination.longitude)
                ) {
                    throw IOException("Invalid origin or destination coordinates")
                }
                if (haversineMeters(origin, destination) < 20.0) {
                    throw IOException("Origin and destination are too close for transit")
                }

                val savedApiKey = runSuspendCatching { prefs.googleMapsApiKey.first() }.getOrDefault("")
                val apiKey = savedApiKey.ifBlank { BuildConfig.MAPS_API_KEY }

                coroutineScope {
                    val googleApiDeferred =
                        async {
                            if (apiKey.isNotBlank()) {
                                runSuspendCatching {
                                    fetchGoogleDirectionsApiTransit(origin, destination, apiKey, departureEpochSec, arrivalEpochSec)
                                }.getOrDefault(emptyList())
                            } else {
                                emptyList()
                            }
                        }
                    val googleWebDeferred =
                        async {
                            if (departureEpochSec == null && arrivalEpochSec == null) {
                                runSuspendCatching { fetchGoogleMapsLiveTransit(origin, destination) }.getOrDefault(emptyList())
                            } else {
                                emptyList()
                            }
                        }
                    val edelweissDeferred =
                        async {
                            val depHint =
                                arrivalEpochSec?.let { (it - 2400L).coerceAtLeast(System.currentTimeMillis() / 1000L) }
                                    ?: departureEpochSec
                            runSuspendCatching { fetchCatenaryEdelweissTransit(origin, destination, depHint) }.getOrDefault(emptyList())
                        }

                    val rawResult =
                        run {
                            val googleApiRoutes = googleApiDeferred.await()
                            val googleWebRoutes = googleWebDeferred.await()
                            val edelweissRoutes = edelweissDeferred.await()
                            val googleRoutes = if (googleApiRoutes.isNotEmpty()) googleApiRoutes else googleWebRoutes

                            when {
                                googleRoutes.isNotEmpty() -> {
                                    val enriched = googleRoutes.map { enrichGoogleItinerary(it, edelweissRoutes) }
                                    val extraCatenary =
                                        edelweissRoutes.filter { cat ->
                                            enriched.none { sameSummary(it, cat) }
                                        }.take(2)
                                    enriched + extraCatenary
                                }
                                edelweissRoutes.isNotEmpty() -> edelweissRoutes
                                else ->
                                    runSuspendCatching {
                                        fetchTransitousTransit(origin, destination, departureEpochSec, arrivalEpochSec)
                                    }.getOrDefault(emptyList())
                            }
                        }

                    if (rawResult.isEmpty()) {
                        throw IOException("No real-time transit routes found between these addresses")
                    }

                    if (arrivalEpochSec != null) {
                        val onTime = rawResult.filter { it.endEpochSec <= arrivalEpochSec + 120L }.sortedByDescending { it.endEpochSec }
                        val late = rawResult.filter { it.endEpochSec > arrivalEpochSec + 120L }.sortedBy { it.endEpochSec }
                        return@coroutineScope (onTime + late)
                    }
                    rawResult
                }
            }

        private fun fetchGoogleDirectionsApiTransit(
            origin: LatLng,
            destination: LatLng,
            apiKey: String,
            departureEpochSec: Long? = null,
            arrivalEpochSec: Long? = null,
        ): List<TransitItinerary> {
            val timeClause =
                if (arrivalEpochSec != null) {
                    "arrival_time=$arrivalEpochSec"
                } else {
                    "departure_time=${departureEpochSec ?: "now"}"
                }
            val url =
                "https://maps.googleapis.com/maps/api/directions/json" +
                    "?origin=${origin.latitude},${origin.longitude}" +
                    "&destination=${destination.latitude},${destination.longitude}" +
                    "&mode=transit&$timeClause&alternatives=true&key=$apiKey"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = parseJsonObject(body) ?: return emptyList()
                if (root.get("status").asStringOrNull() != "OK") return emptyList()
                val routes = root.getAsJsonArray("routes") ?: return emptyList()
                return routes.mapIndexedNotNull { idx, elem ->
                    elem.asObjectOrNull()?.let { parseGoogleApiRoute(idx, it) }
                }
            }
        }

        private fun parseGoogleApiRoute(
            index: Int,
            routeObj: JsonObject,
        ): TransitItinerary? {
            val legObj = routeObj.getAsJsonArray("legs")?.firstOrNull().asObjectOrNull() ?: return null
            val steps = legObj.getAsJsonArray("steps") ?: return null
            val durationSec = legObj.get("duration").asObjectOrNull()?.get("value").asIntOrNull() ?: 0
            val distanceM = legObj.get("distance").asObjectOrNull()?.get("value").asIntOrNull() ?: 0
            val startSec = legObj.get("departure_time").asObjectOrNull()?.get("value").asLongOrNull() ?: (System.currentTimeMillis() / 1000)
            val endSec = legObj.get("arrival_time").asObjectOrNull()?.get("value").asLongOrNull() ?: (startSec + durationSec)
            val fareText = routeObj.get("fare").asObjectOrNull()?.get("text").asStringOrNull()

            val legs =
                steps.mapNotNull { stepElem ->
                    val step = stepElem.asObjectOrNull() ?: return@mapNotNull null
                    val travelMode = step.get("travel_mode").asStringOrNull() ?: "WALKING"
                    val stepPoly = step.get("polyline").asObjectOrNull()?.get("points").asStringOrNull().orEmpty()
                    val decoded = PolylineDecoder.decode(stepPoly, 5)
                    val stepDist = step.get("distance").asObjectOrNull()?.get("value").asIntOrNull() ?: 0
                    val stepDur = step.get("duration").asObjectOrNull()?.get("value").asIntOrNull() ?: 0

                    if (travelMode == "TRANSIT") {
                        val td = step.get("transit_details").asObjectOrNull()
                        val line = td?.get("line").asObjectOrNull()
                        val vehicleType = line?.get("vehicle").asObjectOrNull()?.get("type").asStringOrNull().orEmpty()
                        val mode = mapGoogleVehicleType(vehicleType)
                        val depStop = td?.get("departure_stop").asObjectOrNull()
                        val arrStop = td?.get("arrival_stop").asObjectOrNull()
                        val depLoc = depStop?.get("location").asObjectOrNull()
                        val arrLoc = arrStop?.get("location").asObjectOrNull()
                        val depLat = depLoc?.get("lat").asDoubleOrNull()
                        val depLng = depLoc?.get("lng").asDoubleOrNull()
                        val arrLat = arrLoc?.get("lat").asDoubleOrNull()
                        val arrLng = arrLoc?.get("lng").asDoubleOrNull()
                        val depEpoch = td?.get("departure_time").asObjectOrNull()?.get("value").asLongOrNull() ?: startSec
                        val arrEpoch = td?.get("arrival_time").asObjectOrNull()?.get("value").asLongOrNull() ?: (depEpoch + stepDur)
                        val agency = line?.getAsJsonArray("agencies")?.firstOrNull().asObjectOrNull()?.get("name").asStringOrNull()

                        TransitLeg(
                            mode = mode,
                            lineShortName = line?.get("short_name").asStringOrNull() ?: line?.get("name").asStringOrNull(),
                            lineName = line?.get("name").asStringOrNull(),
                            headsign = td?.get("headsign").asStringOrNull(),
                            agencyName = agency,
                            colorHex = line?.get("color").asStringOrNull(),
                            textColorHex = line?.get("text_color").asStringOrNull(),
                            durationSeconds = stepDur,
                            distanceMeters = stepDist,
                            startEpochSec = depEpoch,
                            endEpochSec = arrEpoch,
                            isRealTime = true,
                            boardingStop =
                                if (depLat != null && depLng != null && isValidCoord(depLat, depLng)) {
                                    TransitStop(
                                        name = depStop?.get("name").asStringOrNull() ?: "Boarding Stop",
                                        location = LatLng(depLat, depLng),
                                        departureEpochSec = depEpoch,
                                        isRealTime = true,
                                    )
                                } else {
                                    null
                                },
                            alightingStop =
                                if (arrLat != null && arrLng != null && isValidCoord(arrLat, arrLng)) {
                                    TransitStop(
                                        name = arrStop?.get("name").asStringOrNull() ?: "Alighting Stop",
                                        location = LatLng(arrLat, arrLng),
                                        arrivalEpochSec = arrEpoch,
                                        isRealTime = true,
                                    )
                                } else {
                                    null
                                },
                            polyline = decoded,
                        )
                    } else {
                        TransitLeg(
                            mode = TransitLegMode.WALK,
                            durationSeconds = stepDur,
                            distanceMeters = stepDist,
                            polyline = decoded,
                        )
                    }
                }

            if (legs.isEmpty()) return null
            val transfers = (legs.count { it.mode.isTransit } - 1).coerceAtLeast(0)
            return TransitItinerary(
                id = "gapi-$index",
                source = "Google Maps API",
                durationSeconds = durationSec,
                distanceMeters = distanceM,
                transfers = transfers,
                startEpochSec = startSec,
                endEpochSec = endSec,
                fareText = fareText,
                isRealTime = true,
                legs = legs,
            )
        }

        private fun fetchGoogleMapsLiveTransit(
            origin: LatLng,
            destination: LatLng,
        ): List<TransitItinerary> {
            val dirPageUrl =
                "https://www.google.com/maps/dir/?api=1" +
                    "&origin=${origin.latitude},${origin.longitude}" +
                    "&destination=${destination.latitude},${destination.longitude}" +
                    "&travelmode=transit"
            val dirReq =
                Request.Builder()
                    .url(dirPageUrl)
                    .header("User-Agent", DESKTOP_UA)
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()

            val html =
                okHttpClient.newCall(dirReq).execute().use { resp ->
                    if (!resp.isSuccessful) return emptyList()
                    resp.body?.string() ?: return emptyList()
                }

            val match = Regex("""(/maps/preview/directions\?[^"\\]+)""").find(html) ?: return emptyList()
            val previewPath =
                match.groupValues[1]
                    .replace("&amp;", "&")
                    .replace("\\u003d", "=")
                    .replace("\\u0026", "&")

            val previewReq =
                Request.Builder()
                    .url("https://www.google.com$previewPath")
                    .header("User-Agent", DESKTOP_UA)
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()

            val rawJson =
                okHttpClient.newCall(previewReq).execute().use { resp ->
                    if (!resp.isSuccessful) return emptyList()
                    resp.body?.string() ?: return emptyList()
                }

            val cleanJson = if (rawJson.startsWith(")]}'")) rawJson.substring(4) else rawJson
            val root = parseJsonArray(cleanJson) ?: return emptyList()
            val routes = root.getOrNull(0)?.asArrayOrNull()?.getOrNull(1)?.asArrayOrNull() ?: return emptyList()

            return routes.mapIndexedNotNull { index, routeElem ->
                parseGooglePreviewRoute(index, routeElem.asArrayOrNull(), origin, destination)
            }
        }

        private fun parseGooglePreviewRoute(
            index: Int,
            routeArr: JsonArray?,
            origin: LatLng,
            destination: LatLng,
        ): TransitItinerary? {
            if (routeArr == null) return null
            val summary = routeArr.getOrNull(0)?.asArrayOrNull() ?: return null
            val durationSec = summary.getOrNull(3)?.asArrayOrNull()?.getOrNull(0)?.asIntOrNull() ?: 0
            val distanceM = summary.getOrNull(2)?.asArrayOrNull()?.getOrNull(0)?.asIntOrNull() ?: 0
            val freqText = summary.getOrNull(1)?.asStringOrNull()
            val fareText = summary.getOrNull(11)?.asArrayOrNull()?.getOrNull(1)?.asStringOrNull()

            val timesArr = summary.getOrNull(5)?.asArrayOrNull()
            val startEpoch = timesArr?.getOrNull(0)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull() ?: (System.currentTimeMillis() / 1000)
            val endEpoch = timesArr?.getOrNull(1)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull() ?: (startEpoch + durationSec)

            val rawLegs =
                routeArr.getOrNull(1)?.asArrayOrNull()
                    ?.getOrNull(0)?.asArrayOrNull()
                    ?.getOrNull(1)?.asArrayOrNull()
                    ?: return null

            val parsedLegs =
                rawLegs.mapNotNull { legElem ->
                    parseGooglePreviewLeg(legElem.asArrayOrNull(), startEpoch)
                }
            if (parsedLegs.isEmpty()) return null

            // Fill missing start/end coordinates on walk legs using adjacent stop/origin/dest
            val connectedLegs = connectLegEndpoints(parsedLegs, origin, destination)
            val transitCount = connectedLegs.count { it.mode.isTransit }
            val anyRealtime = connectedLegs.any { it.isRealTime }

            return TransitItinerary(
                id = "gmaps-$index",
                source = "Google Maps Live",
                durationSeconds = if (durationSec > 0) durationSec else connectedLegs.sumOf { it.durationSeconds },
                distanceMeters = if (distanceM > 0) distanceM else connectedLegs.sumOf { it.distanceMeters },
                transfers = (transitCount - 1).coerceAtLeast(0),
                startEpochSec = startEpoch,
                endEpochSec = endEpoch,
                fareText = fareText,
                frequencyText = freqText,
                isRealTime = anyRealtime,
                legs = connectedLegs,
            )
        }

        private fun parseGooglePreviewLeg(
            legArr: JsonArray?,
            fallbackStartEpoch: Long,
        ): TransitLeg? {
            if (legArr == null) return null
            val legMeta = legArr.getOrNull(0)?.asArrayOrNull() ?: return null
            val durationSec = legMeta.getOrNull(3)?.asArrayOrNull()?.getOrNull(0)?.asIntOrNull() ?: 60
            val distanceM = legMeta.getOrNull(2)?.asArrayOrNull()?.getOrNull(0)?.asIntOrNull() ?: 0

            val legTimes = legMeta.getOrNull(5)?.asArrayOrNull()
            val depEpoch = legTimes?.getOrNull(0)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull() ?: fallbackStartEpoch
            val schedDepEpoch = legTimes?.getOrNull(4)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull()
            val arrEpoch = legTimes?.getOrNull(1)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull() ?: (depEpoch + durationSec)

            val transitInfo = legArr.getOrNull(5)?.asArrayOrNull()
            if (transitInfo != null && transitInfo.size() >= 2) {
                val depStopArr = transitInfo.getOrNull(0)?.asArrayOrNull()
                val arrStopArr = transitInfo.getOrNull(1)?.asArrayOrNull()
                val depCoord = extractGoogleCoord(depStopArr?.getOrNull(4))
                val arrCoord = extractGoogleCoord(arrStopArr?.getOrNull(4))

                val intermediateStops =
                    transitInfo.getOrNull(7)?.asArrayOrNull()?.mapNotNull { stopElem ->
                        val sArr = stopElem.asArrayOrNull() ?: return@mapNotNull null
                        val sCoord = extractGoogleCoord(sArr.getOrNull(4)) ?: return@mapNotNull null
                        val sArrEpoch = sArr.getOrNull(2)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull()
                        val sDepEpoch = sArr.getOrNull(3)?.asArrayOrNull()?.getOrNull(0)?.asLongOrNull()
                        TransitStop(
                            name = sArr.getOrNull(0)?.asStringOrNull() ?: "Stop",
                            code = sArr.getOrNull(1)?.asStringOrNull(),
                            location = sCoord,
                            arrivalEpochSec = sArrEpoch,
                            departureEpochSec = sDepEpoch,
                            isRealTime = true,
                        )
                    }.orEmpty()

                val chips = legMeta.getOrNull(14)?.asArrayOrNull()
                val modeDesc = chips?.getOrNull(0)?.asArrayOrNull()?.getOrNull(2)?.asArrayOrNull()?.getOrNull(3)?.asStringOrNull().orEmpty()
                val lineShort = chips?.getOrNull(1)?.asArrayOrNull()?.getOrNull(1)?.asArrayOrNull()?.getOrNull(0)?.asStringOrNull()
                val colorHex = chips?.getOrNull(1)?.asArrayOrNull()?.getOrNull(1)?.asArrayOrNull()?.getOrNull(2)?.asStringOrNull()
                val textColorHex = chips?.getOrNull(1)?.asArrayOrNull()?.getOrNull(1)?.asArrayOrNull()?.getOrNull(3)?.asStringOrNull()
                val headsign = chips?.getOrNull(2)?.asArrayOrNull()?.getOrNull(1)?.asArrayOrNull()?.getOrNull(0)?.asStringOrNull()
                val agency =
                    legMeta.getOrNull(6)?.asArrayOrNull()
                        ?.getOrNull(4)?.asArrayOrNull()
                        ?.getOrNull(0)?.asArrayOrNull()
                        ?.getOrNull(0)?.asStringOrNull()

                val mode = mapGoogleModeDescription(modeDesc)
                val poly =
                    buildList {
                        depCoord?.let { add(it) }
                        intermediateStops.forEach { add(it.location) }
                        arrCoord?.let { add(it) }
                    }
                val computedDist = computePolylineDistance(poly).toInt().coerceAtLeast(distanceM)
                val delayMin =
                    if (schedDepEpoch != null && schedDepEpoch > 0) {
                        ((depEpoch - schedDepEpoch) / 60L).toInt()
                    } else {
                        null
                    }

                return TransitLeg(
                    mode = mode,
                    lineShortName = lineShort,
                    lineName = lineShort,
                    headsign = headsign,
                    agencyName = agency,
                    colorHex = colorHex,
                    textColorHex = textColorHex,
                    durationSeconds = durationSec,
                    distanceMeters = computedDist,
                    startEpochSec = depEpoch,
                    endEpochSec = arrEpoch,
                    isRealTime = true,
                    delayMinutes = delayMin,
                    boardingStop =
                        depCoord?.let {
                            TransitStop(
                                name = depStopArr?.getOrNull(0)?.asStringOrNull() ?: "Boarding Stop",
                                code = depStopArr?.getOrNull(1)?.asStringOrNull(),
                                location = it,
                                departureEpochSec = depEpoch,
                                isRealTime = true,
                            )
                        },
                    alightingStop =
                        arrCoord?.let {
                            TransitStop(
                                name = arrStopArr?.getOrNull(0)?.asStringOrNull() ?: "Alighting Stop",
                                code = arrStopArr?.getOrNull(1)?.asStringOrNull(),
                                location = it,
                                arrivalEpochSec = arrEpoch,
                                isRealTime = true,
                            )
                        },
                    intermediateStops = intermediateStops,
                    polyline = poly,
                )
            } else {
                // Walk leg: extract step coordinates from legArr[1]
                val walkSteps = legArr.getOrNull(1)?.asArrayOrNull()
                val walkPoints = mutableListOf<LatLng>()
                walkSteps?.forEach { stepElem ->
                    val stepMeta = stepElem.asArrayOrNull()?.getOrNull(0)?.asArrayOrNull()
                    val coordContainer = stepMeta?.getOrNull(7)?.asArrayOrNull()
                    val coord =
                        extractGoogleCoord(coordContainer?.getOrNull(2))
                            ?: extractGoogleCoord(coordContainer?.getOrNull(1)?.asArrayOrNull()?.getOrNull(1))
                    if (coord != null) {
                        if (walkPoints.isEmpty() || haversineMeters(walkPoints.last(), coord) > 3.0) {
                            walkPoints.add(coord)
                        }
                    }
                }
                val dist = if (distanceM > 0) distanceM else computePolylineDistance(walkPoints).toInt()
                return TransitLeg(
                    mode = TransitLegMode.WALK,
                    durationSeconds = durationSec,
                    distanceMeters = dist,
                    startEpochSec = depEpoch,
                    endEpochSec = arrEpoch,
                    polyline = walkPoints,
                )
            }
        }

        private suspend fun enrichGoogleItinerary(
            googleItinerary: TransitItinerary,
            catenaryRoutes: List<TransitItinerary>,
        ): TransitItinerary {
            val allCatenaryLegs = catenaryRoutes.flatMap { it.legs }
            val enrichedLegs =
                googleItinerary.legs.map { leg ->
                    if (leg.mode == TransitLegMode.WALK) {
                        val start = leg.polyline.firstOrNull()
                        val end = leg.polyline.lastOrNull()
                        if (start != null && end != null && haversineMeters(start, end) > 25.0) {
                            val snapped =
                                runSuspendCatching {
                                    directionsRepo.getRoute(start, end, TransportMode.WALK)
                                }.getOrNull()
                            if (snapped != null && snapped.polyline.isNotEmpty()) {
                                return@map leg.copy(
                                    polyline = snapped.polyline,
                                    elevations = snapped.elevations,
                                    distanceMeters = computePolylineDistance(snapped.polyline).toInt().coerceAtLeast(leg.distanceMeters),
                                )
                            }
                        }
                        leg
                    } else {
                        // Try matching high-resolution Catenary Edelweiss leg geometry for same line
                        val matchedPoly = findSlicedCatenaryPolyline(leg, allCatenaryLegs)
                        if (matchedPoly != null) {
                            leg.copy(
                                polyline = matchedPoly,
                                distanceMeters = computePolylineDistance(matchedPoly).toInt(),
                            )
                        } else if (leg.mode == TransitLegMode.BUS && leg.polyline.size >= 2) {
                            // Snap bus stops along street geometry if no Catenary match
                            val start = leg.polyline.first()
                            val end = leg.polyline.last()
                            val snapped =
                                runSuspendCatching {
                                    directionsRepo.getRoute(start, end, TransportMode.CAR).polyline
                                }.getOrNull()
                            if (!snapped.isNullOrEmpty()) {
                                leg.copy(
                                    polyline = snapped,
                                    distanceMeters = computePolylineDistance(snapped).toInt().coerceAtLeast(leg.distanceMeters),
                                )
                            } else {
                                leg
                            }
                        } else {
                            leg
                        }
                    }
                }
            return googleItinerary.copy(
                legs = enrichedLegs,
                distanceMeters = enrichedLegs.sumOf { it.distanceMeters }.coerceAtLeast(googleItinerary.distanceMeters),
            )
        }

        private fun findSlicedCatenaryPolyline(
            leg: TransitLeg,
            catenaryLegs: List<TransitLeg>,
        ): List<LatLng>? {
            val line = leg.lineShortName ?: return null
            val boardLoc = leg.boardingStop?.location ?: leg.polyline.firstOrNull() ?: return null
            val alightLoc = leg.alightingStop?.location ?: leg.polyline.lastOrNull() ?: return null

            for (catLeg in catenaryLegs) {
                if (!catLeg.mode.isTransit || catLeg.polyline.size <= leg.polyline.size) continue
                if (!line.equals(catLeg.lineShortName, ignoreCase = true)) continue

                var startIdx = 0
                var minStartDist = Double.MAX_VALUE
                var endIdx = catLeg.polyline.lastIndex
                var minEndDist = Double.MAX_VALUE

                catLeg.polyline.forEachIndexed { idx, pt ->
                    val dStart = haversineMeters(pt, boardLoc)
                    if (dStart < minStartDist) {
                        minStartDist = dStart
                        startIdx = idx
                    }
                    val dEnd = haversineMeters(pt, alightLoc)
                    if (dEnd < minEndDist) {
                        minEndDist = dEnd
                        endIdx = idx
                    }
                }

                if (minStartDist < 650.0 && minEndDist < 650.0 && startIdx < endIdx) {
                    val sliced = catLeg.polyline.subList(startIdx, endIdx + 1)
                    if (sliced.size >= 2) {
                        return listOf(boardLoc) + sliced + listOf(alightLoc)
                    }
                }
            }
            return null
        }

        private fun fetchCatenaryEdelweissTransit(
            origin: LatLng,
            destination: LatLng,
            departureEpochSec: Long? = null,
        ): List<TransitItinerary> {
            val depSec = departureEpochSec ?: (System.currentTimeMillis() / 1000L)
            val payload =
                gson.toJson(
                    mapOf(
                        "from" to mapOf("lat" to origin.latitude, "lon" to origin.longitude),
                        "to" to mapOf("lat" to destination.latitude, "lon" to destination.longitude),
                        "departure_unix_seconds" to depSec,
                        "detailed_legs" to true,
                    ),
                )
            val request =
                Request.Builder()
                    .url("https://edelweiss.catenarymaps.org/v2/route")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .header("User-Agent", "SpooferProAndroid/1.2")
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = parseJsonObject(body) ?: return emptyList()
                val itineraries = root.getAsJsonArray("itineraries") ?: return emptyList()
                return itineraries.mapIndexedNotNull { idx, elem ->
                    elem.asObjectOrNull()?.let { parseEdelweissItinerary("cat-$idx", "Catenary GTFS-RT", it) }
                }
            }
        }

        private fun fetchTransitousTransit(
            origin: LatLng,
            destination: LatLng,
            departureEpochSec: Long? = null,
            arrivalEpochSec: Long? = null,
        ): List<TransitItinerary> {
            val targetTime = arrivalEpochSec ?: departureEpochSec
            val timeQuery =
                targetTime?.let {
                    val encoded = java.net.URLEncoder.encode(Instant.ofEpochSecond(it).toString(), "UTF-8")
                    val arriveFlag = if (arrivalEpochSec != null) "&arriveBy=true" else ""
                    "&time=$encoded$arriveFlag"
                }.orEmpty()
            val url =
                "https://api.transitous.org/api/v1/plan" +
                    "?fromPlace=${origin.latitude},${origin.longitude}" +
                    "&toPlace=${destination.latitude},${destination.longitude}$timeQuery"
            val request =
                Request.Builder()
                    .url(url)
                    .header("User-Agent", "SpooferProAndroid/1.2")
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = parseJsonObject(body) ?: return emptyList()
                val itineraries = root.getAsJsonArray("itineraries") ?: return emptyList()
                return itineraries.mapIndexedNotNull { idx, elem ->
                    elem.asObjectOrNull()?.let { parseEdelweissItinerary("tr-$idx", "Transitous GTFS-RT", it) }
                }
            }
        }

        private fun parseEdelweissItinerary(
            id: String,
            source: String,
            obj: JsonObject,
        ): TransitItinerary? {
            val startIso = obj.get("startTime").asStringOrNull() ?: return null
            val endIso = obj.get("endTime").asStringOrNull() ?: return null
            val startEpoch = parseIsoEpoch(startIso)
            val endEpoch = parseIsoEpoch(endIso)
            val duration = obj.get("duration").asIntOrNull() ?: (endEpoch - startEpoch).toInt().coerceAtLeast(60)
            val transfers = obj.get("transfers").asIntOrNull() ?: 0
            val legsJson = obj.getAsJsonArray("legs") ?: return null

            val legs =
                legsJson.mapNotNull { legElem ->
                    val l = legElem.asObjectOrNull() ?: return@mapNotNull null
                    val modeStr = l.get("mode").asStringOrNull() ?: "WALK"
                    val mode = mapGtfsMode(modeStr)
                    val lStart = l.get("startTime").asStringOrNull()?.let { parseIsoEpoch(it) } ?: startEpoch
                    val lEnd = l.get("endTime").asStringOrNull()?.let { parseIsoEpoch(it) } ?: endEpoch
                    val lDur = l.get("duration").asIntOrNull() ?: (lEnd - lStart).toInt().coerceAtLeast(30)

                    val geom = l.get("legGeometry").asObjectOrNull()
                    val pts = geom?.get("points").asStringOrNull().orEmpty()
                    val precision = geom?.get("precision").asIntOrNull() ?: 6
                    val polyline = PolylineDecoder.decode(pts, precision)

                    val fromObj = l.get("from").asObjectOrNull()
                    val toObj = l.get("to").asObjectOrNull()
                    val boarding = parseGtfsStop(fromObj, true)
                    val alighting = parseGtfsStop(toObj, false)
                    val inter =
                        l.getAsJsonArray("intermediateStops")?.mapNotNull {
                            parseGtfsStop(it.asObjectOrNull(), false)
                        }.orEmpty()

                    val serviceDep = l.get("ServiceDeparture").asObjectOrNull()
                    val estDep = serviceDep?.get("EstimatedTime").asStringOrNull()
                    val schedDep = serviceDep?.get("TimetabledTime").asStringOrNull()
                    val delayMin =
                        if (estDep != null && schedDep != null) {
                            ((parseIsoEpoch(estDep) - parseIsoEpoch(schedDep)) / 60L).toInt()
                        } else {
                            null
                        }
                    val isRt = l.get("realTime").asBooleanOrNull() == true || estDep != null

                    val dist =
                        l.get("distance").asIntOrNull()
                            ?: computePolylineDistance(polyline).toInt()

                    val normalizedPolyline =
                        if (polyline.size >= 2) {
                            if (mode == TransitLegMode.WALK) {
                                PolylineSmoother.offsetToSidewalk(PolylineSmoother.roundCorners(polyline))
                            } else {
                                PolylineSmoother.roundCorners(polyline)
                            }
                        } else {
                            listOfNotNull(boarding?.location, alighting?.location)
                        }
                    TransitLeg(
                        mode = mode,
                        lineShortName = l.get("routeShortName")?.asStringOrNull(),
                        lineName = l.get("routeLongName")?.asStringOrNull() ?: l.get("routeShortName")?.asStringOrNull(),
                        headsign = l.get("headsign")?.asStringOrNull(),
                        agencyName = l.get("agencyName")?.asStringOrNull(),
                        colorHex = l.get("routeColor")?.asStringOrNull(),
                        textColorHex = l.get("routeTextColor")?.asStringOrNull(),
                        durationSeconds = lDur,
                        distanceMeters = dist,
                        startEpochSec = lStart,
                        endEpochSec = lEnd,
                        isRealTime = isRt,
                        delayMinutes = delayMin,
                        boardingStop = boarding,
                        alightingStop = alighting,
                        intermediateStops = inter,
                        polyline = normalizedPolyline,
                        tripId = l.get("tripId")?.asStringOrNull(),
                    )
                }

            if (legs.isEmpty()) return null
            return TransitItinerary(
                id = id,
                source = source,
                durationSeconds = duration,
                distanceMeters = legs.sumOf { it.distanceMeters },
                transfers = transfers,
                startEpochSec = startEpoch,
                endEpochSec = endEpoch,
                isRealTime = legs.any { it.isRealTime },
                legs = legs,
            )
        }

        private fun parseGtfsStop(
            obj: JsonObject?,
            isDeparture: Boolean,
        ): TransitStop? {
            if (obj == null) return null
            val lat = obj.get("lat").asDoubleOrNull() ?: return null
            val lon = obj.get("lon").asDoubleOrNull() ?: return null
            if (!isValidCoord(lat, lon)) return null
            val name = obj.get("name").asStringOrNull() ?: "Stop"
            val code = obj.get("stopCode")?.asStringOrNull()
            val stopId = obj.get("stopId")?.asStringOrNull()
            val arr = obj.get("arrival")?.asStringOrNull()?.let { parseIsoEpoch(it) }
            val dep = obj.get("departure")?.asStringOrNull()?.let { parseIsoEpoch(it) }
            return TransitStop(
                name = name,
                code = code,
                location = LatLng(lat, lon),
                arrivalEpochSec = arr,
                departureEpochSec = if (isDeparture) dep ?: arr else dep,
                isRealTime = obj.get("departureTimestampReason")?.asStringOrNull() == "REALTIME",
                stopId = stopId,
            )
        }

        private fun connectLegEndpoints(
            legs: List<TransitLeg>,
            origin: LatLng,
            destination: LatLng,
        ): List<TransitLeg> {
            return legs.mapIndexed { idx, leg ->
                if (leg.mode != TransitLegMode.WALK) {
                    leg
                } else {
                    val prevEnd =
                        legs.getOrNull(idx - 1)?.let { prev ->
                            prev.alightingStop?.location ?: prev.polyline.lastOrNull()
                        } ?: origin
                    val nextStart =
                        legs.getOrNull(idx + 1)?.let { next ->
                            next.boardingStop?.location ?: next.polyline.firstOrNull()
                        } ?: destination

                    val pts = leg.polyline.toMutableList()
                    if (pts.isEmpty()) {
                        pts.add(prevEnd)
                        pts.add(nextStart)
                    } else {
                        if (haversineMeters(pts.first(), prevEnd) > 20.0) pts.add(0, prevEnd)
                        if (haversineMeters(pts.last(), nextStart) > 20.0) pts.add(nextStart)
                    }
                    leg.copy(polyline = pts)
                }
            }
        }

        private fun sameSummary(
            a: TransitItinerary,
            b: TransitItinerary,
        ): Boolean {
            val aLines = a.legs.mapNotNull { it.lineShortName }.joinToString(",")
            val bLines = b.legs.mapNotNull { it.lineShortName }.joinToString(",")
            return aLines.isNotBlank() && aLines == bLines
        }

        private fun parseIsoEpoch(iso: String): Long {
            return runCatching { Instant.parse(iso).epochSecond }.getOrDefault(System.currentTimeMillis() / 1000L)
        }

        private fun mapGtfsMode(mode: String): TransitLegMode =
            when (mode.uppercase()) {
                "BUS", "COACH" -> TransitLegMode.BUS
                "TRAM", "LIGHT_RAIL" -> TransitLegMode.TRAM
                "SUBWAY", "METRO" -> TransitLegMode.SUBWAY
                "RAIL", "REGIONAL_RAIL", "REGIONAL_FAST_RAIL", "HIGH_SPEED_RAIL" -> TransitLegMode.RAIL
                "FERRY" -> TransitLegMode.FERRY
                else -> TransitLegMode.WALK
            }

        private fun mapGoogleModeDescription(desc: String): TransitLegMode {
            val lower = desc.lowercase()
            return when {
                "bus" in lower -> TransitLegMode.BUS
                "light rail" in lower || "tram" in lower || "streetcar" in lower -> TransitLegMode.TRAM
                "subway" in lower || "metro" in lower || "underground" in lower -> TransitLegMode.SUBWAY
                "train" in lower || "rail" in lower -> TransitLegMode.RAIL
                "ferry" in lower -> TransitLegMode.FERRY
                else -> TransitLegMode.BUS
            }
        }

        private fun mapGoogleVehicleType(type: String): TransitLegMode =
            when (type.uppercase()) {
                "BUS", "INTERCITY_BUS", "TROLLEYBUS" -> TransitLegMode.BUS
                "TRAM", "MONORAIL" -> TransitLegMode.TRAM
                "SUBWAY", "METRO_RAIL" -> TransitLegMode.SUBWAY
                "HEAVY_RAIL", "COMMUTER_TRAIN", "HIGH_SPEED_TRAIN", "RAIL" -> TransitLegMode.RAIL
                "FERRY" -> TransitLegMode.FERRY
                else -> TransitLegMode.BUS
            }

        private fun extractGoogleCoord(elem: JsonElement?): LatLng? {
            val arr = elem?.asArrayOrNull() ?: return null
            val lat = arr.getOrNull(2)?.asDoubleOrNull() ?: return null
            val lng = arr.getOrNull(3)?.asDoubleOrNull() ?: return null
            if (!isValidCoord(lat, lng)) return null
            return LatLng(lat, lng)
        }

        private fun computePolylineDistance(points: List<LatLng>): Double {
            if (points.size < 2) return 0.0
            var total = 0.0
            for (i in 0 until points.lastIndex) {
                total += haversineMeters(points[i], points[i + 1])
            }
            return total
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

        suspend fun getNearbyStops(
            center: LatLng,
            radiusMeters: Double = 700.0,
        ): List<NearbyTransitStop> =
            withContext(Dispatchers.IO) {
                val dLat = radiusMeters / 111_320.0
                val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(0.1)
                val dLng = radiusMeters / (111_320.0 * cosLat)
                val minLat = center.latitude - dLat
                val minLng = center.longitude - dLng
                val maxLat = center.latitude + dLat
                val maxLng = center.longitude + dLng
                val url = "https://api.transitous.org/api/v1/map/stops?min=$minLat,$minLng&max=$maxLat,$maxLng"
                val request = Request.Builder().url(url).header("User-Agent", "SpooferProAndroid/1.2").build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Nearby stops error ${response.code}")
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val arr = parseJsonArray(body) ?: return@withContext emptyList()
                    arr.mapNotNull { elem ->
                        val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                        val id = obj.get("stopId").asStringOrNull() ?: return@mapNotNull null
                        val name = obj.get("name").asStringOrNull() ?: return@mapNotNull null
                        val lat = obj.get("lat").asDoubleOrNull() ?: return@mapNotNull null
                        val lon = obj.get("lon").asDoubleOrNull() ?: return@mapNotNull null
                        if (!isValidCoord(lat, lon)) return@mapNotNull null
                        val code = obj.get("stopCode").asStringOrNull()
                        val modes =
                            obj.getAsJsonArray("modes")?.mapNotNull { m ->
                                m.asStringOrNull()?.let { mapGtfsMode(it) }
                            }.orEmpty()
                        val loc = LatLng(lat, lon)
                        NearbyTransitStop(
                            stopId = id,
                            name = name,
                            code = code,
                            location = loc,
                            distanceMeters = haversineMeters(center, loc).toInt(),
                            modes = modes,
                        )
                    }.sortedBy { it.distanceMeters }
                        .take(20)
                }
            }

        suspend fun getStopDepartures(stopId: String): List<NearbyDeparture> =
            withContext(Dispatchers.IO) {
                val encodedId = java.net.URLEncoder.encode(stopId, "UTF-8")
                val url = "https://api.transitous.org/api/v1/stoptimes?stopId=$encodedId&n=10"
                val request = Request.Builder().url(url).header("User-Agent", "SpooferProAndroid/1.2").build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val root = parseJsonObject(body) ?: return@withContext emptyList()
                    val list = root.getAsJsonArray("stopTimes") ?: return@withContext emptyList()
                    list.mapNotNull { elem ->
                        val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                        val route = obj.get("routeShortName").asStringOrNull() ?: return@mapNotNull null
                        val headsign = obj.get("headsign").asStringOrNull() ?: "Transit"
                        val place = obj.get("place").asObjectOrNull()
                        val depIso =
                            place?.get("departure").asStringOrNull()
                                ?: place?.get("arrival").asStringOrNull()
                                ?: return@mapNotNull null
                        val schedIso =
                            place?.get("scheduledDeparture").asStringOrNull()
                                ?: place?.get("scheduledArrival").asStringOrNull()
                        val depEpoch = parseIsoEpoch(depIso)
                        val schedEpoch = schedIso?.let { parseIsoEpoch(it) } ?: depEpoch
                        val delayMin = ((depEpoch - schedEpoch) / 60L).toInt()
                        val realTime = obj.get("realTime").asBooleanOrNull() == true
                        val tripId = obj.get("tripId").asStringOrNull()
                        NearbyDeparture(
                            routeShortName = route,
                            headsign = headsign,
                            departureEpochSec = depEpoch,
                            isRealTime = realTime,
                            delayMinutes = delayMin,
                            tripId = tripId,
                        )
                    }
                }
            }

        suspend fun getLiveVehicles(
            center: LatLng,
            radiusMeters: Double = 2200.0,
        ): List<LiveTransitVehicle> =
            withContext(Dispatchers.IO) {
                val dLat = radiusMeters / 111_320.0
                val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(0.1)
                val dLng = radiusMeters / (111_320.0 * cosLat)
                val now = Instant.now()
                val startIso = java.net.URLEncoder.encode(now.minusSeconds(120).toString(), "UTF-8")
                val endIso = java.net.URLEncoder.encode(now.plusSeconds(300).toString(), "UTF-8")
                val minLat = center.latitude - dLat
                val minLng = center.longitude - dLng
                val maxLat = center.latitude + dLat
                val maxLng = center.longitude + dLng
                val url =
                    "https://api.transitous.org/api/v1/map/trips" +
                        "?min=$minLat,$minLng&max=$maxLat,$maxLng&zoom=17&startTime=$startIso&endTime=$endIso"
                val request = Request.Builder().url(url).header("User-Agent", "SpooferProAndroid/1.3").build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Live vehicles error ${response.code}")
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val arr = parseJsonArray(body) ?: return@withContext emptyList()
                    val nowEpoch = now.epochSecond
                    val seenTrips = HashSet<String>()
                    val vehicles = mutableListOf<LiveTransitVehicle>()
                    for (elem in arr) {
                        val obj = elem.asObjectOrNull() ?: continue
                        val mode = mapGtfsMode(obj.get("mode").asStringOrNull() ?: "BUS")
                        if (!mode.isTransit) continue
                        val tripObj = obj.getAsJsonArray("trips")?.getOrNull(0).asObjectOrNull() ?: continue
                        val tripId = tripObj.get("tripId").asStringOrNull() ?: continue
                        val routeShort = tripObj.get("routeShortName").asStringOrNull() ?: mode.label
                        val fromObj = obj.get("from").asObjectOrNull() ?: continue
                        val toObj = obj.get("to").asObjectOrNull() ?: continue
                        val fromLat = fromObj.get("lat").asDoubleOrNull() ?: continue
                        val fromLon = fromObj.get("lon").asDoubleOrNull() ?: continue
                        val toLat = toObj.get("lat").asDoubleOrNull() ?: continue
                        val toLon = toObj.get("lon").asDoubleOrNull() ?: continue
                        if (!isValidCoord(fromLat, fromLon) || !isValidCoord(toLat, toLon)) continue
                        val fromName = fromObj.get("name").asStringOrNull() ?: "Stop"
                        val toName = toObj.get("name").asStringOrNull() ?: "Next Stop"
                        val depEpoch = obj.get("departure").asStringOrNull()?.let { parseIsoEpoch(it) } ?: nowEpoch
                        val arrEpoch = obj.get("arrival").asStringOrNull()?.let { parseIsoEpoch(it) } ?: (depEpoch + 120)
                        val span = (arrEpoch - depEpoch).coerceAtLeast(1L).toDouble()
                        val frac = ((nowEpoch - depEpoch) / span).coerceIn(0.0, 1.0)
                        val curLat = fromLat + (toLat - fromLat) * frac
                        val curLng = fromLon + (toLon - fromLon) * frac
                        val distFromCenter = haversineMeters(center, LatLng(curLat, curLng))
                        if (distFromCenter > radiusMeters * 1.4 || !seenTrips.add(tripId)) continue

                        val dLonR = Math.toRadians(toLon - fromLon)
                        val fLatR = Math.toRadians(fromLat)
                        val tLatR = Math.toRadians(toLat)
                        val yB = sin(dLonR) * cos(tLatR)
                        val xB = cos(fLatR) * sin(tLatR) - sin(fLatR) * cos(tLatR) * cos(dLonR)
                        val bearing = (((Math.toDegrees(atan2(yB, xB)) + 360.0) % 360.0)).toFloat()

                        vehicles.add(
                            LiveTransitVehicle(
                                tripId = tripId,
                                routeShortName = routeShort,
                                mode = mode,
                                fromStopName = fromName,
                                toStopName = toName,
                                currentPosition = LatLng(curLat, curLng),
                                bearing = bearing,
                                colorHex = obj.get("routeColor").asStringOrNull(),
                                departureEpochSec = depEpoch,
                                arrivalEpochSec = arrEpoch,
                            ),
                        )
                    }
                    vehicles.sortedBy { haversineMeters(center, it.currentPosition) }.take(30)
                }
            }

        suspend fun getTripAsItinerary(
            tripId: String,
            walkOrigin: LatLng? = null,
            boardAtPosition: LatLng? = null,
        ): TransitItinerary? =
            withContext(Dispatchers.IO) {
                val encodedId = java.net.URLEncoder.encode(tripId, "UTF-8")
                val url = "https://api.transitous.org/api/v1/trip?tripId=$encodedId"
                val request = Request.Builder().url(url).header("User-Agent", "SpooferProAndroid/1.3").build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val root = parseJsonObject(body) ?: return@withContext null
                    val parsed = parseEdelweissItinerary("live-$tripId", "Catenary / Transitous Live", root) ?: return@withContext null
                    val mainLeg = parsed.legs.firstOrNull { it.mode.isTransit } ?: parsed.legs.firstOrNull() ?: return@withContext null

                    // Trim polyline so trip starts near current vehicle/board point if provided
                    val trimmedLeg =
                        if (boardAtPosition != null && mainLeg.polyline.size >= 4) {
                            var closestIdx = 0
                            var bestDist = Double.MAX_VALUE
                            mainLeg.polyline.forEachIndexed { idx, pt ->
                                val d = haversineMeters(boardAtPosition, pt)
                                if (d < bestDist) {
                                    bestDist = d
                                    closestIdx = idx
                                }
                            }
                            if (closestIdx in 1 until (mainLeg.polyline.lastIndex - 1)) {
                                val sub = mainLeg.polyline.subList(closestIdx, mainLeg.polyline.size)
                                mainLeg.copy(
                                    polyline = sub,
                                    boardingStop = mainLeg.boardingStop?.copy(location = sub.first()),
                                    distanceMeters = computePolylineDistance(sub).toInt().coerceAtLeast(50),
                                )
                            } else {
                                mainLeg
                            }
                        } else {
                            mainLeg
                        }

                    val legsOut = mutableListOf<TransitLeg>()
                    val firstBoard = trimmedLeg.boardingStop?.location ?: trimmedLeg.polyline.firstOrNull()
                    if (walkOrigin != null && firstBoard != null && haversineMeters(walkOrigin, firstBoard) > 25.0) {
                        val walkRoute =
                            runSuspendCatching {
                                directionsRepo.getRoute(walkOrigin, firstBoard, TransportMode.WALK)
                            }.getOrNull()
                        if (walkRoute != null && walkRoute.polyline.size >= 2) {
                            legsOut.add(
                                TransitLeg(
                                    mode = TransitLegMode.WALK,
                                    durationSeconds = walkRoute.durationSeconds,
                                    distanceMeters = walkRoute.distanceMeters,
                                    polyline = walkRoute.polyline,
                                    elevations = walkRoute.elevations,
                                ),
                            )
                        }
                    }
                    legsOut.add(trimmedLeg)
                    parsed.copy(
                        legs = legsOut,
                        distanceMeters = legsOut.sumOf { it.distanceMeters },
                        durationSeconds = legsOut.sumOf { it.durationSeconds }.coerceAtLeast(60),
                    )
                }
            }

        suspend fun getLegLiveDepartureUpdate(
            tripId: String?,
            stopId: String?,
            lineShortName: String?,
        ): Pair<Long, Int>? =
            withContext(Dispatchers.IO) {
                if (!tripId.isNullOrBlank()) {
                    val encoded = java.net.URLEncoder.encode(tripId, "UTF-8")
                    val url = "https://api.transitous.org/api/v1/trip?tripId=$encoded"
                    val request = Request.Builder().url(url).header("User-Agent", "SpooferProAndroid/1.4").build()
                    runSuspendCatching {
                        okHttpClient.newCall(request).execute().use { resp ->
                            if (!resp.isSuccessful) return@use null
                            val body = resp.body?.string() ?: return@use null
                            val root = parseJsonObject(body) ?: return@use null
                            val leg =
                                root.getAsJsonArray("legs")
                                    ?.firstOrNull()
                                    .asObjectOrNull()
                                    ?: return@use null
                            val depEpoch =
                                leg.get("startTime").asStringOrNull()?.let { parseIsoEpoch(it) }
                                    ?: return@use null
                            val schedDep = leg.get("scheduledStartTime").asStringOrNull()?.let { parseIsoEpoch(it) }
                            val delayMin =
                                if (schedDep != null) ((depEpoch - schedDep) / 60L).toInt() else 0
                            depEpoch to delayMin
                        }
                    }.getOrNull()?.let { return@withContext it }
                }

                if (!stopId.isNullOrBlank()) {
                    val departures = runSuspendCatching { getStopDepartures(stopId) }.getOrDefault(emptyList())
                    val matching =
                        if (!lineShortName.isNullOrBlank()) {
                            departures.firstOrNull { it.routeShortName.equals(lineShortName, ignoreCase = true) }
                        } else {
                            departures.firstOrNull()
                        }
                    if (matching != null) {
                        return@withContext matching.departureEpochSec to matching.delayMinutes
                    }
                }
                null
            }

        private suspend inline fun <T> runSuspendCatching(crossinline block: suspend () -> T): Result<T> {
            return try {
                Result.success(block())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        private fun parseJsonObject(body: String): JsonObject? =
            try {
                gson.fromJson(body, JsonObject::class.java)
            } catch (_: Exception) {
                null
            }

        private fun parseJsonArray(body: String): JsonArray? =
            try {
                gson.fromJson(body, JsonArray::class.java)
            } catch (_: Exception) {
                null
            }

        private fun isValidCoord(
            lat: Double,
            lon: Double,
        ): Boolean = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

        private fun JsonElement?.asArrayOrNull(): JsonArray? = if (this != null && isJsonArray) asJsonArray else null

        private fun JsonElement?.asObjectOrNull(): JsonObject? = if (this != null && isJsonObject) asJsonObject else null

        private fun JsonArray.getOrNull(index: Int): JsonElement? = if (index in 0 until size()) get(index) else null

        private fun JsonElement?.asStringOrNull(): String? =
            if (this != null && !isJsonNull && isJsonPrimitive && asJsonPrimitive.isString) asString else null

        private fun JsonElement?.asBooleanOrNull(): Boolean? =
            if (this != null && !isJsonNull && isJsonPrimitive && asJsonPrimitive.isBoolean) asBoolean else null

        private fun JsonElement?.asIntOrNull(): Int? =
            if (this != null && !isJsonNull && isJsonPrimitive && asJsonPrimitive.isNumber) {
                try {
                    asInt
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }

        private fun JsonElement?.asLongOrNull(): Long? =
            if (this != null && !isJsonNull && isJsonPrimitive && asJsonPrimitive.isNumber) {
                try {
                    asLong
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }

        private fun JsonElement?.asDoubleOrNull(): Double? {
            if (this == null || isJsonNull || !isJsonPrimitive || !asJsonPrimitive.isNumber) return null
            val v =
                try {
                    asDouble
                } catch (_: Exception) {
                    null
                }
            return v?.takeIf { it.isFinite() }
        }

        companion object {
            private const val DESKTOP_UA =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
        }
    }
