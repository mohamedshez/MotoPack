package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DecryptedRiderState
import com.example.data.model.RidePack
import com.example.data.remote.ComputedMotoRoute
import com.example.data.remote.MotoRouteAndWeatherRepository
import com.example.location.LiveGpsFix
import com.example.ui.theme.HudThemeMode
import com.example.ui.theme.TelemetryMonoFontFamily
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.TileProvider
import com.google.maps.android.PolyUtil
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.TileOverlay
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import java.util.Locale

internal const val AUTO_NIGHT_RED_HUD_MAP_STYLE = """
[
  {"elementType":"geometry","stylers":[{"color":"#000000"}]},
  {"elementType":"labels.text.fill","stylers":[{"color":"#991b1b"}]},
  {"elementType":"labels.text.stroke","stylers":[{"color":"#000000"}]},
  {"featureType":"road","elementType":"geometry","stylers":[{"color":"#1c0505"}]},
  {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#330a0a"}]},
  {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#3f0d0d"}]},
  {"featureType":"road.highway","elementType":"geometry.stroke","stylers":[{"color":"#5c1414"}]},
  {"featureType":"water","elementType":"geometry","stylers":[{"color":"#080202"}]},
  {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#0c0404"}]}
]
"""

data class HudCameraSpec(
    val target: LatLng,
    val zoom: Float,
    val tilt: Float,
    val bearing: Float
)

object RiderHudMapCameraHelper {
    const val CHASE_3D_ZOOM = 17.5f
    const val CHASE_3D_TILT = 58f
    const val FLAT_2D_ZOOM = 15.2f

    fun normalizeHeading(headingDeg: Float): Float {
        if (!headingDeg.isFinite()) return 0f
        val mod = headingDeg % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    fun computeCameraSpec(fix: LiveGpsFix, is3dChaseMode: Boolean): HudCameraSpec {
        val bearing = if (is3dChaseMode) normalizeHeading(fix.headingDeg) else 0f
        return HudCameraSpec(
            target = LatLng(fix.lat, fix.lng),
            zoom = if (is3dChaseMode) CHASE_3D_ZOOM else FLAT_2D_ZOOM,
            tilt = if (is3dChaseMode) CHASE_3D_TILT else 0f,
            bearing = bearing
        )
    }

    fun resolveHudMapStyleJson(
        hudThemeMode: HudThemeMode,
        isNightSurface: Boolean,
        isAmbientLowLight: Boolean
    ): String? {
        return when {
            hudThemeMode == HudThemeMode.AUTO_NIGHT && isAmbientLowLight -> AUTO_NIGHT_RED_HUD_MAP_STYLE
            isNightSurface -> NIGHT_HUD_MAP_STYLE
            else -> null
        }
    }

    fun resolveHudRoutePolyline(
        plannedRoute: ComputedMotoRoute?,
        activePackPolyline: String?
    ): List<LatLng> {
        return when {
            plannedRoute != null && plannedRoute.points.isNotEmpty() -> plannedRoute.points
            !activePackPolyline.isNullOrBlank() -> {
                runCatching { PolyUtil.decode(activePackPolyline) }.getOrDefault(emptyList())
            }
            else -> emptyList()
        }
    }
}

@Composable
fun RiderHud3dNavigationMap(
    myGpsFix: LiveGpsFix,
    currentUserId: String,
    riders: List<DecryptedRiderState>,
    plannedRoute: ComputedMotoRoute?,
    activePack: RidePack?,
    hudThemeMode: HudThemeMode,
    isNightHud: Boolean,
    isAmbientLowLight: Boolean,
    isEffectiveOffline: Boolean,
    offlineTileProvider: TileProvider?,
    modifier: Modifier = Modifier,
    is3dChaseMode: Boolean = true,
    isCameraFollowing: Boolean = true,
    showEmbeddedOverlayControls: Boolean = false,
    onToggle3dChaseMode: () -> Unit = {},
    onManualCameraPanGesture: () -> Unit = {},
    onRecenterCamera: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    var isMapLoaded by remember { mutableStateOf(false) }

    val isAutoNightRed = hudThemeMode == HudThemeMode.AUTO_NIGHT && isAmbientLowLight
    val normalizedHeading = remember(myGpsFix.headingDeg) {
        RiderHudMapCameraHelper.normalizeHeading(myGpsFix.headingDeg)
    }
    val cardinal = remember(normalizedHeading) {
        MotoRouteAndWeatherRepository.compassCardinal(normalizedHeading.toDouble())
    }

    val routePoints = remember(plannedRoute, activePack?.activeRoutePolyline) {
        RiderHudMapCameraHelper.resolveHudRoutePolyline(plannedRoute, activePack?.activeRoutePolyline)
    }

    val mapStyleJson = remember(hudThemeMode, isNightHud, isAmbientLowLight) {
        RiderHudMapCameraHelper.resolveHudMapStyleJson(
            hudThemeMode = hudThemeMode,
            isNightSurface = isNightHud,
            isAmbientLowLight = isAmbientLowLight
        )
    }

    val mapProperties = remember(mapStyleJson, isEffectiveOffline, isNightHud, isAutoNightRed) {
        MapProperties(
            isTrafficEnabled = !isEffectiveOffline,
            isMyLocationEnabled = false,
            isBuildingEnabled = true,
            isIndoorEnabled = false,
            mapType = if (isAutoNightRed || isNightHud) MapType.NORMAL else MapType.TERRAIN,
            mapStyleOptions = mapStyleJson?.let { MapStyleOptions(it) }
        )
    }

    val cameraPositionState = rememberCameraPositionState {
        val initialSpec = RiderHudMapCameraHelper.computeCameraSpec(myGpsFix, is3dChaseMode = is3dChaseMode)
        position = CameraPosition.Builder()
            .target(initialSpec.target)
            .zoom(initialSpec.zoom)
            .tilt(initialSpec.tilt)
            .bearing(initialSpec.bearing)
            .build()
    }

    // Pause camera auto-follow if the rider pans or tilts the map manually
    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            onManualCameraPanGesture()
        }
    }

    // Smoothly track current GPS fix, bearing, and 3D perspective once map is ready
    LaunchedEffect(
        isMapLoaded,
        myGpsFix.lat,
        myGpsFix.lng,
        normalizedHeading,
        is3dChaseMode,
        isCameraFollowing
    ) {
        if (!isMapLoaded || !isCameraFollowing) return@LaunchedEffect
        val spec = RiderHudMapCameraHelper.computeCameraSpec(myGpsFix, is3dChaseMode)
        val camPos = CameraPosition.Builder()
            .target(spec.target)
            .zoom(spec.zoom)
            .tilt(spec.tilt)
            .bearing(spec.bearing)
            .build()
        runCatching {
            cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(camPos), 650)
        }
    }

    val motoPos = LatLng(myGpsFix.lat, myGpsFix.lng)
    val motoMarkerState = rememberUpdatedMarkerState(position = motoPos)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("hud_3d_map_container")
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = MapUiSettings(
                tiltGesturesEnabled = true,
                rotationGesturesEnabled = true,
                scrollGesturesEnabled = true,
                zoomGesturesEnabled = true,
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false,
                compassEnabled = false,
                mapToolbarEnabled = false
            ),
            onMapLoaded = { isMapLoaded = true }
        ) {
            if (offlineTileProvider != null) {
                TileOverlay(
                    tileProvider = offlineTileProvider,
                    fadeIn = true,
                    zIndex = -1f
                )
            }

            if (routePoints.size >= 2) {
                val casingColor = when {
                    isAutoNightRed -> Color(0xFF450A0A)
                    isNightHud -> Color(0xFF0A2E36)
                    else -> Color(0xFF0F294A)
                }
                val routeColor = when {
                    isAutoNightRed -> Color(0xFFFF4D4D)
                    isNightHud -> Color(0xFF2EE59D)
                    else -> Color(0xFF1D4ED8)
                }
                Polyline(
                    points = routePoints,
                    color = casingColor,
                    width = 18f
                )
                Polyline(
                    points = routePoints,
                    color = routeColor,
                    width = 11f
                )
            }

            // Fuel stops along route
            plannedRoute?.fuelStations.orEmpty().forEach { station ->
                key("hud_fuel_${station.id}") {
                    val fuelState = rememberUpdatedMarkerState(position = LatLng(station.lat, station.lng))
                    MarkerComposable(
                        keys = arrayOf<Any>(station.id, isAutoNightRed),
                        state = fuelState,
                        title = station.name
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isAutoNightRed) scheme.primary else Color(0xFFFFB300),
                            border = BorderStroke(1.5.dp, scheme.background)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalGasStation,
                                contentDescription = station.name,
                                tint = scheme.onPrimary,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                }
            }

            // Other convoy riders
            riders.filter { it.userId != currentUserId }.forEach { rider ->
                key("hud_pack_rider_${rider.userId}") {
                    val riderState = rememberUpdatedMarkerState(position = LatLng(rider.lat, rider.lng))
                    MarkerComposable(
                        keys = arrayOf<Any>(rider.userId, rider.isOnline, isAutoNightRed),
                        state = riderState,
                        title = rider.displayName
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.secondary,
                            border = BorderStroke(1.5.dp, scheme.background),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = rider.displayName.take(1).uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Live Moving Motorcycle Icon + Directional Heading Arrow (flat on 3D tarmac)
            key("hud_my_motorcycle") {
                MarkerComposable(
                    keys = arrayOf<Any>(isAutoNightRed, isNightHud, normalizedHeading.toInt()),
                    state = motoMarkerState,
                    anchor = Offset(0.5f, 0.5f),
                    rotation = normalizedHeading,
                    flat = true,
                    zIndex = 5f,
                    title = "You (${myGpsFix.speedKmh.toInt()} km/h)"
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Heading $cardinal",
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Surface(
                            shape = CircleShape,
                            color = scheme.primary,
                            border = BorderStroke(2.5.dp, scheme.background),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.dp, scheme.onPrimary.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.TwoWheeler,
                                    contentDescription = "Your motorcycle live GPS marker",
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showEmbeddedOverlayControls) {
            RiderHudMapOverlayControls(
                myGpsFix = myGpsFix,
                is3dChaseMode = is3dChaseMode,
                isCameraFollowing = isCameraFollowing,
                onToggle3dChaseMode = onToggle3dChaseMode,
                onRecenterCamera = onRecenterCamera,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun RiderHudMapOverlayControls(
    myGpsFix: LiveGpsFix,
    is3dChaseMode: Boolean,
    isCameraFollowing: Boolean,
    onToggle3dChaseMode: () -> Unit,
    onRecenterCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val normalizedHeading = remember(myGpsFix.headingDeg) {
        RiderHudMapCameraHelper.normalizeHeading(myGpsFix.headingDeg)
    }
    val cardinal = remember(normalizedHeading) {
        MotoRouteAndWeatherRepository.compassCardinal(normalizedHeading.toDouble())
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Top-left 3D Perspective & GPS Compass Status Pill
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = scheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .semantics(mergeDescendants = true) {}
                .testTag("hud_map_mode_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.TwoWheeler,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (is3dChaseMode) {
                        "3D CHASE • $cardinal ${normalizedHeading.toInt()}°"
                    } else {
                        "2D NORTH-UP • $cardinal ${normalizedHeading.toInt()}°"
                    },
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Top-right 3D / 2D Camera Mode Toggle & Follow Re-center Pill
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggle3dChaseMode,
                shape = RoundedCornerShape(14.dp),
                color = scheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.5.dp, scheme.primary),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("hud_map_3d_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (is3dChaseMode) Icons.Default.ViewInAr else Icons.Default.Map,
                        contentDescription = if (is3dChaseMode) "Switch to 2D North-Up map" else "Switch to 3D chase view",
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (is3dChaseMode) "3D" else "2D",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.primary
                    )
                }
            }

            if (!isCameraFollowing) {
                Surface(
                    onClick = onRecenterCamera,
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primary,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("hud_map_recenter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Recenter map on moving motorcycle",
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Follow",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = scheme.onPrimary
                        )
                    }
                }
            }
        }

        // Bottom-left Live GPS Coordinate Lock Pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = scheme.surface.copy(alpha = 0.84f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = String.format(Locale.US, "GPS %.4f, %.4f", myGpsFix.lat, myGpsFix.lng),
                fontFamily = TelemetryMonoFontFamily,
                fontSize = 10.sp,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
