package com.spooferpro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spooferpro.data.PreferencesDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val prefs: PreferencesDataStore,
    ) : ViewModel() {
        val gpsUpdateInterval: StateFlow<Long> =
            prefs.gpsUpdateInterval
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 500L)

        val jitterEnabled: StateFlow<Boolean> =
            prefs.jitterEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val jitterIntensity: StateFlow<Float> =
            prefs.jitterIntensity
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2f)

        val defaultTransportMode: StateFlow<String> =
            prefs.defaultTransportMode
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "BIKE")

        val darkTheme: StateFlow<Boolean> =
            prefs.darkTheme
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val googleMapsApiKey: StateFlow<String> =
            prefs.googleMapsApiKey
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

        val sidewalkSide: StateFlow<String> =
            prefs.sidewalkSide
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "RIGHT")

        val sidewalkOffsetMeters: StateFlow<Float> =
            prefs.sidewalkOffsetMeters
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3.8f)

        val stopAndGoEnabled: StateFlow<Boolean> =
            prefs.stopAndGoEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val realisticAccuracyEnabled: StateFlow<Boolean> =
            prefs.realisticAccuracyEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val lowBatteryGuardEnabled: StateFlow<Boolean> =
            prefs.lowBatteryGuardEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        fun setGpsUpdateInterval(ms: Long) {
            viewModelScope.launch { prefs.setGpsUpdateInterval(ms) }
        }

        fun setJitterEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setJitterEnabled(enabled) }
        }

        fun setJitterIntensity(value: Float) {
            viewModelScope.launch { prefs.setJitterIntensity(value) }
        }

        fun setDefaultTransportMode(mode: String) {
            viewModelScope.launch { prefs.setDefaultTransportMode(mode) }
        }

        fun setDarkTheme(enabled: Boolean) {
            viewModelScope.launch { prefs.setDarkTheme(enabled) }
        }

        fun setGoogleMapsApiKey(apiKey: String) {
            viewModelScope.launch { prefs.setGoogleMapsApiKey(apiKey) }
        }

        fun setSidewalkSide(side: String) {
            viewModelScope.launch { prefs.setSidewalkSide(side) }
        }

        fun setSidewalkOffsetMeters(meters: Float) {
            viewModelScope.launch { prefs.setSidewalkOffsetMeters(meters) }
        }

        fun setStopAndGoEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setStopAndGoEnabled(enabled) }
        }

        fun setRealisticAccuracyEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setRealisticAccuracyEnabled(enabled) }
        }

        fun setLowBatteryGuardEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setLowBatteryGuardEnabled(enabled) }
        }
    }
