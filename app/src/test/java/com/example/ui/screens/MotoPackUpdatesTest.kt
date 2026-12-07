package com.example.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiBriefingUiState
import com.example.ai.AiCopilotUiState
import com.example.ai.ScenicRouteSuggesterService
import com.example.data.local.RiderSettings
import com.example.data.model.BikerBrewCatalog
import com.example.data.model.PassportStamp
import com.example.data.remote.PlaceSearchSuggestion
import com.example.location.LiveGpsFix
import com.example.ui.theme.HudThemeMode
import com.example.ui.theme.LARGE_FONT_SCALE_MULTIPLIER
import com.example.ui.theme.MotoPackTheme
import com.example.ui.viewmodel.HudNavigationUiState
import com.example.util.DistanceUnit
import com.example.util.RiderUnits
import com.example.util.SpeedUnit
import com.example.util.TemperatureUnit
import com.example.util.UnitFormatter
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class MotoPackUpdatesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun passportDistanceThresholds_enforceHalfKmGate_quarterKmVerify_andUnstamp() {
        assertTrue(BikerBrewCatalog.canStampAtDistanceKm(0.0))
        assertTrue(BikerBrewCatalog.canStampAtDistanceKm(0.50))
        assertFalse(BikerBrewCatalog.canStampAtDistanceKm(0.51))

        assertTrue(BikerBrewCatalog.isExactVerificationRangeKm(0.25))
        assertFalse(BikerBrewCatalog.isExactVerificationRangeKm(0.26))

        val firstStop = BikerBrewCatalog.passportStops[0]
        val secondStop = BikerBrewCatalog.passportStops[1]
        var unstampedId = ""

        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                EventsAndPassportScreen(
                    currentUserId = "rider_1",
                    myGpsFix = LiveGpsFix(
                        lat = firstStop.lat,
                        lng = firstStop.lng,
                        speedKmh = 0.0,
                        headingDeg = 0f,
                        altitudeM = 150.0,
                        timestampMs = System.currentTimeMillis()
                    ),
                    passportStamps = listOf(
                        PassportStamp(
                            id = firstStop.id,
                            userId = "rider_1",
                            locationId = firstStop.id,
                            locationName = firstStop.name,
                            stampCode = firstStop.passportStampCode,
                            verifiedGps = true
                        )
                    ),
                    personalEvents = emptyList(),
                    packEvents = emptyList(),
                    onStampLocation = { _, _ -> },
                    onUnstampLocation = { unstampedId = it.id },
                    onCreateEvent = { _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleRsvp = {},
                    onRouteToDestination = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify aligned buttons on first event card (non-overlapping, aligned row)
        val firstEvent = BikerBrewCatalog.curatedCommunityEvents.first()
        val rsvpBounds = composeTestRule.onNodeWithTag("rsvp_event_${firstEvent.id}").fetchSemanticsNode().boundsInRoot
        val routeBounds = composeTestRule.onNodeWithTag("event_route_${firstEvent.id}").fetchSemanticsNode().boundsInRoot
        assertTrue(abs(rsvpBounds.top - routeBounds.top) < 8f)
        assertTrue(routeBounds.left >= rsvpBounds.right)

        // Switch to Brew Passport tab
        composeTestRule.onNodeWithTag("events_tab_passport").performClick()
        composeTestRule.waitForIdle()

        // Second stop (> 0.50 km away) must have disabled stamp button
        composeTestRule.onNodeWithTag("checkin_location_${secondStop.id}")
            .performScrollTo()
            .assertIsNotEnabled()

        // Already-stamped first stop remains enabled -> opens dialog -> Unstamp fires callback
        composeTestRule.onNodeWithTag("checkin_location_${firstStop.id}")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_unstamp_passport_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(firstStop.id, unstampedId)
    }

    @Test
    fun unitFormatter_andHudTelemetryGrid_renderMphMiAndFahrenheit() {
        assertEquals("62 mph", UnitFormatter.formatSpeed(100.0, SpeedUnit.MPH))
        assertEquals("100 km/h", UnitFormatter.formatSpeed(100.0, SpeedUnit.KMH))
        assertEquals("68°F", UnitFormatter.formatTemperature(20.0, TemperatureUnit.F))
        assertTrue(UnitFormatter.formatDistanceKm(10.0, DistanceUnit.MI).contains("mi"))

        val units = RiderUnits(
            speedUnit = SpeedUnit.MPH,
            distanceUnit = DistanceUnit.MI,
            temperatureUnit = TemperatureUnit.F
        )
        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                RiderHudTelemetryGrid(
                    myGpsFix = LiveGpsFix(53.38, -1.47, speedKmh = 96.6, headingDeg = 0f, altitudeM = 120.0, timestampMs = 0L),
                    hudNav = HudNavigationUiState(
                        hasActiveRoute = true,
                        routeName = "Peak District Pass",
                        distanceToNextTurnMeters = 450,
                        remainingRouteKm = 16.1,
                        remainingEtaMin = 18
                    ),
                    batteryPercent = 85,
                    ecoRideMode = false,
                    onToggleEcoMode = {},
                    units = units
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_telemetry_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("mph", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("mi", substring = true).assertIsDisplayed()
    }

    @Test
    fun largeFontMode_scalesDensity_andQuickSettingsSwitchesWork() {
        var capturedScale = 1f
        var toggledLargeFont: Boolean? = null
        var selectedSpeed: SpeedUnit? = null

        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD, largeFontMode = true) {
                capturedScale = LocalDensity.current.fontScale
                RiderQuickSettingsSheet(
                    settings = RiderSettings(largeFontMode = true, speedUnit = SpeedUnit.KMH),
                    onSetLargeFontMode = { toggledLargeFont = it },
                    onSetSpeedUnit = { selectedSpeed = it },
                    onSetDistanceUnit = {},
                    onSetTemperatureUnit = {},
                    onSetHudThemeMode = {},
                    onSetHudHaptics = {},
                    onSetSmartBatterySaver = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(capturedScale >= LARGE_FONT_SCALE_MULTIPLIER - 0.05f)
        composeTestRule.onNodeWithTag("large_font_toggle_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("unit_speed_mph").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(false, toggledLargeFont)
        assertEquals(SpeedUnit.MPH, selectedSpeed)
    }

    @Test
    fun routePlanner_supportsOriginDestinationSwap_andLiveSuggestions() {
        var plannedOrigin = ""
        var plannedDest = ""
        val mockSuggestions = listOf(
            PlaceSearchSuggestion(
                name = "Snake Pass Summit (A57)",
                subtitle = "Peak District National Park",
                lat = 53.4339,
                lng = -1.8732,
                isCuratedPass = true,
                sourceTag = "Pass"
            )
        )

        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                RoutePlannerScreen(
                    myGpsFix = LiveGpsFix(53.3811, -1.4701, 0.0, 0f, 150.0, 0L),
                    plannedRoute = null,
                    isPlanning = false,
                    savedOfflineRoutes = emptyList(),
                    isEffectiveOffline = false,
                    recentRouteSearches = listOf("Cat & Fiddle Pass"),
                    onSuggestRoutes = { mockSuggestions },
                    onPlanRoute = { _, _, _ -> },
                    onPlanRouteWithOrigin = { orig, _, _, dest, _ ->
                        plannedOrigin = orig
                        plannedDest = dest
                    },
                    onSaveRouteOffline = {},
                    onLoadOfflineRoute = {},
                    onBroadcastWeatherAlert = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("route_origin_input").performScrollTo().performTextReplacement("Sheffield Station")
        composeTestRule.onNodeWithTag("route_destination_input").performScrollTo().performTextReplacement("Snake")
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            runCatching {
                composeTestRule.onNodeWithTag("route_suggestion_0").assertExists()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("route_suggestion_0").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Sheffield Station", plannedOrigin)
        assertEquals("Snake Pass Summit (A57)", plannedDest)
    }

    @Test
    fun aiCopilotSheet_showsSimpleAskUiWithMicAndVoiceToggle() {
        var asked = ""
        composeTestRule.setContent {
            MotoPackTheme(hudThemeMode = HudThemeMode.NIGHT_HUD) {
                AiCopilotBottomSheet(
                    weatherAlert = null,
                    briefingState = AiBriefingUiState.Idle,
                    copilotState = AiCopilotUiState.Idle,
                    onRunBriefing = {},
                    onAskQuestion = { asked = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_copilot_tts_toggle").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("ai_copilot_mic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_copilot_input").performTextReplacement("Is A57 clear of fog?")
        composeTestRule.onNodeWithTag("ai_copilot_send_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Is A57 clear of fog?", asked)
    }

    @Test
    fun scenicSuggester_formatsTimeoutCancellationExceptionCleanly() {
        runBlocking {
            var caughtTimeout: TimeoutCancellationException? = null
            try {
                withTimeout(5L) {
                    delay(200L)
                }
            } catch (t: TimeoutCancellationException) {
                caughtTimeout = t
            }
            val msg = ScenicRouteSuggesterService.formatErrorMessage(caughtTimeout!!)
            assertTrue(msg.contains("timed out", ignoreCase = true) || msg.contains("slow", ignoreCase = true))
        }
    }
}
