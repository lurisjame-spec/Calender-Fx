package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class TreasuryYieldSnapshot(
    val date: String,
    val us2Year: Double?,
    val us10Year: Double?,
    val us30Year: Double?,
    val prev2Year: Double?,
    val prev10Year: Double?,
    val real10Year: Double?,
    val prevReal10Year: Double?,
    val real5Year: Double?,
    val source: String = "U.S. Dept. of the Treasury"
)

class TreasuryFeedService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    private val ymFormatter = DateTimeFormatter.ofPattern("yyyyMM")

    suspend fun fetchLatestYields(): ApiResult<TreasuryYieldSnapshot> = withContext(Dispatchers.IO) {
        try {
            val currentYm = YearMonth.now()
            val nominalRows = fetchCurveEntries("daily_treasury_yield_curve", currentYm)
                .ifEmpty { fetchCurveEntries("daily_treasury_yield_curve", currentYm.minusMonths(1)) }
            val realRows = fetchCurveEntries("daily_treasury_real_yield_curve", currentYm)
                .ifEmpty { fetchCurveEntries("daily_treasury_real_yield_curve", currentYm.minusMonths(1)) }

            if (nominalRows.isEmpty() && realRows.isEmpty()) {
                return@withContext ApiResult.Error(
                    providerName = "U.S. Treasury",
                    message = "No daily Treasury yield entries returned for the current or previous month."
                )
            }

            val latestNom = nominalRows.lastOrNull()
            val prevNom = if (nominalRows.size >= 2) nominalRows[nominalRows.size - 2] else null
            val latestReal = realRows.lastOrNull()
            val prevReal = if (realRows.size >= 2) realRows[realRows.size - 2] else null

            val dateStr = latestNom?.get("NEW_DATE")?.substringBefore('T')
                ?: latestReal?.get("NEW_DATE")?.substringBefore('T')
                ?: ""

            ApiResult.Success(
                data = TreasuryYieldSnapshot(
                    date = dateStr,
                    us2Year = latestNom?.get("BC_2YEAR")?.toDoubleOrNull(),
                    us10Year = latestNom?.get("BC_10YEAR")?.toDoubleOrNull(),
                    us30Year = latestNom?.get("BC_30YEAR")?.toDoubleOrNull(),
                    prev2Year = prevNom?.get("BC_2YEAR")?.toDoubleOrNull(),
                    prev10Year = prevNom?.get("BC_10YEAR")?.toDoubleOrNull(),
                    real10Year = latestReal?.get("TC_10YEAR")?.toDoubleOrNull(),
                    prevReal10Year = prevReal?.get("TC_10YEAR")?.toDoubleOrNull(),
                    real5Year = latestReal?.get("TC_5YEAR")?.toDoubleOrNull()
                ),
                source = "U.S. Dept. of the Treasury (Official XML Feed)"
            )
        } catch (e: Exception) {
            ApiResult.Error(
                providerName = "U.S. Treasury",
                message = e.localizedMessage ?: "Failed to fetch Treasury yield curve."
            )
        }
    }

    private suspend fun fetchCurveEntries(feedName: String, ym: YearMonth): List<Map<String, String>> {
        val url = "https://home.treasury.gov/resource-center/data-chart-center/interest-rates/pages/xml" +
            "?data=$feedName&field_tdr_date_value_month=${ymFormatter.format(ym)}"
        val xml = NetworkClient.executeWithRetry {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("Treasury HTTP ${response.code}")
                }
                response.body?.string().orEmpty()
            }
        }
        return parseTreasuryAtomXml(xml)
    }

    internal fun parseTreasuryAtomXml(xml: String): List<Map<String, String>> {
        if (xml.isBlank()) return emptyList()
        val entries = mutableListOf<Map<String, String>>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(StringReader(xml))

        var currentMap: MutableMap<String, String>? = null
        var currentTag: String? = null
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val localName = parser.name
                    if (localName == "properties") {
                        currentMap = mutableMapOf()
                    } else if (currentMap != null) {
                        currentTag = localName
                    }
                }
                XmlPullParser.TEXT -> {
                    val tag = currentTag
                    val text = parser.text?.trim()
                    if (currentMap != null && tag != null && !text.isNullOrEmpty()) {
                        currentMap[tag] = text
                    }
                }
                XmlPullParser.END_TAG -> {
                    val localName = parser.name
                    if (localName == "properties" && currentMap != null) {
                        if (currentMap.containsKey("NEW_DATE")) {
                            entries.add(currentMap)
                        }
                        currentMap = null
                    }
                    if (localName == currentTag) {
                        currentTag = null
                    }
                }
            }
            eventType = parser.next()
        }
        return entries.sortedBy { it["NEW_DATE"].orEmpty() }
    }
}
