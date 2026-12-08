package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class StaticSpoofUseCase
    @Inject
    constructor() {
        fun getJitteredLocation(
            target: LatLng,
            jitterEnabled: Boolean = true,
            jitterRadiusMeters: Float = 2.0f,
        ): LatLng {
            if (!jitterEnabled) return target

            val maxDist = jitterRadiusMeters.coerceIn(0.5f, 10.0f).toDouble()
            val angle = Random.nextDouble(0.0, 2 * PI)
            val distance = Random.nextDouble(0.2, maxDist)
            val dLat = (distance * cos(angle)) / 111_320.0
            val cosLat = cos(Math.toRadians(target.latitude)).coerceAtLeast(0.01)
            val dLng = (distance * sin(angle)) / (111_320.0 * cosLat)

            return LatLng(target.latitude + dLat, target.longitude + dLng)
        }
    }
