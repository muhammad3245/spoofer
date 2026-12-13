package com.spooferpro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spooferpro.data.AppUpdateManager
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.UpdateCheckResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val prefs: PreferencesDataStore,
        private val appUpdateManager: AppUpdateManager,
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

        val autoUpdateOnLaunch: StateFlow<Boolean> =
            prefs.autoUpdateOnLaunch
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        private val _updateStatusMessage = MutableStateFlow<String?>(null)
        val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

        private val _isCheckingUpdate = MutableStateFlow(false)
        val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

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

        fun setAutoUpdateOnLaunch(enabled: Boolean) {
            viewModelScope.launch { prefs.setAutoUpdateOnLaunch(enabled) }
        }

        fun checkAndInstallUpdateNow(onNeedInstallPermission: (android.content.Intent) -> Unit = {}) {
            viewModelScope.launch {
                _isCheckingUpdate.value = true
                _updateStatusMessage.value = "Checking GitHub Releases..."
                when (val result = appUpdateManager.checkForUpdate()) {
                    is UpdateCheckResult.UpToDate -> {
                        _updateStatusMessage.value = "Up to date (v${result.currentVersion})"
                    }
                    is UpdateCheckResult.Failed -> {
                        _updateStatusMessage.value = "Check failed: ${result.reason}"
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        val url = result.apkDownloadUrl
                        if (url == null) {
                            _updateStatusMessage.value = "${result.versionTag} found (open Releases page to download APK)"
                        } else {
                            _updateStatusMessage.value = "Downloading ${result.versionTag}..."
                            val file =
                                appUpdateManager.downloadApk(url, result.versionTag) { pct ->
                                    _updateStatusMessage.value = "Downloading ${result.versionTag}... ${(pct * 100).toInt()}%"
                                }
                            if (file == null) {
                                _updateStatusMessage.value = "Download failed for ${result.versionTag}"
                            } else if (!appUpdateManager.canRequestInstalls()) {
                                _updateStatusMessage.value = "Allow 'Install unknown apps' to finish updating ${result.versionTag}"
                                onNeedInstallPermission(appUpdateManager.buildInstallPermissionIntent())
                            } else {
                                _updateStatusMessage.value = "Launching installer for ${result.versionTag}..."
                                appUpdateManager.launchApkInstaller(file)
                            }
                        }
                    }
                }
                _isCheckingUpdate.value = false
            }
        }
    }
