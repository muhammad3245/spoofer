package com.spooferpro.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.spooferpro.model.PinnedPlace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) {
        val gpsUpdateInterval: Flow<Long> = dataStore.data.map { it[KEY_GPS_INTERVAL] ?: 500L }
        val jitterEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_JITTER_ENABLED] ?: true }
        val jitterIntensity: Flow<Float> = dataStore.data.map { it[KEY_JITTER_INTENSITY] ?: 2f }
        val defaultTransportMode: Flow<String> = dataStore.data.map { it[KEY_TRANSPORT_MODE] ?: "BIKE" }
        val darkTheme: Flow<Boolean> = dataStore.data.map { it[KEY_DARK_THEME] ?: true }
        val googleMapsApiKey: Flow<String> = dataStore.data.map { it[KEY_GOOGLE_API_KEY] ?: "" }
        val sidewalkSide: Flow<String> = dataStore.data.map { it[KEY_SIDEWALK_SIDE] ?: "RIGHT" }
        val sidewalkOffsetMeters: Flow<Float> = dataStore.data.map { it[KEY_SIDEWALK_OFFSET] ?: 3.8f }
        val stopAndGoEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_STOP_AND_GO] ?: true }
        val realisticAccuracyEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_REALISTIC_ACCURACY] ?: true }
        val lowBatteryGuardEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_LOW_BATTERY_GUARD] ?: true }
        val autoUpdateOnLaunch: Flow<Boolean> = dataStore.data.map { it[KEY_AUTO_UPDATE] ?: true }

        val homePlace: Flow<PinnedPlace?> =
            dataStore.data.map { prefs ->
                val lat = prefs[KEY_HOME_LAT]
                val lng = prefs[KEY_HOME_LNG]
                val lbl = prefs[KEY_HOME_LABEL]
                if (lat != null && lng != null) PinnedPlace(lbl ?: "Home", lat, lng) else null
            }

        val workPlace: Flow<PinnedPlace?> =
            dataStore.data.map { prefs ->
                val lat = prefs[KEY_WORK_LAT]
                val lng = prefs[KEY_WORK_LNG]
                val lbl = prefs[KEY_WORK_LABEL]
                if (lat != null && lng != null) PinnedPlace(lbl ?: "School / Work", lat, lng) else null
            }

        val activeSnapshot: Flow<ActiveSpoofSnapshot?> =
            dataStore.data.map { prefs ->
                if (prefs[KEY_SNAP_ACTIVE] != true) return@map null
                val lat = prefs[KEY_SNAP_LAT] ?: return@map null
                val lng = prefs[KEY_SNAP_LNG] ?: return@map null
                ActiveSpoofSnapshot(
                    mode = prefs[KEY_SNAP_MODE] ?: "STATIC",
                    latitude = lat,
                    longitude = lng,
                    destLatitude = prefs[KEY_SNAP_DEST_LAT],
                    destLongitude = prefs[KEY_SNAP_DEST_LNG],
                    label = prefs[KEY_SNAP_LABEL].orEmpty(),
                    speedMps = prefs[KEY_SNAP_SPEED] ?: 4.17f,
                    transportMode = prefs[KEY_SNAP_TRANSPORT] ?: "WALK",
                )
            }

        suspend fun setGpsUpdateInterval(ms: Long) {
            dataStore.edit { it[KEY_GPS_INTERVAL] = ms }
        }

        suspend fun setJitterEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_JITTER_ENABLED] = enabled }
        }

        suspend fun setJitterIntensity(value: Float) {
            dataStore.edit { it[KEY_JITTER_INTENSITY] = value }
        }

        suspend fun setDefaultTransportMode(mode: String) {
            dataStore.edit { it[KEY_TRANSPORT_MODE] = mode }
        }

        suspend fun setDarkTheme(enabled: Boolean) {
            dataStore.edit { it[KEY_DARK_THEME] = enabled }
        }

        suspend fun setGoogleMapsApiKey(apiKey: String) {
            dataStore.edit { it[KEY_GOOGLE_API_KEY] = apiKey.trim() }
        }

        suspend fun setSidewalkSide(side: String) {
            dataStore.edit { it[KEY_SIDEWALK_SIDE] = side }
        }

        suspend fun setSidewalkOffsetMeters(meters: Float) {
            dataStore.edit { it[KEY_SIDEWALK_OFFSET] = meters.coerceIn(0f, 6f) }
        }

        suspend fun setStopAndGoEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_STOP_AND_GO] = enabled }
        }

        suspend fun setRealisticAccuracyEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_REALISTIC_ACCURACY] = enabled }
        }

        suspend fun setLowBatteryGuardEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_LOW_BATTERY_GUARD] = enabled }
        }

        suspend fun setAutoUpdateOnLaunch(enabled: Boolean) {
            dataStore.edit { it[KEY_AUTO_UPDATE] = enabled }
        }

        suspend fun setHomePlace(
            label: String,
            lat: Double,
            lng: Double,
        ) {
            dataStore.edit {
                it[KEY_HOME_LABEL] = label.ifBlank { "Home" }
                it[KEY_HOME_LAT] = lat
                it[KEY_HOME_LNG] = lng
            }
        }

        suspend fun setWorkPlace(
            label: String,
            lat: Double,
            lng: Double,
        ) {
            dataStore.edit {
                it[KEY_WORK_LABEL] = label.ifBlank { "School / Work" }
                it[KEY_WORK_LAT] = lat
                it[KEY_WORK_LNG] = lng
            }
        }

        suspend fun saveActiveSnapshot(snapshot: ActiveSpoofSnapshot) {
            dataStore.edit {
                it[KEY_SNAP_ACTIVE] = true
                it[KEY_SNAP_MODE] = snapshot.mode
                it[KEY_SNAP_LAT] = snapshot.latitude
                it[KEY_SNAP_LNG] = snapshot.longitude
                if (snapshot.destLatitude != null) it[KEY_SNAP_DEST_LAT] = snapshot.destLatitude else it.remove(KEY_SNAP_DEST_LAT)
                if (snapshot.destLongitude != null) it[KEY_SNAP_DEST_LNG] = snapshot.destLongitude else it.remove(KEY_SNAP_DEST_LNG)
                it[KEY_SNAP_LABEL] = snapshot.label
                it[KEY_SNAP_SPEED] = snapshot.speedMps
                it[KEY_SNAP_TRANSPORT] = snapshot.transportMode
            }
        }

        suspend fun clearActiveSnapshot() {
            dataStore.edit { it[KEY_SNAP_ACTIVE] = false }
        }

        companion object {
            private val KEY_GPS_INTERVAL = longPreferencesKey("gps_interval")
            private val KEY_JITTER_ENABLED = booleanPreferencesKey("jitter_enabled")
            private val KEY_JITTER_INTENSITY = floatPreferencesKey("jitter_intensity")
            private val KEY_TRANSPORT_MODE = stringPreferencesKey("transport_mode")
            private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
            private val KEY_GOOGLE_API_KEY = stringPreferencesKey("google_maps_api_key")
            private val KEY_SIDEWALK_SIDE = stringPreferencesKey("sidewalk_side")
            private val KEY_SIDEWALK_OFFSET = floatPreferencesKey("sidewalk_offset")
            private val KEY_STOP_AND_GO = booleanPreferencesKey("stop_and_go_enabled")
            private val KEY_REALISTIC_ACCURACY = booleanPreferencesKey("realistic_accuracy_enabled")
            private val KEY_LOW_BATTERY_GUARD = booleanPreferencesKey("low_battery_guard")
            private val KEY_AUTO_UPDATE = booleanPreferencesKey("auto_update_on_launch")
            private val KEY_HOME_LABEL = stringPreferencesKey("home_label")
            private val KEY_HOME_LAT = doublePreferencesKey("home_lat")
            private val KEY_HOME_LNG = doublePreferencesKey("home_lng")
            private val KEY_WORK_LABEL = stringPreferencesKey("work_label")
            private val KEY_WORK_LAT = doublePreferencesKey("work_lat")
            private val KEY_WORK_LNG = doublePreferencesKey("work_lng")
            private val KEY_SNAP_ACTIVE = booleanPreferencesKey("snap_active")
            private val KEY_SNAP_MODE = stringPreferencesKey("snap_mode")
            private val KEY_SNAP_LAT = doublePreferencesKey("snap_lat")
            private val KEY_SNAP_LNG = doublePreferencesKey("snap_lng")
            private val KEY_SNAP_DEST_LAT = doublePreferencesKey("snap_dest_lat")
            private val KEY_SNAP_DEST_LNG = doublePreferencesKey("snap_dest_lng")
            private val KEY_SNAP_LABEL = stringPreferencesKey("snap_label")
            private val KEY_SNAP_SPEED = floatPreferencesKey("snap_speed")
            private val KEY_SNAP_TRANSPORT = stringPreferencesKey("snap_transport")
        }
    }

data class ActiveSpoofSnapshot(
    val mode: String,
    val latitude: Double,
    val longitude: Double,
    val destLatitude: Double? = null,
    val destLongitude: Double? = null,
    val label: String = "",
    val speedMps: Float = 4.17f,
    val transportMode: String = "WALK",
)
