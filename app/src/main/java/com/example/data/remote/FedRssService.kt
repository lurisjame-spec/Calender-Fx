package com.example.data.remote

import com.example.domain.model.FedAnnouncement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class FedRssService(private val client: OkHttpClient = NetworkClient.okHttpClient) {

    suspend fun fetchAnnouncements(): ApiResult<List<FedAnnouncement>> = withContext(Dispatchers.IO) {
        try {
            val monetary = fetchRss(
                url = "https://www.federalreserve.gov/feeds/press_monetary.xml",
                feedType = "MONETARY POLICY"
            )
            val speeches = fetchRss(
                url = "https://www.federalreserve.gov/feeds/speeches.xml",
                feedType = "FED SPEECH"
            )
            val combined = (monetary + speeches)
                .distinctBy { it.id }
                .sortedByDescending { it.publishedEpochMs }
                .take(25)

            if (combined.isEmpty()) {
                ApiResult.Error("Federal Reserve RSS", "No announcements returned from federalreserve.gov.")
            } else {
                ApiResult.Success(combined, "Federal Reserve Board RSS")
            }
        } catch (e: Exception) {
            ApiResult.Error("Federal Reserve RSS", e.localizedMessage ?: "Failed to load Fed RSS feeds.")
        }
    }

    private suspend fun fetchRss(url: String, feedType: String): List<FedAnnouncement> {
        val xml = NetworkClient.executeWithRetry {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw java.io.IOException("Fed RSS HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        }
        return parseRssXml(xml, feedType)
    }

    internal fun parseRssXml(xml: String, feedType: String): List<FedAnnouncement> {
        if (xml.isBlank()) return emptyList()
        val list = mutableListOf<FedAnnouncement>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(StringReader(xml))

        var insideItem = false
        var currentTag: String? = null
        var title = ""
        var desc = ""
        var link = ""
        var pubDate = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "item" -> {
                            insideItem = true
                            title = ""; desc = ""; link = ""; pubDate = ""
                        }
                        "title", "description", "link", "pubdate" -> {
                            if (insideItem) currentTag = parser.name.lowercase(Locale.US)
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem && currentTag != null) {
                        val txt = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += txt
                            "description" -> desc += txt
                            "link" -> link += txt
                            "pubdate" -> pubDate += txt
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.lowercase(Locale.US)
                    if (name == "item" && insideItem) {
                        val cleanTitle = title.trim()
                        val cleanLink = link.trim()
                        if (cleanTitle.isNotEmpty()) {
                            val epoch = parseRfc1123Date(pubDate.trim())
                            val id = cleanLink.ifBlank { "$feedType-$epoch-${cleanTitle.hashCode()}" }
                            list.add(
                                FedAnnouncement(
                                    id = id,
                                    title = cleanTitle,
                                    summary = desc.trim().replace(Regex("<[^>]*>"), "").trim(),
                                    publishedEpochMs = epoch,
                                    feedType = feedType,
                                    url = cleanLink,
                                    source = "Federal Reserve Board"
                                )
                            )
                        }
                        insideItem = false
                    }
                    if (name == currentTag) currentTag = null
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun parseRfc1123Date(dateStr: String): Long {
        return try {
            ZonedDateTime.parse(dateStr, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                ZonedDateTime.parse(dateStr, DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss z", Locale.US))
                    .toInstant().toEpochMilli()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
    }
}
