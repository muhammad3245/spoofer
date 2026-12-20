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
        val themeId: Flow<String> = dataStore.data.map { it[KEY_THEME_ID] ?: "CUPERTINO" }
        val appearanceMode: Flow<String> = dataStore.data.map { it[KEY_APPEARANCE_MODE] ?: "SYSTEM" }
        val iosFeelEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_IOS_FEEL_ENABLED] ?: true }
        val compactPostSpoofHud: Flow<Boolean> = dataStore.data.map { it[KEY_COMPACT_POST_SPOOF_HUD] ?: true }
        val autoCollapseSheetOnStart: Flow<Boolean> = dataStore.data.map { it[KEY_AUTO_COLLAPSE_SHEET] ?: true }
        val hapticsEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_HAPTICS_ENABLED] ?: true }
        val keepScreenOn: Flow<Boolean> = dataStore.data.map { it[KEY_KEEP_SCREEN_ON] ?: false }
        val confirmStopSpoofing: Flow<Boolean> = dataStore.data.map { it[KEY_CONFIRM_STOP_SPOOFING] ?: false }
        val maskCoordinates: Flow<Boolean> = dataStore.data.map { it[KEY_MASK_COORDINATES] ?: false }
        val mapFollowMode: Flow<Boolean> = dataStore.data.map { it[KEY_MAP_FOLLOW_MODE] ?: true }
        val reducedMotion: Flow<Boolean> = dataStore.data.map { it[KEY_REDUCED_MOTION] ?: false }
        val autoHoldOnArrival: Flow<Boolean> = dataStore.data.map { it[KEY_AUTO_HOLD_ON_ARRIVAL] ?: true }
        val speedUnitMph: Flow<Boolean> = dataStore.data.map { it[KEY_SPEED_UNIT_MPH] ?: false }
        val showDiagnosticsOverlay: Flow<Boolean> = dataStore.data.map { it[KEY_SHOW_DIAGNOSTICS] ?: false }
        val indoorWanderEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_INDOOR_WANDER_ENABLED] ?: true }
        val indoorWanderRadiusMeters: Flow<Float> = dataStore.data.map { (it[KEY_INDOOR_WANDER_RADIUS] ?: 15f).coerceIn(5f, 25f) }
        val jumpGuardEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_JUMP_GUARD_ENABLED] ?: true }
        val adaptiveRoadSpeedEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_ADAPTIVE_ROAD_SPEED] ?: true }
        val googleMapsApiKey: Flow<String> = dataStore.data.map { it[KEY_GOOGLE_API_KEY] ?: "" }
        val sidewalkSide: Flow<String> = dataStore.data.map { it[KEY_SIDEWALK_SIDE] ?: "RIGHT" }
        val sidewalkOffsetMeters: Flow<Float> = dataStore.data.map { it[KEY_SIDEWALK_OFFSET] ?: 3.8f }
        val stopAndGoEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_STOP_AND_GO] ?: true }
        val realisticAccuracyEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_REALISTIC_ACCURACY] ?: true }
        val lowBatteryGuardEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_LOW_BATTERY_GUARD] ?: true }
        val autoUpdateOnLaunch: Flow<Boolean> = dataStore.data.map { it[KEY_AUTO_UPDATE] ?: true }

        val uiPreferences: Flow<SpooferUiPreferences> =
            dataStore.data.map { prefs ->
                SpooferUiPreferences(
                    themeId = prefs[KEY_THEME_ID] ?: "CUPERTINO",
                    appearanceMode = prefs[KEY_APPEARANCE_MODE] ?: "SYSTEM",
                    darkTheme = prefs[KEY_DARK_THEME] ?: true,
                    iosFeelEnabled = prefs[KEY_IOS_FEEL_ENABLED] ?: true,
                    compactPostSpoofHud = prefs[KEY_COMPACT_POST_SPOOF_HUD] ?: true,
                    autoCollapseSheetOnStart = prefs[KEY_AUTO_COLLAPSE_SHEET] ?: true,
                    hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
                    keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: false,
                    confirmStopSpoofing = prefs[KEY_CONFIRM_STOP_SPOOFING] ?: false,
                    maskCoordinates = prefs[KEY_MASK_COORDINATES] ?: false,
                    mapFollowMode = prefs[KEY_MAP_FOLLOW_MODE] ?: true,
                    reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
                    autoHoldOnArrival = prefs[KEY_AUTO_HOLD_ON_ARRIVAL] ?: true,
                    speedUnitMph = prefs[KEY_SPEED_UNIT_MPH] ?: false,
                    showDiagnosticsOverlay = prefs[KEY_SHOW_DIAGNOSTICS] ?: false,
                    indoorWanderEnabled = prefs[KEY_INDOOR_WANDER_ENABLED] ?: true,
                    indoorWanderRadiusMeters = (prefs[KEY_INDOOR_WANDER_RADIUS] ?: 15f).coerceIn(5f, 25f),
                    jumpGuardEnabled = prefs[KEY_JUMP_GUARD_ENABLED] ?: true,
                    adaptiveRoadSpeedEnabled = prefs[KEY_ADAPTIVE_ROAD_SPEED] ?: true,
                )
            }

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
            dataStore.edit {
                it[KEY_DARK_THEME] = enabled
                it[KEY_APPEARANCE_MODE] = if (enabled) "DARK" else "LIGHT"
            }
        }

        suspend fun setThemeId(id: String) {
            dataStore.edit { it[KEY_THEME_ID] = id }
        }

        suspend fun setAppearanceMode(mode: String) {
            val normalized =
                when (mode.uppercase()) {
                    "LIGHT" -> "LIGHT"
                    "DARK" -> "DARK"
                    else -> "SYSTEM"
                }
            dataStore.edit {
                it[KEY_APPEARANCE_MODE] = normalized
                if (normalized == "LIGHT") {
                    it[KEY_DARK_THEME] = false
                } else if (normalized == "DARK") {
                    it[KEY_DARK_THEME] = true
                }
            }
        }

        suspend fun setIosFeelEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_IOS_FEEL_ENABLED] = enabled }
        }

        suspend fun setCompactPostSpoofHud(enabled: Boolean) {
            dataStore.edit { it[KEY_COMPACT_POST_SPOOF_HUD] = enabled }
        }

        suspend fun setAutoCollapseSheetOnStart(enabled: Boolean) {
            dataStore.edit { it[KEY_AUTO_COLLAPSE_SHEET] = enabled }
        }

        suspend fun setHapticsEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_HAPTICS_ENABLED] = enabled }
        }

        suspend fun setKeepScreenOn(enabled: Boolean) {
            dataStore.edit { it[KEY_KEEP_SCREEN_ON] = enabled }
        }

        suspend fun setConfirmStopSpoofing(enabled: Boolean) {
            dataStore.edit { it[KEY_CONFIRM_STOP_SPOOFING] = enabled }
        }

        suspend fun setMaskCoordinates(enabled: Boolean) {
            dataStore.edit { it[KEY_MASK_COORDINATES] = enabled }
        }

        suspend fun setMapFollowMode(enabled: Boolean) {
            dataStore.edit { it[KEY_MAP_FOLLOW_MODE] = enabled }
        }

        suspend fun setReducedMotion(enabled: Boolean) {
            dataStore.edit { it[KEY_REDUCED_MOTION] = enabled }
        }

        suspend fun setAutoHoldOnArrival(enabled: Boolean) {
            dataStore.edit { it[KEY_AUTO_HOLD_ON_ARRIVAL] = enabled }
        }

        suspend fun setSpeedUnitMph(enabled: Boolean) {
            dataStore.edit { it[KEY_SPEED_UNIT_MPH] = enabled }
        }

        suspend fun setShowDiagnosticsOverlay(enabled: Boolean) {
            dataStore.edit { it[KEY_SHOW_DIAGNOSTICS] = enabled }
        }

        suspend fun setIndoorWanderEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_INDOOR_WANDER_ENABLED] = enabled }
        }

        suspend fun setIndoorWanderRadiusMeters(meters: Float) {
            dataStore.edit { it[KEY_INDOOR_WANDER_RADIUS] = meters.coerceIn(5f, 25f) }
        }

        suspend fun setJumpGuardEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_JUMP_GUARD_ENABLED] = enabled }
        }

        suspend fun setAdaptiveRoadSpeedEnabled(enabled: Boolean) {
            dataStore.edit { it[KEY_ADAPTIVE_ROAD_SPEED] = enabled }
        }

        suspend fun resetUiPreferencesToDefaults() {
            dataStore.edit {
                it[KEY_THEME_ID] = "CUPERTINO"
                it[KEY_APPEARANCE_MODE] = "SYSTEM"
                it[KEY_DARK_THEME] = true
                it[KEY_IOS_FEEL_ENABLED] = true
                it[KEY_COMPACT_POST_SPOOF_HUD] = true
                it[KEY_AUTO_COLLAPSE_SHEET] = true
                it[KEY_HAPTICS_ENABLED] = true
                it[KEY_KEEP_SCREEN_ON] = false
                it[KEY_CONFIRM_STOP_SPOOFING] = false
                it[KEY_MASK_COORDINATES] = false
                it[KEY_MAP_FOLLOW_MODE] = true
                it[KEY_REDUCED_MOTION] = false
                it[KEY_AUTO_HOLD_ON_ARRIVAL] = true
                it[KEY_SPEED_UNIT_MPH] = false
                it[KEY_SHOW_DIAGNOSTICS] = false
                it[KEY_INDOOR_WANDER_ENABLED] = true
                it[KEY_INDOOR_WANDER_RADIUS] = 15f
                it[KEY_JUMP_GUARD_ENABLED] = true
                it[KEY_ADAPTIVE_ROAD_SPEED] = true
            }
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
            private val KEY_THEME_ID = stringPreferencesKey("theme_id")
            private val KEY_APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
            private val KEY_IOS_FEEL_ENABLED = booleanPreferencesKey("ios_feel_enabled")
            private val KEY_COMPACT_POST_SPOOF_HUD = booleanPreferencesKey("compact_post_spoof_hud")
            private val KEY_AUTO_COLLAPSE_SHEET = booleanPreferencesKey("auto_collapse_sheet_on_start")
            private val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
            private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
            private val KEY_CONFIRM_STOP_SPOOFING = booleanPreferencesKey("confirm_stop_spoofing")
            private val KEY_MASK_COORDINATES = booleanPreferencesKey("mask_coordinates")
            private val KEY_MAP_FOLLOW_MODE = booleanPreferencesKey("map_follow_mode")
            private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
            private val KEY_AUTO_HOLD_ON_ARRIVAL = booleanPreferencesKey("auto_hold_on_arrival")
            private val KEY_SPEED_UNIT_MPH = booleanPreferencesKey("speed_unit_mph")
            private val KEY_SHOW_DIAGNOSTICS = booleanPreferencesKey("show_diagnostics_overlay")
            private val KEY_INDOOR_WANDER_ENABLED = booleanPreferencesKey("indoor_wander_enabled")
            private val KEY_INDOOR_WANDER_RADIUS = floatPreferencesKey("indoor_wander_radius_m")
            private val KEY_JUMP_GUARD_ENABLED = booleanPreferencesKey("jump_guard_enabled")
            private val KEY_ADAPTIVE_ROAD_SPEED = booleanPreferencesKey("adaptive_road_speed_enabled")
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

data class SpooferUiPreferences(
    val themeId: String = "CUPERTINO",
    val appearanceMode: String = "SYSTEM",
    val darkTheme: Boolean = true,
    val iosFeelEnabled: Boolean = true,
    val compactPostSpoofHud: Boolean = true,
    val autoCollapseSheetOnStart: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val confirmStopSpoofing: Boolean = false,
    val maskCoordinates: Boolean = false,
    val mapFollowMode: Boolean = true,
    val reducedMotion: Boolean = false,
    val autoHoldOnArrival: Boolean = true,
    val speedUnitMph: Boolean = false,
    val showDiagnosticsOverlay: Boolean = false,
    val indoorWanderEnabled: Boolean = true,
    val indoorWanderRadiusMeters: Float = 15f,
    val jumpGuardEnabled: Boolean = true,
    val adaptiveRoadSpeedEnabled: Boolean = true,
)
