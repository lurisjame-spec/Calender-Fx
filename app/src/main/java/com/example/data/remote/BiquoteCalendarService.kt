package com.example.data.remote

import com.example.data.local.EconomicEventEntity
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.abs

/**
 * Free, keyless multi-currency macroeconomic calendar REST API (biquote.io/api/calendar).
 * Covers major Forex economies (USD, EUR, GBP, JPY, AUD, NZD, CAD, CHF, CNY) with
 * actual, forecast, previous, revisedPrevious, importance, and timeMode fields.
 *
 * Notice: Never fabricates missing forecast/actual figures. Null JSON fields remain null.
 */
class BiquoteCalendarService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    companion object {
        const val SOURCE_NAME = "Biquote Calendar API"
        const val MAJOR_FX_COUNTRIES = "US,EU,GB,JP,AU,NZ,CA,CH,CN"

        private val COUNTRY_TO_CURRENCY = mapOf(
            "US" to "USD", "EU" to "EUR", "DE" to "EUR", "FR" to "EUR", "IT" to "EUR", "ES" to "EUR",
            "GB" to "GBP", "UK" to "GBP", "JP" to "JPY", "AU" to "AUD", "NZ" to "NZD",
            "CA" to "CAD", "CH" to "CHF", "CN" to "CNY"
        )

        private val COUNTRY_NAMES = mapOf(
            "US" to "United States", "EU" to "Euro Area", "GB" to "United Kingdom",
            "JP" to "Japan", "AU" to "Australia", "NZ" to "New Zealand",
            "CA" to "Canada", "CH" to "Switzerland", "CN" to "China",
            "DE" to "Germany", "FR" to "France", "IT" to "Italy", "ES" to "Spain"
        )
    }

    suspend fun fetchCalendarRange(
        fromDate: LocalDate,
        toDate: LocalDate,
        countries: String = MAJOR_FX_COUNTRIES
    ): ApiResult<List<EconomicEventEntity>> = withContext(Dispatchers.IO) {
        val url = "https://biquote.io/api/calendar?from=$fromDate&to=$toDate&countries=$countries"
        try {
            val fetchedAt = System.currentTimeMillis()
            val body = NetworkClient.executeWithRetry {
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 429) {
                        throw RateLimitException("Biquote Calendar rate limit reached (HTTP 429).")
                    }
                    if (!resp.isSuccessful) {
                        throw java.io.IOException("Biquote HTTP ${resp.code}")
                    }
                    resp.body?.string().orEmpty()
                }
            }
            val array = parseRootArray(body)
                ?: return@withContext ApiResult.Error(SOURCE_NAME, "Unexpected JSON structure from calendar feed.")

            val entities = mutableListOf<EconomicEventEntity>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                parseEventObject(obj, fetchedAt)?.let { entities.add(it) }
            }
            ApiResult.Success(
                data = entities.distinctBy { it.id }.sortedBy { it.releaseTimeEpochMs },
                source = SOURCE_NAME,
                fetchedAtMs = fetchedAt
            )
        } catch (e: RateLimitException) {
            ApiResult.Error(SOURCE_NAME, e.message ?: "Rate limited", isRateLimited = true)
        } catch (e: Exception) {
            ApiResult.Error(SOURCE_NAME, e.localizedMessage ?: "Failed to fetch live economic calendar.")
        }
    }

    internal fun parseJsonPayload(body: String, fetchedAt: Long): List<EconomicEventEntity> {
        val array = parseRootArray(body) ?: return emptyList()
        val entities = mutableListOf<EconomicEventEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parseEventObject(obj, fetchedAt)?.let { entities.add(it) }
        }
        return entities.distinctBy { it.id }.sortedBy { it.releaseTimeEpochMs }
    }

    private fun parseRootArray(raw: String): JSONArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("events") ?: root.optJSONArray("data")
            }
            else -> null
        }
    }

    private fun parseEventObject(obj: JSONObject, fetchedAt: Long): EconomicEventEntity? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null

        val timeRaw = obj.optString("time", "").trim()
        val epochMs = parseIsoEpochMs(timeRaw) ?: return null

        val countryCode = obj.optString("countryCode", "US").trim().uppercase(Locale.US)
            .let { if (it == "UK") "GB" else it }
        val currency = obj.optString("currency", "").trim().uppercase(Locale.US)
            .ifEmpty { COUNTRY_TO_CURRENCY[countryCode] ?: "USD" }
        val eventType = obj.optString("type", "indicator").trim().lowercase(Locale.US)
        val importanceRaw = obj.optString("importance", "low").trim().lowercase(Locale.US)
        val impact = when {
            eventType == "holiday" -> ImpactLevel.HOLIDAY
            importanceRaw == "high" -> ImpactLevel.HIGH
            importanceRaw == "medium" || importanceRaw == "med" -> ImpactLevel.MEDIUM
            importanceRaw == "holiday" -> ImpactLevel.HOLIDAY
            else -> ImpactLevel.LOW
        }
        val timeMode = obj.optString("timeMode", "exact").trim().lowercase(Locale.US)
            .ifEmpty { if (eventType == "holiday") "date" else "exact" }

        val unitRaw = obj.optString("unit", "").trim().lowercase(Locale.US)
        val multiplierRaw = obj.optString("multiplier", "").trim().lowercase(Locale.US)
        val suffix = resolveDisplaySuffix(unitRaw, multiplierRaw)

        val actualStr = formatValue(obj, "actual", suffix)
        val forecastStr = formatValue(obj, "forecast", suffix)
        val previousStr = formatValue(obj, "previous", suffix)
        val revisedPrevStr = formatValue(obj, "revisedPrevious", suffix)

        val rawId = obj.optString("eventId", "").trim()
        val stableId = if (rawId.isNotEmpty()) {
            "BQ_${rawId.replace(':', '_')}"
        } else {
            "BQ_${currency}_${epochMs}_${name.hashCode().toUInt()}"
        }

        val category = inferCategory(name, eventType)
        val countryName = COUNTRY_NAMES[countryCode] ?: countryCode
        val description = buildDescription(name, countryName, currency, eventType, unitRaw, multiplierRaw, timeMode)

        return EconomicEventEntity(
            id = stableId,
            seriesCode = currency + "_" + name.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), "_").take(24),
            title = name,
            titleMy = name,
            country = countryName,
            countryCode = countryCode,
            currency = currency,
            categoryName = category.name,
            impactName = impact.name,
            releaseTimeEpochMs = epochMs,
            actualValue = actualStr,
            forecastValue = forecastStr,
            previousValue = previousStr,
            previousRevisedValue = revisedPrevStr,
            unit = suffix.ifEmpty { unitRaw.replaceFirstChar { it.uppercase() } },
            descriptionEn = description,
            descriptionMy = description,
            source = SOURCE_NAME,
            isLiveVerified = true,
            observedXauReaction = null,
            observedDxyReaction = null,
            observedUs10yReaction = null,
            observedRealYieldReaction = null,
            lastSyncedEpochMs = fetchedAt,
            alertEnabled = impact == ImpactLevel.HIGH,
            timeMode = timeMode,
            eventType = eventType
        )
    }

    private fun parseIsoEpochMs(raw: String): Long? {
        if (raw.isEmpty()) return null
        return try {
            Instant.parse(raw).toEpochMilli()
        } catch (_: Exception) {
            try {
                OffsetDateTime.parse(raw).toInstant().toEpochMilli()
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Per Biquote API contract, never multiply numeric values programmatically;
     * use multiplier strictly as a compact display suffix.
     */
    private fun resolveDisplaySuffix(unit: String, multiplier: String): String {
        return when {
            unit == "percent" || unit == "%" -> "%"
            multiplier.startsWith("tril") -> "T"
            multiplier.startsWith("bil") -> "B"
            multiplier.startsWith("mil") -> "M"
            multiplier.startsWith("thou") -> "K"
            else -> ""
        }
    }

    private fun formatValue(obj: JSONObject, key: String, suffix: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key) ?: return null
        val formattedNumber = when (raw) {
            is Number -> {
                val d = raw.toDouble()
                if (d.isNaN() || d.isInfinite()) return null
                formatCompactNumber(d)
            }
            is String -> {
                val s = raw.trim()
                if (s.isEmpty() || s.equals("null", ignoreCase = true)) return null
                val parsed = s.toDoubleOrNull()
                if (parsed != null) formatCompactNumber(parsed) else return s
            }
            else -> return null
        }
        return if (suffix.isNotEmpty() && !formattedNumber.endsWith(suffix)) {
            "$formattedNumber$suffix"
        } else {
            formattedNumber
        }
    }

    private fun formatCompactNumber(d: Double): String {
        val absVal = abs(d)
        return when {
            d % 1.0 == 0.0 -> String.format(Locale.US, "%.0f", d)
            absVal >= 100.0 -> String.format(Locale.US, "%.1f", d)
            else -> String.format(Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')
        }
    }

    private fun inferCategory(name: String, eventType: String): EventCategory {
        val lower = name.lowercase(Locale.US)
        return when {
            eventType == "holiday" || lower.contains("holiday") -> EventCategory.GEOPOLITICAL
            lower.contains("cpi") || lower.contains("pce") || lower.contains("ppi") ||
                lower.contains("inflation") || lower.contains("price index") || lower.contains("hicp") -> EventCategory.INFLATION
            lower.contains("payroll") || lower.contains("employment") || lower.contains("unemployment") ||
                lower.contains("jobless") || lower.contains("claims") || lower.contains("adp") ||
                lower.contains("wage") || lower.contains("earnings") || lower.contains("jolts") ||
                lower.contains("claimant") -> EventCategory.EMPLOYMENT
            lower.contains("fomc") || lower.contains("fed ") || lower.contains("powell") ||
                lower.contains("ecb") || lower.contains("lagarde") || lower.contains("boe") ||
                lower.contains("bailey") || lower.contains("boj") || lower.contains("ueda") ||
                lower.contains("rba") || lower.contains("rbnz") || lower.contains("boc") ||
                lower.contains("snb") || lower.contains("pboc") || lower.contains("interest rate") ||
                lower.contains("cash rate") || lower.contains("policy rate") || lower.contains("minutes") ||
                lower.contains("speaks") || lower.contains("press conference") || lower.contains("monetary policy") -> EventCategory.FEDERAL_RESERVE
            lower.contains("auction") || lower.contains("bond") || lower.contains("treasury") ||
                lower.contains("bill") || lower.contains("note") || lower.contains("gilt") || lower.contains("bund") -> EventCategory.TREASURY_BOND
            else -> EventCategory.ECONOMIC_GROWTH
        }
    }

    private fun buildDescription(
        name: String,
        country: String,
        currency: String,
        type: String,
        unit: String,
        multiplier: String,
        timeMode: String
    ): String {
        val typeLabel = type.replaceFirstChar { it.uppercase() }
        val unitText = listOf(unit, multiplier).filter { it.isNotBlank() }.joinToString(" · ")
        val modeNote = when (timeMode) {
            "tentative" -> " Schedule time is tentative."
            "date", "notime" -> " All-day / date-only release."
            else -> ""
        }
        return "$typeLabel for $country ($currency): $name." +
            (if (unitText.isNotBlank()) " Unit: $unitText." else "") +
            modeNote
    }

    private class RateLimitException(message: String) : Exception(message)
}
