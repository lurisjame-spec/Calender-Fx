package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class ProxyMarketSnapshot(
    val xauUsdPrice: Double?,
    val xauUsdDailyChange: Double?,
    val xauUsdDailyChangePct: Double?,
    val dxyPrice: Double?,
    val dxyDailyChange: Double?,
    val dxyDailyChangePct: Double?,
    val providerAttribution: String,
    val timestampEpochMs: Long
)

/**
 * Abstraction for a secure backend proxy serving licensed real-time XAUUSD and DXY quotes.
 * Never embeds private vendor API keys inside the Android APK.
 *
 * Expected JSON response from GET {MARKET_PROXY_BASE_URL}/v1/quotes/gold-dashboard:
 * {
 *   "xauusd": { "price": 2650.4, "change": 12.2, "changePercent": 0.46 },
 *   "dxy": { "price": 106.12, "change": -0.18, "changePercent": -0.17 },
 *   "provider": "Licensed Vendor Name",
 *   "timestamp": 1735000000000
 * }
 */
class MarketProxyService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    val isConfigured: Boolean
        get() = BuildConfig.MARKET_PROXY_BASE_URL.isNotBlank() &&
            BuildConfig.MARKET_PROXY_BASE_URL.startsWith("https://")

    suspend fun fetchGoldAndDxy(): ApiResult<ProxyMarketSnapshot> = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.MARKET_PROXY_BASE_URL.trim().trimEnd('/')
        if (baseUrl.isEmpty() || !baseUrl.startsWith("https://")) {
            return@withContext ApiResult.NotConfigured(
                providerName = "Market Data Proxy",
                guide = "Configure an HTTPS backend proxy (MARKET_PROXY_BASE_URL) backed by your licensed XAUUSD/DXY vendor. Live prices are never fabricated."
            )
        }
        try {
            val reqBuilder = Request.Builder()
                .url("$baseUrl/v1/quotes/gold-dashboard")
                .get()
            val token = BuildConfig.MARKET_PROXY_TOKEN.trim()
            if (token.isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }

            val body = NetworkClient.executeWithRetry {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw java.io.IOException("Proxy HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
            }
            val root = JSONObject(body)
            val xau = root.optJSONObject("xauusd")
            val dxy = root.optJSONObject("dxy")
            ApiResult.Success(
                data = ProxyMarketSnapshot(
                    xauUsdPrice = xau?.optDouble("price")?.takeIf { !it.isNaN() },
                    xauUsdDailyChange = xau?.optDouble("change")?.takeIf { !it.isNaN() },
                    xauUsdDailyChangePct = xau?.optDouble("changePercent")?.takeIf { !it.isNaN() },
                    dxyPrice = dxy?.optDouble("price")?.takeIf { !it.isNaN() },
                    dxyDailyChange = dxy?.optDouble("change")?.takeIf { !it.isNaN() },
                    dxyDailyChangePct = dxy?.optDouble("changePercent")?.takeIf { !it.isNaN() },
                    providerAttribution = root.optString("provider", "Configured Market Proxy"),
                    timestampEpochMs = root.optLong("timestamp", System.currentTimeMillis())
                ),
                source = root.optString("provider", "Configured Market Proxy")
            )
        } catch (e: Exception) {
            ApiResult.Error("Market Data Proxy", e.localizedMessage ?: "Failed to reach market proxy.")
        }
    }
}
