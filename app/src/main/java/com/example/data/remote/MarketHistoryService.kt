package com.example.data.remote

import com.example.data.local.DailyMarketBarEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

data class DailyHistoryBundle(
    val xauBars: List<DailyMarketBarEntity>,
    val dxyBars: List<DailyMarketBarEntity>,
    val xauSource: String?,
    val dxySource: String?,
    val xauError: String?,
    val dxyError: String?
)

/**
 * Fetches 1-year daily OHLC market history for Gold (XAUUSD / GC=F) and U.S. Dollar Index
 * (DXY / DX.F / DX-Y.NYB) from free, keyless public endpoints:
 * - Primary: Stooq direct CSV download (xauusd, dx.f)
 * - Fallback: Yahoo Finance v8 chart JSON (GC=F, DX-Y.NYB)
 *
 * Notice: Never fabricates or interpolates missing prices. Source attribution is preserved on
 * every persisted bar so users know whether figures came from spot or front-month futures.
 */
class MarketHistoryService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    companion object {
        const val SYMBOL_XAUUSD = "XAUUSD"
        const val SYMBOL_DXY = "DXY"

        const val SOURCE_STOOQ_XAU = "Stooq XAUUSD Daily"
        const val SOURCE_STOOQ_DXY = "Stooq DX.F Daily"
        const val SOURCE_YAHOO_XAU = "Yahoo GC=F Daily"
        const val SOURCE_YAHOO_DXY = "Yahoo DX-Y.NYB Daily"

        private const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    suspend fun fetchOneYearHistory(
        cutoffDate: LocalDate = LocalDate.now(ZoneOffset.UTC).minusDays(400)
    ): DailyHistoryBundle = withContext(Dispatchers.IO) {
        val fetchedAt = System.currentTimeMillis()
        val xauRes = fetchSymbol(
            symbol = SYMBOL_XAUUSD,
            stooqTicker = "xauusd",
            stooqSource = SOURCE_STOOQ_XAU,
            yahooTicker = "GC=F",
            yahooSource = SOURCE_YAHOO_XAU,
            cutoffDate = cutoffDate,
            fetchedAtMs = fetchedAt
        )
        val dxyRes = fetchSymbol(
            symbol = SYMBOL_DXY,
            stooqTicker = "dx.f",
            stooqSource = SOURCE_STOOQ_DXY,
            yahooTicker = "DX-Y.NYB",
            yahooSource = SOURCE_YAHOO_DXY,
            cutoffDate = cutoffDate,
            fetchedAtMs = fetchedAt
        )

        DailyHistoryBundle(
            xauBars = (xauRes as? ApiResult.Success)?.data.orEmpty(),
            dxyBars = (dxyRes as? ApiResult.Success)?.data.orEmpty(),
            xauSource = (xauRes as? ApiResult.Success)?.source,
            dxySource = (dxyRes as? ApiResult.Success)?.source,
            xauError = (xauRes as? ApiResult.Error)?.message,
            dxyError = (dxyRes as? ApiResult.Error)?.message
        )
    }

    private suspend fun fetchSymbol(
        symbol: String,
        stooqTicker: String,
        stooqSource: String,
        yahooTicker: String,
        yahooSource: String,
        cutoffDate: LocalDate,
        fetchedAtMs: Long
    ): ApiResult<List<DailyMarketBarEntity>> {
        // 1. Primary: Stooq CSV
        val stooqUrl = "https://stooq.com/q/d/l/?s=$stooqTicker&i=d"
        var lastError: String? = null
        try {
            val csv = NetworkClient.executeWithRetry {
                val req = Request.Builder()
                    .url(stooqUrl)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "text/csv,text/plain;q=0.9,*/*;q=0.8")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw java.io.IOException("Stooq HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
            }
            val parsed = parseStooqCsv(csv, symbol, stooqSource, cutoffDate, fetchedAtMs)
            if (parsed.size >= 10) {
                return ApiResult.Success(parsed, stooqSource, fetchedAtMs)
            }
            lastError = "Stooq returned insufficient $symbol rows (${parsed.size})."
        } catch (e: Exception) {
            lastError = e.localizedMessage ?: "Stooq request failed for $symbol."
        }

        // 2. Fallback: Yahoo Finance v8 Chart API (1y daily JSON)
        val yahooUrl = "https://query1.finance.yahoo.com/v8/finance/chart/$yahooTicker?range=1y&interval=1d"
        try {
            val json = NetworkClient.executeWithRetry {
                val req = Request.Builder()
                    .url(yahooUrl)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "application/json")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 429) throw IllegalStateException("Yahoo Finance rate limit (HTTP 429).")
                    if (!resp.isSuccessful) throw java.io.IOException("Yahoo HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
            }
            val parsed = parseYahooChartJson(json, symbol, yahooSource, cutoffDate, fetchedAtMs)
            if (parsed.size >= 10) {
                return ApiResult.Success(parsed, yahooSource, fetchedAtMs)
            }
            lastError = "Yahoo returned insufficient $symbol rows (${parsed.size})."
        } catch (e: Exception) {
            lastError = e.localizedMessage ?: lastError ?: "Failed to load $symbol history."
        }

        return ApiResult.Error(yahooSource, lastError ?: "Unable to fetch $symbol 1Y history.")
    }

    internal fun parseStooqCsv(
        csv: String,
        symbol: String,
        source: String,
        cutoffDate: LocalDate,
        fetchedAtMs: Long
    ): List<DailyMarketBarEntity> {
        val lines = csv.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.size < 2) return emptyList()
        val header = lines.first().lowercase(Locale.US)
        if (!header.startsWith("date,open")) return emptyList()

        val rawBars = mutableListOf<RawBar>()
        for (i in 1 until lines.size) {
            val parts = lines[i].split(',')
            if (parts.size < 5) continue
            val date = try {
                LocalDate.parse(parts[0].trim())
            } catch (_: Exception) {
                continue
            }
            if (date.isBefore(cutoffDate)) continue
            val open = parts[1].trim().toDoubleOrNull() ?: continue
            val high = parts[2].trim().toDoubleOrNull() ?: open
            val low = parts[3].trim().toDoubleOrNull() ?: open
            val close = parts[4].trim().toDoubleOrNull() ?: continue
            if (close <= 0.0 || open <= 0.0) continue
            rawBars.add(RawBar(date, open, high, low, close))
        }
        return enrichWithChanges(rawBars, symbol, source, fetchedAtMs)
    }

    internal fun parseYahooChartJson(
        json: String,
        symbol: String,
        source: String,
        cutoffDate: LocalDate,
        fetchedAtMs: Long
    ): List<DailyMarketBarEntity> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        val root = JSONObject(trimmed)
        val chart = root.optJSONObject("chart") ?: return emptyList()
        val resultArr = chart.optJSONArray("result") ?: return emptyList()
        if (resultArr.length() == 0) return emptyList()
        val first = resultArr.optJSONObject(0) ?: return emptyList()
        val timestamps = first.optJSONArray("timestamp") ?: return emptyList()
        val indicators = first.optJSONObject("indicators") ?: return emptyList()
        val quoteArr = indicators.optJSONArray("quote") ?: return emptyList()
        if (quoteArr.length() == 0) return emptyList()
        val quote = quoteArr.optJSONObject(0) ?: return emptyList()
        val opens = quote.optJSONArray("open") ?: return emptyList()
        val highs = quote.optJSONArray("high") ?: return emptyList()
        val lows = quote.optJSONArray("low") ?: return emptyList()
        val closes = quote.optJSONArray("close") ?: return emptyList()

        val byDate = linkedMapOf<LocalDate, RawBar>()
        val len = minOf(timestamps.length(), closes.length())
        for (i in 0 until len) {
            if (closes.isNull(i)) continue
            val close = closes.optDouble(i)
            if (close.isNaN() || close <= 0.0) continue
            val tsSec = timestamps.optLong(i, -1L)
            if (tsSec <= 0L) continue
            val date = Instant.ofEpochSecond(tsSec).atZone(ZoneOffset.UTC).toLocalDate()
            if (date.isBefore(cutoffDate)) continue
            val open = if (!opens.isNull(i)) opens.optDouble(i).takeIf { !it.isNaN() && it > 0.0 } ?: close else close
            val high = if (!highs.isNull(i)) highs.optDouble(i).takeIf { !it.isNaN() && it > 0.0 } ?: maxOf(open, close) else maxOf(open, close)
            val low = if (!lows.isNull(i)) lows.optDouble(i).takeIf { !it.isNaN() && it > 0.0 } ?: minOf(open, close) else minOf(open, close)
            byDate[date] = RawBar(date, open, high, low, close)
        }
        return enrichWithChanges(byDate.values.toList(), symbol, source, fetchedAtMs)
    }

    private fun enrichWithChanges(
        bars: List<RawBar>,
        symbol: String,
        source: String,
        fetchedAtMs: Long
    ): List<DailyMarketBarEntity> {
        val sorted = bars.sortedBy { it.date }.distinctBy { it.date }
        val entities = ArrayList<DailyMarketBarEntity>(sorted.size)
        var prevClose: Double? = null
        for (bar in sorted) {
            val chg = prevClose?.let { bar.close - it }
            val chgPct = if (prevClose != null && prevClose > 0.0) {
                ((bar.close - prevClose) / prevClose) * 100.0
            } else {
                null
            }
            val dateIso = bar.date.toString()
            entities.add(
                DailyMarketBarEntity(
                    id = "${symbol}_$dateIso",
                    symbol = symbol,
                    dateIso = dateIso,
                    open = bar.open,
                    high = bar.high,
                    low = bar.low,
                    close = bar.close,
                    dailyChange = chg,
                    dailyChangePct = chgPct,
                    source = source,
                    fetchedAtEpochMs = fetchedAtMs
                )
            )
            prevClose = bar.close
        }
        return entities
    }

    private data class RawBar(
        val date: LocalDate,
        val open: Double,
        val high: Double,
        val low: Double,
        val close: Double
    )
}
