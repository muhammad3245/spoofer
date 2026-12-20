package com.spooferpro.data

import com.google.gson.GsonBuilder
import com.spooferpro.data.db.SavedLocationDao
import com.spooferpro.data.db.SavedLocationEntity
import com.spooferpro.data.db.SavedRoutineDao
import com.spooferpro.data.db.SpoofRoutineEntity
import com.spooferpro.model.PinnedPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

data class SavedLocationBackup(
    val name: String = "",
    val address: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SavedRoutineBackup(
    val name: String = "",
    val stopsJson: String = "[]",
    val scheduledHour: Int? = null,
    val scheduledMinute: Int? = null,
    val loopRoutine: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SpoofSettingsBackup(
    val gpsUpdateInterval: Long = 500L,
    val jitterEnabled: Boolean = true,
    val jitterIntensity: Float = 2f,
    val defaultTransportMode: String = "BIKE",
    val sidewalkSide: String = "RIGHT",
    val sidewalkOffsetMeters: Float = 3.8f,
    val stopAndGoEnabled: Boolean = true,
    val realisticAccuracyEnabled: Boolean = true,
    val lowBatteryGuardEnabled: Boolean = true,
    val autoUpdateOnLaunch: Boolean = true,
)

data class SpooferBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val homePlace: PinnedPlace? = null,
    val workPlace: PinnedPlace? = null,
    val favorites: List<SavedLocationBackup> = emptyList(),
    val routines: List<SavedRoutineBackup> = emptyList(),
    val uiPreferences: SpooferUiPreferences = SpooferUiPreferences(),
    val spoofSettings: SpoofSettingsBackup = SpoofSettingsBackup(),
)

data class BackupRestoreSummary(
    val favoritesAdded: Int,
    val routinesAdded: Int,
    val restoredHome: Boolean,
    val restoredWork: Boolean,
)

@Singleton
class SpooferBackupManager
    @Inject
    constructor(
        private val prefs: PreferencesDataStore,
        private val savedLocationDao: SavedLocationDao,
        private val savedRoutineDao: SavedRoutineDao,
    ) {
        private val gson = GsonBuilder().setPrettyPrinting().create()

        suspend fun exportBackupJson(): String =
            withContext(Dispatchers.IO) {
                val home = prefs.homePlace.first()
                val work = prefs.workPlace.first()
                val uiPrefs = prefs.uiPreferences.first()
                val favorites =
                    savedLocationDao.getAll().first().map { entity ->
                        SavedLocationBackup(
                            name = entity.name,
                            address = entity.address,
                            latitude = entity.latitude,
                            longitude = entity.longitude,
                            createdAt = entity.createdAt,
                        )
                    }
                val routines =
                    savedRoutineDao.getAll().first().map { entity ->
                        SavedRoutineBackup(
                            name = entity.name,
                            stopsJson = entity.stopsJson,
                            scheduledHour = entity.scheduledHour,
                            scheduledMinute = entity.scheduledMinute,
                            loopRoutine = entity.loopRoutine,
                            createdAt = entity.createdAt,
                        )
                    }
                val spoofSettings =
                    SpoofSettingsBackup(
                        gpsUpdateInterval = prefs.gpsUpdateInterval.first(),
                        jitterEnabled = prefs.jitterEnabled.first(),
                        jitterIntensity = prefs.jitterIntensity.first(),
                        defaultTransportMode = prefs.defaultTransportMode.first(),
                        sidewalkSide = prefs.sidewalkSide.first(),
                        sidewalkOffsetMeters = prefs.sidewalkOffsetMeters.first(),
                        stopAndGoEnabled = prefs.stopAndGoEnabled.first(),
                        realisticAccuracyEnabled = prefs.realisticAccuracyEnabled.first(),
                        lowBatteryGuardEnabled = prefs.lowBatteryGuardEnabled.first(),
                        autoUpdateOnLaunch = prefs.autoUpdateOnLaunch.first(),
                    )
                val payload =
                    SpooferBackupPayload(
                        schemaVersion = 1,
                        exportedAtMillis = System.currentTimeMillis(),
                        homePlace = home,
                        workPlace = work,
                        favorites = favorites,
                        routines = routines,
                        uiPreferences = uiPrefs,
                        spoofSettings = spoofSettings,
                    )
                gson.toJson(payload)
            }

        suspend fun exportBackupToStream(outputStream: OutputStream) {
            val json = exportBackupJson()
            withContext(Dispatchers.IO) {
                outputStream.bufferedWriter().use { writer ->
                    writer.write(json)
                }
            }
        }

        suspend fun importBackupFromStream(inputStream: InputStream): Result<BackupRestoreSummary> {
            val raw =
                withContext(Dispatchers.IO) {
                    inputStream.bufferedReader().use { it.readText() }
                }
            return importBackupJson(raw)
        }

        suspend fun importBackupJson(json: String): Result<BackupRestoreSummary> =
            withContext(Dispatchers.IO) {
                if (json.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Backup file is empty"))
                }
                val payload =
                    try {
                        gson.fromJson(json, SpooferBackupPayload::class.java)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        return@withContext Result.failure(IllegalArgumentException("Invalid JSON backup format", e))
                    } ?: return@withContext Result.failure(IllegalArgumentException("Backup payload is null"))

                if (payload.schemaVersion < 1) {
                    return@withContext Result.failure(IllegalArgumentException("Unsupported backup version"))
                }

                try {
                    var restoredHome = false
                    payload.homePlace?.takeIf { isValidCoord(it.latitude, it.longitude) }?.let { home ->
                        prefs.setHomePlace(home.label.ifBlank { "Home" }, home.latitude, home.longitude)
                        restoredHome = true
                    }

                    var restoredWork = false
                    payload.workPlace?.takeIf { isValidCoord(it.latitude, it.longitude) }?.let { work ->
                        prefs.setWorkPlace(work.label.ifBlank { "School / Work" }, work.latitude, work.longitude)
                        restoredWork = true
                    }

                    val existingFavKeys =
                        savedLocationDao.getAll().first().mapTo(HashSet()) { fav ->
                            favKey(fav.name, fav.latitude, fav.longitude)
                        }
                    var favoritesAdded = 0
                    payload.favorites.orEmpty().forEach { fav ->
                        val cleanName = fav.name.trim()
                        if (cleanName.isNotEmpty() && isValidCoord(fav.latitude, fav.longitude)) {
                            val key = favKey(cleanName, fav.latitude, fav.longitude)
                            if (existingFavKeys.add(key)) {
                                savedLocationDao.insert(
                                    SavedLocationEntity(
                                        name = cleanName,
                                        address = fav.address,
                                        latitude = fav.latitude,
                                        longitude = fav.longitude,
                                        createdAt = fav.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                    ),
                                )
                                favoritesAdded++
                            }
                        }
                    }

                    val existingRoutineKeys =
                        savedRoutineDao.getAll().first().mapTo(HashSet()) { routine ->
                            "${routine.name.trim()}|${routine.stopsJson}"
                        }
                    var routinesAdded = 0
                    payload.routines.orEmpty().forEach { routine ->
                        val cleanName = routine.name.trim()
                        if (cleanName.isNotEmpty() && routine.stopsJson.isNotBlank()) {
                            val key = "$cleanName|${routine.stopsJson}"
                            if (existingRoutineKeys.add(key)) {
                                savedRoutineDao.insert(
                                    SpoofRoutineEntity(
                                        name = cleanName,
                                        stopsJson = routine.stopsJson,
                                        scheduledHour = routine.scheduledHour?.coerceIn(0, 23),
                                        scheduledMinute = routine.scheduledMinute?.coerceIn(0, 59),
                                        loopRoutine = routine.loopRoutine,
                                        createdAt = routine.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                    ),
                                )
                                routinesAdded++
                            }
                        }
                    }

                    applyUiPreferences(payload.uiPreferences)
                    applySpoofSettings(payload.spoofSettings)

                    Result.success(
                        BackupRestoreSummary(
                            favoritesAdded = favoritesAdded,
                            routinesAdded = routinesAdded,
                            restoredHome = restoredHome,
                            restoredWork = restoredWork,
                        ),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        private suspend fun applyUiPreferences(ui: SpooferUiPreferences?) {
            if (ui == null) return
            prefs.setThemeId(ui.themeId.ifBlank { "CUPERTINO" })
            prefs.setAppearanceMode(ui.appearanceMode.ifBlank { "SYSTEM" })
            prefs.setIosFeelEnabled(ui.iosFeelEnabled)
            prefs.setCompactPostSpoofHud(ui.compactPostSpoofHud)
            prefs.setAutoCollapseSheetOnStart(ui.autoCollapseSheetOnStart)
            prefs.setHapticsEnabled(ui.hapticsEnabled)
            prefs.setKeepScreenOn(ui.keepScreenOn)
            prefs.setConfirmStopSpoofing(ui.confirmStopSpoofing)
            prefs.setMaskCoordinates(ui.maskCoordinates)
            prefs.setMapFollowMode(ui.mapFollowMode)
            prefs.setReducedMotion(ui.reducedMotion)
            prefs.setAutoHoldOnArrival(ui.autoHoldOnArrival)
            prefs.setSpeedUnitMph(ui.speedUnitMph)
            prefs.setShowDiagnosticsOverlay(ui.showDiagnosticsOverlay)
            prefs.setIndoorWanderEnabled(ui.indoorWanderEnabled)
            prefs.setIndoorWanderRadiusMeters(ui.indoorWanderRadiusMeters)
            prefs.setJumpGuardEnabled(ui.jumpGuardEnabled)
            prefs.setAdaptiveRoadSpeedEnabled(ui.adaptiveRoadSpeedEnabled)
        }

        private suspend fun applySpoofSettings(settings: SpoofSettingsBackup?) {
            if (settings == null) return
            prefs.setGpsUpdateInterval(settings.gpsUpdateInterval.coerceIn(250L, 5000L))
            prefs.setJitterEnabled(settings.jitterEnabled)
            prefs.setJitterIntensity(settings.jitterIntensity.coerceIn(1f, 5f))
            if (settings.defaultTransportMode.isNotBlank()) {
                prefs.setDefaultTransportMode(settings.defaultTransportMode)
            }
            if (settings.sidewalkSide in setOf("LEFT", "CENTER", "RIGHT")) {
                prefs.setSidewalkSide(settings.sidewalkSide)
            }
            prefs.setSidewalkOffsetMeters(settings.sidewalkOffsetMeters.coerceIn(0f, 6f))
            prefs.setStopAndGoEnabled(settings.stopAndGoEnabled)
            prefs.setRealisticAccuracyEnabled(settings.realisticAccuracyEnabled)
            prefs.setLowBatteryGuardEnabled(settings.lowBatteryGuardEnabled)
            prefs.setAutoUpdateOnLaunch(settings.autoUpdateOnLaunch)
        }

        private fun isValidCoord(
            lat: Double,
            lng: Double,
        ): Boolean = lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0

        private fun favKey(
            name: String,
            lat: Double,
            lng: Double,
        ): String {
            val rLat = (lat * 100000.0).roundToLong()
            val rLng = (lng * 100000.0).roundToLong()
            return "${name.trim().lowercase()}|$rLat|$rLng"
        }
    }
