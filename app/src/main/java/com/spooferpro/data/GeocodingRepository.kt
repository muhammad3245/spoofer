package com.spooferpro.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.abs

@Singleton
class GeocodingRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val okHttpClient: OkHttpClient,
        private val gson: Gson,
    ) {
        private val reverseCache =
            object : LinkedHashMap<String, String>(64, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 64
            }

        suspend fun search(
            query: String,
            biasLat: Double? = null,
            biasLon: Double? = null,
            limit: Int = 8,
        ): List<PlaceSuggestion> {
            val trimmed = query.trim()
            if (trimmed.length < 2) return emptyList()

            LocationLinkParser.parse(trimmed)?.let { parsed ->
                val resolved = reverseGeocode(parsed.latitude, parsed.longitude)
                return listOf(
                    PlaceSuggestion(
                        label = resolved,
                        name = resolved,
                        locality = "Resolved from pasted location",
                        latitude = parsed.latitude,
                        longitude = parsed.longitude,
                        type = "link",
                    ),
                )
            }

            return withContext(Dispatchers.IO) {
                val arcGisResults =
                    withTimeoutOrNull(4000L) {
                        safeSuspendCall(emptyList()) { searchArcGis(trimmed, biasLat, biasLon, limit) }
                    }.orEmpty()
                if (arcGisResults.isNotEmpty()) {
                    return@withContext deduplicateSuggestions(arcGisResults).take(limit)
                }

                val cypressResults =
                    withTimeoutOrNull(4500L) {
                        safeSuspendCall(emptyList()) { searchCypress(trimmed, biasLat, biasLon) }
                    }.orEmpty()
                if (cypressResults.isNotEmpty()) {
                    return@withContext deduplicateSuggestions(cypressResults).take(limit)
                }

                val nominatimResults =
                    withTimeoutOrNull(4500L) {
                        safeSuspendCall(emptyList()) { searchNominatim(trimmed, limit) }
                    }.orEmpty()
                if (nominatimResults.isNotEmpty()) {
                    return@withContext deduplicateSuggestions(nominatimResults).take(limit)
                }

                val photonResults =
                    withTimeoutOrNull(3500L) {
                        safeSuspendCall(emptyList()) { searchPhoton(trimmed, biasLat, biasLon, limit) }
                    }.orEmpty()
                if (photonResults.isNotEmpty()) {
                    return@withContext deduplicateSuggestions(photonResults).take(limit)
                }

                safeSuspendCall(emptyList()) { searchAndroidGeocoder(trimmed, limit) }
            }
        }

        suspend fun reverseGeocode(
            latitude: Double,
            longitude: Double,
        ): String {
            if (!isValidCoord(latitude, longitude)) return "Selected Address"
            val key = String.format(Locale.US, "%.5f,%.5f", latitude, longitude)
            synchronized(reverseCache) {
                reverseCache[key]?.let { return it }
            }

            val resolved =
                withContext(Dispatchers.IO) {
                    safeSuspendCall<String?>(null) { reverseAndroidGeocoder(latitude, longitude) }
                        ?.takeIf { it.isNotBlank() }
                        ?: safeSuspendCall<String?>(null) { reverseCypress(latitude, longitude) }
                            ?.takeIf { it.isNotBlank() }
                        ?: safeSuspendCall<String?>(null) { reverseNominatim(latitude, longitude) }
                            ?.takeIf { it.isNotBlank() }
                        ?: safeSuspendCall<String?>(null) { reversePhoton(latitude, longitude) }
                            ?.takeIf { it.isNotBlank() }
                        ?: "Selected Address"
                }

            synchronized(reverseCache) {
                reverseCache[key] = resolved
            }
            return resolved
        }

        private fun searchArcGis(
            query: String,
            biasLat: Double?,
            biasLon: Double?,
            limit: Int,
        ): List<PlaceSuggestion> {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                StringBuilder(
                    "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/findAddressCandidates" +
                        "?f=json&maxLocations=$limit&outFields=PlaceName,Place_addr,Type,City,Region,Country&SingleLine=$encoded",
                ).apply {
                    if (biasLat != null && biasLon != null) {
                        append("&location=$biasLon,$biasLat")
                    }
                }.toString()

            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val json = parseJsonObject(body) ?: return emptyList()
                val candidates = json.getAsJsonArray("candidates") ?: return emptyList()
                return candidates.mapNotNull { elem ->
                    try {
                        val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                        val location = obj.get("location").asObjectOrNull() ?: return@mapNotNull null
                        val lon = location.get("x").asDoubleOrNull() ?: return@mapNotNull null
                        val lat = location.get("y").asDoubleOrNull() ?: return@mapNotNull null
                        if (!isValidCoord(lat, lon)) return@mapNotNull null
                        val attrs = obj.get("attributes").asObjectOrNull()
                        val address = obj.get("address").asStringOrNull()?.trim().orEmpty()
                        val placeName = attrs?.get("PlaceName").asStringOrNull()?.trim().orEmpty()
                        val placeAddr = attrs?.get("Place_addr").asStringOrNull()?.trim().orEmpty()
                        val city = attrs?.get("City").asStringOrNull()?.trim()
                        val region = attrs?.get("Region").asStringOrNull()?.trim()
                        val country = attrs?.get("Country").asStringOrNull()?.trim()
                        val type = attrs?.get("Type").asStringOrNull()?.trim().orEmpty()

                        val primaryName = placeName.ifBlank { address.ifBlank { placeAddr } }
                        val fullLabel =
                            when {
                                placeName.isNotBlank() && placeAddr.isNotBlank() -> "$placeName, $placeAddr"
                                placeAddr.isNotBlank() -> placeAddr
                                address.isNotBlank() -> address
                                else -> primaryName
                            }
                        val locality =
                            placeAddr.takeIf { it.isNotBlank() && placeName.isNotBlank() }
                                ?: formatUniqueParts(listOf(city, region, country))

                        if (fullLabel.isBlank()) return@mapNotNull null

                        PlaceSuggestion(
                            label = fullLabel,
                            name = primaryName,
                            locality = locality,
                            latitude = lat,
                            longitude = lon,
                            type = type,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }

        private fun searchCypress(
            query: String,
            biasLat: Double?,
            biasLon: Double?,
        ): List<PlaceSuggestion> {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                StringBuilder("https://cypress.catenarymaps.org/v2/search?text=$encoded")
                    .apply {
                        if (biasLat != null && biasLon != null) {
                            append("&focus.point.lat=$biasLat&focus.point.lon=$biasLon&focus.point.weight=4")
                        }
                    }.toString()

            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val json = parseJsonObject(body) ?: return emptyList()
                val features = json.getAsJsonArray("features") ?: return emptyList()
                return parseGeoJsonFeatures(features)
            }
        }

        private fun searchPhoton(
            query: String,
            biasLat: Double?,
            biasLon: Double?,
            limit: Int,
        ): List<PlaceSuggestion> {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                StringBuilder("https://photon.komoot.io/api/?q=$encoded&limit=$limit&lang=en")
                    .apply {
                        if (biasLat != null && biasLon != null) {
                            append("&lat=$biasLat&lon=$biasLon")
                        }
                    }.toString()

            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val json = parseJsonObject(body) ?: return emptyList()
                val features = json.getAsJsonArray("features") ?: return emptyList()
                return parseGeoJsonFeatures(features)
            }
        }

        private fun searchNominatim(
            query: String,
            limit: Int,
        ): List<PlaceSuggestion> {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&addressdetails=1&limit=$limit"
            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val array = parseJsonArray(body) ?: return emptyList()
                return array.mapNotNull { elem ->
                    try {
                        val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                        val lat = obj.get("lat").asDoubleOrNull() ?: return@mapNotNull null
                        val lon = obj.get("lon").asDoubleOrNull() ?: return@mapNotNull null
                        if (!isValidCoord(lat, lon)) return@mapNotNull null
                        val addr = obj.get("address").asObjectOrNull()
                        val house = addr?.get("house_number").asStringOrNull()
                        val road = addr?.get("road").asStringOrNull()
                        val streetLine = listOfNotNull(house, road).joinToString(" ").trim()
                        val name =
                            obj.get("name").asStringOrNull()?.takeIf { it.isNotBlank() }
                                ?: streetLine.ifBlank { obj.get("display_name").asStringOrNull()?.substringBefore(",") ?: "" }
                        val city =
                            addr?.get("city").asStringOrNull()
                                ?: addr?.get("town").asStringOrNull()
                                ?: addr?.get("village").asStringOrNull()
                        val state = addr?.get("state").asStringOrNull()
                        val country = addr?.get("country").asStringOrNull()
                        val locality = formatUniqueParts(listOf(streetLine.takeIf { it != name }, city, state, country))
                        val label = formatUniqueParts(listOf(name, streetLine, city, state))
                        PlaceSuggestion(
                            label = label.ifBlank { obj.get("display_name").asStringOrNull() ?: "Unknown address" },
                            name = name.ifBlank { label },
                            locality = locality,
                            latitude = lat,
                            longitude = lon,
                            type = obj.get("type").asStringOrNull() ?: "",
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }

        private fun searchAndroidGeocoder(
            query: String,
            limit: Int,
        ): List<PlaceSuggestion> {
            if (!Geocoder.isPresent()) return emptyList()
            val geocoder = Geocoder(context, Locale.getDefault())

            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocationName(query, limit) ?: return emptyList()
            return addresses.mapNotNull { addressToSuggestion(it) }
        }

        private suspend fun reverseAndroidGeocoder(
            lat: Double,
            lon: Double,
        ): String? {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses: List<Address>? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(2500L) {
                        suspendCancellableCoroutine { cont ->
                            try {
                                geocoder.getFromLocation(lat, lon, 1) { list ->
                                    if (cont.isActive) cont.resume(list)
                                }
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                } else {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(lat, lon, 1)
                    } catch (_: Exception) {
                        null
                    }
                }
            val first = addresses?.firstOrNull() ?: return null
            return formatAndroidAddress(first)
        }

        private fun reverseCypress(
            lat: Double,
            lon: Double,
        ): String? {
            val url = "https://cypress.catenarymaps.org/v2/reverse?point.lat=$lat&point.lon=$lon"
            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = parseJsonObject(body) ?: return null
                val features = json.getAsJsonArray("features") ?: return null
                val suggestions = parseGeoJsonFeatures(features)
                // Prefer a result that has a street address if present
                val withStreet = suggestions.firstOrNull { it.label.any(Char::isDigit) }
                return (withStreet ?: suggestions.firstOrNull())?.label
            }
        }

        private fun reverseNominatim(
            lat: Double,
            lon: Double,
        ): String? {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&addressdetails=1"
            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val obj = parseJsonObject(body) ?: return null
                val addr = obj.get("address").asObjectOrNull()
                val house = addr?.get("house_number").asStringOrNull()
                val road = addr?.get("road").asStringOrNull()
                val streetLine = listOfNotNull(house, road).joinToString(" ").trim()
                val city =
                    addr?.get("city").asStringOrNull()
                        ?: addr?.get("town").asStringOrNull()
                        ?: addr?.get("village").asStringOrNull()
                val state = addr?.get("state").asStringOrNull()
                val formatted = formatUniqueParts(listOf(streetLine, city, state))
                return formatted.ifBlank { obj.get("display_name").asStringOrNull() }
            }
        }

        private fun reversePhoton(
            lat: Double,
            lon: Double,
        ): String? {
            val url = "https://photon.komoot.io/reverse?lat=$lat&lon=$lon&lang=en"
            val request =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = parseJsonObject(body) ?: return null
                val features = json.getAsJsonArray("features") ?: return null
                return parseGeoJsonFeatures(features).firstOrNull()?.label
            }
        }

        private fun parseGeoJsonFeatures(features: JsonArray): List<PlaceSuggestion> {
            return features.mapNotNull { feature ->
                try {
                    val obj = feature.asObjectOrNull() ?: return@mapNotNull null
                    val props = obj.get("properties").asObjectOrNull() ?: return@mapNotNull null
                    val geom = obj.get("geometry").asObjectOrNull() ?: return@mapNotNull null
                    val coords = geom.getAsJsonArray("coordinates") ?: return@mapNotNull null
                    if (coords.size() < 2) return@mapNotNull null

                    val lon = coords[0].asDoubleOrNull() ?: return@mapNotNull null
                    val lat = coords[1].asDoubleOrNull() ?: return@mapNotNull null
                    if (!isValidCoord(lat, lon)) return@mapNotNull null
                    val layer = props.get("layer").asStringOrNull()?.lowercase()
                    if (layer == "route") return@mapNotNull null

                    val name = props.get("name").asStringOrNull()?.trim().orEmpty()
                    val street = props.get("street").asStringOrNull()?.trim()
                    val housenumber = props.get("housenumber").asStringOrNull()?.trim()
                    val streetAddress =
                        if (!housenumber.isNullOrBlank() && !street.isNullOrBlank()) {
                            "$housenumber $street"
                        } else {
                            street
                        }
                    val city =
                        props.get("locality").asStringOrNull()
                            ?: props.get("localadmin").asStringOrNull()
                            ?: props.get("city").asStringOrNull()
                            ?: props.get("town").asStringOrNull()
                            ?: props.get("village").asStringOrNull()
                            ?: props.get("county").asStringOrNull()
                    val state =
                        props.get("region").asStringOrNull()
                            ?: props.get("state").asStringOrNull()
                    val country = props.get("country").asStringOrNull()
                    val displayName = props.get("display_name").asStringOrNull()
                    val type = props.get("osm_value").asStringOrNull() ?: layer.orEmpty()

                    val primaryName =
                        when {
                            name.isNotBlank() && !streetAddress.isNullOrBlank() && !name.equals(streetAddress, ignoreCase = true) ->
                                "$name ($streetAddress)"
                            !streetAddress.isNullOrBlank() -> streetAddress
                            name.isNotBlank() -> name
                            else -> displayName?.substringBefore(",")?.trim().orEmpty()
                        }

                    val fullLabel =
                        formatUniqueParts(
                            listOf(
                                if (!streetAddress.isNullOrBlank()) streetAddress else name,
                                city,
                                state,
                            ),
                        ).ifBlank { displayName.orEmpty() }

                    val locality =
                        formatUniqueParts(
                            listOf(
                                streetAddress?.takeIf { !primaryName.contains(it, ignoreCase = true) },
                                city,
                                state,
                                country,
                            ),
                        )

                    if (fullLabel.isBlank() && primaryName.isBlank()) return@mapNotNull null

                    PlaceSuggestion(
                        label = fullLabel.ifBlank { primaryName },
                        name = primaryName.ifBlank { fullLabel },
                        locality = locality,
                        latitude = lat,
                        longitude = lon,
                        type = type,
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }

        private fun addressToSuggestion(address: Address): PlaceSuggestion? {
            val formatted = formatAndroidAddress(address) ?: return null
            val streetLine =
                listOfNotNull(address.subThoroughfare, address.thoroughfare)
                    .joinToString(" ")
                    .trim()
            val primary =
                address.featureName?.takeIf { it.isNotBlank() && !it.equals(streetLine, ignoreCase = true) }
                    ?: streetLine.ifBlank { formatted }
            val locality = formatUniqueParts(listOf(address.locality, address.adminArea, address.countryName))
            return PlaceSuggestion(
                label = formatted,
                name = primary,
                locality = locality,
                latitude = address.latitude,
                longitude = address.longitude,
            )
        }

        private fun formatAndroidAddress(address: Address): String? {
            val street = listOfNotNull(address.subThoroughfare, address.thoroughfare).joinToString(" ").trim()
            val parts =
                formatUniqueParts(
                    listOf(
                        street.ifBlank { address.featureName },
                        address.locality,
                        address.adminArea,
                    ),
                )
            return parts.ifBlank { address.getAddressLine(0) }
        }

        private fun formatUniqueParts(parts: List<String?>): String {
            val seen = HashSet<String>()
            return parts.mapNotNull { part ->
                val clean = part?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val key = clean.lowercase(Locale.US)
                if (seen.add(key)) clean else null
            }.joinToString(", ")
        }

        private fun deduplicateSuggestions(items: List<PlaceSuggestion>): List<PlaceSuggestion> {
            val result = mutableListOf<PlaceSuggestion>()
            for (item in items) {
                val duplicate =
                    result.any { existing ->
                        abs(existing.latitude - item.latitude) < 0.00025 &&
                            abs(existing.longitude - item.longitude) < 0.00025 &&
                            existing.label.equals(item.label, ignoreCase = true)
                    }
                if (!duplicate) result.add(item)
            }
            return result
        }

        private suspend inline fun <T> safeSuspendCall(
            fallback: T,
            crossinline block: suspend () -> T,
        ): T {
            return try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                fallback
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

        private fun JsonElement?.asObjectOrNull(): JsonObject? = if (this != null && isJsonObject) asJsonObject else null

        private fun JsonElement?.asStringOrNull(): String? = if (this != null && !isJsonNull && isJsonPrimitive) asString else null

        private fun JsonElement?.asDoubleOrNull(): Double? {
            if (this == null || isJsonNull || !isJsonPrimitive) return null
            val v =
                try {
                    asDouble
                } catch (_: Exception) {
                    null
                }
            return v?.takeIf { it.isFinite() }
        }

        private fun isValidCoord(
            lat: Double,
            lon: Double,
        ): Boolean = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

        companion object {
            private const val USER_AGENT = "SpooferProAndroid/1.2"
        }
    }

data class PlaceSuggestion(
    val label: String,
    val name: String,
    val locality: String,
    val latitude: Double,
    val longitude: Double,
    val type: String = "",
)
