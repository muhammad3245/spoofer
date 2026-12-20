package com.spooferpro.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.spooferpro.data.PreferencesDataStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Automatically restores the active spoof session immediately after an APK
 * update (`MY_PACKAGE_REPLACED`), minimizing any window where real location
 * could be sampled.
 */
@AndroidEntryPoint
class PackageReplacedReceiver : BroadcastReceiver() {
    @Inject lateinit var prefsDataStore: PreferencesDataStore

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap =
                    try {
                        prefsDataStore.activeSnapshot.first()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                if (snap != null) {
                    val resumeIntent =
                        if (snap.mode == "DIRECTIONS" && snap.destLatitude != null && snap.destLongitude != null) {
                            Intent(context, MockLocationService::class.java).apply {
                                action = MockLocationService.ACTION_START_MOVEMENT
                                putExtra(MockLocationService.EXTRA_LATITUDE, snap.latitude)
                                putExtra(MockLocationService.EXTRA_LONGITUDE, snap.longitude)
                                putExtra(MockLocationService.EXTRA_DEST_LATITUDE, snap.destLatitude)
                                putExtra(MockLocationService.EXTRA_DEST_LONGITUDE, snap.destLongitude)
                                putExtra(MockLocationService.EXTRA_SPEED, snap.speedMps)
                                putExtra(MockLocationService.EXTRA_TRANSPORT_MODE, snap.transportMode)
                                putExtra(MockLocationService.EXTRA_LABEL, snap.label)
                            }
                        } else {
                            Intent(context, MockLocationService::class.java).apply {
                                action = MockLocationService.ACTION_SET_STATIC
                                putExtra(MockLocationService.EXTRA_LATITUDE, snap.latitude)
                                putExtra(MockLocationService.EXTRA_LONGITUDE, snap.longitude)
                                putExtra(MockLocationService.EXTRA_LABEL, snap.label)
                            }
                        }
                    try {
                        ContextCompat.startForegroundService(context, resumeIntent)
                    } catch (_: Exception) {
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
