package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ai.SmartHudCallout
import com.example.ai.SmartHudUiState
import com.example.data.remote.MotoRouteAndWeatherRepository
import com.example.location.AmbientLightState
import com.example.location.AmbientLightThreshold
import com.example.location.LiveGpsFix
import com.example.location.TurnHapticCueType
import com.example.location.TurnHapticFeedbackManager
import com.example.location.TurnHapticWindow
import com.example.ui.theme.AutoNightBackground
import com.example.ui.theme.AutoNightPrimary
import com.example.ui.theme.AutoNightRedColorScheme
import com.example.ui.theme.DayBackground
import com.example.ui.theme.HudThemeMode
import com.example.ui.theme.MotoPackTheme
import com.example.ui.viewmodel.HudNavigationUiState
import com.example.ui.viewmodel.HudSmartAdvisory
import com.google.android.gms.maps.model.LatLng
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class RiderHudTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun formatHudDistance_formatsMetersAndKilometersCleanly() {
        assertEquals("340 m", formatHudDistance(340))
        assertEquals("1.4 km", formatHudDistance(1420))
        assertEquals("14 km", formatHudDistance(14300))
    }

    @Test
    fun geometricNavigationSteps_detectsTurnsAndArrival() {
        val points = listOf(
            LatLng(53.3800, -1.4700),
            LatLng(53.3900, -1.4700), // Heading North (~0 deg)
            LatLng(53.3900, -1.4500), // Turn East (~90 deg -> TURN_RIGHT)
            LatLng(53.4000, -1.4500)  // Final leg North -> ARRIVE
        )
        val steps = MotoRouteAndWeatherRepository.buildGeometricNavigationSteps(points, "Snake Pass")
        assertTrue(steps.size >= 2)
        assertTrue(steps.first().maneuver.contains("RIGHT"))
        assertEquals("ARRIVE", steps.last().maneuver)
        assertTrue(steps.all { it.distanceMeters > 0 })
    }

    @Test
    fun riderHudScreen_displaysLargeTurnDistanceInstructionAndSmartIntel() {
        var aiScanCount = 0
        val navState = HudNavigationUiState(
            hasActiveRoute = true,
            routeName = "Snake Pass Twisties",
            currentStepIndex = 0,
            totalSteps = 4,
            currentInstruction = "Turn left onto A57 Snake Pass",
            currentManeuver = "TURN_LEFT",
            distanceToNextTurnMeters = 350,
            stepProgressFraction = 0.65f,
            thenInstruction = "Bear right at Ladybower",
            thenManeuver = "TURN_SLIGHT_RIGHT",
            thenDistanceMeters = 1200,
            remainingRouteKm = 24.5,
            remainingEtaMin = 28,
            nextFuelStopLabel = "Bamford Petrol (+6.2 km)",
            smartAdvisories = listOf(
                HudSmartAdvisory(
                    severity = "CRITICAL",
                    title = "Ease speed for turn in 350m",
                    detail = "Approaching Turn left onto A57 Snake Pass at 78 km/h",
                    tag = "CORNER GUARD"
                )
            )
        )

        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(
                        lat = 53.3811,
                        lng = -1.4701,
                        speedKmh = 78.4,
                        headingDeg = 315f,
                        altitudeM = 340.0,
                        timestampMs = 1_700_000_000_000L
                    ),
                    batteryPercent = 82,
                    ecoRideMode = false,
                    hudThemeMode = HudThemeMode.NIGHT_HUD,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = navState,
                    smartHudState = SmartHudUiState.Success(
                        SmartHudCallout(
                            priority = "CAUTION",
                            headline = "Wet camber on summit hairpins",
                            spokenTip = "Ease throttle before A57 left turn and check mirror spacing.",
                            paceAction = "EASE THROTTLE"
                        )
                    ),
                    hudVoiceEnabled = false,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    onToggleVoice = {},
                    onToggleEcoMode = {},
                    onSetHudThemeMode = {},
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { _, _, _ -> },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = { aiScanCount++ },
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_next_turn_distance").performScrollTo().assertIsDisplayed().assertTextContains("350 m")
        composeTestRule.onNodeWithTag("hud_next_turn_instruction").performScrollTo().assertIsDisplayed().assertTextContains("Turn left onto A57 Snake Pass")
        composeTestRule.onNodeWithTag("hud_speed_value").performScrollTo().assertIsDisplayed().assertTextContains("78")
        composeTestRule.onNodeWithTag("hud_smart_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("EASE THROTTLE").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("hud_ai_scan_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, aiScanCount)
    }

    @Test
    fun riderHudScreen_freeRideModeShowsQuickRouteLaunch() {
        var quickLaunchedName: String? = null
        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.DAYLIGHT) {
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 0.0, 45f, 120.0, 1_700_000_000_000L),
                    batteryPercent = 90,
                    ecoRideMode = false,
                    hudThemeMode = HudThemeMode.DAYLIGHT,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = HudNavigationUiState(hasActiveRoute = false),
                    smartHudState = SmartHudUiState.Idle,
                    hudVoiceEnabled = false,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    onToggleVoice = {},
                    onToggleEcoMode = {},
                    onSetHudThemeMode = {},
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { name, _, _ -> quickLaunchedName = name },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = {},
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_free_ride_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_quick_route_snake_pass").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Snake Pass Twisties", quickLaunchedName)
    }

    @Test
    fun turnHapticFeedbackManager_buildsDistinctPatterns_andAppliesSmartBatterySaver() {
        val leftPattern = TurnHapticFeedbackManager.buildPatternForManeuver(
            maneuver = "TURN_LEFT",
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = false
        )
        val rightPattern = TurnHapticFeedbackManager.buildPatternForManeuver(
            maneuver = "TURN_RIGHT",
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = false
        )
        val sharpPattern = TurnHapticFeedbackManager.buildPatternForManeuver(
            maneuver = "TURN_SHARP_LEFT",
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = false
        )

        assertEquals(TurnHapticCueType.LEFT_TURN, leftPattern.cueType)
        assertEquals(TurnHapticCueType.RIGHT_TURN, rightPattern.cueType)
        assertEquals(TurnHapticCueType.SHARP_OR_UTURN, sharpPattern.cueType)
        // Left = 2 pulses (len 4), Right = 1 long pulse (len 2), Sharp = 3 pulses (len 6)
        assertEquals(4, leftPattern.timingsMs.size)
        assertEquals(2, rightPattern.timingsMs.size)
        assertEquals(6, sharpPattern.timingsMs.size)

        // Smart Battery Saver skips distant STEP cues & straight APPROACH ticks and reduces pulse power
        assertFalse(TurnHapticFeedbackManager.shouldTriggerHaptic(TurnHapticWindow.STEP, TurnHapticCueType.LEFT_TURN, smartBatterySaver = true))
        assertFalse(TurnHapticFeedbackManager.shouldTriggerHaptic(TurnHapticWindow.APPROACH, TurnHapticCueType.STRAIGHT_CHECKPOINT, smartBatterySaver = true))
        assertTrue(TurnHapticFeedbackManager.shouldTriggerHaptic(TurnHapticWindow.APPROACH, TurnHapticCueType.LEFT_TURN, smartBatterySaver = true))
        assertTrue(TurnHapticFeedbackManager.shouldTriggerHaptic(TurnHapticWindow.FINAL, TurnHapticCueType.RIGHT_TURN, smartBatterySaver = true))

        val saverLeft = TurnHapticFeedbackManager.buildPatternForManeuver(
            maneuver = "TURN_LEFT",
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = true
        )
        assertTrue(saverLeft.totalDurationMs < leftPattern.totalDurationMs)
        assertTrue(saverLeft.amplitudes.max() <= 195)
    }

    @Test
    fun autoNightHudTheme_shiftsToDeepBlackAndLowIntensityRed_onLowAmbientLux() {
        assertTrue(AmbientLightThreshold.nextLowLightState(lux = 10f, currentlyLowLight = false))
        assertTrue(AmbientLightThreshold.nextLowLightState(lux = 30f, currentlyLowLight = true)) // Hysteresis holds
        assertFalse(AmbientLightThreshold.nextLowLightState(lux = 60f, currentlyLowLight = true))

        var capturedBg: Color? = null
        var capturedPrimary: Color? = null
        var ambientLowLight = true

        composeTestRule.setContent {
            MotoPackTheme(
                hudThemeMode = HudThemeMode.AUTO_NIGHT,
                isAmbientLowLight = ambientLowLight,
                isRiderHudSurface = true
            ) {
                capturedBg = MaterialTheme.colorScheme.background
                capturedPrimary = MaterialTheme.colorScheme.primary
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 42.0, 90f, 210.0, 1_700_000_000_000L),
                    batteryPercent = 76,
                    ecoRideMode = false,
                    hudThemeMode = HudThemeMode.AUTO_NIGHT,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = HudNavigationUiState(
                        hasActiveRoute = true,
                        routeName = "Night Canyon Run",
                        currentStepIndex = 0,
                        totalSteps = 2,
                        currentInstruction = "Turn left onto Ridge Rd",
                        currentManeuver = "TURN_LEFT",
                        distanceToNextTurnMeters = 180,
                        stepProgressFraction = 0.7f,
                        remainingRouteKm = 8.4,
                        remainingEtaMin = 11
                    ),
                    smartHudState = SmartHudUiState.Idle,
                    hudVoiceEnabled = true,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    hudHapticsEnabled = true,
                    smartBatterySaverActive = true,
                    ambientLightState = AmbientLightState(
                        lux = 8f,
                        hasLightSensor = true,
                        isLowLightNight = true
                    ),
                    onToggleVoice = {},
                    onToggleHaptics = {},
                    onToggleEcoMode = {},
                    onToggleSmartBatterySaver = {},
                    onSetHudThemeMode = {},
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { _, _, _ -> },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = {},
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(AutoNightBackground, capturedBg)
        assertEquals(AutoNightPrimary, capturedPrimary)
        assertEquals(AutoNightRedColorScheme.background, capturedBg)
        composeTestRule.onNodeWithTag("hud_auto_night_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("AUTO-NIGHT • RED NV (8 lx)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_haptic_pattern_label").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_smart_battery_saver_pill").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun autoNightHudTheme_usesDaylightPalette_whenAmbientLightIsBright() {
        var daylightBg: Color? = null
        composeTestRule.setContent {
            MotoPackTheme(
                hudThemeMode = HudThemeMode.AUTO_NIGHT,
                isAmbientLowLight = false,
                isRiderHudSurface = true
            ) {
                daylightBg = MaterialTheme.colorScheme.background
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(DayBackground, daylightBg)
    }

    @Test
    fun riderHudScreen_togglesHapticsSmartBatterySaverAndAutoNightCycle() {
        var latestHaptics = true
        var latestSaver = false
        var latestMode = HudThemeMode.NIGHT_HUD

        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = latestMode) {
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 20.0, 0f, 120.0, 1_700_000_000_000L),
                    batteryPercent = 85,
                    ecoRideMode = false,
                    hudThemeMode = latestMode,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = HudNavigationUiState(hasActiveRoute = false),
                    smartHudState = SmartHudUiState.Idle,
                    hudVoiceEnabled = false,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    hudHapticsEnabled = latestHaptics,
                    smartBatterySaverActive = latestSaver,
                    onToggleVoice = {},
                    onToggleHaptics = { latestHaptics = it },
                    onToggleEcoMode = {},
                    onToggleSmartBatterySaver = { latestSaver = it },
                    onSetHudThemeMode = { latestMode = it },
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { _, _, _ -> },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = {},
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_contrast_toggle_button").performClick()
        composeTestRule.onNodeWithTag("hud_haptics_toggle_button").performClick()
        composeTestRule.onNodeWithTag("hud_smart_battery_saver_pill").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(HudThemeMode.AUTO_NIGHT, latestMode)
        assertFalse(latestHaptics)
        assertTrue(latestSaver)
    }

    @Test
    fun riderHudMapCameraHelper_builds3dChaseAnd2dNorthUpSpecs_andRedAutoNightStyle() {
        val fix = LiveGpsFix(53.3811, -1.4701, 64.0, -45f, 240.0, 1_700_000_000_000L)
        val chase = RiderHudMapCameraHelper.computeCameraSpec(fix, is3dChaseMode = true)
        assertEquals(53.3811, chase.target.latitude, 0.0001)
        assertEquals(-1.4701, chase.target.longitude, 0.0001)
        assertEquals(RiderHudMapCameraHelper.CHASE_3D_ZOOM, chase.zoom, 0.01f)
        assertEquals(RiderHudMapCameraHelper.CHASE_3D_TILT, chase.tilt, 0.01f)
        assertEquals(315f, chase.bearing, 0.01f)

        val northUp = RiderHudMapCameraHelper.computeCameraSpec(fix, is3dChaseMode = false)
        assertEquals(RiderHudMapCameraHelper.FLAT_2D_ZOOM, northUp.zoom, 0.01f)
        assertEquals(0f, northUp.tilt, 0.01f)
        assertEquals(0f, northUp.bearing, 0.01f)

        assertEquals(
            AUTO_NIGHT_RED_HUD_MAP_STYLE,
            RiderHudMapCameraHelper.resolveHudMapStyleJson(
                hudThemeMode = HudThemeMode.AUTO_NIGHT,
                isNightSurface = true,
                isAmbientLowLight = true
            )
        )
        assertEquals(
            NIGHT_HUD_MAP_STYLE,
            RiderHudMapCameraHelper.resolveHudMapStyleJson(
                hudThemeMode = HudThemeMode.NIGHT_HUD,
                isNightSurface = true,
                isAmbientLowLight = false
            )
        )
        assertEquals(
            null,
            RiderHudMapCameraHelper.resolveHudMapStyleJson(
                hudThemeMode = HudThemeMode.DAYLIGHT,
                isNightSurface = false,
                isAmbientLowLight = false
            )
        )
    }

    @Test
    fun hasRoadHazardAhead_expandsOnlyWhenRoadIsDangerous() {
        val safeNav = HudNavigationUiState(hasActiveRoute = true, routeName = "Clear Run")
        assertFalse(hasRoadHazardAhead(safeNav, SmartHudUiState.Idle))
        assertFalse(
            hasRoadHazardAhead(
                safeNav,
                SmartHudUiState.Success(
                    SmartHudCallout(
                        priority = "INFO",
                        headline = "Smooth dry asphalt ahead",
                        spokenTip = "Conditions are dry and clear.",
                        paceAction = "HOLD PACE"
                    )
                )
            )
        )
        assertTrue(
            hasRoadHazardAhead(
                safeNav.copy(
                    smartAdvisories = listOf(
                        HudSmartAdvisory("CRITICAL", "Sharp bend", "Slow down", "CORNER GUARD")
                    )
                ),
                SmartHudUiState.Idle
            )
        )
        assertTrue(
            hasRoadHazardAhead(
                safeNav,
                SmartHudUiState.Success(
                    SmartHudCallout(
                        priority = "CAUTION",
                        headline = "Wet gravel ahead",
                        spokenTip = "Ease throttle before apex.",
                        paceAction = "EASE THROTTLE"
                    )
                )
            )
        )
    }

    @Test
    fun riderHudScreen_rendersLive3dMapContainer_toggles2dAndShowsCompactClearRoadWhenSafe() {
        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 52.0, 315f, 185.0, 1_700_000_000_000L),
                    batteryPercent = 88,
                    ecoRideMode = false,
                    hudThemeMode = HudThemeMode.NIGHT_HUD,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = HudNavigationUiState(
                        hasActiveRoute = true,
                        routeName = "Peak Clear Loop",
                        currentStepIndex = 0,
                        totalSteps = 3,
                        currentInstruction = "Continue straight on A57",
                        currentManeuver = "STRAIGHT",
                        distanceToNextTurnMeters = 450,
                        remainingRouteKm = 6.2,
                        remainingEtaMin = 8
                    ),
                    smartHudState = SmartHudUiState.Idle,
                    hudVoiceEnabled = false,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    onToggleVoice = {},
                    onToggleEcoMode = {},
                    onSetHudThemeMode = {},
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { _, _, _ -> },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = {},
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_3d_map_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_map_mode_badge").assertTextContains("3D CHASE", substring = true)
        composeTestRule.onNodeWithTag("hud_map_3d_toggle_button").assertTextContains("3D", substring = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_map_mode_badge").assertTextContains("2D NORTH-UP", substring = true)
        composeTestRule.onNodeWithTag("hud_map_3d_toggle_button").assertTextContains("2D", substring = true)
        composeTestRule.onNodeWithText("No hazards detected ahead").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun ambientLightThreshold_debouncesShortSpikes_untilDwellTimeElapses() {
        // Starts bright (committed = false); brief dark spike (< 2500ms) starts pending timer without flipping
        val spike1 = AmbientLightThreshold.nextStableLowLightState(
            lux = 5f,
            committedLowLight = false,
            pendingTargetState = null,
            pendingSinceMs = 0L,
            nowMs = 1_000L
        )
        assertFalse(spike1.first)
        assertEquals(true, spike1.second)
        assertEquals(1_000L, spike1.third)

        // Still under dwell time at 2_800ms -> stays committed false
        val stillPending = AmbientLightThreshold.nextStableLowLightState(
            lux = 8f,
            committedLowLight = spike1.first,
            pendingTargetState = spike1.second,
            pendingSinceMs = spike1.third,
            nowMs = 2_800L
        )
        assertFalse(stillPending.first)

        // Sustained past 2500ms dwell -> commits to true
        val committed = AmbientLightThreshold.nextStableLowLightState(
            lux = 8f,
            committedLowLight = stillPending.first,
            pendingTargetState = stillPending.second,
            pendingSinceMs = stillPending.third,
            nowMs = 3_600L
        )
        assertTrue(committed.first)
        assertEquals(null, committed.second)
    }

    @Test
    fun speedLimitEstimatorAndAutoMode_renderRoadSignAndIgnoreAmbientSensorFlicker() {
        assertEquals(110, estimateRoadSpeedLimitKmh("Merge onto M1 Motorway", "North Run", hasActiveRoute = true))
        assertEquals(80, estimateRoadSpeedLimitKmh("Continue onto A57 Snake Pass", "Peak Loop", hasActiveRoute = true))
        assertEquals(50, estimateRoadSpeedLimitKmh("Turn left onto Leopold St", "Town Run", hasActiveRoute = true))
        assertEquals(60, estimateRoadSpeedLimitKmh("", "", hasActiveRoute = false))

        var capturedBg: Color? = null
        composeTestRule.setContent {
            // AUTO mode should ignore ambient low-light spikes so it stays rock-solid with system theme
            MotoPackTheme(
                hudThemeMode = HudThemeMode.AUTO,
                isAmbientLowLight = true,
                isRiderHudSurface = true
            ) {
                capturedBg = MaterialTheme.colorScheme.background
                RiderHudScreen(
                    currentUserId = "uid_1",
                    activePack = null,
                    riders = emptyList(),
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 62.0, 90f, 185.0, 1_700_000_000_000L),
                    batteryPercent = 84,
                    ecoRideMode = false,
                    hudThemeMode = HudThemeMode.AUTO,
                    isEffectiveOffline = false,
                    isPlanningRoute = false,
                    hudNav = HudNavigationUiState(
                        hasActiveRoute = true,
                        routeName = "City Loop",
                        currentStepIndex = 0,
                        totalSteps = 4,
                        currentInstruction = "Turn left onto Leopold St",
                        currentManeuver = "TURN_LEFT",
                        distanceToNextTurnMeters = 180,
                        remainingRouteKm = 4.2,
                        remainingEtaMin = 9
                    ),
                    smartHudState = SmartHudUiState.Idle,
                    hudVoiceEnabled = false,
                    isSosActive = false,
                    sosLastBroadcastMs = null,
                    ambientLightState = AmbientLightState(
                        lux = 2f,
                        hasLightSensor = true,
                        isLowLightNight = true
                    ),
                    onToggleVoice = {},
                    onToggleEcoMode = {},
                    onSetHudThemeMode = {},
                    onStepDelta = {},
                    onResetAutoStep = {},
                    onQuickPlanPreset = { _, _, _ -> },
                    onRouteToPackLeader = {},
                    onOpenRoutePlanner = {},
                    onRunSmartScan = {},
                    onTriggerSos = {},
                    onStandDownSos = {},
                    onExitHud = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(DayBackground, capturedBg)
        composeTestRule.onNodeWithTag("hud_speed_limit_sign").performScrollTo().assertIsDisplayed().assertTextContains("50", substring = true)
        composeTestRule.onNodeWithText("4.2 km • 9 min").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_speed_value").performScrollTo().assertTextContains("62", substring = true)
    }
}

