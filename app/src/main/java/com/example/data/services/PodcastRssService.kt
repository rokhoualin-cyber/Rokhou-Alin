package com.example.data.services

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PodcastEpisode(
    val id: String,
    val title: String,
    val podcastName: String,
    val audioUrl: String,
    val durationLabel: String = "",
    val pubDate: String = ""
)

class PodcastRssService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun fetchPodcastFeed(rssUrl: String): Result<List<PodcastEpisode>> = withContext(Dispatchers.IO) {
        val cleanUrl = rssUrl.trim()
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("URL flux podcast RSS HTTP/HTTPS invalide."))
        }
        try {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/rss+xml, application/xml, text/xml")
                .header("User-Agent", "RokhouDigitalPro/3.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}: ${resp.message}"))
                }
                val xml = resp.body?.string().orEmpty()
                if (xml.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Flux podcast vide"))
                }
                Result.success(parsePodcastRss(xml))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parsePodcastRss(xmlText: String, feedTitleFallback: String = "Podcast"): List<PodcastEpisode> {
        val episodes = mutableListOf<PodcastEpisode>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText.trim()))

        var channelTitle = feedTitleFallback
        var inItem = false
        var currentTag = ""
        var title = ""
        var audioUrl = ""
        var duration = ""
        var pubDate = ""
        var idx = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    currentTag = tag
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        audioUrl = ""
                        duration = ""
                        pubDate = ""
                    } else if (inItem && tag == "enclosure") {
                        val encUrl = parser.getAttributeValue(null, "url").orEmpty()
                        val encType = parser.getAttributeValue(null, "type").orEmpty()
                        if (encUrl.isNotBlank() && (encType.isBlank() || encType.contains("audio", true) || encType.contains("mpeg", true))) {
                            audioUrl = encUrl
                        }
                    } else if (inItem && tag == "link") {
                        val rel = parser.getAttributeValue(null, "rel").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        if (rel == "enclosure" && href.isNotBlank()) {
                            audioUrl = href
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty().trim()
                    if (txt.isNotBlank()) {
                        if (!inItem && currentTag == "title" && channelTitle == feedTitleFallback) {
                            channelTitle = txt
                        } else if (inItem) {
                            when (currentTag) {
                                "title" -> if (title.isBlank()) title = txt
                                "itunes:duration", "duration" -> if (duration.isBlank()) duration = txt
                                "pubdate", "published" -> if (pubDate.isBlank()) pubDate = txt
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    if (inItem && (tag == "item" || tag == "entry")) {
                        if (title.isNotBlank() && audioUrl.isNotBlank()) {
                            idx++
                            episodes.add(
                                PodcastEpisode(
                                    id = "pod_${idx}_${title.hashCode()}",
                                    title = title,
                                    podcastName = channelTitle,
                                    audioUrl = audioUrl,
                                    durationLabel = duration,
                                    pubDate = pubDate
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
        return episodes.take(40)
    }
}
