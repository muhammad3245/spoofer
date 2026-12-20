package com.spooferpro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spooferpro.data.AppUpdateManager
import com.spooferpro.data.PreferencesDataStore
import com.spooferpro.data.SpooferBackupManager
import com.spooferpro.data.SpooferUiPreferences
import com.spooferpro.data.UpdateCheckResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
        private val backupManager: SpooferBackupManager,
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

        val uiPreferences: StateFlow<SpooferUiPreferences> =
            prefs.uiPreferences
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpooferUiPreferences())

        val themeId: StateFlow<String> =
            prefs.themeId
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "CUPERTINO")

        val appearanceMode: StateFlow<String> =
            prefs.appearanceMode
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "SYSTEM")

        val iosFeelEnabled: StateFlow<Boolean> =
            prefs.iosFeelEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val compactPostSpoofHud: StateFlow<Boolean> =
            prefs.compactPostSpoofHud
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val autoCollapseSheetOnStart: StateFlow<Boolean> =
            prefs.autoCollapseSheetOnStart
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val hapticsEnabled: StateFlow<Boolean> =
            prefs.hapticsEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val keepScreenOn: StateFlow<Boolean> =
            prefs.keepScreenOn
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val confirmStopSpoofing: StateFlow<Boolean> =
            prefs.confirmStopSpoofing
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val maskCoordinates: StateFlow<Boolean> =
            prefs.maskCoordinates
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val mapFollowMode: StateFlow<Boolean> =
            prefs.mapFollowMode
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val reducedMotion: StateFlow<Boolean> =
            prefs.reducedMotion
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val autoHoldOnArrival: StateFlow<Boolean> =
            prefs.autoHoldOnArrival
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val speedUnitMph: StateFlow<Boolean> =
            prefs.speedUnitMph
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val showDiagnosticsOverlay: StateFlow<Boolean> =
            prefs.showDiagnosticsOverlay
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

        val indoorWanderEnabled: StateFlow<Boolean> =
            prefs.indoorWanderEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val indoorWanderRadiusMeters: StateFlow<Float> =
            prefs.indoorWanderRadiusMeters
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 15f)

        val jumpGuardEnabled: StateFlow<Boolean> =
            prefs.jumpGuardEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

        val adaptiveRoadSpeedEnabled: StateFlow<Boolean> =
            prefs.adaptiveRoadSpeedEnabled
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

        private val _backupStatusMessage = MutableStateFlow<String?>(null)
        val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

        private val _isBackupBusy = MutableStateFlow(false)
        val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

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

        fun setThemeId(id: String) {
            viewModelScope.launch { prefs.setThemeId(id) }
        }

        fun setAppearanceMode(mode: String) {
            viewModelScope.launch { prefs.setAppearanceMode(mode) }
        }

        fun setIosFeelEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setIosFeelEnabled(enabled) }
        }

        fun setCompactPostSpoofHud(enabled: Boolean) {
            viewModelScope.launch { prefs.setCompactPostSpoofHud(enabled) }
        }

        fun setAutoCollapseSheetOnStart(enabled: Boolean) {
            viewModelScope.launch { prefs.setAutoCollapseSheetOnStart(enabled) }
        }

        fun setHapticsEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setHapticsEnabled(enabled) }
        }

        fun setKeepScreenOn(enabled: Boolean) {
            viewModelScope.launch { prefs.setKeepScreenOn(enabled) }
        }

        fun setConfirmStopSpoofing(enabled: Boolean) {
            viewModelScope.launch { prefs.setConfirmStopSpoofing(enabled) }
        }

        fun setMaskCoordinates(enabled: Boolean) {
            viewModelScope.launch { prefs.setMaskCoordinates(enabled) }
        }

        fun setMapFollowMode(enabled: Boolean) {
            viewModelScope.launch { prefs.setMapFollowMode(enabled) }
        }

        fun setReducedMotion(enabled: Boolean) {
            viewModelScope.launch { prefs.setReducedMotion(enabled) }
        }

        fun setAutoHoldOnArrival(enabled: Boolean) {
            viewModelScope.launch { prefs.setAutoHoldOnArrival(enabled) }
        }

        fun setSpeedUnitMph(enabled: Boolean) {
            viewModelScope.launch { prefs.setSpeedUnitMph(enabled) }
        }

        fun setShowDiagnosticsOverlay(enabled: Boolean) {
            viewModelScope.launch { prefs.setShowDiagnosticsOverlay(enabled) }
        }

        fun setIndoorWanderEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setIndoorWanderEnabled(enabled) }
        }

        fun setIndoorWanderRadiusMeters(meters: Float) {
            viewModelScope.launch { prefs.setIndoorWanderRadiusMeters(meters) }
        }

        fun setJumpGuardEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setJumpGuardEnabled(enabled) }
        }

        fun setAdaptiveRoadSpeedEnabled(enabled: Boolean) {
            viewModelScope.launch { prefs.setAdaptiveRoadSpeedEnabled(enabled) }
        }

        suspend fun exportBackupJson(): String = backupManager.exportBackupJson()

        fun reportBackupStatus(message: String) {
            _backupStatusMessage.value = message
        }

        fun clearBackupStatus() {
            _backupStatusMessage.value = null
        }

        fun importBackupJson(rawJson: String) {
            viewModelScope.launch {
                _isBackupBusy.value = true
                try {
                    val result = backupManager.importBackupJson(rawJson)
                    result.fold(
                        onSuccess = { summary ->
                            val extras =
                                buildList {
                                    if (summary.favoritesAdded > 0) add("${summary.favoritesAdded} favorites")
                                    if (summary.routinesAdded > 0) add("${summary.routinesAdded} routines")
                                    if (summary.restoredHome) add("Home")
                                    if (summary.restoredWork) add("Work")
                                }
                            val detail =
                                if (extras.isEmpty()) {
                                    "Preferences restored"
                                } else {
                                    "Restored ${extras.joinToString(", ")} + preferences"
                                }
                            _backupStatusMessage.value = detail
                        },
                        onFailure = { err ->
                            _backupStatusMessage.value = "Import failed: ${err.message ?: "Invalid backup"}"
                        },
                    )
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    _isBackupBusy.value = false
                }
            }
        }

        fun resetUiPreferencesToDefaults() {
            viewModelScope.launch { prefs.resetUiPreferencesToDefaults() }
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
