package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class FredObservation(
    val seriesId: String,
    val date: String,
    val value: Double
)

/**
 * St. Louis Fed FRED API integration.
 * Requires optional FRED_API_KEY configured via Gradle property / environment / backend proxy.
 */
class FredApiService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    companion object {
        const val SERIES_PCE = "PCEPI"
        const val SERIES_CORE_PCE = "PCEPILFE"
        const val SERIES_BROAD_USD = "DTWEXBGS"
        const val SERIES_BREAKEVEN_10Y = "T10YIE"
        const val SERIES_FED_FUNDS_UPPER = "DFEDTARU"
    }

    val isConfigured: Boolean
        get() = BuildConfig.FRED_API_KEY.isNotBlank()

    suspend fun fetchSeries(seriesId: String, limit: Int = 6): ApiResult<List<FredObservation>> =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.FRED_API_KEY.trim()
            if (apiKey.isEmpty()) {
                return@withContext ApiResult.NotConfigured(
                    providerName = "FRED API",
                    guide = "Set FRED_API_KEY via backend proxy or build environment to enable PCE, Core PCE, DTWEXBGS USD index, and 10Y Breakeven Inflation."
                )
            }
            try {
                val url = "https://api.stlouisfed.org/fred/series/observations" +
                    "?series_id=$seriesId&api_key=$apiKey&file_type=json&sort_order=desc&limit=$limit"
                val json = NetworkClient.executeWithRetry {
                    val req = Request.Builder().url(url).get().build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.code == 429) throw IllegalStateException("FRED rate limit reached (HTTP 429).")
                        if (!resp.isSuccessful) throw java.io.IOException("FRED HTTP ${resp.code}")
                        resp.body?.string().orEmpty()
                    }
                }
                val root = JSONObject(json)
                val obsArr = root.optJSONArray("observations") ?: return@withContext ApiResult.Error("FRED API", "Missing observations array.")
                val result = mutableListOf<FredObservation>()
                for (i in 0 until obsArr.length()) {
                    val item = obsArr.getJSONObject(i)
                    val value = item.optString("value").toDoubleOrNull() ?: continue
                    result.add(FredObservation(seriesId, item.optString("date"), value))
                }
                ApiResult.Success(result, "FRED (Federal Reserve Bank of St. Louis)")
            } catch (e: Exception) {
                ApiResult.Error("FRED API", e.localizedMessage ?: "Failed to fetch FRED series $seriesId.")
            }
        }
}
