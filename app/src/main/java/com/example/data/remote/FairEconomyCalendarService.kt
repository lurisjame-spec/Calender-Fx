package com.example.data.remote

import com.example.data.local.EconomicEventEntity
import com.example.domain.model.EventCategory
import com.example.domain.model.ImpactLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.OffsetDateTime
import java.util.Locale

/**
 * Fallback public weekly Forex calendar JSON feed (FairEconomy / Forex Factory export).
 * Enforces a strict 5-minute client-side cooldown to respect FairEconomy's 2 req/5 min limit.
 */
class FairEconomyCalendarService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    companion object {
        const val SOURCE_NAME = "FairEconomy Weekly Feed"
        private const val THIS_WEEK_URL = "https://nfs.faireconomy.media/ff_calendar_thisweek.json"
        private const val NEXT_WEEK_URL = "https://nfs.faireconomy.media/ff_calendar_nextweek.json"
        private const val COOLDOWN_MS = 5 * 60 * 1000L

        private val CURRENCY_TO_COUNTRY = mapOf(
            "USD" to ("US" to "United States"),
            "EUR" to ("EU" to "Euro Area"),
            "GBP" to ("GB" to "United Kingdom"),
            "JPY" to ("JP" to "Japan"),
            "AUD" to ("AU" to "Australia"),
            "NZD" to ("NZ" to "New Zealand"),
            "CAD" to ("CA" to "Canada"),
            "CHF" to ("CH" to "Switzerland"),
            "CNY" to ("CN" to "China")
        )
    }

    @Volatile
    private var lastThisWeekFetchMs: Long = 0L

    @Volatile
    private var lastNextWeekFetchMs: Long = 0L

    suspend fun fetchThisWeek(forceIgnoreCooldown: Boolean = false): ApiResult<List<EconomicEventEntity>> =
        fetchFeed(THIS_WEEK_URL, isNextWeek = false, forceIgnoreCooldown = forceIgnoreCooldown)

    suspend fun fetchNextWeek(forceIgnoreCooldown: Boolean = false): ApiResult<List<EconomicEventEntity>> =
        fetchFeed(NEXT_WEEK_URL, isNextWeek = true, forceIgnoreCooldown = forceIgnoreCooldown)

    private suspend fun fetchFeed(
        url: String,
        isNextWeek: Boolean,
        forceIgnoreCooldown: Boolean
    ): ApiResult<List<EconomicEventEntity>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val last = if (isNextWeek) lastNextWeekFetchMs else lastThisWeekFetchMs
        if (!forceIgnoreCooldown && last > 0L && now - last < COOLDOWN_MS) {
            return@withContext ApiResult.Error(
                SOURCE_NAME,
                "Cooldown active (5 min limit) — displaying cached weekly calendar.",
                isRateLimited = true
            )
        }
        try {
            val req = Request.Builder().url(url).get().build()
            val body = client.newCall(req).execute().use { resp ->
                if (resp.code == 429) {
                    return@withContext ApiResult.Error(
                        SOURCE_NAME,
                        "FairEconomy rate limit reached (wait 5 minutes).",
                        isRateLimited = true
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(SOURCE_NAME, "FairEconomy HTTP ${resp.code}")
                }
                resp.body?.string().orEmpty()
            }
            val trimmed = body.trim()
            if (!trimmed.startsWith("[")) {
                return@withContext ApiResult.Error(
                    SOURCE_NAME,
                    "FairEconomy feed temporarily rate-limited (non-JSON response).",
                    isRateLimited = true
                )
            }
            if (isNextWeek) lastNextWeekFetchMs = now else lastThisWeekFetchMs = now
            val parsed = parseJsonPayload(trimmed, now)
            ApiResult.Success(data = parsed, source = SOURCE_NAME, fetchedAtMs = now)
        } catch (e: Exception) {
            ApiResult.Error(SOURCE_NAME, e.localizedMessage ?: "Failed to fetch weekly calendar feed.")
        }
    }

    internal fun parseJsonPayload(json: String, fetchedAt: Long): List<EconomicEventEntity> {
        val array = JSONArray(json)
        val out = mutableListOf<EconomicEventEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            val currency = obj.optString("country", "").trim().uppercase(Locale.US)
            val dateRaw = obj.optString("date", "").trim()
            if (title.isEmpty() || currency.isEmpty() || dateRaw.isEmpty()) continue

            val epochMs = try {
                OffsetDateTime.parse(dateRaw).toInstant().toEpochMilli()
            } catch (_: Exception) {
                continue
            }

            val impactRaw = obj.optString("impact", "Low").trim().lowercase(Locale.US)
            val impact = when (impactRaw) {
                "high" -> ImpactLevel.HIGH
                "medium" -> ImpactLevel.MEDIUM
                "holiday", "non-economic" -> ImpactLevel.HOLIDAY
                else -> ImpactLevel.LOW
            }
            val eventType = if (impact == ImpactLevel.HOLIDAY) "holiday" else "indicator"
            val timeMode = when {
                impact == ImpactLevel.HOLIDAY -> "date"
                title.contains("Tentative", ignoreCase = true) -> "tentative"
                else -> "exact"
            }

            val actual = obj.optString("actual", "").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
            val forecast = obj.optString("forecast", "").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
            val previous = obj.optString("previous", "").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
            val (countryCode, countryName) = CURRENCY_TO_COUNTRY[currency] ?: (currency.take(2) to currency)

            val category = when {
                eventType == "holiday" -> EventCategory.GEOPOLITICAL
                title.contains("CPI", true) || title.contains("PCE", true) || title.contains("PPI", true) || title.contains("Inflation", true) -> EventCategory.INFLATION
                title.contains("Payroll", true) || title.contains("Employment", true) || title.contains("Unemployment", true) || title.contains("Claims", true) -> EventCategory.EMPLOYMENT
                title.contains("Rate", true) || title.contains("FOMC", true) || title.contains("ECB", true) || title.contains("BOE", true) || title.contains("BOJ", true) || title.contains("Speaks", true) || title.contains("Statement", true) || title.contains("Minutes", true) -> EventCategory.FEDERAL_RESERVE
                title.contains("Auction", true) || title.contains("Bond", true) -> EventCategory.TREASURY_BOND
                else -> EventCategory.ECONOMIC_GROWTH
            }

            val stableId = "FF_${currency}_${epochMs}_${title.lowercase(Locale.US).hashCode().toUInt()}"
            out.add(
                EconomicEventEntity(
                    id = stableId,
                    seriesCode = currency + "_" + title.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), "_").take(24),
                    title = title,
                    titleMy = title,
                    country = countryName,
                    countryCode = countryCode,
                    currency = currency,
                    categoryName = category.name,
                    impactName = impact.name,
                    releaseTimeEpochMs = epochMs,
                    actualValue = actual,
                    forecastValue = forecast,
                    previousValue = previous,
                    previousRevisedValue = null,
                    unit = "",
                    descriptionEn = "$countryName ($currency) — $title. Source: FairEconomy weekly economic calendar export.",
                    descriptionMy = "$countryName ($currency) — $title. Source: FairEconomy weekly economic calendar export.",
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
            )
        }
        return out.distinctBy { it.id }.sortedBy { it.releaseTimeEpochMs }
    }
}
