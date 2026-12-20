package com.spooferpro.usecase

import com.google.android.gms.maps.model.LatLng
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class StaticSpoofSample(
    val position: LatLng,
    val accuracyMeters: Float,
    val isWandering: Boolean,
)

class StaticSpoofUseCase
    @Inject
    constructor() {
        private var wanderAnchor: LatLng? = null
        private var prevWaypoint: LatLng? = null
        private var targetWaypoint: LatLng? = null
        private var transitionStartMs: Long = 0L
        private var transitionDurationMs: Long = 12_000L
        private var nextWaypointMs: Long = 0L

        @Synchronized
        fun resetWander() {
            wanderAnchor = null
            prevWaypoint = null
            targetWaypoint = null
            transitionStartMs = 0L
            nextWaypointMs = 0L
        }

        fun getJitteredLocation(
            target: LatLng,
            jitterEnabled: Boolean = true,
            jitterRadiusMeters: Float = 2.0f,
        ): LatLng {
            if (!jitterEnabled) return target

            val maxDist = jitterRadiusMeters.coerceIn(0.5f, 10.0f).toDouble()
            val angle = Random.nextDouble(0.0, 2 * PI)
            val distance = Random.nextDouble(0.2, maxDist)
            return offsetPoint(target, distance, angle)
        }

        /**
         * Generates a static hold sample with optional Indoor "Venue Wander" drift
         * (organic waypoints inside 5..25m every 90..210s and 5..15m indoor GPS accuracy scatter).
         */
        @Synchronized
        fun getStaticSample(
            target: LatLng,
            nowElapsedMs: Long,
            jitterEnabled: Boolean = true,
            jitterRadiusMeters: Float = 2.0f,
            indoorWanderEnabled: Boolean = false,
            indoorWanderRadiusMeters: Float = 15.0f,
            realisticAccuracy: Boolean = true,
        ): StaticSpoofSample {
            if (!indoorWanderEnabled) {
                resetWander()
                val pos = getJitteredLocation(target, jitterEnabled, jitterRadiusMeters)
                val acc =
                    if (!realisticAccuracy) {
                        if (jitterEnabled) 2.5f else 1.5f
                    } else {
                        Random.nextDouble(2.8, 6.8).toFloat()
                    }
                return StaticSpoofSample(position = pos, accuracyMeters = acc, isWandering = false)
            }

            val clampedRadius =
                if (indoorWanderRadiusMeters.isFinite()) {
                    indoorWanderRadiusMeters.coerceIn(MIN_WANDER_RADIUS_M, MAX_WANDER_RADIUS_M)
                } else {
                    DEFAULT_WANDER_RADIUS_M
                }
            val currentAnchor = wanderAnchor
            val anchorChanged =
                currentAnchor == null ||
                    distanceMeters(currentAnchor, target) > ANCHOR_RESET_DISTANCE_M

            if (anchorChanged) {
                wanderAnchor = target
                prevWaypoint = target
                targetWaypoint = pickWanderWaypoint(target, clampedRadius)
                transitionStartMs = nowElapsedMs
                transitionDurationMs = Random.nextLong(10_000L, 18_000L)
                nextWaypointMs = nowElapsedMs + Random.nextLong(MIN_WAYPOINT_INTERVAL_MS, MAX_WAYPOINT_INTERVAL_MS + 1L)
            } else if (nowElapsedMs >= nextWaypointMs) {
                val curr = currentInterpolatedWaypoint(nowElapsedMs) ?: target
                prevWaypoint = curr
                targetWaypoint = pickWanderWaypoint(target, clampedRadius)
                transitionStartMs = nowElapsedMs
                transitionDurationMs = Random.nextLong(10_000L, 18_000L)
                nextWaypointMs = nowElapsedMs + Random.nextLong(MIN_WAYPOINT_INTERVAL_MS, MAX_WAYPOINT_INTERVAL_MS + 1L)
            }

            val basePoint = currentInterpolatedWaypoint(nowElapsedMs) ?: target
            val pos =
                if (jitterEnabled) {
                    getJitteredLocation(basePoint, jitterEnabled = true, jitterRadiusMeters = jitterRadiusMeters.coerceAtMost(3.5f))
                } else {
                    basePoint
                }
            val accuracy =
                if (realisticAccuracy) {
                    Random.nextDouble(MIN_INDOOR_ACCURACY_M, MAX_INDOOR_ACCURACY_M).toFloat()
                } else {
                    if (jitterEnabled) 2.5f else 1.5f
                }
            return StaticSpoofSample(position = pos, accuracyMeters = accuracy, isWandering = true)
        }

        private fun currentInterpolatedWaypoint(nowElapsedMs: Long): LatLng? {
            val from = prevWaypoint ?: return null
            val to = targetWaypoint ?: return from
            val dur = transitionDurationMs.coerceAtLeast(1L).toDouble()
            val rawT = ((nowElapsedMs - transitionStartMs).coerceAtLeast(0L) / dur).coerceIn(0.0, 1.0)
            // Smoothstep S-curve for natural pedestrian drift between chairs/aisles
            val eased = rawT * rawT * (3.0 - 2.0 * rawT)
            return LatLng(
                from.latitude + (to.latitude - from.latitude) * eased,
                from.longitude + (to.longitude - from.longitude) * eased,
            )
        }

        private fun pickWanderWaypoint(
            anchor: LatLng,
            radiusMeters: Float,
        ): LatLng {
            val angle = Random.nextDouble(0.0, 2 * PI)
            val dist = sqrt(Random.nextDouble(0.05, 1.0)) * radiusMeters.toDouble()
            return offsetPoint(anchor, dist, angle)
        }

        companion object {
            const val MIN_WANDER_RADIUS_M = 5f
            const val MAX_WANDER_RADIUS_M = 25f
            const val DEFAULT_WANDER_RADIUS_M = 15f
            const val MIN_WAYPOINT_INTERVAL_MS = 90_000L
            const val MAX_WAYPOINT_INTERVAL_MS = 210_000L
            private const val MIN_INDOOR_ACCURACY_M = 5.0
            private const val MAX_INDOOR_ACCURACY_M = 15.0
            private const val ANCHOR_RESET_DISTANCE_M = 2.0
            private const val EARTH_RADIUS_M = 6_371_000.0

            fun offsetPoint(
                origin: LatLng,
                distanceMeters: Double,
                bearingRadians: Double,
            ): LatLng {
                val dLat = (distanceMeters * cos(bearingRadians)) / 111_320.0
                val cosLat = cos(Math.toRadians(origin.latitude)).coerceAtLeast(0.01)
                val dLng = (distanceMeters * sin(bearingRadians)) / (111_320.0 * cosLat)
                return LatLng(origin.latitude + dLat, origin.longitude + dLng)
            }

            fun distanceMeters(
                a: LatLng,
                b: LatLng,
            ): Double {
                val dLat = Math.toRadians(b.latitude - a.latitude)
                val dLng = Math.toRadians(b.longitude - a.longitude)
                val sinLat = sin(dLat / 2)
                val sinLng = sin(dLng / 2)
                val aVal =
                    (
                        sinLat * sinLat + cos(Math.toRadians(a.latitude)) *
                            cos(Math.toRadians(b.latitude)) * sinLng * sinLng
                    ).coerceIn(0.0, 1.0)
                return EARTH_RADIUS_M * 2 * atan2(sqrt(aVal), sqrt(1.0 - aVal))
            }
        }
    }
