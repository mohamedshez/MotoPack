package com.example.ui.screens

import android.app.Activity
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.SmartHudUiState
import com.example.audio.PttRecordingUiState
import com.example.data.model.DecryptedRiderState
import com.example.data.model.RidePack
import com.example.data.remote.ComputedMotoRoute
import com.example.location.AmbientLightState
import com.example.location.LiveGpsFix
import com.example.location.TurnHapticFeedbackManager
import com.example.ui.theme.AutoNightRedColorScheme
import com.example.ui.theme.DaylightColorScheme
import com.example.ui.theme.HudThemeMode
import com.example.ui.theme.NightHudColorScheme
import com.example.ui.viewmodel.HudNavigationUiState
import com.example.util.RiderUnits
import com.example.util.UnitFormatter
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.TileProvider
import java.util.Locale

@Composable
fun RiderHudScreen(
    currentUserId: String,
    activePack: RidePack?,
    riders: List<DecryptedRiderState>,
    myGpsFix: LiveGpsFix,
    batteryPercent: Int,
    ecoRideMode: Boolean,
    hudThemeMode: HudThemeMode,
    isEffectiveOffline: Boolean,
    isPlanningRoute: Boolean,
    hudNav: HudNavigationUiState,
    smartHudState: SmartHudUiState,
    hudVoiceEnabled: Boolean,
    isSosActive: Boolean,
    sosLastBroadcastMs: Long?,
    hudHapticsEnabled: Boolean = true,
    smartBatterySaverActive: Boolean = ecoRideMode,
    ambientLightState: AmbientLightState = AmbientLightState(),
    pttRecordingState: PttRecordingUiState = PttRecordingUiState(),
    onStartPttRecording: () -> Unit = {},
    onStopAndSendPttRecording: () -> Unit = {},
    onCancelPttRecording: () -> Unit = {},
    onToggleVoice: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit = {},
    onToggleEcoMode: (Boolean) -> Unit,
    onToggleSmartBatterySaver: (Boolean) -> Unit = onToggleEcoMode,
    onSetHudThemeMode: (HudThemeMode) -> Unit,
    onStepDelta: (Int) -> Unit,
    onResetAutoStep: () -> Unit,
    onQuickPlanPreset: (routeName: String, destinationLabel: String, destLatLng: LatLng?) -> Unit,
    onRouteToPackLeader: () -> Unit,
    onOpenRoutePlanner: () -> Unit,
    onRunSmartScan: () -> Unit,
    onTriggerSos: (String) -> Unit,
    onStandDownSos: () -> Unit,
    onExitHud: () -> Unit,
    plannedRoute: ComputedMotoRoute? = null,
    offlineTileProvider: TileProvider? = null,
    units: RiderUnits = RiderUnits()
) {
    val systemDark = isSystemInDarkTheme()
    val isBatteryEcoDark = smartBatterySaverActive || ecoRideMode
    val activeHudScheme = when (hudThemeMode) {
        HudThemeMode.AUTO -> if (systemDark || isBatteryEcoDark) NightHudColorScheme else DaylightColorScheme
        HudThemeMode.NIGHT_HUD -> NightHudColorScheme
        HudThemeMode.DAYLIGHT -> DaylightColorScheme
        HudThemeMode.AUTO_NIGHT -> {
            if (ambientLightState.isLowLightNight) {
                AutoNightRedColorScheme
            } else if (systemDark) {
                NightHudColorScheme
            } else {
                DaylightColorScheme
            }
        }
    }

    MaterialTheme(colorScheme = activeHudScheme) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val isNightHud = scheme.background.luminance() < 0.3f
    val isMapAmbientLowLight = hudThemeMode == HudThemeMode.AUTO_NIGHT && ambientLightState.isLowLightNight

    var showSosSheet by remember { mutableStateOf(false) }
    var lastSpokenStepKey by remember { mutableStateOf<String?>(null) }
    var lastHapticStepKey by remember { mutableStateOf<String?>(null) }
    var lastSpokenAiHeadline by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    BackHandler(onBack = onExitHud)

    // Keep bike-mounted screen awake while Rider HUD is visible
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // On-device TextToSpeech engine for hands-free helmet intercom turn & hazard announcements
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakAnnouncement(text: String) {
        if (!ttsReady || !hudVoiceEnabled || text.isBlank()) return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hud_${System.currentTimeMillis()}")
    }

    // Automatic turn-by-turn voice cue when advancing steps or entering final 450m / 120m approach window
    LaunchedEffect(hudNav.hasActiveRoute, hudNav.currentStepIndex, hudNav.distanceToNextTurnMeters, hudVoiceEnabled, ttsReady) {
        if (!hudNav.hasActiveRoute || !hudVoiceEnabled || !ttsReady) return@LaunchedEffect
        val bucket = when {
            hudNav.distanceToNextTurnMeters <= 120 -> "FINAL"
            hudNav.distanceToNextTurnMeters <= 450 -> "APPROACH"
            else -> "STEP"
        }
        val key = "${hudNav.currentStepIndex}_$bucket"
        if (lastSpokenStepKey != key) {
            lastSpokenStepKey = key
            val distPhrase = UnitFormatter.formatApproachDistanceMeters(hudNav.distanceToNextTurnMeters, units.distanceUnit)
            speakAnnouncement("In $distPhrase, ${hudNav.currentInstruction}")
        }
    }

    // Tactile handlebar vibration patterns for eyes-free turn cues (honors Smart Battery Saver scaling)
    val hapticWindow = remember(hudNav.distanceToNextTurnMeters) {
        TurnHapticFeedbackManager.resolveWindow(hudNav.distanceToNextTurnMeters)
    }
    LaunchedEffect(
        hudNav.hasActiveRoute,
        hudNav.currentStepIndex,
        hapticWindow,
        hudHapticsEnabled,
        smartBatterySaverActive
    ) {
        if (!hudNav.hasActiveRoute || !hudHapticsEnabled) return@LaunchedEffect
        val key = "${hudNav.currentStepIndex}_${hapticWindow.name}"
        if (lastHapticStepKey != key) {
            lastHapticStepKey = key
            TurnHapticFeedbackManager.triggerTurnNavigationHaptic(
                context = context,
                maneuver = hudNav.currentManeuver,
                distanceMeters = hudNav.distanceToNextTurnMeters,
                smartBatterySaver = smartBatterySaverActive,
                windowOverride = hapticWindow
            )
        }
    }

    // Automatic voice readout for freshly generated Gemini Smart HUD callouts
    LaunchedEffect(smartHudState, hudVoiceEnabled, ttsReady) {
        if (smartHudState is SmartHudUiState.Success && hudVoiceEnabled && ttsReady) {
            val headline = smartHudState.callout.headline
            if (lastSpokenAiHeadline != headline) {
                lastSpokenAiHeadline = headline
                speakAnnouncement(smartHudState.callout.spokenTip)
            }
        }
    }

    val otherRidersExist = remember(riders, currentUserId) {
        riders.any { it.userId != currentUserId }
    }

    var is3dChaseMode by rememberSaveable { mutableStateOf(true) }
    var isCameraFollowing by rememberSaveable { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .testTag("rider_hud_screen")
    ) {
        // 1. Full-Screen Edge-to-Edge Live 3D Navigation Map
        RiderHud3dNavigationMap(
            myGpsFix = myGpsFix,
            currentUserId = currentUserId,
            riders = riders,
            plannedRoute = plannedRoute,
            activePack = activePack,
            hudThemeMode = hudThemeMode,
            isNightHud = isNightHud,
            isAmbientLowLight = isMapAmbientLowLight,
            isEffectiveOffline = isEffectiveOffline,
            offlineTileProvider = offlineTileProvider,
            is3dChaseMode = is3dChaseMode,
            isCameraFollowing = isCameraFollowing,
            showEmbeddedOverlayControls = false,
            onToggle3dChaseMode = {
                is3dChaseMode = !is3dChaseMode
                isCameraFollowing = true
            },
            onManualCameraPanGesture = { isCameraFollowing = false },
            onRecenterCamera = { isCameraFollowing = true },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Floating Translucent Cockpit Overlays Leaving Center Map Full-Screen Interactive
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            val isWide = maxWidth >= 600.dp
            val topMaxHeight = (maxHeight * 0.42f).coerceAtLeast(180.dp)
            val bottomMaxHeight = (maxHeight * 0.44f).coerceAtLeast(210.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Top Floating Overlay: Slim Cockpit Action Bar + Next Turn (or Free Ride)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWide) 480.dp else 600.dp)
                        .heightIn(max = topMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (hudNav.hasActiveRoute) hudNav.routeName.uppercase(Locale.US) else "MOTO RIDER HUD",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(activePack?.name ?: "Solo Ride")
                                        if (isEffectiveOffline) append(" • OFFLINE")
                                        if (hudHapticsEnabled) append(" • HAPTICS")
                                        if (hudVoiceEnabled) append(" • VOICE") else append(" • MUTED")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hudThemeMode == HudThemeMode.AUTO_NIGHT) {
                                    val luxLabel = if (ambientLightState.hasLightSensor && ambientLightState.lux >= 0f) {
                                        "${ambientLightState.lux.toInt()} lx"
                                    } else {
                                        "SENSOR"
                                    }
                                    val paletteLabel = if (ambientLightState.isLowLightNight) "RED NV" else "DAYLIGHT"
                                    Text(
                                        text = "AUTO-NIGHT • $paletteLabel ($luxLabel)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("hud_auto_night_status_pill")
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val nextMode = when (hudThemeMode) {
                                            HudThemeMode.AUTO -> HudThemeMode.NIGHT_HUD
                                            HudThemeMode.NIGHT_HUD -> HudThemeMode.AUTO_NIGHT
                                            HudThemeMode.AUTO_NIGHT -> HudThemeMode.DAYLIGHT
                                            HudThemeMode.DAYLIGHT -> HudThemeMode.AUTO
                                        }
                                        onSetHudThemeMode(nextMode)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(scheme.surfaceVariant)
                                        .testTag("hud_contrast_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = when (hudThemeMode) {
                                            HudThemeMode.AUTO_NIGHT -> Icons.Default.BrightnessAuto
                                            else -> if (isNightHud) Icons.Default.BrightnessHigh else Icons.Default.NightlightRound
                                        },
                                        contentDescription = when (hudThemeMode) {
                                            HudThemeMode.AUTO_NIGHT -> "Auto-Night sensor HUD active"
                                            else -> if (isNightHud) "Switch HUD contrast mode" else "Switch to Night Cockpit"
                                        },
                                        tint = scheme.primary
                                    )
                                }

                                IconButton(
                                    onClick = { onToggleHaptics(!hudHapticsEnabled) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (hudHapticsEnabled) scheme.primary.copy(alpha = 0.2f) else scheme.surfaceVariant)
                                        .testTag("hud_haptics_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Vibration,
                                        contentDescription = if (hudHapticsEnabled) "Disable turn haptics" else "Enable turn haptics",
                                        tint = if (hudHapticsEnabled) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = { onToggleVoice(!hudVoiceEnabled) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (hudVoiceEnabled) scheme.secondary.copy(alpha = 0.22f) else scheme.surfaceVariant)
                                        .testTag("hud_voice_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (hudVoiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                        contentDescription = if (hudVoiceEnabled) "Mute voice cues" else "Enable voice cues",
                                        tint = if (hudVoiceEnabled) scheme.secondary else scheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = onExitHud,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(scheme.surfaceVariant)
                                        .testTag("hud_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Exit Rider HUD",
                                        tint = scheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (hudNav.hasActiveRoute) {
                        RiderHudManeuverHeroCard(
                            hudNav = hudNav,
                            hudHapticsEnabled = hudHapticsEnabled,
                            smartBatterySaverActive = smartBatterySaverActive,
                            onStepDelta = onStepDelta,
                            onResetAutoStep = onResetAutoStep,
                            units = units
                        )
                    } else {
                        RiderHudFreeRideCard(
                            myGpsFix = myGpsFix,
                            hasPackRiders = otherRidersExist,
                            isPlanningRoute = isPlanningRoute,
                            onQuickPlanPreset = onQuickPlanPreset,
                            onRouteToPackLeader = onRouteToPackLeader,
                            onOpenRoutePlanner = onOpenRoutePlanner
                        )
                    }
                }

                // Open Center Full-Screen Map Viewport (gestures fall straight through to GoogleMap)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    RiderHudMapOverlayControls(
                        myGpsFix = myGpsFix,
                        is3dChaseMode = is3dChaseMode,
                        isCameraFollowing = isCameraFollowing,
                        onToggle3dChaseMode = {
                            is3dChaseMode = !is3dChaseMode
                            isCameraFollowing = true
                        },
                        onRecenterCamera = { isCameraFollowing = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom Floating Overlay: Hazard Strip + Speed/Limit/Dist/ETA + Action Dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWide) 540.dp else 600.dp)
                        .heightIn(max = bottomMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RiderHudSmartCard(
                        hudNav = hudNav,
                        smartHudState = smartHudState,
                        isEffectiveOffline = isEffectiveOffline,
                        onRunSmartScan = onRunSmartScan,
                        onSpeakCallout = { text -> speakAnnouncement(text) }
                    )

                    RiderHudTelemetryGrid(
                        myGpsFix = myGpsFix,
                        hudNav = hudNav,
                        batteryPercent = batteryPercent,
                        ecoRideMode = ecoRideMode,
                        smartBatterySaverActive = smartBatterySaverActive,
                        onToggleEcoMode = onToggleEcoMode,
                        onToggleSmartBatterySaver = onToggleSmartBatterySaver,
                        units = units
                    )

                    PttLiveRecordingBanner(
                        recordingState = pttRecordingState,
                        onStopAndSend = onStopAndSendPttRecording,
                        onCancel = onCancelPttRecording
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onExitHud,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, scheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = scheme.surface.copy(alpha = 0.88f)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("hud_exit_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Map", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        if (activePack != null) {
                            PttHoldOrTapButton(
                                isRecording = pttRecordingState.isRecording,
                                compactLabel = true,
                                testTag = "hud_ptt_button",
                                onStartRecording = onStartPttRecording,
                                onStopAndSendRecording = onStopAndSendPttRecording
                            )
                        }

                        Button(
                            onClick = { showSosSheet = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.error,
                                contentColor = scheme.onError
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("hud_sos_button")
                        ) {
                            Icon(Icons.Default.Sos, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSosActive) "SOS ACTIVE" else "SOS",
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSosSheet) {
        EmergencySosBottomSheet(
            isSosActive = isSosActive,
            sosLastBroadcastMs = sosLastBroadcastMs,
            activePack = activePack,
            currentUserId = currentUserId,
            riders = riders,
            myGpsFix = myGpsFix,
            batteryPercent = batteryPercent,
            isEffectiveOffline = isEffectiveOffline,
            onTriggerSos = onTriggerSos,
            onStandDownSos = onStandDownSos,
            onDismiss = { showSosSheet = false }
        )
    }
    }
}
