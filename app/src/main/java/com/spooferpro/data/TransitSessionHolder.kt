package com.spooferpro.data

import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.repository.RoutineStop
import com.spooferpro.model.TransitItinerary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransitSessionHolder
    @Inject
    constructor() {
        @Volatile
        var pendingItinerary: TransitItinerary? = null

        @Volatile
        var pendingAddressLabel: String? = null

        @Volatile
        var pendingCustomPolyline: List<LatLng>? = null

        @Volatile
        var pendingRoutineStops: List<RoutineStop>? = null

        private val _pendingSharedLocation = MutableStateFlow<LatLng?>(null)
        val pendingSharedLocation: StateFlow<LatLng?> = _pendingSharedLocation.asStateFlow()

        private val _changeDestinationRequested = MutableStateFlow(false)
        val changeDestinationRequested: StateFlow<Boolean> = _changeDestinationRequested.asStateFlow()

        fun postSharedLocation(latLng: LatLng) {
            _pendingSharedLocation.value = latLng
        }

        fun consumeSharedLocation() {
            _pendingSharedLocation.value = null
        }

        fun requestChangeDestination() {
            _changeDestinationRequested.value = true
        }

        fun consumeChangeDestinationRequest() {
            _changeDestinationRequested.value = false
        }
    }
