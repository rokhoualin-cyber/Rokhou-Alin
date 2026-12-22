package com.example.data.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class FreeChannelCategory(val labelAr: String, val iptvOrgSlug: String) {
    ALL("الكل", ""),
    NEWS("أخبار", "news"),
    SPORTS("رياضة", "sports"),
    MOVIES("أفلام", "movies"),
    KIDS("أطفال", "kids"),
    DOCUMENTARY("وثائقيات", "documentary"),
    ENTERTAINMENT("ترفيه", "entertainment"),
    CULTURE("ثقافة", "culture"),
    EDUCATION("تعليم", "education"),
    MUSIC("موسيقى", "music")
}

enum class FreeChannelContinent(val labelAr: String) {
    ALL("كل القارات"),
    AFRICA("أفريقيا"),
    MIDDLE_EAST("الشرق الأوسط"),
    EUROPE("أوروبا"),
    AMERICAS("الأمريكيتان"),
    ASIA("آسيا"),
    INTERNATIONAL("دولي")
}

data class FreeTvSourcePreset(
    val id: String,
    val labelAr: String,
    val descriptionAr: String,
    val m3uUrl: String,
    val defaultContinent: FreeChannelContinent = FreeChannelContinent.INTERNATIONAL
)

data class FreeWorldChannel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val country: String = "",
    val continent: FreeChannelContinent = FreeChannelContinent.INTERNATIONAL,
    val language: String = "",
    val category: FreeChannelCategory = FreeChannelCategory.ENTERTAINMENT,
    val rawGroup: String = "",
    val epgId: String = "",
    val currentProgram: String = ""
)

/**
 * Legal, open-access worldwide TV directory using the public community iptv-org playlists.
 * Never serves pirated or paid/DRM-protected streams.
 */
class FreeChannelsService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    val sourcePresets: List<FreeTvSourcePreset> = listOf(
        FreeTvSourcePreset(
            id = "src_arab",
            labelAr = "قنوات عربية مفتوحة",
            descriptionAr = "المصدر العام iptv-org (قنوات البث المفتوح باللغة العربية)",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/ara.m3u",
            defaultContinent = FreeChannelContinent.MIDDLE_EAST
        ),
        FreeTvSourcePreset(
            id = "src_news",
            labelAr = "أخبار العالم المباشرة",
            descriptionAr = "iptv-org • الأخبار المفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/news.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_sports",
            labelAr = "رياضة مفتوحة",
            descriptionAr = "iptv-org • القنوات الرياضية المجانية",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/sports.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_doc",
            labelAr = "وثائقيات وثقافة",
            descriptionAr = "iptv-org • وثائقيات مجانية مفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/documentary.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_kids",
            labelAr = "قنوات الأطفال",
            descriptionAr = "iptv-org • أطفال وعائلة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/kids.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_movies",
            labelAr = "أفلام وترفيه مفتوح",
            descriptionAr = "iptv-org • أفلام مفتوحة قانونياً",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/movies.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_music",
            labelAr = "موسيقى",
            descriptionAr = "iptv-org • قنوات موسيقية مفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/music.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_education",
            labelAr = "تعليم ومعرفة",
            descriptionAr = "iptv-org • قنوات تعليمية",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/education.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        ),
        FreeTvSourcePreset(
            id = "src_fr",
            labelAr = "فرنسية مفتوحة",
            descriptionAr = "iptv-org • اللغة الفرنسية",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/fra.m3u",
            defaultContinent = FreeChannelContinent.EUROPE
        ),
        FreeTvSourcePreset(
            id = "src_en",
            labelAr = "إنجليزية دولية",
            descriptionAr = "iptv-org • اللغة الإنجليزية",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/eng.m3u",
            defaultContinent = FreeChannelContinent.INTERNATIONAL
        )
    )

    suspend fun fetchChannelsFromPreset(
        preset: FreeTvSourcePreset,
        limit: Int = 220
    ): Result<List<FreeWorldChannel>> = fetchChannelsFromM3uUrl(
        m3uUrl = preset.m3uUrl,
        defaultContinent = preset.defaultContinent,
        limit = limit
    )

    suspend fun fetchChannelsFromM3uUrl(
        m3uUrl: String,
        defaultContinent: FreeChannelContinent = FreeChannelContinent.INTERNATIONAL,
        limit: Int = 220
    ): Result<List<FreeWorldChannel>> = withContext(Dispatchers.IO) {
        val url = m3uUrl.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return@withContext Result.failure(IllegalArgumentException("رابط المصدر غير صالح."))
        }
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RokhouWorldLauncher/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("تعذر الوصول للمصدر المفتوح (HTTP ${resp.code})"))
                }
                val body = resp.body?.string().orEmpty()
                val channels = parseOpenM3u(body, defaultContinent = defaultContinent, limit = limit)
                if (channels.isEmpty()) {
                    Result.failure(IllegalStateException("لم يتم العثور على قنوات مفتوحة في هذا المصدر."))
                } else {
                    Result.success(channels)
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("المصدر غير متاح حالياً (${e.localizedMessage ?: "خطأ شبكة"})", e))
        }
    }

    fun parseOpenM3u(
        content: String,
        defaultContinent: FreeChannelContinent = FreeChannelContinent.INTERNATIONAL,
        limit: Int = 220
    ): List<FreeWorldChannel> {
        val lines = content.lineSequence().iterator()
        val result = ArrayList<FreeWorldChannel>()
        var pendingExtInf: String? = null
        val seenUrls = HashSet<String>()

        while (lines.hasNext() && result.size < limit) {
            val line = lines.next().trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                pendingExtInf = line
            } else if (!line.startsWith("#") && (line.startsWith("https://", true) || line.startsWith("http://", true))) {
                val info = pendingExtInf.orEmpty()
                pendingExtInf = null
                if (!seenUrls.add(line)) continue
                val title = info.substringAfterLast(",", "").trim().ifBlank { "قناة مفتوحة ${result.size + 1}" }
                val logo = extractAttr(info, "tvg-logo")
                val group = extractAttr(info, "group-title")
                val country = extractAttr(info, "tvg-country").uppercase()
                val language = extractAttr(info, "tvg-language")
                val epgId = extractAttr(info, "tvg-id")
                val category = classifyCategory(group, title)
                val continent = classifyContinent(country, defaultContinent)
                val stableId = "free_${(line.hashCode() and Int.MAX_VALUE)}"
                result.add(
                    FreeWorldChannel(
                        id = stableId,
                        name = title,
                        streamUrl = line,
                        logoUrl = logo,
                        country = country.ifBlank { inferCountryLabel(defaultContinent) },
                        continent = continent,
                        language = language.ifBlank { inferLanguage(title, line) },
                        category = category,
                        rawGroup = group,
                        epgId = epgId,
                        currentProgram = ""
                    )
                )
            }
        }
        return result
    }

    private fun extractAttr(extInf: String, attr: String): String {
        val regex = Regex("""$attr="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(extInf)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun classifyCategory(group: String, title: String): FreeChannelCategory {
        val s = "$group $title".lowercase()
        return when {
            s.contains("news") || s.contains("أخبار") || s.contains("اخبار") || s.contains("info") -> FreeChannelCategory.NEWS
            s.contains("sport") || s.contains("رياض") || s.contains("foot") -> FreeChannelCategory.SPORTS
            s.contains("movie") || s.contains("cinema") || s.contains("film") || s.contains("أفلام") -> FreeChannelCategory.MOVIES
            s.contains("kid") || s.contains("child") || s.contains("cartoon") || s.contains("أطفال") -> FreeChannelCategory.KIDS
            s.contains("doc") || s.contains("nature") || s.contains("history") || s.contains("وثائق") -> FreeChannelCategory.DOCUMENTARY
            s.contains("music") || s.contains("موسيق") -> FreeChannelCategory.MUSIC
            s.contains("edu") || s.contains("learn") || s.contains("تعليم") -> FreeChannelCategory.EDUCATION
            s.contains("cultur") || s.contains("art") || s.contains("ثقاف") -> FreeChannelCategory.CULTURE
            else -> FreeChannelCategory.ENTERTAINMENT
        }
    }

    private fun classifyContinent(countryCode: String, fallback: FreeChannelContinent): FreeChannelContinent {
        return when (countryCode.uppercase()) {
            "DZ", "MA", "TN", "LY", "EG", "SD", "NG", "ZA", "KE", "SN", "CM", "CI", "GH", "ET" -> FreeChannelContinent.AFRICA
            "SA", "AE", "QA", "KW", "BH", "OM", "JO", "LB", "SY", "IQ", "YE", "PS" -> FreeChannelContinent.MIDDLE_EAST
            "FR", "DE", "GB", "UK", "ES", "IT", "PT", "BE", "NL", "CH", "SE", "NO", "PL", "GR", "RO", "UA", "TR" -> FreeChannelContinent.EUROPE
            "US", "CA", "MX", "BR", "AR", "CL", "CO", "PE" -> FreeChannelContinent.AMERICAS
            "JP", "KR", "CN", "IN", "PK", "ID", "MY", "TH", "VN", "PH", "IR" -> FreeChannelContinent.ASIA
            else -> fallback
        }
    }

    private fun inferCountryLabel(continent: FreeChannelContinent): String = when (continent) {
        FreeChannelContinent.MIDDLE_EAST -> "عربي"
        FreeChannelContinent.EUROPE -> "EU"
        else -> "INT"
    }

    private fun inferLanguage(title: String, url: String): String {
        val hasArabic = title.any { it in '\u0600'..'\u06FF' }
        return when {
            hasArabic -> "العربية"
            url.contains("/fra") -> "Français"
            url.contains("/eng") -> "English"
            else -> "دولي"
        }
    }
}
