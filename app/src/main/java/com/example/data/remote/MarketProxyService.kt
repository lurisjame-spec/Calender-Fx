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
    val breakeven10y: Double?,
    val fedFundsUpper: Double?,
    val providerAttribution: String,
    val timestampEpochMs: Long
)

/**
 * Abstraction for a secure HTTPS backend proxy (e.g. Cloudflare Worker included in /proxy/cloudflare-worker)
 * serving licensed real-time XAUUSD, DXY, and optional FRED breakeven/Fed Funds quotes.
 * Private vendor API keys stay strictly on the server — never inside the Android APK.
 */
class MarketProxyService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    fun resolveBaseUrl(overrideUrl: String? = null): String {
        val candidate = overrideUrl?.trim().orEmpty().ifEmpty { BuildConfig.MARKET_PROXY_BASE_URL.trim() }
        return candidate.trimEnd('/')
    }

    fun isConfigured(overrideUrl: String? = null): Boolean {
        val url = resolveBaseUrl(overrideUrl)
        return url.isNotEmpty() && url.startsWith("https://")
    }

    suspend fun fetchGoldAndDxy(overrideUrl: String? = null): ApiResult<ProxyMarketSnapshot> =
        withContext(Dispatchers.IO) {
            val baseUrl = resolveBaseUrl(overrideUrl)
            if (baseUrl.isEmpty() || !baseUrl.startsWith("https://")) {
                return@withContext ApiResult.NotConfigured(
                    providerName = "Market Data Proxy",
                    guide = "Set an HTTPS proxy endpoint (see /proxy/cloudflare-worker) in Settings or MARKET_PROXY_BASE_URL. Live prices are never fabricated."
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
                        if (resp.code == 429) throw IllegalStateException("Proxy rate limit reached (HTTP 429).")
                        if (!resp.isSuccessful) throw java.io.IOException("Proxy HTTP ${resp.code}")
                        resp.body?.string().orEmpty()
                    }
                }
                val root = JSONObject(body)
                val xau = root.optJSONObject("xauusd")
                val dxy = root.optJSONObject("dxy")
                val macro = root.optJSONObject("macro")
                ApiResult.Success(
                    data = ProxyMarketSnapshot(
                        xauUsdPrice = xau?.optDouble("price")?.takeIf { !it.isNaN() && it > 0.0 },
                        xauUsdDailyChange = xau?.optDouble("change")?.takeIf { !it.isNaN() },
                        xauUsdDailyChangePct = xau?.optDouble("changePercent")?.takeIf { !it.isNaN() },
                        dxyPrice = dxy?.optDouble("price")?.takeIf { !it.isNaN() && it > 0.0 },
                        dxyDailyChange = dxy?.optDouble("change")?.takeIf { !it.isNaN() },
                        dxyDailyChangePct = dxy?.optDouble("changePercent")?.takeIf { !it.isNaN() },
                        breakeven10y = macro?.optDouble("breakeven10y")?.takeIf { !it.isNaN() },
                        fedFundsUpper = macro?.optDouble("fedFundsUpper")?.takeIf { !it.isNaN() },
                        providerAttribution = root.optString("provider", "Configured HTTPS Proxy"),
                        timestampEpochMs = root.optLong("timestamp", System.currentTimeMillis())
                    ),
                    source = root.optString("provider", "Configured HTTPS Proxy")
                )
            } catch (e: Exception) {
                ApiResult.Error("Market Data Proxy", e.localizedMessage ?: "Failed to reach HTTPS market proxy.")
            }
        }
}
