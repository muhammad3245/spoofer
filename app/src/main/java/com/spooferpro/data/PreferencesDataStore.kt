package com.spooferpro.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
        }
    }
