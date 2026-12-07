package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiBriefingUiState
import com.example.ai.AiCopilotUiState
import com.example.ai.MotoAiCopilotService
import com.example.ai.ScenicRoutePreferences
import com.example.ai.ScenicRouteSuggesterService
import com.example.ai.ScenicRouteUiState
import com.example.ai.SmartHudUiState
import com.example.data.local.GuestSessionState
import com.example.data.local.MapAreaDownloadProgress
import com.example.data.local.MotoPackPreferences
import com.example.data.local.OfflineMapAreaEntity
import com.example.data.local.OfflineMapAreaManager
import com.example.data.local.OfflineRouteEntity
import com.example.data.local.RiderSettings
import com.example.data.model.BikerBrewCatalog
import com.example.data.model.BikerEvent
import com.example.data.model.GarageBike
import com.example.data.model.MaintenanceReminderItem
import com.example.data.model.PassportStamp
import com.example.data.model.RideTrip
import com.example.data.model.ServiceHistoryLog
import com.example.data.remote.ComputedMotoRoute
import com.example.data.remote.ElevationSample
import com.example.data.remote.FuelStationStop
import com.example.data.remote.MotoRouteAndWeatherRepository
import com.example.data.remote.OpenWeatherRepository
import com.example.data.remote.PlaceSearchSuggestion
import com.example.data.remote.RiderLiveWeatherAlert
import com.example.data.remote.RouteNavigationStep
import com.example.data.remote.RouteWeatherWarning
import com.example.export.TripReportExporter
import com.example.location.AmbientLightState
import com.example.location.DeviceTelemetryMonitor
import com.example.location.LiveGpsFix
import com.example.ui.theme.HudThemeMode
import com.example.ui.theme.MotoPackTheme
import com.example.ui.viewmodel.MotoPackViewModel
import com.example.util.DistanceUnit
import com.example.util.SpeedUnit
import com.example.util.TemperatureUnit
import com.example.weather.ProactiveRouteWeatherAlert
import com.example.weather.ProactiveRouteWeatherEngine
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.PolyUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun GuestModeBanner(
    onSignInNow: () -> Unit,
    onOpenQuickSettings: (() -> Unit)? = null,
    onOpenAiCopilot: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceVariant,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("guest_mode_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Guest Mode • Unlimited",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Sign in for cloud pack sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onOpenAiCopilot != null) {
                IconButton(
                    onClick = onOpenAiCopilot,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("guest_ai_copilot_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Ask Moto AI",
                        tint = scheme.secondary
                    )
                }
            }
            if (onOpenQuickSettings != null) {
                IconButton(
                    onClick = onOpenQuickSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("guest_quick_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Quick Settings & Text Size",
                        tint = scheme.onSurface
                    )
                }
            }
            TextButton(
                onClick = onSignInNow,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("guest_upgrade_signin_button")
            ) {
                Text("Sign In", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun GuestMotoPackShell(
    guestState: GuestSessionState,
    onExitGuestToSignIn: () -> Unit,
    onGoogleSignInSuccess: () -> Unit,
    preferences: MotoPackPreferences? = null,
    guestSettings: RiderSettings = RiderSettings(),
    recentRouteSearches: List<String> = emptyList()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolvedPreferences = remember(context, preferences) {
        preferences ?: MotoPackPreferences(context.applicationContext)
    }
    val activeSettings by resolvedPreferences.settingsFlow
        .collectAsStateWithLifecycle(initialValue = guestSettings)
    val activeRecentSearches by resolvedPreferences.recentRouteSearchesFlow
        .collectAsStateWithLifecycle(initialValue = recentRouteSearches)

    val routeRepo = remember { MotoRouteAndWeatherRepository() }
    val weatherRepo = remember { OpenWeatherRepository() }
    val scenicService = remember { ScenicRouteSuggesterService() }
    val aiCopilotService = remember { MotoAiCopilotService() }
    val telemetryMonitor = remember(context) { DeviceTelemetryMonitor(context.applicationContext) }
    val json = remember { Json { ignoreUnknownKeys = true } }

    val ambientLightState by telemetryMonitor.observeAmbientLightLux()
        .collectAsStateWithLifecycle(initialValue = AmbientLightState())

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showGuestOfflineMaps by rememberSaveable { mutableStateOf(false) }
    var showGuestRiderHud by rememberSaveable { mutableStateOf(false) }
    var showGuestAiSheet by rememberSaveable { mutableStateOf(false) }
    var showGuestSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var guestHudStepOverride by remember { mutableStateOf<Int?>(null) }
    var guestHudVoiceEnabled by rememberSaveable { mutableStateOf(true) }
    var guestSmartHudState by remember { mutableStateOf<SmartHudUiState>(SmartHudUiState.Idle) }
    var guestBriefingState by remember { mutableStateOf<AiBriefingUiState>(AiBriefingUiState.Idle) }
    var guestCopilotState by remember { mutableStateOf<AiCopilotUiState>(AiCopilotUiState.Idle) }
    var guestSosActive by rememberSaveable { mutableStateOf(false) }
    var guestSosTimeMs by remember { mutableStateOf<Long?>(null) }

    var hasLocationPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasLocationPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            runCatching {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    var liveGpsFix by remember { mutableStateOf<LiveGpsFix?>(null) }
    val effectiveEcoMode = activeSettings.ecoRideMode || activeSettings.smartBatterySaverEnabled
    LaunchedEffect(hasLocationPermission, effectiveEcoMode) {
        if (hasLocationPermission) {
            telemetryMonitor.observeLocationFixes(ecoMode = effectiveEcoMode)
                .catch { }
                .collect { fix ->
                    liveGpsFix = fix
                }
        }
    }

    val guestUid = "guest_preview"
    val fallbackGuestFix = remember {
        LiveGpsFix(
            lat = 53.3811,
            lng = -1.4701,
            speedKmh = 0.0,
            headingDeg = 0f,
            altitudeM = 185.0,
            timestampMs = System.currentTimeMillis()
        )
    }
    val myGpsFix = liveGpsFix ?: fallbackGuestFix
    val hasRealGpsFix = liveGpsFix != null

    var plannedRoute by remember { mutableStateOf<ComputedMotoRoute?>(null) }
    var isPlanning by remember { mutableStateOf(false) }
    var guestSavedRoutes by remember { mutableStateOf<List<OfflineRouteEntity>>(emptyList()) }
    var liveWeather by remember { mutableStateOf<RiderLiveWeatherAlert?>(null) }
    var guestProactiveWeatherPush by rememberSaveable { mutableStateOf(true) }
    var guestProactiveWeatherAlert by remember { mutableStateOf<ProactiveRouteWeatherAlert?>(null) }
    var isScanningRouteWeather by remember { mutableStateOf(false) }
    var scenicPrefs by remember { mutableStateOf(ScenicRoutePreferences()) }
    var scenicState by remember { mutableStateOf<ScenicRouteUiState>(ScenicRouteUiState.Idle) }
    var scenicJob by remember { mutableStateOf<Job?>(null) }
    var guestOfflineAreas by remember { mutableStateOf<List<OfflineMapAreaEntity>>(emptyList()) }
    var activeGuestOfflineArea by remember { mutableStateOf<OfflineMapAreaEntity?>(null) }

    fun cacheGuestOfflineArea(
        title: String,
        center: LatLng,
        radiusKm: Double,
        routeForSteps: ComputedMotoRoute?
    ) {
        val pts = routeForSteps?.points.orEmpty()
        val est = OfflineMapAreaManager.estimateAreaDownload(
            center = center,
            routePoints = pts,
            radiusKm = radiusKm
        )
        val latDelta = radiusKm / 111.0
        val lngDelta = radiusKm / 70.0
        val previewArea = OfflineMapAreaEntity(
            areaId = "guest_area_${System.currentTimeMillis()}",
            packId = "guest",
            title = title,
            centerLat = center.latitude,
            centerLng = center.longitude,
            minLat = center.latitude - latDelta,
            maxLat = center.latitude + latDelta,
            minLng = center.longitude - lngDelta,
            maxLng = center.longitude + lngDelta,
            radiusKm = radiusKm,
            zoomRangeLabel = est.zoomRangeLabel,
            tileCount = est.tileCount,
            storageBytes = est.estimatedBytes,
            routePolyline = routeForSteps?.encodedPolyline ?: "",
            navStepCount = routeForSteps?.navigationSteps?.size ?: 0,
            fuelStopCount = routeForSteps?.fuelStations?.size ?: 0,
            elevationSampleCount = routeForSteps?.elevationSamples?.size ?: 0,
            elevationGainM = routeForSteps?.totalAscentM ?: 0.0,
            maxElevationM = routeForSteps?.maxElevationM ?: 0.0
        )
        guestOfflineAreas = listOf(previewArea) + guestOfflineAreas
        activeGuestOfflineArea = previewArea
        Toast.makeText(context, "Cached $title (${est.tileCount} tiles) in guest preview", Toast.LENGTH_SHORT).show()
    }

    fun launchGuestPlanRoute(
        name: String,
        label: String,
        coords: LatLng?,
        originLabel: String = "Your Location",
        originCoords: LatLng? = null
    ) {
        scope.launch {
            isPlanning = true
            guestHudStepOverride = null
            val useCustomOrigin = originLabel.isNotBlank() &&
                !originLabel.equals("Your Location", ignoreCase = true)
            val route = routeRepo.planMotorcycleRoute(
                routeName = name,
                origin = originCoords ?: LatLng(myGpsFix.lat, myGpsFix.lng),
                destinationLabel = label,
                destinationLatLng = coords,
                originLabel = originLabel.ifBlank { "Your Location" },
                originAddressOrNull = if (useCustomOrigin && originCoords == null) originLabel else null,
                context = context
            )
            resolvedPreferences.recordRecentRouteSearch(label)
            if (useCustomOrigin) {
                resolvedPreferences.recordRecentRouteSearch(originLabel)
            }
            plannedRoute = route
            isPlanning = false
            if (guestProactiveWeatherPush) {
                isScanningRouteWeather = true
                guestProactiveWeatherAlert = ProactiveRouteWeatherEngine.analyzeRoute(
                    route = route,
                    currentFix = myGpsFix,
                    routeRepository = routeRepo
                )
                isScanningRouteWeather = false
            }
        }
    }

    var guestStamps by remember { mutableStateOf<List<PassportStamp>>(emptyList()) }
    var guestEvents by remember { mutableStateOf<List<BikerEvent>>(emptyList()) }

    val initialBike = remember {
        GarageBike(
            id = "guest_bike_1",
            userId = guestUid,
            name = "Demo Tracer 9",
            makeModel = "Yamaha Tracer 9 GT",
            year = 2024,
            currentOdometerKm = 11250.0,
            engineCc = 890,
            tirePsiFront = 36,
            tirePsiRear = 42,
            isPrimary = true
        )
    }
    var guestBikes by remember { mutableStateOf(listOf(initialBike)) }
    var guestReminders by remember {
        mutableStateOf(
            com.example.data.model.GarageMaintenanceCalculator.starterRemindersForBike(
                guestUid,
                initialBike.id,
                initialBike.name,
                initialBike.currentOdometerKm
            )
        )
    }
    var guestLogs by remember { mutableStateOf<List<ServiceHistoryLog>>(emptyList()) }

    val sampleGuestTrip = remember {
        RideTrip(
            id = "guest_demo_trip",
            userId = guestUid,
            title = "Peak District Guest Preview Loop",
            distanceKm = 68.4,
            elevationGainM = 620.0,
            elevationChangeNetM = 285.0,
            durationMin = 74L,
            avgSpeedKmh = 55.5,
            startLat = 53.3811,
            startLng = -1.4701,
            endLat = 53.4339,
            endLng = -1.8732,
            weatherSummary = "Clear afternoon • Moderate ridge breeze",
            weatherSeverity = "CLEAR",
            maxWindGustKmh = 24.0,
            batteryEfficiencyUsed = false,
            batteryPercentUsed = 12
        )
    }
    var showGuestTripSummary by remember { mutableStateOf(false) }
    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = TripReportExporter.writeTripReportPdfToUri(
                    context = context,
                    destinationUri = uri,
                    trip = sampleGuestTrip,
                    elevationSamples = buildEstimatedTripElevationSamples(sampleGuestTrip),
                    riderName = "Guest Rider",
                    bikeModel = guestBikes.firstOrNull()?.makeModel ?: "Demo Tracer 9"
                )
                Toast.makeText(
                    context,
                    if (res.isSuccess) "PDF trip report saved!" else "Failed to write PDF file",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    if (showGuestRiderHud) {
        val guestHudNav = remember(plannedRoute, myGpsFix, guestHudStepOverride) {
            MotoPackViewModel.computeRouteHudNavigationState(
                route = plannedRoute,
                fix = myGpsFix,
                overrideIdx = guestHudStepOverride
            )
        }
        MotoPackTheme(
            hudThemeMode = activeSettings.hudThemeMode,
            isBatteryEfficiencyMode = effectiveEcoMode,
            isAmbientLowLight = ambientLightState.isLowLightNight,
            isRiderHudSurface = true,
            largeFontMode = activeSettings.largeFontMode
        ) {
            RiderHudScreen(
                currentUserId = guestUid,
                activePack = null,
                riders = emptyList(),
                myGpsFix = myGpsFix,
                batteryPercent = 88,
                ecoRideMode = effectiveEcoMode,
                hudThemeMode = activeSettings.hudThemeMode,
                isEffectiveOffline = false,
                isPlanningRoute = isPlanning,
                hudNav = guestHudNav,
                smartHudState = guestSmartHudState,
                hudVoiceEnabled = guestHudVoiceEnabled,
                isSosActive = guestSosActive,
                sosLastBroadcastMs = guestSosTimeMs,
                hudHapticsEnabled = activeSettings.hudHapticsEnabled,
                smartBatterySaverActive = effectiveEcoMode,
                ambientLightState = ambientLightState,
                onToggleVoice = { guestHudVoiceEnabled = it },
                onToggleHaptics = { enabled ->
                    scope.launch { resolvedPreferences.setHudHapticsEnabled(enabled) }
                },
                onToggleEcoMode = { enabled ->
                    scope.launch { resolvedPreferences.setEcoRideMode(enabled) }
                },
                onToggleSmartBatterySaver = { enabled ->
                    scope.launch { resolvedPreferences.setSmartBatterySaverEnabled(enabled) }
                },
                onSetHudThemeMode = { mode ->
                    scope.launch { resolvedPreferences.setHudThemeMode(mode) }
                },
                onStepDelta = { delta ->
                    val steps = plannedRoute?.navigationSteps.orEmpty()
                    if (steps.isNotEmpty()) {
                        val current = guestHudStepOverride ?: guestHudNav.currentStepIndex
                        guestHudStepOverride = (current + delta).coerceIn(0, steps.lastIndex)
                    }
                },
                onResetAutoStep = { guestHudStepOverride = null },
                onQuickPlanPreset = { name, label, coords -> launchGuestPlanRoute(name, label, coords) },
                onRouteToPackLeader = {
                    Toast.makeText(context, "Sign in with Google to route to a pack leader", Toast.LENGTH_SHORT).show()
                },
                onOpenRoutePlanner = {
                    showGuestRiderHud = false
                    selectedTab = 0
                },
                onRunSmartScan = {
                    scope.launch {
                        guestSmartHudState = SmartHudUiState.Loading
                        runCatching {
                            aiCopilotService.generateSmartHudCallout(
                                speedKmh = myGpsFix.speedKmh,
                                nextTurnInstruction = if (guestHudNav.hasActiveRoute) guestHudNav.currentInstruction else null,
                                nextTurnDistanceMeters = if (guestHudNav.hasActiveRoute) guestHudNav.distanceToNextTurnMeters else null,
                                batteryPercent = 88,
                                packName = null,
                                weather = liveWeather,
                                riders = emptyList(),
                                plannedRoute = plannedRoute,
                                isOffline = false
                            )
                        }.onSuccess { callout ->
                            guestSmartHudState = SmartHudUiState.Success(callout)
                        }.onFailure { err ->
                            guestSmartHudState = SmartHudUiState.Error(err.localizedMessage ?: "AI scan unavailable")
                        }
                    }
                },
                onTriggerSos = { note ->
                    guestSosActive = true
                    guestSosTimeMs = System.currentTimeMillis()
                    Toast.makeText(context, "Preview SOS armed: $note", Toast.LENGTH_SHORT).show()
                },
                onStandDownSos = { guestSosActive = false },
                onExitHud = { showGuestRiderHud = false },
                plannedRoute = plannedRoute,
                units = activeSettings.units
            )
        }
    } else {
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(if (selectedTab == 0) Icons.Filled.Route else Icons.Outlined.Route, contentDescription = "Routes") },
                    label = { Text("Routes") },
                    modifier = Modifier.testTag("guest_nav_route")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(if (selectedTab == 1) Icons.Filled.Event else Icons.Outlined.Event, contentDescription = "Events") },
                    label = { Text("Events") },
                    modifier = Modifier.testTag("guest_nav_events")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(if (selectedTab == 2) Icons.Filled.Build else Icons.Outlined.Build, contentDescription = "Garage") },
                    label = { Text("Garage") },
                    modifier = Modifier.testTag("guest_nav_garage")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(if (selectedTab == 3) Icons.Filled.Map else Icons.Outlined.Map, contentDescription = "Summary") },
                    label = { Text("Summary") },
                    modifier = Modifier.testTag("guest_nav_summary")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            GuestModeBanner(
                onSignInNow = onExitGuestToSignIn,
                onOpenQuickSettings = { showGuestSettingsSheet = true },
                onOpenAiCopilot = { showGuestAiSheet = true }
            )

            Box(modifier = Modifier.weight(1f)) {
                if (showGuestOfflineMaps) {
                    OfflineMapsScreen(
                        offlineMapAreas = guestOfflineAreas,
                        activeOfflineArea = activeGuestOfflineArea,
                        plannedRoute = plannedRoute,
                        myGpsFix = myGpsFix,
                        mapDownloadProgress = MapAreaDownloadProgress(),
                        isEffectiveOffline = false,
                        onSearchPlaces = { q ->
                            routeRepo.searchPlacesForOfflineArea(
                                query = q,
                                biasCenter = LatLng(myGpsFix.lat, myGpsFix.lng),
                                context = context
                            )
                        },
                        onDownloadArea = { title, center, radiusKm, useActiveRoute ->
                            cacheGuestOfflineArea(
                                title = title,
                                center = center,
                                radiusKm = radiusKm,
                                routeForSteps = if (useActiveRoute) plannedRoute else null
                            )
                        },
                        onSelectOfflineArea = { activeGuestOfflineArea = it },
                        onDeleteOfflineArea = { target ->
                            guestOfflineAreas = guestOfflineAreas.filterNot { it.areaId == target.areaId }
                            if (activeGuestOfflineArea?.areaId == target.areaId) {
                                activeGuestOfflineArea = null
                            }
                        },
                        onBack = { showGuestOfflineMaps = false }
                    )
                } else {
                when (selectedTab) {
                    0 -> RoutePlannerScreen(
                        myGpsFix = myGpsFix,
                        plannedRoute = plannedRoute,
                        isPlanning = isPlanning,
                        savedOfflineRoutes = guestSavedRoutes,
                        offlineMapAreas = guestOfflineAreas,
                        activeOfflineArea = activeGuestOfflineArea,
                        isEffectiveOffline = false,
                        scenicPreferences = scenicPrefs,
                        scenicRouteState = scenicState,
                        onUpdateScenicPreferences = { scenicPrefs = it },
                        onOpenOfflineMaps = { showGuestOfflineMaps = true },
                        onOpenRiderHud = { showGuestRiderHud = true },
                        onDownloadRouteMapArea = {
                            val r = plannedRoute
                            val center = r?.points?.firstOrNull() ?: LatLng(myGpsFix.lat, myGpsFix.lng)
                            cacheGuestOfflineArea(
                                title = r?.routeName ?: "Active Route Corridor",
                                center = center,
                                radiusKm = 10.0,
                                routeForSteps = r
                            )
                        },
                        onDownloadRadiusMapArea = { label, radiusKm ->
                            cacheGuestOfflineArea(
                                title = label.ifBlank { "Current Riding Area" },
                                center = LatLng(myGpsFix.lat, myGpsFix.lng),
                                radiusKm = radiusKm,
                                routeForSteps = null
                            )
                        },
                        onDownloadArea = { title, center, radiusKm, useActiveRoute ->
                            cacheGuestOfflineArea(
                                title = title,
                                center = center,
                                radiusKm = radiusKm,
                                routeForSteps = if (useActiveRoute) plannedRoute else null
                            )
                        },
                        onSelectOfflineMapArea = { activeGuestOfflineArea = it },
                        onDeleteOfflineMapArea = { target ->
                            guestOfflineAreas = guestOfflineAreas.filterNot { it.areaId == target.areaId }
                            if (activeGuestOfflineArea?.areaId == target.areaId) {
                                activeGuestOfflineArea = null
                            }
                        },
                        onSuggestScenicRoutes = {
                            scenicJob?.cancel()
                            scenicJob = scope.launch {
                                scenicState = ScenicRouteUiState.Loading
                                try {
                                    val wx = liveWeather ?: withTimeoutOrNull(2_000L) {
                                        weatherRepo.fetchRiderWeatherAlert(myGpsFix.lat, myGpsFix.lng)
                                    }?.also { liveWeather = it }
                                    val brewSummary = BikerBrewCatalog.passportStops.take(4).joinToString("; ") { it.name }
                                    val bundle = scenicService.suggestScenicRoutes(
                                        myGpsFix = myGpsFix,
                                        weather = wx,
                                        trafficDelayMin = plannedRoute?.trafficDelayMin ?: 0,
                                        preferences = scenicPrefs,
                                        bikeModel = guestBikes.firstOrNull()?.makeModel ?: "Adventure Tourer",
                                        nearbyBrewStopsSummary = brewSummary
                                    )
                                    scenicState = ScenicRouteUiState.Success(bundle)
                                } catch (tce: TimeoutCancellationException) {
                                    scenicState = ScenicRouteUiState.Error(ScenicRouteSuggesterService.formatErrorMessage(tce))
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    scenicState = ScenicRouteUiState.Error(ScenicRouteSuggesterService.formatErrorMessage(t))
                                }
                            }
                        },
                        onCancelScenicRoutes = {
                            scenicJob?.cancel()
                            scenicJob = null
                            if (scenicState is ScenicRouteUiState.Loading) {
                                scenicState = ScenicRouteUiState.Idle
                            }
                        },
                        hasLocationPermission = hasLocationPermission,
                        hasRealGpsFix = hasRealGpsFix,
                        recentRouteSearches = activeRecentSearches,
                        onSuggestRoutes = { q ->
                            val pastSaved = guestSavedRoutes.map { saved ->
                                PlaceSearchSuggestion(
                                    name = saved.destinationLabel.ifBlank { saved.name },
                                    subtitle = "${saved.originLabel} -> ${saved.name}",
                                    lat = myGpsFix.lat,
                                    lng = myGpsFix.lng,
                                    sourceTag = "Past Route"
                                )
                            }
                            routeRepo.suggestRoutePlaces(
                                query = q,
                                biasCenter = LatLng(myGpsFix.lat, myGpsFix.lng),
                                recentQueries = activeRecentSearches,
                                pastRoutes = pastSaved,
                                context = context
                            )
                        },
                        onPlanRouteWithOrigin = { originLabel, originLatLng, name, label, coords ->
                            launchGuestPlanRoute(name, label, coords, originLabel, originLatLng)
                        },
                        onOpenQuickSettings = { showGuestSettingsSheet = true },
                        onOpenAiCopilot = { showGuestAiSheet = true },
                        units = activeSettings.units,
                        onPlanRoute = { name, label, coords -> launchGuestPlanRoute(name, label, coords) },
                        onSaveRouteOffline = {
                            val route = plannedRoute
                            if (route != null) {
                                val entity = OfflineRouteEntity(
                                    routeId = "guest_route_${route.routeName.hashCode()}",
                                    packId = "guest",
                                    name = route.routeName,
                                    originLabel = route.originLabel,
                                    destinationLabel = route.destinationLabel,
                                    encodedPolyline = route.encodedPolyline,
                                    distanceKm = route.distanceKm,
                                    durationMin = route.durationMin,
                                    trafficDelayMin = route.trafficDelayMin,
                                    elevationPointsJson = json.encodeToString(route.elevationSamples),
                                    fuelStopsJson = json.encodeToString(route.fuelStations),
                                    weatherAlertsJson = json.encodeToString(route.weatherWarnings),
                                    navigationStepsJson = json.encodeToString(route.navigationSteps)
                                )
                                guestSavedRoutes = (listOf(entity) + guestSavedRoutes.filterNot { it.routeId == entity.routeId })
                                Toast.makeText(context, "Saved '${route.routeName}' for offline preview", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onLoadOfflineRoute = { entity ->
                            val pts = runCatching { PolyUtil.decode(entity.encodedPolyline) }.getOrDefault(emptyList())
                            val elev = runCatching { json.decodeFromString<List<ElevationSample>>(entity.elevationPointsJson) }.getOrDefault(emptyList())
                            val fuel = runCatching { json.decodeFromString<List<FuelStationStop>>(entity.fuelStopsJson) }.getOrDefault(emptyList())
                            val wx = runCatching { json.decodeFromString<List<RouteWeatherWarning>>(entity.weatherAlertsJson) }.getOrDefault(emptyList())
                            val steps = runCatching { json.decodeFromString<List<RouteNavigationStep>>(entity.navigationStepsJson) }.getOrDefault(emptyList())
                            guestHudStepOverride = null
                            plannedRoute = ComputedMotoRoute(
                                routeName = entity.name,
                                originLabel = entity.originLabel,
                                destinationLabel = entity.destinationLabel,
                                points = pts,
                                encodedPolyline = entity.encodedPolyline,
                                distanceKm = entity.distanceKm,
                                durationMin = entity.durationMin,
                                trafficDelayMin = entity.trafficDelayMin,
                                elevationSamples = elev,
                                maxElevationM = elev.maxOfOrNull { it.elevationM } ?: 0.0,
                                totalAscentM = elev.zipWithNext { a, b -> (b.elevationM - a.elevationM).coerceAtLeast(0.0) }.sum(),
                                fuelStations = fuel,
                                weatherWarnings = wx,
                                navigationSteps = steps,
                                isLiveGoogleData = false
                            )
                        },
                        onBroadcastWeatherAlert = {
                            Toast.makeText(context, "Sign in with Google to broadcast alerts to a pack", Toast.LENGTH_SHORT).show()
                        },
                        proactiveWeatherPushEnabled = guestProactiveWeatherPush,
                        isScanningRouteWeather = isScanningRouteWeather,
                        proactiveWeatherAlert = guestProactiveWeatherAlert,
                        onToggleProactiveWeatherPush = { guestProactiveWeatherPush = it },
                        onScanRouteWeatherNow = {
                            val r = plannedRoute
                            if (r == null) {
                                Toast.makeText(context, "Plan a route first to scan incoming weather ahead", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    isScanningRouteWeather = true
                                    guestProactiveWeatherAlert = ProactiveRouteWeatherEngine.analyzeRoute(
                                        route = r,
                                        currentFix = myGpsFix,
                                        routeRepository = routeRepo
                                    )
                                    isScanningRouteWeather = false
                                }
                            }
                        },
                        onApplyWeatherSuggestedStop = { alert ->
                            val stop = alert.suggestedStop
                            if (stop != null) {
                                guestProactiveWeatherAlert = null
                                launchGuestPlanRoute("Safe Stop: ${stop.name}", stop.name, LatLng(stop.lat, stop.lng))
                            }
                        },
                        onApplyWeatherSuggestedDetour = { alert ->
                            val d = alert.suggestedRouteChange
                            guestProactiveWeatherAlert = null
                            launchGuestPlanRoute(d.title, d.destinationLabel, LatLng(d.detourLat, d.detourLng))
                        },
                        onDismissProactiveWeatherAlert = { guestProactiveWeatherAlert = null }
                    )

                    1 -> EventsAndPassportScreen(
                        currentUserId = guestUid,
                        myGpsFix = myGpsFix,
                        passportStamps = guestStamps,
                        personalEvents = guestEvents,
                        packEvents = emptyList(),
                        onStampLocation = { loc, note ->
                            val distKm = BikerBrewCatalog.distanceKmTo(myGpsFix.lat, myGpsFix.lng, loc.lat, loc.lng)
                            if (BikerBrewCatalog.canStampAtDistanceKm(distKm)) {
                                val existing = guestStamps.filterNot { it.locationId == loc.id }
                                guestStamps = existing + PassportStamp(
                                    id = loc.id,
                                    userId = guestUid,
                                    locationId = loc.id,
                                    locationName = loc.name,
                                    stampCode = loc.passportStampCode,
                                    brewNote = note,
                                    lat = loc.lat,
                                    lng = loc.lng,
                                    verifiedGps = BikerBrewCatalog.isExactVerificationRangeKm(distKm)
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "Move within 0.50 km to stamp (currently ${String.format("%.2f", distKm)} km away)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onUnstampLocation = { loc ->
                            guestStamps = guestStamps.filterNot { it.locationId == loc.id }
                        },
                        onCreateEvent = { title, desc, type, locName, brew, sched, lat, lng, isPass, locId ->
                            guestEvents = listOf(
                                BikerEvent(
                                    id = "g_evt_${System.currentTimeMillis()}",
                                    packId = "personal",
                                    creatorId = guestUid,
                                    creatorName = "Guest Rider",
                                    title = title,
                                    description = desc,
                                    eventType = type,
                                    locationId = locId,
                                    locationName = locName,
                                    brewSpecialty = brew,
                                    scheduledLabel = sched,
                                    lat = lat,
                                    lng = lng,
                                    attendeeUids = listOf(guestUid),
                                    isPassportEvent = isPass
                                )
                            ) + guestEvents
                        },
                        onToggleRsvp = { evt ->
                            Toast.makeText(context, "Preview RSVP toggled for ${evt.title}", Toast.LENGTH_SHORT).show()
                        },
                        onRouteToDestination = { name, label, coords ->
                            selectedTab = 0
                            launchGuestPlanRoute(name, label, coords)
                        },
                        units = activeSettings.units
                    )

                    2 -> GarageScreen(
                        bikes = guestBikes,
                        reminders = guestReminders,
                        serviceLogs = guestLogs,
                        defaultBikeName = "Demo Tracer 9",
                        onAddBike = { name, model, year, odo, cc, psiF, psiR ->
                            val newBike = GarageBike(
                                id = "g_bike_${System.currentTimeMillis()}",
                                userId = guestUid,
                                name = name,
                                makeModel = model,
                                year = year,
                                currentOdometerKm = odo,
                                engineCc = cc,
                                tirePsiFront = psiF,
                                tirePsiRear = psiR,
                                isPrimary = false
                            )
                            guestBikes = guestBikes + newBike
                            guestReminders = guestReminders + com.example.data.model.GarageMaintenanceCalculator.starterRemindersForBike(
                                guestUid,
                                newBike.id,
                                newBike.name,
                                odo
                            )
                        },
                        onUpdateOdometer = { bikeId, km ->
                            guestBikes = guestBikes.map { if (it.id == bikeId) it.copy(currentOdometerKm = km) else it }
                        },
                        onAddReminder = { bike, type, title, intervalKm, notes ->
                            guestReminders = guestReminders + MaintenanceReminderItem(
                                id = "g_rem_${System.currentTimeMillis()}",
                                userId = guestUid,
                                bikeId = bike.id,
                                bikeName = bike.name,
                                taskType = type.code,
                                title = title,
                                notes = notes,
                                intervalKm = intervalKm,
                                lastServiceOdometerKm = bike.currentOdometerKm,
                                nextDueOdometerKm = bike.currentOdometerKm + intervalKm
                            )
                        },
                        onLogServiceDone = { bike, rem, type, title, odo, cost, shop, notes ->
                            guestLogs = listOf(
                                ServiceHistoryLog(
                                    id = "g_log_${System.currentTimeMillis()}",
                                    userId = guestUid,
                                    bikeId = bike.id,
                                    bikeName = bike.name,
                                    taskType = type.code,
                                    title = title,
                                    odometerKm = odo,
                                    costAmount = cost,
                                    shopOrDiy = shop,
                                    notes = notes
                                )
                            ) + guestLogs
                            if (rem != null) {
                                guestReminders = guestReminders.map {
                                    if (it.id == rem.id) {
                                        it.copy(lastServiceOdometerKm = odo, nextDueOdometerKm = odo + it.intervalKm)
                                    } else it
                                }
                            }
                        },
                        onDeleteReminder = { id -> guestReminders = guestReminders.filterNot { it.id == id } },
                        onDeleteServiceLog = { id -> guestLogs = guestLogs.filterNot { it.id == id } },
                        units = activeSettings.units
                    )

                    3 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Trip Report, Units & HUD", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Preview Bike-Mount Rider HUD, PDF Trip Report export, Large Text mode, custom mph/km/h units, and Ask Moto AI. Sign in with Google for Live Pack Radar & Cloud Sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showGuestRiderHud = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("guest_summary_open_hud_button")
                        ) {
                            Text("Launch Bike-Mount Rider HUD", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showGuestAiSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("guest_summary_open_ai_button")
                        ) {
                            Text("Ask Moto AI (Voice or Text)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showGuestSettingsSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("guest_summary_open_settings_button")
                        ) {
                            Text("Display Size & Unit Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showGuestTripSummary = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("guest_open_trip_summary_button")
                        ) {
                            Text("Open Sample Trip Summary & Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onExitGuestToSignIn,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                        ) {
                            Text("Sign in with Google for Full Features", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                }
            }
        }

        if (showGuestSettingsSheet) {
            RiderQuickSettingsSheet(
                settings = activeSettings,
                onSetLargeFontMode = { enabled -> scope.launch { resolvedPreferences.setLargeFontMode(enabled) } },
                onSetSpeedUnit = { unit -> scope.launch { resolvedPreferences.setSpeedUnit(unit) } },
                onSetDistanceUnit = { unit -> scope.launch { resolvedPreferences.setDistanceUnit(unit) } },
                onSetTemperatureUnit = { unit -> scope.launch { resolvedPreferences.setTemperatureUnit(unit) } },
                onSetHudThemeMode = { mode -> scope.launch { resolvedPreferences.setHudThemeMode(mode) } },
                onSetHudHaptics = { enabled -> scope.launch { resolvedPreferences.setHudHapticsEnabled(enabled) } },
                onSetSmartBatterySaver = { enabled -> scope.launch { resolvedPreferences.setSmartBatterySaverEnabled(enabled) } },
                onDismiss = { showGuestSettingsSheet = false }
            )
        }

        if (showGuestAiSheet) {
            AiCopilotBottomSheet(
                weatherAlert = liveWeather,
                briefingState = guestBriefingState,
                copilotState = guestCopilotState,
                units = activeSettings.units,
                onRunBriefing = {
                    scope.launch {
                        guestBriefingState = AiBriefingUiState.Loading
                        runCatching {
                            val wx = liveWeather ?: withTimeoutOrNull(2_000L) {
                                weatherRepo.fetchRiderWeatherAlert(myGpsFix.lat, myGpsFix.lng)
                            }?.also { liveWeather = it }
                            aiCopilotService.generateSafetyBriefing(
                                packName = "Guest Solo Ride",
                                weather = wx,
                                riders = emptyList(),
                                plannedRoute = plannedRoute,
                                isOffline = false
                            )
                        }.onSuccess { briefing ->
                            guestBriefingState = AiBriefingUiState.Success(briefing)
                        }.onFailure { err ->
                            guestBriefingState = AiBriefingUiState.Error(
                                err.localizedMessage ?: "Briefing unavailable"
                            )
                        }
                    }
                },
                onAskQuestion = { question ->
                    scope.launch {
                        guestCopilotState = AiCopilotUiState.Loading
                        runCatching {
                            val wx = liveWeather ?: withTimeoutOrNull(2_000L) {
                                weatherRepo.fetchRiderWeatherAlert(myGpsFix.lat, myGpsFix.lng)
                            }?.also { liveWeather = it }
                            aiCopilotService.streamRiderCopilotAnswer(
                                question = question,
                                packName = "Guest Solo Ride",
                                weather = wx,
                                riders = emptyList(),
                                plannedRoute = plannedRoute,
                                isOffline = false
                            ).collect { state ->
                                guestCopilotState = state
                            }
                        }.onFailure { err ->
                            guestCopilotState = AiCopilotUiState.Error(
                                err.localizedMessage ?: "Unable to reach Moto AI"
                            )
                        }
                    }
                },
                onDismiss = { showGuestAiSheet = false }
            )
        }

        if (showGuestTripSummary) {
            val elev = remember { buildEstimatedTripElevationSamples(sampleGuestTrip) }
            TripSummaryDashboardSheet(
                trip = sampleGuestTrip,
                elevationSamples = elev,
                riderName = "Guest Rider",
                bikeModel = guestBikes.firstOrNull()?.makeModel ?: "Demo Tracer 9",
                isBatteryEfficiencyEnabled = false,
                onToggleBatteryEfficiency = {},
                onSavePdf = { tripToExport, _ ->
                    pdfCreateLauncher.launch(TripReportExporter.buildSuggestedPdfFileName(tripToExport))
                },
                onSharePdf = { tripToExport, samples ->
                    val bikeName = guestBikes.firstOrNull()?.makeModel ?: "Demo Tracer 9"
                    scope.launch {
                        TripReportExporter.createShareablePdfFile(
                            context = context,
                            trip = tripToExport,
                            elevationSamples = samples,
                            riderName = "Guest Rider",
                            bikeModel = bikeName
                        ).onSuccess { file ->
                            TripReportExporter.launchShareTripReportChooser(
                                context = context,
                                pdfFile = file,
                                trip = tripToExport,
                                riderName = "Guest Rider",
                                bikeModel = bikeName
                            )
                        }.onFailure {
                            Toast.makeText(context, "Failed to generate PDF share file", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onDismiss = { showGuestTripSummary = false }
            )
        }
    }
    }
}
