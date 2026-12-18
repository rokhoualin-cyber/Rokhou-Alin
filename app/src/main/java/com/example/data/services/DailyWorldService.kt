package com.example.data.services

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class WorldClockCity(
    val id: String,
    val name: String,
    val flag: String,
    val timeZoneId: String
)

data class WorldNewsPreset(
    val id: String,
    val label: String,
    val rssUrl: String
)

data class WorldNewsItem(
    val id: String,
    val title: String,
    val source: String,
    val publishedAt: String,
    val link: String,
    val summary: String
)

class DailyWorldService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    companion object {
        val worldClocks = listOf(
            WorldClockCity("paris", "Paris", "\uD83C\uDDEB\uD83C\uDDF7", "Europe/Paris"),
            WorldClockCity("casablanca", "Casablanca", "\uD83C\uDDF2\uD83C\uDDE6", "Africa/Casablanca"),
            WorldClockCity("london", "Londres", "\uD83C\uDDEC\uD83C\uDDE7", "Europe/London"),
            WorldClockCity("new_york", "New York", "\uD83C\uDDFA\uD83C\uDDF8", "America/New_York"),
            WorldClockCity("cairo", "Le Caire", "\uD83C\uDDEA\uD83C\uDDEC", "Africa/Cairo"),
            WorldClockCity("dubai", "Dubaï", "\uD83C\uDDE6\uD83C\uDDEA", "Asia/Dubai"),
            WorldClockCity("tokyo", "Tokyo", "\uD83C\uDDEF\uD83C\uDDF5", "Asia/Tokyo")
        )

        val newsPresets = listOf(
            WorldNewsPreset(
                id = "france24",
                label = "France 24 (FR)",
                rssUrl = "https://www.france24.com/fr/rss"
            ),
            WorldNewsPreset(
                id = "bbc_world",
                label = "BBC World (EN)",
                rssUrl = "https://feeds.bbci.co.uk/news/world/rss.xml"
            ),
            WorldNewsPreset(
                id = "aljazeera",
                label = "Al Jazeera (EN)",
                rssUrl = "https://www.aljazeera.com/xml/rss/all.xml"
            )
        )

        fun formatClock(city: WorldClockCity, nowMs: Long): String {
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone(city.timeZoneId)
            }
            return fmt.format(Date(nowMs))
        }
    }

    suspend fun fetchNewsFeed(
        rssUrl: String,
        sourceLabel: String
    ): Result<List<WorldNewsItem>> = withContext(Dispatchers.IO) {
        val cleanUrl = rssUrl.trim()
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("URL RSS HTTP/HTTPS invalide."))
        }
        try {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .header("User-Agent", "RokhouDigitalPro/3.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}: ${resp.message}"))
                }
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Flux RSS vide"))
                }
                Result.success(parseRssOrAtom(xml, sourceLabel))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseRssOrAtom(xmlText: String, sourceLabel: String): List<WorldNewsItem> {
        val items = mutableListOf<WorldNewsItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText.trim()))

        var feedTitle = sourceLabel.trim()
        var inItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var summary = ""
        var currentTag = ""

        var event = parser.eventType
        var idx = 0
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    currentTag = tag
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        link = ""
                        pubDate = ""
                        summary = ""
                    } else if (inItem && tag == "link") {
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        if (href.isNotBlank()) link = href
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty().trim()
                    if (txt.isNotBlank()) {
                        if (!inItem && currentTag == "title" && feedTitle.isBlank()) {
                            feedTitle = txt
                        } else if (inItem) {
                            when (currentTag) {
                                "title" -> if (title.isBlank()) title = txt
                                "link" -> if (link.isBlank()) link = txt
                                "pubdate", "published", "updated", "dc:date" -> if (pubDate.isBlank()) pubDate = txt
                                "description", "summary", "content" -> if (summary.isBlank()) summary = cleanHtml(txt)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    if (inItem && (tag == "item" || tag == "entry")) {
                        if (title.isNotBlank()) {
                            idx++
                            items.add(
                                WorldNewsItem(
                                    id = "news_${idx}_${title.hashCode()}",
                                    title = title,
                                    source = feedTitle.ifBlank { "Actualités" },
                                    publishedAt = pubDate,
                                    link = link,
                                    summary = summary.take(240)
                                )
                            )
                        }
                        inItem = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return items.take(30)
    }

    private fun cleanHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
}
