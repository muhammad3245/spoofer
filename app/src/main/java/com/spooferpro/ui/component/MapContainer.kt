package com.spooferpro.ui.component

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.spooferpro.BuildConfig
import com.spooferpro.R
import com.spooferpro.location.SpoofLocationSource
import com.spooferpro.model.LiveTransitVehicle
import com.spooferpro.model.TransitItinerary
import com.spooferpro.model.TransitLegMode
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import android.graphics.Color as AndroidColor
import org.osmdroid.views.overlay.Marker as OsmMarker
import org.osmdroid.views.overlay.Polygon as OsmPolygon
import org.osmdroid.views.overlay.Polyline as OsmPolyline

@Composable
fun SpooferMapView(
    modifier: Modifier = Modifier,
    isDarkMap: Boolean,
    fineLocationGranted: Boolean,
    isSpoofing: Boolean,
    spoofLocationSource: SpoofLocationSource,
    originLatLng: LatLng?,
    targetLatLng: LatLng?,
    currentSpoofedLocation: LatLng?,
    routePreview: List<LatLng>,
    selectedTransitItinerary: TransitItinerary?,
    liveVehicles: List<LiveTransitVehicle> = emptyList(),
    cameraTarget: LatLng?,
    cameraZoom: Float,
    cameraNonce: Int,
    pulseRadius: Float,
    primaryColor: Color,
    onMapClick: (LatLng) -> Unit,
    onTargetDragged: (LatLng) -> Unit,
) {
    if (BuildConfig.MAPS_API_KEY.isNotBlank()) {
        GoogleMapContainer(
            modifier = modifier,
            isDarkMap = isDarkMap,
            fineLocationGranted = fineLocationGranted,
            isSpoofing = isSpoofing,
            spoofLocationSource = spoofLocationSource,
            originLatLng = originLatLng,
            targetLatLng = targetLatLng,
            currentSpoofedLocation = currentSpoofedLocation,
            routePreview = routePreview,
            selectedTransitItinerary = selectedTransitItinerary,
            liveVehicles = liveVehicles,
            cameraTarget = cameraTarget,
            cameraZoom = cameraZoom,
            cameraNonce = cameraNonce,
            pulseRadius = pulseRadius,
            primaryColor = primaryColor,
            onMapClick = onMapClick,
        )
    } else {
        OsmMapContainer(
            modifier = modifier,
            isDarkMap = isDarkMap,
            originLatLng = originLatLng,
            targetLatLng = targetLatLng,
            currentSpoofedLocation = currentSpoofedLocation,
            routePreview = routePreview,
            selectedTransitItinerary = selectedTransitItinerary,
            liveVehicles = liveVehicles,
            cameraTarget = cameraTarget,
            cameraZoom = cameraZoom,
            cameraNonce = cameraNonce,
            pulseRadius = pulseRadius,
            primaryColor = primaryColor,
            onMapClick = onMapClick,
            onTargetDragged = onTargetDragged,
        )
    }
}

@Composable
private fun GoogleMapContainer(
    modifier: Modifier,
    isDarkMap: Boolean,
    fineLocationGranted: Boolean,
    isSpoofing: Boolean,
    spoofLocationSource: SpoofLocationSource,
    originLatLng: LatLng?,
    targetLatLng: LatLng?,
    currentSpoofedLocation: LatLng?,
    routePreview: List<LatLng>,
    selectedTransitItinerary: TransitItinerary?,
    liveVehicles: List<LiveTransitVehicle> = emptyList(),
    cameraTarget: LatLng?,
    cameraZoom: Float,
    cameraNonce: Int,
    pulseRadius: Float,
    primaryColor: Color,
    onMapClick: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    val cameraState = rememberCameraPositionState()
    val originMarkerState = rememberMarkerState()
    val targetMarkerState = rememberMarkerState()

    LaunchedEffect(originLatLng) {
        originLatLng?.let { originMarkerState.position = it }
    }
    LaunchedEffect(targetLatLng) {
        targetLatLng?.let { targetMarkerState.position = it }
    }
    LaunchedEffect(cameraTarget, cameraNonce) {
        cameraTarget?.let {
            cameraState.animate(CameraUpdateFactory.newLatLngZoom(it, cameraZoom))
        }
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraState,
        locationSource = spoofLocationSource,
        properties =
            MapProperties(
                isMyLocationEnabled = fineLocationGranted,
                mapStyleOptions =
                    if (isDarkMap) {
                        runCatching {
                            MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark)
                        }.getOrNull()
                    } else {
                        null
                    },
            ),
        uiSettings =
            MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false,
                mapToolbarEnabled = false,
            ),
        onMapClick = onMapClick,
    ) {
        originLatLng?.let {
            Marker(
                state = originMarkerState,
                title = "Origin",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
            )
        }
        targetLatLng?.let {
            Marker(
                state = targetMarkerState,
                title = "Destination",
                draggable = true,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
            )
        }

        if (selectedTransitItinerary != null) {
            selectedTransitItinerary.legs.forEach { leg ->
                if (leg.polyline.size >= 2) {
                    val legColor = parseLegColor(leg.mode, leg.colorHex, primaryColor)
                    Polyline(
                        points = leg.polyline,
                        color = legColor,
                        width = if (leg.mode == TransitLegMode.WALK) 8f else 12f,
                    )
                }
                leg.boardingStop?.let { stop ->
                    key("board_${leg.lineShortName}_${stop.stopId}_${stop.location.latitude}_${stop.location.longitude}") {
                        Marker(
                            state = rememberMarkerState(position = stop.location),
                            title = "Board ${leg.lineShortName ?: leg.mode.label}: ${stop.name}",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                        )
                    }
                }
            }
        } else if (routePreview.isNotEmpty()) {
            Polyline(
                points = routePreview,
                color = primaryColor,
                width = 10f,
            )
        }

        liveVehicles.forEach { v ->
            key(v.tripId) {
                Marker(
                    state = rememberMarkerState(key = v.tripId, position = v.currentPosition),
                    title = "${v.mode.label} ${v.routeShortName}",
                    snippet = "${v.fromStopName} -> ${v.toStopName}",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN),
                )
            }
        }

        currentSpoofedLocation?.let { loc ->
            Circle(
                center = loc,
                radius = pulseRadius.toDouble(),
                fillColor = primaryColor.copy(alpha = 0.22f),
                strokeColor = primaryColor,
                strokeWidth = 3f,
            )
        }
    }
}

@Composable
private fun OsmMapContainer(
    modifier: Modifier,
    isDarkMap: Boolean,
    originLatLng: LatLng?,
    targetLatLng: LatLng?,
    currentSpoofedLocation: LatLng?,
    routePreview: List<LatLng>,
    selectedTransitItinerary: TransitItinerary?,
    liveVehicles: List<LiveTransitVehicle> = emptyList(),
    cameraTarget: LatLng?,
    cameraZoom: Float,
    cameraNonce: Int,
    pulseRadius: Float,
    primaryColor: Color,
    onMapClick: (LatLng) -> Unit,
    onTargetDragged: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var latestOnMapClick by remember { mutableStateOf(onMapClick) }
    var latestOnTargetDragged by remember { mutableStateOf(onTargetDragged) }
    latestOnMapClick = onMapClick
    latestOnTargetDragged = onTargetDragged

    remember {
        Configuration.getInstance().userAgentValue = "SpooferProAndroid/1.2 (com.spooferpro)"
        true
    }

    val darkTileFilter =
        remember {
            // Invert + hue-preserving slate tone for dark theme OSM tiles
            val matrix =
                ColorMatrix(
                    floatArrayOf(
                        -0.9f, 0f, 0f, 0f, 240f,
                        0f, -0.9f, 0f, 0f, 240f,
                        0f, 0f, -0.85f, 0f, 245f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            ColorMatrixColorFilter(matrix)
        }

    val mapEventsOverlay =
        remember {
            MapEventsOverlay(
                object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                        p?.let { latestOnMapClick(LatLng(it.latitude, it.longitude)) }
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint?): Boolean = false
                },
            )
        }

    val mapView =
        remember {
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(2.5)
                controller.setCenter(GeoPoint(20.0, 0.0))
                overlays.add(mapEventsOverlay)
            }
        }

    val routeAndMarkerOverlays = remember { mutableListOf<org.osmdroid.views.overlay.Overlay>() }
    val pulseOverlay = remember { OsmPolygon(mapView) }
    val spoofMarker =
        remember {
            OsmMarker(mapView).apply {
                title = "Spoofed Location"
                setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
            }
        }
    var lastSpoofColorArgb by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_DESTROY -> mapView.onDetach()
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isDarkMap) {
        mapView.overlayManager.tilesOverlay.setColorFilter(if (isDarkMap) darkTileFilter else null)
        mapView.invalidate()
    }

    LaunchedEffect(cameraTarget, cameraNonce) {
        cameraTarget?.let { target ->
            mapView.controller.animateTo(GeoPoint(target.latitude, target.longitude), cameraZoom.toDouble(), 450L)
        }
    }

    LaunchedEffect(
        originLatLng,
        targetLatLng,
        routePreview,
        selectedTransitItinerary,
        liveVehicles,
        primaryColor,
    ) {
        mapView.overlays.removeAll(routeAndMarkerOverlays.toSet())
        routeAndMarkerOverlays.clear()

        if (selectedTransitItinerary != null) {
            selectedTransitItinerary.legs.forEach { leg ->
                if (leg.polyline.size >= 2) {
                    val legColor = parseLegColor(leg.mode, leg.colorHex, primaryColor).toArgb()
                    val line =
                        OsmPolyline(mapView).apply {
                            setPoints(leg.polyline.map { GeoPoint(it.latitude, it.longitude) })
                            outlinePaint.color = legColor
                            outlinePaint.strokeWidth = if (leg.mode == TransitLegMode.WALK) 9f else 14f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                        }
                    routeAndMarkerOverlays.add(line)
                }
                leg.boardingStop?.let { stop ->
                    routeAndMarkerOverlays.add(
                        OsmMarker(mapView).apply {
                            position = GeoPoint(stop.location.latitude, stop.location.longitude)
                            title = "Board ${leg.lineShortName ?: leg.mode.label}: ${stop.name}"
                            setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                            icon = createDotDrawable(AndroidColor.parseColor("#38BDF8"), 22)
                        },
                    )
                }
            }
        } else if (routePreview.size >= 2) {
            val line =
                OsmPolyline(mapView).apply {
                    setPoints(routePreview.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = primaryColor.toArgb()
                    outlinePaint.strokeWidth = 12f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
            routeAndMarkerOverlays.add(line)
        }

        originLatLng?.let { orig ->
            routeAndMarkerOverlays.add(
                OsmMarker(mapView).apply {
                    position = GeoPoint(orig.latitude, orig.longitude)
                    title = "Origin"
                    setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                    icon = createDotDrawable(AndroidColor.parseColor("#22C55E"), 28)
                },
            )
        }

        targetLatLng?.let { dest ->
            routeAndMarkerOverlays.add(
                OsmMarker(mapView).apply {
                    position = GeoPoint(dest.latitude, dest.longitude)
                    title = "Destination"
                    isDraggable = true
                    setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                    icon = createDotDrawable(AndroidColor.parseColor("#EF4444"), 32)
                    setOnMarkerDragListener(
                        object : OsmMarker.OnMarkerDragListener {
                            override fun onMarkerDrag(marker: OsmMarker?) = Unit

                            override fun onMarkerDragStart(marker: OsmMarker?) = Unit

                            override fun onMarkerDragEnd(marker: OsmMarker?) {
                                marker?.position?.let {
                                    latestOnTargetDragged(LatLng(it.latitude, it.longitude))
                                }
                            }
                        },
                    )
                },
            )
        }

        liveVehicles.forEach { v ->
            routeAndMarkerOverlays.add(
                OsmMarker(mapView).apply {
                    position = GeoPoint(v.currentPosition.latitude, v.currentPosition.longitude)
                    title = "${v.mode.label} ${v.routeShortName}: ${v.fromStopName} -> ${v.toStopName}"
                    setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                    val hex =
                        v.colorHex?.let {
                            val normalized = if (it.startsWith("#")) it else "#$it"
                            runCatching { AndroidColor.parseColor(normalized) }.getOrNull()
                        } ?: AndroidColor.parseColor("#0EA5E9")
                    icon = createDotDrawable(hex, 24)
                },
            )
        }

        // Insert routes/markers right after mapEventsOverlay so spoof marker stays on top
        val insertIdx = if (mapView.overlays.isNotEmpty()) 1 else 0
        mapView.overlays.addAll(insertIdx, routeAndMarkerOverlays)
        mapView.invalidate()
    }

    LaunchedEffect(currentSpoofedLocation, pulseRadius, primaryColor) {
        val spoof = currentSpoofedLocation
        if (spoof == null) {
            mapView.overlays.remove(pulseOverlay)
            mapView.overlays.remove(spoofMarker)
        } else {
            val center = GeoPoint(spoof.latitude, spoof.longitude)
            val colorArgb = primaryColor.toArgb()
            pulseOverlay.points = OsmPolygon.pointsAsCircle(center, pulseRadius.toDouble().coerceAtLeast(15.0))
            pulseOverlay.fillPaint.color = primaryColor.copy(alpha = 0.22f).toArgb()
            pulseOverlay.outlinePaint.color = colorArgb
            pulseOverlay.outlinePaint.strokeWidth = 4f
            spoofMarker.position = center
            if (lastSpoofColorArgb != colorArgb) {
                spoofMarker.icon = createDotDrawable(colorArgb, 30)
                lastSpoofColorArgb = colorArgb
            }
            if (pulseOverlay !in mapView.overlays) {
                mapView.overlays.add(pulseOverlay)
            }
            if (spoofMarker !in mapView.overlays) {
                mapView.overlays.add(spoofMarker)
            }
        }
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
    )
}

private fun createDotDrawable(
    fillColor: Int,
    sizePx: Int,
): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fillColor)
        setStroke(4, AndroidColor.WHITE)
        setSize(sizePx, sizePx)
    }
}

private fun parseLegColor(
    mode: TransitLegMode,
    colorHex: String?,
    fallback: Color,
): Color {
    if (mode == TransitLegMode.WALK) {
        return Color(0xFF60A5FA)
    }
    if (!colorHex.isNullOrBlank()) {
        val normalized = if (colorHex.startsWith("#")) colorHex else "#$colorHex"
        runCatching {
            return Color(AndroidColor.parseColor(normalized))
        }
    }
    return when (mode) {
        TransitLegMode.TRAM -> Color(0xFFEF4444)
        TransitLegMode.SUBWAY -> Color(0xFFF59E0B)
        TransitLegMode.RAIL -> Color(0xFF10B981)
        TransitLegMode.FERRY -> Color(0xFF06B6D4)
        else -> fallback
    }
}
