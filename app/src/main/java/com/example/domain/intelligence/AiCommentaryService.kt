package com.example.domain.intelligence

import android.util.Log
import com.example.domain.model.AppLanguage
import com.example.domain.model.EconomicEvent
import com.example.domain.model.GoldImpactAnalysis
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiMacroBrief(
    val headline: String,
    val transmissionMechanism: String,
    val bullCaseDrivers: List<String>,
    val bearCaseDrivers: List<String>,
    val watchPoints: String,
    val dataGapNote: String,
    val modelUsed: String
)

private const val TAG = "AiCommentaryService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiCommentaryService {

    private val briefSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Concise institutional macro headline (no Buy/Sell advice)"),
            "transmissionMechanism" to Schema.string(description = "How this release interacts with USD, real yields, Fed policy, and XAUUSD"),
            "bullCaseDrivers" to Schema.array(items = Schema.string(), description = "2-3 objective scenarios where this event creates bullish Gold pressure"),
            "bearCaseDrivers" to Schema.array(items = Schema.string(), description = "2-3 objective scenarios where this event creates bearish Gold pressure"),
            "watchPoints" to Schema.string(description = "Sub-components, revisions, or correlated rates traders should observe"),
            "dataGapNote" to Schema.string(description = "Explicit statement of any missing live data or forecast feeds")
        )
    )

    private val systemPrompt = content("system") {
        text(
            """
            You are an institutional macroeconomic research analyst writing strictly analytical context for professional Gold (XAUUSD) traders.
            Rules:
            - Never issue Buy, Sell, entry, stop-loss, or price-target recommendations.
            - Never fabricate live prices, consensus forecasts, or historical values that are not supplied in the prompt.
            - Explicitly acknowledge any missing data fields.
            - Never assume strong data always lowers Gold or weak data always raises Gold; explain real-yield, inflation-expectation, and Fed-policy channels.
            - Stay crisp, objective, and terminal-grade.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = briefSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun generateBrief(
        event: EconomicEvent,
        analysis: GoldImpactAnalysis,
        language: AppLanguage
    ): Result<AiMacroBrief> {
        val langInstruction = if (language == AppLanguage.MYANMAR) {
            "Respond strictly in clear, professional Myanmar (Burmese) language while keeping financial tickers (XAUUSD, DXY, CPI, NFP, FOMC, TIPS, US10Y) in English."
        } else {
            "Respond in concise, institutional English."
        }
        val prompt = """
            $langInstruction

            Event: ${event.title} (${event.source})
            Category: ${event.category.labelEn} | Impact: ${event.impact.labelEn}
            Description: ${event.descriptionEn}
            Current Pressure Classification: ${analysis.pressure.labelEn}

            Verified Facts:
            ${analysis.historicalFacts.joinToString("\n") { "- $it" }}

            Observed Market Context:
            ${if (analysis.observedMarketReaction.isEmpty()) "- No live market quotes synced yet." else analysis.observedMarketReaction.joinToString("\n") { "- $it" }}

            Missing / Unconfigured Data:
            ${if (analysis.missingDataNotices.isEmpty()) "- None reported." else analysis.missingDataNotices.joinToString("\n") { "- $it" }}
        """.trimIndent()

        return try {
            val (json, modelName) = runWithFallback { model, name ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString() to name
            }
            if (json.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty commentary response."))
            }
            val obj = JSONObject(json)
            val bulls = obj.optJSONArray("bullCaseDrivers")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }.orEmpty()
            val bears = obj.optJSONArray("bearCaseDrivers")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }.orEmpty()

            Result.success(
                AiMacroBrief(
                    headline = obj.optString("headline"),
                    transmissionMechanism = obj.optString("transmissionMechanism"),
                    bullCaseDrivers = bulls,
                    bearCaseDrivers = bears,
                    watchPoints = obj.optString("watchPoints"),
                    dataGapNote = obj.optString("dataGapNote"),
                    modelUsed = modelName
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI commentary timed out after failover", e)
            Result.failure(Exception("AI commentary timed out. Check connection and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI commentary generation failed", e)
            Result.failure(e)
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel, String) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, "gemini-4-hydrogen") }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, "gemini-3.5-flash-lite") }
    }
}
