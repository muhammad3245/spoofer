package com.spooferpro.model

import com.google.android.gms.maps.model.LatLng

enum class TransitLegMode(val label: String) {
    WALK("Walk"),
    BUS("Bus"),
    TRAM("Light Rail"),
    SUBWAY("Subway"),
    RAIL("Train"),
    FERRY("Ferry"),
    ;

    val isTransit: Boolean get() = this != WALK
}

enum class TransitTimingMode(
    val label: String,
    val description: String,
) {
    WAIT_AT_ORIGIN_UNTIL_LEAVE(
        label = "Hold Until Leave",
        description = "Stay at your origin until just in time to walk out",
    ),
    WAIT_FOR_SCHEDULE(
        label = "Wait for Schedule",
        description = "Hold at stop/terminal until scheduled departure",
    ),
    START_EARLY_ADAPT(
        label = "Start Early (Adapt)",
        description = "Hold for Start Bus tap, then adapt to next connections",
    ),
}

data class PinnedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
)

enum class StairPhase(val label: String) {
    NONE(""),
    ASCENDING("Climbing stairs"),
    DESCENDING("Going down stairs"),
}

data class TransitStop(
    val name: String,
    val code: String? = null,
    val location: LatLng,
    val arrivalEpochSec: Long? = null,
    val departureEpochSec: Long? = null,
    val isRealTime: Boolean = false,
    val stopId: String? = null,
)

data class TransitLeg(
    val mode: TransitLegMode,
    val lineShortName: String? = null,
    val lineName: String? = null,
    val headsign: String? = null,
    val agencyName: String? = null,
    val colorHex: String? = null,
    val textColorHex: String? = null,
    val durationSeconds: Int,
    val distanceMeters: Int = 0,
    val startEpochSec: Long = 0L,
    val endEpochSec: Long = 0L,
    val isRealTime: Boolean = false,
    val delayMinutes: Int? = null,
    val boardingStop: TransitStop? = null,
    val alightingStop: TransitStop? = null,
    val intermediateStops: List<TransitStop> = emptyList(),
    val polyline: List<LatLng> = emptyList(),
    val tripId: String? = null,
    val elevations: List<Double> = emptyList(),
)

data class TransitItinerary(
    val id: String,
    val source: String,
    val durationSeconds: Int,
    val distanceMeters: Int,
    val transfers: Int,
    val startEpochSec: Long,
    val endEpochSec: Long,
    val fareText: String? = null,
    val frequencyText: String? = null,
    val isRealTime: Boolean = false,
    val legs: List<TransitLeg>,
)

data class TransitPlaybackState(
    val routeSummary: String = "",
    val source: String = "",
    val currentLegIndex: Int = 0,
    val totalLegs: Int = 0,
    val currentLegMode: TransitLegMode = TransitLegMode.WALK,
    val currentLine: String? = null,
    val currentHeadsign: String? = null,
    val nextStopName: String? = null,
    val isDwellingAtStop: Boolean = false,
    val isRealTime: Boolean = false,
    val speedMultiplier: Float = 1f,
    val timingMode: TransitTimingMode = TransitTimingMode.WAIT_FOR_SCHEDULE,
    val isHoldingAtOrigin: Boolean = false,
    val isWaitingForDeparture: Boolean = false,
    val isAwaitingBoardTap: Boolean = false,
    val leaveOriginEpochSec: Long? = null,
    val scheduledDepartureEpochSec: Long? = null,
    val waitRemainingSeconds: Long = 0L,
    val delayMinutes: Int? = null,
    val stairPhase: StairPhase = StairPhase.NONE,
    val currentAltitudeMeters: Double = 350.0,
    val verticalOffsetMeters: Double = 0.0,
)

data class NearbyTransitStop(
    val stopId: String,
    val name: String,
    val code: String? = null,
    val location: LatLng,
    val distanceMeters: Int = 0,
    val modes: List<TransitLegMode> = emptyList(),
)

data class NearbyDeparture(
    val routeShortName: String,
    val headsign: String,
    val departureEpochSec: Long,
    val isRealTime: Boolean,
    val delayMinutes: Int = 0,
    val tripId: String? = null,
)

data class LiveTransitVehicle(
    val tripId: String,
    val routeShortName: String,
    val mode: TransitLegMode,
    val fromStopName: String,
    val toStopName: String,
    val currentPosition: LatLng,
    val bearing: Float,
    val colorHex: String? = null,
    val departureEpochSec: Long,
    val arrivalEpochSec: Long,
)
