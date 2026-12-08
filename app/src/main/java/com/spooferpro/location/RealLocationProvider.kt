package com.spooferpro.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class RealLocationProvider
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val fusedClient: FusedLocationProviderClient,
        private val locationManager: LocationManager,
    ) {
        fun hasLocationPermission(): Boolean {
            val fine =
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            val coarse =
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }

        @SuppressLint("MissingPermission")
        suspend fun getLastLocation(): Location? {
            if (!hasLocationPermission()) return null

            // 1. Try fresh high-accuracy fix first (with short timeout)
            val fresh =
                withTimeoutOrNull(3500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cts = CancellationTokenSource()
                        cont.invokeOnCancellation { cts.cancel() }
                        try {
                            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                                .addOnSuccessListener { location -> if (cont.isActive) cont.resume(location) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        } catch (_: SecurityException) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            if (fresh != null) return fresh

            // 2. Try Fused lastLocation
            val last =
                withTimeoutOrNull(1500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        try {
                            fusedClient.lastLocation
                                .addOnSuccessListener { location -> if (cont.isActive) cont.resume(location) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        } catch (_: SecurityException) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            if (last != null) return last

            // 3. Fallback to Android LocationManager providers
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            var best: Location? = null
            for (provider in providers) {
                try {
                    val candidate = locationManager.getLastKnownLocation(provider) ?: continue
                    if (best == null || candidate.time > best.time) {
                        best = candidate
                    }
                } catch (_: Exception) {
                }
            }
            return best
        }

        @SuppressLint("MissingPermission")
        fun getLocationUpdates(intervalMs: Long = 1000): Flow<Location> =
            callbackFlow {
                if (!hasLocationPermission()) {
                    close()
                    return@callbackFlow
                }
                val request =
                    LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
                        .setMinUpdateIntervalMillis(intervalMs / 2)
                        .build()

                val callback =
                    object : com.google.android.gms.location.LocationCallback() {
                        override fun onLocationResult(result: LocationResult) {
                            result.lastLocation?.let { trySend(it) }
                        }
                    }

                try {
                    fusedClient.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())
                } catch (_: SecurityException) {
                    close()
                    return@callbackFlow
                }
                awaitClose { fusedClient.removeLocationUpdates(callback) }
            }

        fun getLocationUpdatesWithSpeed(intervalMs: Long = 1000): Flow<SpeedResult> =
            getLocationUpdates(intervalMs).map { location ->
                SpeedResult(
                    location = location,
                    speedMs = if (location.hasSpeed()) location.speed else 0f,
                )
            }
    }

data class SpeedResult(
    val location: Location,
    val speedMs: Float,
)
