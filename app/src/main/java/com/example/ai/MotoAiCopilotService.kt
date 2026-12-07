package com.example.ai

import android.util.Log
import com.example.data.model.DecryptedRiderState
import com.example.data.remote.ComputedMotoRoute
import com.example.data.remote.RiderLiveWeatherAlert
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MotoAiCopilot"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiSafetyBriefing(
    val riskLevel: String, // "LOW", "MODERATE", "HIGH"
    val headline: String,
    val tacticalAdvice: List<String>,
    val suggestedAction: String
)

sealed interface AiCopilotUiState {
    data object Idle : AiCopilotUiState
    data object Loading : AiCopilotUiState
    data class Streaming(val text: String) : AiCopilotUiState
    data class Success(val text: String) : AiCopilotUiState
    data class Error(val message: String) : AiCopilotUiState
}

sealed interface AiBriefingUiState {
    data object Idle : AiBriefingUiState
    data object Loading : AiBriefingUiState
    data class Success(val briefing: AiSafetyBriefing) : AiBriefingUiState
    data class Error(val message: String) : AiBriefingUiState
}

data class SmartHudCallout(
    val priority: String, // "INFO", "CAUTION", "CRITICAL"
    val headline: String,
    val spokenTip: String,
    val paceAction: String
)

sealed interface SmartHudUiState {
    data object Idle : SmartHudUiState
    data object Loading : SmartHudUiState
    data class Success(val callout: SmartHudCallout) : SmartHudUiState
    data class Error(val message: String) : SmartHudUiState
}

class MotoAiCopilotService {

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are Moto AI, a helpful, friendly riding assistant. " +
                        "Answer any question clearly in plain language — routes, weather, road hazards, motorcycle maintenance, riding gear, fuel stops, or general riding help. " +
                        "Keep answers concise and easy to read on a phone or hear over a helmet headset."
                )
            },
            generationConfig = generationConfig {
                temperature = 0.4f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val briefingSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "riskLevel" to Schema.enumeration(
                    values = listOf("LOW", "MODERATE", "HIGH"),
                    description = "Overall motorcycle riding risk right now"
                ),
                "headline" to Schema.string(
                    description = "One-sentence tactical summary of current pack and weather conditions"
                ),
                "tacticalAdvice" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 4 concise bullet recommendations for the riders"
                ),
                "suggestedAction" to Schema.string(
                    description = "Single immediate action for the pack leader"
                )
            )
        )
    }

    private fun createBriefingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = briefingSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBriefingModel by lazy {
        createBriefingModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackBriefingModel by lazy {
        createBriefingModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val hudCalloutSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "priority" to Schema.enumeration(
                    values = listOf("INFO", "CAUTION", "CRITICAL"),
                    description = "Urgency of the HUD callout based on turn sharpness, speed, weather, and pack status"
                ),
                "headline" to Schema.string(
                    description = "Ultra-short glanceable HUD alert headline (max 8 words)"
                ),
                "spokenTip" to Schema.string(
                    description = "Concise one-sentence voice intercom callout for a helmet speaker (max 22 words)"
                ),
                "paceAction" to Schema.enumeration(
                    values = listOf("HOLD PACE", "EASE THROTTLE", "FUEL SOON", "REGROUP PACK", "WET GRIP"),
                    description = "Immediate single action badge for the rider"
                )
            )
        )
    }

    private val hudCalloutModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.3f
                maxOutputTokens = 2048
                responseMimeType = "application/json"
                responseSchema = hudCalloutSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSafetyBriefing(
        packName: String?,
        weather: RiderLiveWeatherAlert?,
        riders: List<DecryptedRiderState>,
        plannedRoute: ComputedMotoRoute?,
        isOffline: Boolean
    ): AiSafetyBriefing {
        val prompt = buildContextPrompt(
            userQuestion = "Generate a structured motorcycle convoy safety & tactical briefing based on our live telemetry below.",
            packName = packName,
            weather = weather,
            riders = riders,
            plannedRoute = plannedRoute,
            isOffline = isOffline
        )

        val rawJson = runWithFallback(
            primary = primaryBriefingModel,
            fallback = fallbackBriefingModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) {
                    buffer.append(piece)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI briefing model returned an empty response.")
        }
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = JSONObject(cleaned)
        val adviceArr = json.getJSONArray("tacticalAdvice")
        val adviceList = (0 until adviceArr.length()).map { adviceArr.getString(it) }

        return AiSafetyBriefing(
            riskLevel = json.getString("riskLevel"),
            headline = json.getString("headline"),
            tacticalAdvice = adviceList,
            suggestedAction = json.getString("suggestedAction")
        )
    }

    suspend fun generateSmartHudCallout(
        speedKmh: Double,
        nextTurnInstruction: String?,
        nextTurnDistanceMeters: Int?,
        batteryPercent: Int,
        packName: String?,
        weather: RiderLiveWeatherAlert?,
        riders: List<DecryptedRiderState>,
        plannedRoute: ComputedMotoRoute?,
        isOffline: Boolean
    ): SmartHudCallout {
        val baseContext = buildContextPrompt(
            userQuestion = "Produce an immediate glanceable Rider HUD callout and brief helmet intercom spoken tip.",
            packName = packName,
            weather = weather,
            riders = riders,
            plannedRoute = plannedRoute,
            isOffline = isOffline
        )
        val hudSpecific = buildString {
            appendLine(baseContext)
            appendLine()
            appendLine("--- RIDER HUD LIVE SNAPSHOT ---")
            appendLine("Current GPS Speed: ${speedKmh.toInt()} km/h | Phone Battery: $batteryPercent%")
            if (!nextTurnInstruction.isNullOrBlank()) {
                appendLine("Upcoming Turn: $nextTurnInstruction in ${nextTurnDistanceMeters ?: 0} m")
            } else {
                appendLine("Active Turn-by-Turn Route: None selected")
            }
        }
        val response = withTimeout(20_000L) {
            hudCalloutModel.generateContent(hudSpecific)
        }
        val rawJson = response.text
            ?: throw IllegalStateException("Smart HUD model returned an empty response.")
        val json = JSONObject(rawJson)
        return SmartHudCallout(
            priority = json.getString("priority"),
            headline = json.getString("headline"),
            spokenTip = json.getString("spokenTip"),
            paceAction = json.getString("paceAction")
        )
    }

    fun streamRiderCopilotAnswer(
        question: String,
        packName: String?,
        weather: RiderLiveWeatherAlert?,
        riders: List<DecryptedRiderState>,
        plannedRoute: ComputedMotoRoute?,
        isOffline: Boolean
    ): Flow<AiCopilotUiState> = flow {
        emit(AiCopilotUiState.Loading)
        try {
            val prompt = buildContextPrompt(
                userQuestion = question,
                packName = packName,
                weather = weather,
                riders = riders,
                plannedRoute = plannedRoute,
                isOffline = isOffline
            )
            val fullText = runWithFallback(
                primary = primaryChatModel,
                fallback = fallbackChatModel
            ) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(AiCopilotUiState.Streaming(accumulated.toString()))
                    }
                }
                accumulated.toString()
            }
            if (fullText.isNotBlank()) {
                emit(AiCopilotUiState.Success(fullText))
            } else {
                emit(AiCopilotUiState.Error("AI returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Copilot streaming timed out", e)
            emit(AiCopilotUiState.Error("AI response timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic error", e)
            emit(AiCopilotUiState.Error(e.localizedMessage ?: "AI Copilot request failed."))
        }
    }

    private fun buildContextPrompt(
        userQuestion: String,
        packName: String?,
        weather: RiderLiveWeatherAlert?,
        riders: List<DecryptedRiderState>,
        plannedRoute: ComputedMotoRoute?,
        isOffline: Boolean
    ): String = buildString {
        appendLine("Rider Request: $userQuestion")
        appendLine()
        appendLine("--- LIVE CONVOY TELEMETRY ---")
        appendLine("Pack: ${packName ?: "Solo Ride"} (${riders.size} active riders)")
        appendLine("Network Mode: ${if (isOffline) "Offline / Dead-Zone" else "Online"}")

        if (riders.isNotEmpty()) {
            val maxSep = riders.maxOfOrNull { it.distanceFromMeKm } ?: 0.0
            val minBatt = riders.minOfOrNull { it.batteryPercent } ?: 100
            appendLine("Max Rider Separation: ${String.format("%.1f", maxSep)} km | Lowest Phone Battery: $minBatt%")
            riders.take(6).forEach { r ->
                appendLine("  - ${r.displayName} (${r.bikeModel}): ${String.format("%.1f", r.distanceFromMeKm)} km away, ${r.speedKmh.toInt()} km/h, Alt ${r.altitudeM.toInt()}m, Batt ${r.batteryPercent}%")
            }
        }

        appendLine()
        appendLine("--- REAL-TIME WEATHER ---")
        if (weather != null) {
            appendLine("Location: ${weather.locationName} (${weather.providerLabel})")
            appendLine("Severity: ${weather.severity} | ${weather.alertHeadline}")
            appendLine("Temp: ${weather.tempCelsius.toInt()}°C | Wind: ${weather.windSpeedKmh.toInt()} km/h (gusts ${weather.windGustKmh.toInt()} km/h) | Rain: ${String.format("%.1f", weather.rainMmPerHour)} mm/h")
        } else {
            appendLine("Weather feed pending.")
        }

        if (plannedRoute != null) {
            appendLine()
            appendLine("--- PLANNED ROUTE ---")
            appendLine("Route: ${plannedRoute.routeName} (${String.format("%.1f", plannedRoute.distanceKm)} km, ${plannedRoute.durationMin} min, +${plannedRoute.trafficDelayMin}m traffic)")
            appendLine("Elevation: Peak ${plannedRoute.maxElevationM.toInt()}m, Total Climb +${plannedRoute.totalAscentM.toInt()}m")
            appendLine("Fuel Stops Found: ${plannedRoute.fuelStations.size} (${plannedRoute.fuelStations.take(3).joinToString { it.name }})")
            if (plannedRoute.weatherWarnings.isNotEmpty()) {
                appendLine("Corridor Hazards: ${plannedRoute.weatherWarnings.joinToString(" | ") { "${it.locationLabel}: ${it.headline}" }}")
            }
        }
    }
}
