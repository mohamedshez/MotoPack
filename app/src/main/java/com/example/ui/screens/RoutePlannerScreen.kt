package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ScenicRoutePreferences
import com.example.ai.ScenicRouteUiState
import com.example.data.local.MapAreaDownloadProgress
import com.example.data.local.OfflineMapAreaEntity
import com.example.data.local.OfflineRouteEntity
import com.example.data.remote.ComputedMotoRoute
import com.example.data.remote.PlaceSearchSuggestion
import com.example.location.LiveGpsFix
import com.example.util.RiderUnits
import com.example.util.SpeedUnit
import com.example.util.UnitFormatter
import com.example.weather.ProactiveRouteWeatherAlert
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.TileProvider
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.TileOverlay
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RoutePlannerScreen(
    myGpsFix: LiveGpsFix,
    plannedRoute: ComputedMotoRoute?,
    isPlanning: Boolean,
    savedOfflineRoutes: List<OfflineRouteEntity>,
    offlineMapAreas: List<OfflineMapAreaEntity> = emptyList(),
    activeOfflineArea: OfflineMapAreaEntity? = null,
    mapDownloadProgress: MapAreaDownloadProgress = MapAreaDownloadProgress(),
    offlineTileProvider: TileProvider? = null,
    isEffectiveOffline: Boolean,
    isP2pMeshActive: Boolean = false,
    isMeshVpnActive: Boolean = false,
    meshVirtualIp: String = "",
    onPlanRoute: (routeName: String, destinationLabel: String, destLatLng: LatLng?) -> Unit,
    onSaveRouteOffline: () -> Unit,
    onLoadOfflineRoute: (OfflineRouteEntity) -> Unit,
    onBroadcastWeatherAlert: (String) -> Unit,
    onDownloadRouteMapArea: () -> Unit = {},
    onDownloadRadiusMapArea: (String, Double) -> Unit = { _, _ -> },
    onDownloadArea: (title: String, center: LatLng, radiusKm: Double, useActiveRoute: Boolean) -> Unit = { _, _, _, _ -> },
    onSelectOfflineMapArea: (OfflineMapAreaEntity?) -> Unit = {},
    onDeleteOfflineMapArea: (OfflineMapAreaEntity) -> Unit = {},
    onOpenOfflineMaps: () -> Unit = {},
    onOpenRiderHud: () -> Unit = {},
    scenicPreferences: ScenicRoutePreferences = ScenicRoutePreferences(),
    scenicRouteState: ScenicRouteUiState = ScenicRouteUiState.Idle,
    onUpdateScenicPreferences: (ScenicRoutePreferences) -> Unit = {},
    onSuggestScenicRoutes: () -> Unit = {},
    onCancelScenicRoutes: () -> Unit = {},
    proactiveWeatherPushEnabled: Boolean = true,
    isScanningRouteWeather: Boolean = false,
    proactiveWeatherAlert: ProactiveRouteWeatherAlert? = null,
    onToggleProactiveWeatherPush: (Boolean) -> Unit = {},
    onScanRouteWeatherNow: () -> Unit = {},
    onApplyWeatherSuggestedStop: (ProactiveRouteWeatherAlert) -> Unit = {},
    onApplyWeatherSuggestedDetour: (ProactiveRouteWeatherAlert) -> Unit = {},
    onDismissProactiveWeatherAlert: () -> Unit = {},
    hasLocationPermission: Boolean = false,
    hasRealGpsFix: Boolean = false,
    recentRouteSearches: List<String> = emptyList(),
    onSuggestRoutes: suspend (String) -> List<PlaceSearchSuggestion> = { emptyList() },
    onPlanRouteWithOrigin: ((originLabel: String, originLatLng: LatLng?, routeName: String, destinationLabel: String, destLatLng: LatLng?) -> Unit)? = null,
    onOpenQuickSettings: (() -> Unit)? = null,
    onOpenAiCopilot: (() -> Unit)? = null,
    units: RiderUnits = RiderUnits()
) {
    var originInput by rememberSaveable { mutableStateOf("Your Location") }
    var selectedOriginLatLng by remember { mutableStateOf<LatLng?>(null) }
    var destinationInput by rememberSaveable { mutableStateOf("Snake Pass Summit, Peak District") }
    var selectedDestinationLatLng by remember { mutableStateOf<LatLng?>(null) }
    var focusedField by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<PlaceSearchSuggestion>>(emptyList()) }
    var isSearchingSuggestions by remember { mutableStateOf(false) }

    var selectedSectionTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Plan, 1 = AI Scenic, 2 = Weather
    var selectedRouteDetailTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Elevation, 1 = Fuel, 2 = Weather
    val scope = rememberCoroutineScope()
    val isDarkHud = MaterialTheme.colorScheme.background.luminance() < 0.3f

    val presets = remember {
        listOf(
            Triple("Snake Pass Twisties", "Snake Pass, Peak District", LatLng(53.4339, -1.8732)),
            Triple("Cat & Fiddle Run", "Cat and Fiddle, Buxton", LatLng(53.2435, -1.9964)),
            Triple("Matlock Bath Loop", "Matlock Bath, Derbyshire", LatLng(53.1225, -1.5594))
        )
    }

    fun triggerPlan(
        routeName: String = destinationInput.ifBlank { originInput },
        destLabel: String = destinationInput,
        destCoords: LatLng? = selectedDestinationLatLng
    ) {
        if (destLabel.isBlank()) return
        focusedField = null
        if (onPlanRouteWithOrigin != null) {
            onPlanRouteWithOrigin(
                originInput.ifBlank { "Your Location" },
                selectedOriginLatLng,
                routeName,
                destLabel,
                destCoords
            )
        } else {
            onPlanRoute(routeName, destLabel, destCoords)
        }
    }

    LaunchedEffect(focusedField, originInput, destinationInput, recentRouteSearches, savedOfflineRoutes) {
        val field = focusedField
        if (field == null) {
            suggestions = emptyList()
            isSearchingSuggestions = false
            return@LaunchedEffect
        }
        val query = (if (field == "origin") originInput else destinationInput).trim()
        isSearchingSuggestions = true
        delay(180)
        val remote = runCatching { onSuggestRoutes(query) }.getOrDefault(emptyList())
        val fallback = buildList {
            if (field == "origin" && (query.isBlank() || "your location".contains(query.lowercase()))) {
                add(
                    PlaceSearchSuggestion(
                        name = "Your Location",
                        subtitle = "Live rider GPS fix",
                        lat = myGpsFix.lat,
                        lng = myGpsFix.lng,
                        sourceTag = "GPS"
                    )
                )
            }
            recentRouteSearches
                .filter { query.isBlank() || it.contains(query, ignoreCase = true) }
                .take(3)
                .forEach { recent ->
                    add(
                        PlaceSearchSuggestion(
                            name = recent,
                            subtitle = "Recent search",
                            lat = myGpsFix.lat,
                            lng = myGpsFix.lng,
                            sourceTag = "Recent"
                        )
                    )
                }
            savedOfflineRoutes
                .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || it.destinationLabel.contains(query, ignoreCase = true) }
                .take(3)
                .forEach { saved ->
                    add(
                        PlaceSearchSuggestion(
                            name = saved.destinationLabel.ifBlank { saved.name },
                            subtitle = "${saved.originLabel} -> ${saved.name}",
                            lat = myGpsFix.lat,
                            lng = myGpsFix.lng,
                            sourceTag = "Past Route"
                        )
                    )
                }
            presets
                .filter { (name, label, _) ->
                    query.isBlank() || name.contains(query, ignoreCase = true) || label.contains(query, ignoreCase = true)
                }
                .forEach { (name, label, coords) ->
                    add(
                        PlaceSearchSuggestion(
                            name = label,
                            subtitle = name,
                            lat = coords.latitude,
                            lng = coords.longitude,
                            isCuratedPass = true,
                            sourceTag = "Pass"
                        )
                    )
                }
        }
        val merged = (remote + fallback).distinctBy { it.name.trim().lowercase() }.take(6)
        suggestions = merged
        isSearchingSuggestions = false
    }

    var isMapLoaded by remember { mutableStateOf(false) }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(myGpsFix.lat, myGpsFix.lng), 10.5f)
    }

    LaunchedEffect(isMapLoaded, hasRealGpsFix) {
        if (isMapLoaded && hasRealGpsFix && plannedRoute == null) {
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(myGpsFix.lat, myGpsFix.lng), 12f)
                )
            }
        }
    }

    LaunchedEffect(isMapLoaded, plannedRoute?.points) {
        if (!isMapLoaded) return@LaunchedEffect
        val mid = plannedRoute?.points?.let { if (it.isNotEmpty()) it[it.size / 2] else null }
        if (mid != null) {
            runCatching {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(mid, 10.5f))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Compact Top Header + Offline Maps Shortcut + Settings + 3-Tab Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Routes",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenAiCopilot != null) {
                        IconButton(
                            onClick = onOpenAiCopilot,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("route_ai_copilot_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Ask Moto AI")
                        }
                    }
                    if (onOpenQuickSettings != null) {
                        IconButton(
                            onClick = onOpenQuickSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("route_quick_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Rider Units and Display Settings")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenOfflineMaps,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("route_open_offline_maps_button")
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Offline", maxLines = 1, softWrap = false)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    Triple(0, "Plan", "route_tab_plan"),
                    Triple(1, "AI Scenic", "route_tab_scenic"),
                    Triple(
                        2,
                        if (proactiveWeatherAlert != null) "Weather !" else "Weather",
                        "route_tab_weather"
                    )
                )
                tabs.forEach { (idx, label, tag) ->
                    SegmentedButton(
                        selected = selectedSectionTab == idx,
                        onClick = { selectedSectionTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(tag)
                    ) {
                        Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (selectedSectionTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Google Maps-Style Start + Destination Search & Live Suggestions
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = originInput,
                                            onValueChange = {
                                                originInput = it
                                                selectedOriginLatLng = null
                                                focusedField = "origin"
                                            },
                                            label = { Text("Starting point") },
                                            placeholder = { Text("Your Location") },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.MyLocation,
                                                    contentDescription = "Starting point",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                if (!originInput.equals("Your Location", ignoreCase = true)) {
                                                    IconButton(
                                                        onClick = {
                                                            originInput = "Your Location"
                                                            selectedOriginLatLng = null
                                                            focusedField = null
                                                        },
                                                        modifier = Modifier.testTag("route_use_my_location_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Clear,
                                                            contentDescription = "Reset to Your Location",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { if (it.isFocused) focusedField = "origin" }
                                                .testTag("route_origin_input")
                                        )

                                        OutlinedTextField(
                                            value = destinationInput,
                                            onValueChange = {
                                                destinationInput = it
                                                selectedDestinationLatLng = null
                                                focusedField = "destination"
                                            },
                                            label = { Text("Destination or Mountain Pass") },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Place,
                                                    contentDescription = "Destination",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                if (destinationInput.isNotBlank()) {
                                                    IconButton(
                                                        onClick = {
                                                            destinationInput = ""
                                                            selectedDestinationLatLng = null
                                                            focusedField = "destination"
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Clear,
                                                            contentDescription = "Clear destination",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { if (it.isFocused) focusedField = "destination" }
                                                .testTag("route_destination_input")
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val oldOrigin = originInput
                                            val oldOriginCoord = selectedOriginLatLng
                                            originInput = destinationInput.ifBlank { "Your Location" }
                                            selectedOriginLatLng = selectedDestinationLatLng
                                            destinationInput = oldOrigin
                                            selectedDestinationLatLng = oldOriginCoord
                                            focusedField = null
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("route_swap_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SwapVert,
                                            contentDescription = "Swap start and destination"
                                        )
                                    }
                                }

                                if (focusedField != null && (suggestions.isNotEmpty() || isSearchingSuggestions)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (isSearchingSuggestions && suggestions.isEmpty()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                Text(
                                                    text = "Finding matching places & recent routes...",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        suggestions.forEachIndexed { idx, item ->
                                            Surface(
                                                onClick = {
                                                    val coords = LatLng(item.lat, item.lng)
                                                    if (focusedField == "origin") {
                                                        originInput = item.name
                                                        selectedOriginLatLng = if (item.sourceTag == "GPS") null else coords
                                                        focusedField = null
                                                    } else {
                                                        destinationInput = item.name
                                                        selectedDestinationLatLng = coords
                                                        focusedField = null
                                                        triggerPlan(
                                                            routeName = item.name,
                                                            destLabel = item.name,
                                                            destCoords = coords
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("route_suggestion_$idx")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = when (item.sourceTag) {
                                                            "Recent", "Past Route", "Past Ride" -> Icons.Default.History
                                                            "GPS" -> Icons.Default.MyLocation
                                                            else -> Icons.Default.Place
                                                        },
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = item.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = item.subtitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (item.sourceTag.isNotBlank()) {
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                                        ) {
                                                            Text(
                                                                text = item.sourceTag,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.secondary,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { triggerPlan() },
                                        enabled = !isPlanning && !isEffectiveOffline && destinationInput.isNotBlank(),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("plan_route_button")
                                    ) {
                                        if (isPlanning) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Routing...", maxLines = 1, softWrap = false)
                                        } else {
                                            Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Plan Route", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    if (!originInput.equals("Your Location", ignoreCase = true)) {
                                        OutlinedButton(
                                            onClick = {
                                                originInput = "Your Location"
                                                selectedOriginLatLng = null
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("GPS", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(presets) { (name, label, coords) ->
                                FilterChip(
                                    selected = plannedRoute?.routeName == name,
                                    onClick = {
                                        destinationInput = label
                                        selectedDestinationLatLng = coords
                                        triggerPlan(name, label, coords)
                                    },
                                    enabled = !isPlanning,
                                    label = { Text(name, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }

                    // Clean Route Preview Map
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
                        ) {
                            GoogleMap(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)),
                                cameraPositionState = cameraPositionState,
                                properties = MapProperties(
                                    isMyLocationEnabled = hasLocationPermission,
                                    isTrafficEnabled = !isEffectiveOffline,
                                    mapType = if (isDarkHud) MapType.NORMAL else MapType.TERRAIN
                                ),
                                uiSettings = MapUiSettings(
                                    myLocationButtonEnabled = hasLocationPermission,
                                    zoomControlsEnabled = false,
                                    mapToolbarEnabled = false
                                ),
                                onMapLoaded = { isMapLoaded = true }
                            ) {
                                if ((isEffectiveOffline || activeOfflineArea != null) && offlineTileProvider != null) {
                                    TileOverlay(
                                        tileProvider = offlineTileProvider,
                                        fadeIn = true,
                                        zIndex = -1f
                                    )
                                }
                                val pts = plannedRoute?.points.orEmpty()
                                if (pts.size >= 2) {
                                    Polyline(
                                        points = pts,
                                        color = MaterialTheme.colorScheme.primary,
                                        width = 12f
                                    )
                                }
                                plannedRoute?.fuelStations?.forEach { station ->
                                    key("rp_fuel_${station.id}") {
                                        val pos = LatLng(station.lat, station.lng)
                                        val state = rememberUpdatedMarkerState(position = pos)
                                        MarkerComposable(
                                            keys = arrayOf(station.id),
                                            state = state,
                                            title = station.name
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFFFB300),
                                                border = BorderStroke(1.5.dp, Color.White)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LocalGasStation,
                                                    contentDescription = station.name,
                                                    tint = Color.Black,
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Route Summary with Tabbed Elevation / Fuel / Weather (no stacked vertical walls)
                    if (plannedRoute != null) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = plannedRoute.routeName,
                                                style = MaterialTheme.typography.titleLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${UnitFormatter.formatDistanceKm(plannedRoute.distanceKm, units.distanceUnit)} • ${plannedRoute.durationMin} min" +
                                                    if (plannedRoute.trafficDelayMin > 0) " (+${plannedRoute.trafficDelayMin}m)" else " • Clear",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            IconButton(
                                                onClick = onSaveRouteOffline,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("save_offline_button")
                                            ) {
                                                Icon(Icons.Default.CloudDownload, contentDescription = "Save route offline")
                                            }
                                            IconButton(
                                                onClick = onDownloadRouteMapArea,
                                                enabled = !mapDownloadProgress.isDownloading && !isEffectiveOffline,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("download_route_area_button")
                                            ) {
                                                Icon(Icons.Default.OfflinePin, contentDescription = "Cache route corridor tiles")
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = onOpenRiderHud,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("route_planner_open_hud_button")
                                    ) {
                                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Launch Bike-Mount Rider HUD", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item {
                                            FilterChip(
                                                selected = selectedRouteDetailTab == 0,
                                                onClick = { selectedRouteDetailTab = 0 },
                                                label = { Text("Elevation", maxLines = 1, softWrap = false) }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = selectedRouteDetailTab == 1,
                                                onClick = { selectedRouteDetailTab = 1 },
                                                label = { Text("Fuel", maxLines = 1, softWrap = false) }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = selectedRouteDetailTab == 2,
                                                onClick = { selectedRouteDetailTab = 2 },
                                                label = { Text("Weather", maxLines = 1, softWrap = false) }
                                            )
                                        }
                                    }

                                    when (selectedRouteDetailTab) {
                                        0 -> ElevationGraphCard(
                                            title = "Terrain Elevation & Grade",
                                            samples = plannedRoute.elevationSamples,
                                            sourceLabel = if (plannedRoute.isLiveGoogleData) "Elevation API" else "Cached Terrain",
                                            fuelStations = plannedRoute.fuelStations,
                                            testTagPrefix = "route_elevation_graph"
                                        )

                                        1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            plannedRoute.fuelStations.forEach { station ->
                                                Surface(
                                                    onClick = {
                                                        if (isMapLoaded) {
                                                            scope.launch {
                                                                runCatching {
                                                                    cameraPositionState.animate(
                                                                        CameraUpdateFactory.newLatLngZoom(LatLng(station.lat, station.lng), 14f)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(Icons.Default.LocalGasStation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(station.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text(station.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                        Text(
                                                            text = "+${UnitFormatter.formatDistanceKm(station.distanceAlongKm, units.distanceUnit)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        2 -> RouteWeatherCheckpointList(
                                            warnings = plannedRoute.weatherWarnings,
                                            units = units,
                                            onBroadcastWeatherAlert = onBroadcastWeatherAlert
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Select a Pass or Enter Destination", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Switch to AI Scenic for road ideas, or Offline to manage downloaded map areas.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (savedOfflineRoutes.isNotEmpty()) {
                        item {
                            Text("Saved Offline Routes", style = MaterialTheme.typography.titleMedium)
                        }
                        items(savedOfflineRoutes, key = { it.routeId }) { saved ->
                            Surface(
                                onClick = { onLoadOfflineRoute(saved) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(saved.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${UnitFormatter.formatDistanceKm(saved.distanceKm, units.distanceUnit)} • ${saved.durationMin} min",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onLoadOfflineRoute(saved) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Load", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScenicRouteSuggesterCard(
                            preferences = scenicPreferences,
                            scenicState = scenicRouteState,
                            isEffectiveOffline = isEffectiveOffline,
                            onUpdatePreferences = onUpdateScenicPreferences,
                            onSuggestRoutes = onSuggestScenicRoutes,
                            onCancelSuggestRoutes = onCancelScenicRoutes,
                            onApplyRecommendedRoute = { rec ->
                                destinationInput = rec.destinationLabel
                                val destCoord = LatLng(rec.destinationLat, rec.destinationLng)
                                selectedDestinationLatLng = destCoord
                                triggerPlan(
                                    rec.routeName,
                                    rec.destinationLabel,
                                    destCoord
                                )
                                selectedSectionTab = 0
                            }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ProactiveWeatherShieldCard(
                            proactiveWeatherPushEnabled = proactiveWeatherPushEnabled,
                            hasActiveRoute = plannedRoute != null,
                            isEffectiveOffline = isEffectiveOffline,
                            isScanning = isScanningRouteWeather,
                            proactiveAlert = proactiveWeatherAlert,
                            onToggleProactivePush = onToggleProactiveWeatherPush,
                            onScanRouteWeatherNow = onScanRouteWeatherNow,
                            onApplySuggestedStop = {
                                onApplyWeatherSuggestedStop(it)
                                selectedSectionTab = 0
                            },
                            onApplySuggestedDetour = {
                                onApplyWeatherSuggestedDetour(it)
                                selectedSectionTab = 0
                            },
                            onBroadcastToPack = onBroadcastWeatherAlert,
                            onDismissAlert = onDismissProactiveWeatherAlert
                        )
                    }
                    if (plannedRoute != null && plannedRoute.weatherWarnings.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Route Corridor Radar", style = MaterialTheme.typography.titleMedium)
                                RouteWeatherCheckpointList(
                                    warnings = plannedRoute.weatherWarnings,
                                    units = units,
                                    onBroadcastWeatherAlert = onBroadcastWeatherAlert
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteWeatherCheckpointList(
    warnings: List<com.example.data.remote.RouteWeatherWarning>,
    units: RiderUnits = RiderUnits(),
    onBroadcastWeatherAlert: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        warnings.forEach { wx ->
            val isHazard = wx.severity == "WARNING" || wx.severity == "ADVISORY"
            val accent = when (wx.severity) {
                "WARNING" -> MaterialTheme.colorScheme.error
                "ADVISORY" -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.secondary
            }
            val windUnitLabel = if (units.speedUnit == SpeedUnit.MPH) {
                "${UnitFormatter.convertSpeedKmh(wx.windKmh, SpeedUnit.MPH)} mph (gusts ${UnitFormatter.convertSpeedKmh(wx.gustKmh, SpeedUnit.MPH)})"
            } else {
                "${wx.windKmh.toInt()} km/h (gusts ${wx.gustKmh.toInt()})"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (wx.severity) {
                            "WARNING" -> Icons.Default.Warning
                            "ADVISORY" -> Icons.Default.Air
                            else -> Icons.Default.WbSunny
                        },
                        contentDescription = wx.severity,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${wx.locationLabel} • ${UnitFormatter.formatTemperature(wx.tempCelsius, units.temperatureUnit)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = wx.headline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Wind $windUnitLabel • Rain ${wx.rainProbPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    if (isHazard) {
                        TextButton(onClick = { onBroadcastWeatherAlert("${wx.locationLabel}: ${wx.headline}") }) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = "Alert Pack", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
