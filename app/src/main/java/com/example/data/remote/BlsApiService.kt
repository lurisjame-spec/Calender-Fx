package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Year

data class BlsObservation(
    val seriesId: String,
    val year: Int,
    val period: String,
    val periodName: String,
    val value: Double,
    val rawValue: String
)

/**
 * Official U.S. Bureau of Labor Statistics Public Data API.
 * Uses keyless v1 endpoint automatically, or v2 when BuildConfig.BLS_API_KEY is supplied.
 */
class BlsApiService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    companion object {
        const val SERIES_CPI = "CUUR0000SA0"
        const val SERIES_CORE_CPI = "CUUR0000SA0L1E"
        const val SERIES_NFP = "CES0000000001"
        const val SERIES_UNEMPLOYMENT = "LNS14000000"
        const val SERIES_PPI = "WPUFD4"
        val ALL_GOLD_SERIES = listOf(SERIES_CPI, SERIES_CORE_CPI, SERIES_NFP, SERIES_UNEMPLOYMENT, SERIES_PPI)
    }

    suspend fun fetchLatestSeries(seriesIds: List<String> = ALL_GOLD_SERIES): ApiResult<Map<String, List<BlsObservation>>> =
        withContext(Dispatchers.IO) {
            try {
                val apiKey = BuildConfig.BLS_API_KEY.trim()
                val useV2 = apiKey.isNotEmpty()
                val url = if (useV2) {
                    "https://api.bls.gov/publicAPI/v2/timeseries/data/"
                } else {
                    "https://api.bls.gov/publicAPI/v1/timeseries/data/"
                }
                val currentYear = Year.now().value
                val bodyJson = JSONObject().apply {
                    put("seriesid", JSONArray(seriesIds))
                    put("startyear", (currentYear - 1).toString())
                    put("endyear", currentYear.toString())
                    if (useV2) {
                        put("registrationkey", apiKey)
                    }
                }

                val payload = NetworkClient.executeWithRetry {
                    val req = Request.Builder()
                        .url(url)
                        .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.code == 429) {
                            throw RateLimitException("BLS API rate limit reached.")
                        }
                        if (!resp.isSuccessful) {
                            throw java.io.IOException("BLS HTTP ${resp.code}")
                        }
                        resp.body?.string().orEmpty()
                    }
                }

                val root = JSONObject(payload)
                val status = root.optString("status")
                if (!status.equals("REQUEST_SUCCEEDED", ignoreCase = true)) {
                    val msgArr = root.optJSONArray("message")
                    val msg = if (msgArr != null && msgArr.length() > 0) msgArr.getString(0) else "BLS status: $status"
                    return@withContext ApiResult.Error("U.S. BLS API", msg)
                }

                val resultsObj = root.optJSONObject("Results") ?: return@withContext ApiResult.Error("U.S. BLS API", "Missing Results payload")
                val seriesArr = resultsObj.optJSONArray("series") ?: return@withContext ApiResult.Error("U.S. BLS API", "Missing series array")
                val parsed = mutableMapOf<String, List<BlsObservation>>()

                for (i in 0 until seriesArr.length()) {
                    val s = seriesArr.getJSONObject(i)
                    val sId = s.getString("seriesID")
                    val dataArr = s.optJSONArray("data") ?: continue
                    val obsList = mutableListOf<BlsObservation>()
                    for (j in 0 until dataArr.length()) {
                        val item = dataArr.getJSONObject(j)
                        val period = item.optString("period")
                        if (!period.startsWith("M") || period == "M13") continue
                        val raw = item.optString("value")
                        val numeric = raw.toDoubleOrNull() ?: continue
                        val yr = item.optString("year").toIntOrNull() ?: continue
                        obsList.add(
                            BlsObservation(
                                seriesId = sId,
                                year = yr,
                                period = period,
                                periodName = item.optString("periodName"),
                                value = numeric,
                                rawValue = raw
                            )
                        )
                    }
                    parsed[sId] = obsList.sortedWith(compareByDescending<BlsObservation> { it.year }.thenByDescending { it.period })
                }

                ApiResult.Success(
                    data = parsed,
                    source = if (useV2) "U.S. Bureau of Labor Statistics (API v2)" else "U.S. Bureau of Labor Statistics (Public API v1)"
                )
            } catch (e: RateLimitException) {
                ApiResult.Error("U.S. BLS API", e.message ?: "Rate limited", isRateLimited = true)
            } catch (e: Exception) {
                ApiResult.Error("U.S. BLS API", e.localizedMessage ?: "Failed to fetch BLS data.")
            }
        }

    private class RateLimitException(message: String) : Exception(message)
}
