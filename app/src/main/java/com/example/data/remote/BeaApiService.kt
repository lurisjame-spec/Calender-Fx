package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class BeaDataPoint(
    val period: String,
    val value: Double,
    val lineDescription: String
)

/**
 * U.S. Bureau of Economic Analysis (BEA) API interface for GDP & PCE.
 */
class BeaApiService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    val isConfigured: Boolean
        get() = BuildConfig.BEA_API_KEY.isNotBlank()

    suspend fun fetchRealGdp(): ApiResult<List<BeaDataPoint>> = withContext(Dispatchers.IO) {
        val key = BuildConfig.BEA_API_KEY.trim()
        if (key.isEmpty()) {
            return@withContext ApiResult.NotConfigured(
                providerName = "BEA API",
                guide = "Set BEA_API_KEY via backend proxy or build environment to pull official quarterly Real GDP and PCE tables."
            )
        }
        try {
            val url = "https://apps.bea.gov/api/data/?UserID=$key&method=GetData" +
                "&datasetname=NIPA&TableName=T10101&Frequency=Q&Year=LAST5&ResultFormat=JSON"
            val body = NetworkClient.executeWithRetry {
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw java.io.IOException("BEA HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
            }
            val dataArr = JSONObject(body)
                .optJSONObject("BEAAPI")
                ?.optJSONObject("Results")
                ?.optJSONArray("Data")
                ?: return@withContext ApiResult.Error("BEA API", "Unexpected BEA response format.")

            val points = mutableListOf<BeaDataPoint>()
            for (i in 0 until dataArr.length()) {
                val row = dataArr.getJSONObject(i)
                val desc = row.optString("LineDescription")
                if (desc.equals("Gross domestic product", ignoreCase = true)) {
                    val v = row.optString("DataValue").replace(",", "").toDoubleOrNull() ?: continue
                    points.add(BeaDataPoint(row.optString("TimePeriod"), v, desc))
                }
            }
            ApiResult.Success(points.sortedByDescending { it.period }, "U.S. Bureau of Economic Analysis")
        } catch (e: Exception) {
            ApiResult.Error("BEA API", e.localizedMessage ?: "Failed to fetch BEA GDP data.")
        }
    }
}
