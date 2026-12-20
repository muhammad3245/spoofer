package com.spooferpro.location

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import com.google.android.gms.location.FusedLocationProviderClient
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class MockPermissionStatus {
    GRANTED,
    NOT_SELECTED_IN_DEV_OPTIONS,
}

@Singleton
class MockLocationProvider
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val locationManager: LocationManager,
        private val fusedLocationClient: FusedLocationProviderClient,
    ) {
        var isProviderAdded = false
            private set

        var lastError: String? = null
            private set

        fun checkMockPermission(): MockPermissionStatus {
            return try {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

                @Suppress("DEPRECATION")
                val mode =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        appOps.unsafeCheckOpNoThrow(
                            AppOpsManager.OPSTR_MOCK_LOCATION,
                            Process.myUid(),
                            context.packageName,
                        )
                    } else {
                        appOps.checkOpNoThrow(
                            AppOpsManager.OPSTR_MOCK_LOCATION,
                            Process.myUid(),
                            context.packageName,
                        )
                    }
                if (mode == AppOpsManager.MODE_ALLOWED) {
                    MockPermissionStatus.GRANTED
                } else {
                    MockPermissionStatus.NOT_SELECTED_IN_DEV_OPTIONS
                }
            } catch (_: Exception) {
                MockPermissionStatus.NOT_SELECTED_IN_DEV_OPTIONS
            }
        }

        @SuppressLint("MissingPermission")
        fun addTestProvider(): Boolean {
            if (isProviderAdded && checkMockPermission() == MockPermissionStatus.GRANTED) {
                try {
                    fusedLocationClient.setMockMode(true)
                } catch (_: Exception) {
                }
                return true
            }
            removeTestProvider()
            lastError = null

            var addedAny = false
            var securityFailure = false

            providersToMock().forEach { provider ->
                try {
                    try {
                        locationManager.removeTestProvider(provider)
                    } catch (_: Exception) {
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        locationManager.addTestProvider(
                            provider,
                            false,
                            false,
                            false,
                            false,
                            true,
                            true,
                            true,
                            ProviderProperties.POWER_USAGE_LOW,
                            ProviderProperties.ACCURACY_FINE,
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        locationManager.addTestProvider(
                            provider,
                            false,
                            false,
                            false,
                            false,
                            true,
                            true,
                            true,
                            android.location.Criteria.POWER_LOW,
                            android.location.Criteria.ACCURACY_FINE,
                        )
                    }
                    locationManager.setTestProviderEnabled(provider, true)
                    addedAny = true
                } catch (e: SecurityException) {
                    securityFailure = true
                    lastError = "Select SpooferPro as mock location app in Developer Options"
                } catch (_: Exception) {
                }
            }

            try {
                fusedLocationClient.setMockMode(true)
            } catch (e: SecurityException) {
                securityFailure = true
                lastError = "Select SpooferPro as mock location app in Developer Options"
            } catch (_: Exception) {
            }

            isProviderAdded = addedAny && !securityFailure
            return isProviderAdded
        }

        @SuppressLint("MissingPermission")
        fun ensureMockModeActive(): Boolean {
            if (checkMockPermission() != MockPermissionStatus.GRANTED) {
                isProviderAdded = false
                return false
            }
            val anyMissing =
                providersToMock().any { provider ->
                    runCatching { !locationManager.isProviderEnabled(provider) }.getOrDefault(true)
                }
            if (!isProviderAdded || anyMissing) {
                return addTestProvider()
            }
            return try {
                fusedLocationClient.setMockMode(true)
                true
            } catch (_: Exception) {
                addTestProvider()
            }
        }

        @SuppressLint("MissingPermission")
        fun removeTestProvider() {
            try {
                fusedLocationClient.setMockMode(false)
            } catch (_: Exception) {
            }

            providersToMock().forEach { provider ->
                try {
                    @Suppress("DEPRECATION")
                    locationManager.clearTestProviderEnabled(provider)
                } catch (_: Exception) {
                }
                try {
                    @Suppress("DEPRECATION")
                    locationManager.clearTestProviderLocation(provider)
                } catch (_: Exception) {
                }
                try {
                    locationManager.removeTestProvider(provider)
                } catch (_: Exception) {
                }
            }

            isProviderAdded = false
        }

        @SuppressLint("MissingPermission")
        fun setMockLocation(
            latitude: Double,
            longitude: Double,
            accuracy: Float = DEFAULT_ACCURACY_M,
            altitude: Double = DEFAULT_ALTITUDE_M,
            bearing: Float = 0f,
            speed: Float = 0f,
        ) {
            if (!latitude.isFinite() || !longitude.isFinite() ||
                latitude !in -90.0..90.0 || longitude !in -180.0..180.0
            ) {
                return
            }
            if (!isProviderAdded) {
                if (!addTestProvider()) return
            }

            val normalizedBearing = normalizeBearing(bearing)
            val safeAccuracy = if (accuracy.isFinite() && accuracy > 0f) accuracy else DEFAULT_ACCURACY_M
            val safeAltitude = if (altitude.isFinite()) altitude else DEFAULT_ALTITUDE_M
            val safeSpeed = if (speed.isFinite() && speed >= 0f) speed else 0f
            val now = System.currentTimeMillis()
            val elapsedNanos = SystemClock.elapsedRealtimeNanos()

            providersToMock().forEach { provider ->
                val location =
                    buildMockLocation(
                        provider = provider,
                        latitude = latitude,
                        longitude = longitude,
                        accuracy = safeAccuracy,
                        altitude = safeAltitude,
                        bearing = normalizedBearing,
                        speed = safeSpeed,
                        timeMs = now,
                        elapsedNanos = elapsedNanos,
                    )

                try {
                    locationManager.setTestProviderLocation(provider, location)
                } catch (_: SecurityException) {
                    lastError = "Mock location permission revoked"
                } catch (_: Exception) {
                }
            }

            // Critical: push directly to FusedLocationProviderClient so Google Maps,
            // Life360, Transit apps, etc. do not rubber-band back to hardware GPS/Wi-Fi.
            try {
                val fusedLoc =
                    buildMockLocation(
                        provider = LocationManager.GPS_PROVIDER,
                        latitude = latitude,
                        longitude = longitude,
                        accuracy = safeAccuracy,
                        altitude = safeAltitude,
                        bearing = normalizedBearing,
                        speed = safeSpeed,
                        timeMs = now,
                        elapsedNanos = elapsedNanos,
                    )
                fusedLocationClient.setMockLocation(fusedLoc)
            } catch (_: Exception) {
                try {
                    fusedLocationClient.setMockMode(true)
                    val retryLoc =
                        buildMockLocation(
                            provider = LocationManager.GPS_PROVIDER,
                            latitude = latitude,
                            longitude = longitude,
                            accuracy = safeAccuracy,
                            altitude = safeAltitude,
                            bearing = normalizedBearing,
                            speed = safeSpeed,
                            timeMs = now,
                            elapsedNanos = elapsedNanos,
                        )
                    fusedLocationClient.setMockLocation(retryLoc)
                } catch (_: Exception) {
                }
            }
        }

        private fun buildMockLocation(
            provider: String,
            latitude: Double,
            longitude: Double,
            accuracy: Float,
            altitude: Double,
            bearing: Float,
            speed: Float,
            timeMs: Long,
            elapsedNanos: Long,
        ): Location {
            return Location(provider).apply {
                this.latitude = latitude
                this.longitude = longitude
                this.accuracy = accuracy
                this.altitude = altitude
                this.bearing = bearing
                this.speed = speed
                this.time = timeMs
                this.elapsedRealtimeNanos = elapsedNanos
                this.verticalAccuracyMeters = 2.0f
                this.speedAccuracyMetersPerSecond = 0.5f
                this.bearingAccuracyDegrees = 5.0f
                this.extras = Bundle().apply { putBoolean("mockLocation", true) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    this.isMock = true
                }
                try {
                    Location::class.java.getMethod("makeComplete").invoke(this)
                } catch (_: Exception) {
                }
            }
        }

        private fun providersToMock(): List<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)
            } else {
                listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused")
            }
        }

        companion object {
            private const val DEFAULT_ACCURACY_M = 1.5f
            private const val DEFAULT_ALTITUDE_M = 350.0

            fun normalizeBearing(bearing: Float): Float {
                if (!bearing.isFinite()) return 0f
                val mod = bearing % 360f
                return if (mod < 0f) mod + 360f else mod
            }
        }
    }
