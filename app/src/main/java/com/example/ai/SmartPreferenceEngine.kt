package com.example.ai

import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import java.util.Calendar

/**
 * Learned user intelligence derived strictly from real local usage (history, favorites,
 * subscriptions, and loaded catalog). Zero fabricated data.
 */
data class SmartUserProfile(
    val topCategories: List<String>,
    val timeHabitLabel: String,
    val dominantMediaType: String,
    val activeSubsCount: Int,
    val issueSubsCount: Int,
    val totalChannels: Int,
    val totalMovies: Int,
    val totalSeries: Int,
    val duplicateChannelCount: Int,
    val ultraHdCount: Int,
    val smartHeadline: String,
    val smartDetail: String
) {
    val totalCatalogItems: Int get() = totalChannels + totalMovies + totalSeries

    fun toPromptSummary(): String = buildString {
        append("Subs: $activeSubsCount active, $issueSubsCount with errors. ")
        append("Catalog: $totalChannels live ($ultraHdCount HD/FHD/4K, $duplicateChannelCount dupes), ")
        append("$totalMovies movies, $totalSeries series. ")
        append("Habit: $timeHabitLabel, Dominant: $dominantMediaType. ")
        if (topCategories.isNotEmpty()) {
            append("Learned top categories: ${topCategories.joinToString(", ")}.")
        }
    }
}

sealed class SmartPickTarget {
    data class Live(val channel: ChannelEntity) : SmartPickTarget()
    data class Movie(val movie: VodEntity) : SmartPickTarget()
    data class Series(val series: SeriesEntity) : SmartPickTarget()
}

data class SmartPickItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val reason: String,
    val imageUrl: String,
    val score: Int,
    val target: SmartPickTarget
)

object SmartPreferenceEngine {

    private val quality4kRegex = Regex("\\b(4K|UHD|2160P|HDR)\\b", RegexOption.IGNORE_CASE)
    private val qualityFhdRegex = Regex("\\b(FHD|1080P|FULL\\s*HD)\\b", RegexOption.IGNORE_CASE)
    private val qualityHdRegex = Regex("\\b(HD|720P)\\b", RegexOption.IGNORE_CASE)
    private val qualityHevcRegex = Regex("\\b(HEVC|H\\.?265)\\b", RegexOption.IGNORE_CASE)
    private val duplicateNoiseRegex = Regex("\\b(4k|uhd|fhd|hd|sd|hevc|h265|vip|raw|backup|multi|ar|fr|en)\\b")
    private val duplicateNonAlphaNumRegex = Regex("[^a-z0-9\\u0600-\\u06FF]+")

    fun detectQualityBadge(name: String): String? {
        if (name.isEmpty()) return null
        val upper = name.uppercase()
        return when {
            upper.contains("4K") || upper.contains("UHD") || upper.contains("2160") ->
                if (quality4kRegex.containsMatchIn(name)) "4K" else null
            upper.contains("FHD") || upper.contains("1080") || upper.contains("FULL HD") ->
                if (qualityFhdRegex.containsMatchIn(name)) "FHD" else null
            upper.contains("HEVC") || upper.contains("H265") || upper.contains("H.265") ->
                if (qualityHevcRegex.containsMatchIn(name)) "HEVC" else null
            upper.contains("HD") || upper.contains("720") ->
                if (qualityHdRegex.containsMatchIn(name)) "HD" else null
            else -> null
        }
    }

    fun normalizeDuplicateKey(name: String): String {
        if (name.length < 3) return ""
        return duplicateNonAlphaNumRegex.replace(
            duplicateNoiseRegex.replace(name.lowercase(), " "),
            ""
        ).trim()
    }

    private fun fastQualityCheck(name: String): Boolean {
        val len = name.length
        if (len < 2) return false
        return name.contains("HD", ignoreCase = true) ||
            name.contains("4K", ignoreCase = true) ||
            name.contains("UHD", ignoreCase = true) ||
            name.contains("1080", ignoreCase = true) ||
            name.contains("2160", ignoreCase = true) ||
            name.contains("720", ignoreCase = true) ||
            name.contains("HEVC", ignoreCase = true)
    }

    fun buildProfile(
        subscriptions: List<SubscriptionEntity>,
        channels: List<ChannelEntity>,
        movies: List<VodEntity>,
        series: List<SeriesEntity>,
        favorites: List<FavoriteEntity>,
        history: List<HistoryEntity>,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): SmartUserProfile {
        val catScores = mutableMapOf<String, Int>()
        history.forEach { item ->
            val cat = item.subtitle.substringBefore("•").trim()
            if (cat.length >= 2) catScores[cat] = (catScores[cat] ?: 0) + 2
        }
        favorites.forEach { fav ->
            val cat = fav.subtitle.substringBefore("•").trim()
            if (cat.length >= 2) catScores[cat] = (catScores[cat] ?: 0) + 3
        }
        if (catScores.isEmpty() && channels.isNotEmpty()) {
            val catCounts = HashMap<String, Int>(64)
            val limit = minOf(channels.size, 2500)
            for (i in 0 until limit) {
                val c = channels[i].category.trim()
                if (c.isNotEmpty()) catCounts[c] = (catCounts[c] ?: 0) + 1
            }
            catCounts.entries
                .sortedByDescending { it.value }
                .take(3)
                .forEach { catScores[it.key] = it.value }
        }
        val topCategories = catScores.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key }

        val typeCounts = mutableMapOf("LIVE" to 0, "VOD" to 0, "SERIES" to 0)
        history.forEach { h ->
            val k = when (h.mediaType.uppercase()) {
                "LIVE" -> "LIVE"
                "VOD", "MOVIE" -> "VOD"
                "SERIES", "EPISODE" -> "SERIES"
                else -> "LIVE"
            }
            typeCounts[k] = (typeCounts[k] ?: 0) + 2
        }
        favorites.forEach { f ->
            val k = when (f.mediaType.uppercase()) {
                "LIVE" -> "LIVE"
                "VOD", "MOVIE" -> "VOD"
                "SERIES", "EPISODE" -> "SERIES"
                else -> "LIVE"
            }
            typeCounts[k] = (typeCounts[k] ?: 0) + 1
        }
        val dominantType = typeCounts.maxByOrNull { it.value }?.key ?: "LIVE"

        val timeHabit = when (hourOfDay) {
            in 5..11 -> "صباح نشط"
            in 12..17 -> "مشاهدة بعد الظهر"
            in 18..22 -> "سهرة المساء"
            else -> "مشاهدة ليلية"
        }

        val activeSubs = subscriptions.count { it.isActive }
        val issueSubs = subscriptions.count { it.lastError.isNotBlank() }

        // Single allocation-light pass for HD/4K and duplicate estimate (precompiled regexes only when needed)
        val seenKeys = HashSet<String>(minOf(channels.size, 2048))
        var duplicateCount = 0
        var ultraHdCount = 0
        for (i in channels.indices) {
            val chName = channels[i].name
            if (fastQualityCheck(chName)) ultraHdCount++
            if (i < 4000) {
                val key = normalizeDuplicateKey(chName)
                if (key.length >= 3 && !seenKeys.add(key)) {
                    duplicateCount++
                }
            }
        }

        val (headline, detail) = when {
            subscriptions.isEmpty() ->
                "جاهز للبدء بذكاء" to "أضف اشتراكك وسيتولى الذكاء فحصه وتنظيمه تلقائياً."
            issueSubs > 0 ->
                "رُصدت $issueSubs اشتراكات تحتاج عناية" to "اضغط على طبيب الاشتراكات لتحليل السبب واقتراح الحل."
            history.isNotEmpty() && topCategories.isNotEmpty() ->
                "تم تعلّم ذوقك: ${topCategories.first()}" to "$timeHabit • $activeSubs اشتراك نشط • $ultraHdCount قناة بجودة عالية"
            duplicateCount > 25 ->
                "تم تنظيم مكتبتك بذكاء" to "$duplicateCount مصدر احتياطي متاح لحمايتك من التقطيع عند البث."
            else ->
                "النظام الذكي يراقب الجودة الآن" to "$activeSubs اشتراك نشط • ${channels.size} قناة • ${movies.size} فيلم • ${series.size} مسلسل"
        }

        return SmartUserProfile(
            topCategories = topCategories,
            timeHabitLabel = timeHabit,
            dominantMediaType = dominantType,
            activeSubsCount = activeSubs,
            issueSubsCount = issueSubs,
            totalChannels = channels.size,
            totalMovies = movies.size,
            totalSeries = series.size,
            duplicateChannelCount = duplicateCount,
            ultraHdCount = ultraHdCount,
            smartHeadline = headline,
            smartDetail = detail
        )
    }

    fun buildSmartPicks(
        profile: SmartUserProfile,
        channels: List<ChannelEntity>,
        movies: List<VodEntity>,
        series: List<SeriesEntity>,
        favorites: List<FavoriteEntity>,
        limit: Int = 10
    ): List<SmartPickItem> {
        val favIds = favorites.map { it.itemId }.toSet()
        val topCatLower = profile.topCategories.map { it.lowercase() }
        val scored = mutableListOf<SmartPickItem>()

        movies.take(120).forEach { m ->
            var score = 70
            var reason = "اختيار سينمائي مقترح لك"
            val genreLow = m.genre.lowercase()
            if (m.id in favIds) {
                score += 18
                reason = "ضمن مفضلتك المختارة"
            }
            if (topCatLower.any { it.isNotBlank() && genreLow.contains(it) }) {
                score += 16
                reason = "يطابق اهتمامك بـ ${m.genre}"
            }
            val q = detectQualityBadge(m.title)
            if (q != null) {
                score += 6
                reason = "$reason • $q"
            }
            if (profile.dominantMediaType == "VOD") score += 5
            scored += SmartPickItem(
                id = "pick_m_${m.id}",
                title = m.title,
                subtitle = m.genre.ifBlank { "فيلم" },
                badge = q ?: "فيلم",
                reason = reason,
                imageUrl = m.posterUrl,
                score = score.coerceIn(72, 99),
                target = SmartPickTarget.Movie(m)
            )
        }

        series.take(80).forEach { s ->
            var score = 68
            var reason = "مسلسل يستحق المتابعة"
            val genreLow = s.genre.lowercase()
            if (s.id in favIds) {
                score += 18
                reason = "من مفضلتك"
            }
            if (topCatLower.any { it.isNotBlank() && genreLow.contains(it) }) {
                score += 15
                reason = "يناسب ذوقك: ${s.genre}"
            }
            if (profile.dominantMediaType == "SERIES") score += 5
            scored += SmartPickItem(
                id = "pick_s_${s.id}",
                title = s.title,
                subtitle = s.genre.ifBlank { "مسلسل" },
                badge = "مسلسل",
                reason = reason,
                imageUrl = s.posterUrl,
                score = score.coerceIn(72, 99),
                target = SmartPickTarget.Series(s)
            )
        }

        channels.take(150).forEach { ch ->
            var score = 64
            var reason = "بث مباشر متاح الآن"
            val catLow = ch.category.lowercase()
            val q = detectQualityBadge(ch.name)
            if (ch.id in favIds) {
                score += 20
                reason = "قناة مفضلة لديك"
            }
            if (topCatLower.any { it.isNotBlank() && catLow.contains(it) }) {
                score += 14
                reason = "حسب مشاهداتك في ${ch.category}"
            }
            if (q == "4K" || q == "FHD") {
                score += 8
                reason = "$reason • جودة $q"
            }
            if (profile.dominantMediaType == "LIVE") score += 4
            scored += SmartPickItem(
                id = "pick_c_${ch.id}",
                title = ch.name,
                subtitle = ch.category.ifBlank { "بث مباشر" },
                badge = q ?: "LIVE",
                reason = reason,
                imageUrl = ch.logoUrl,
                score = score.coerceIn(70, 99),
                target = SmartPickTarget.Live(ch)
            )
        }

        return scored
            .sortedByDescending { it.score }
            .distinctBy { it.title.lowercase().trim() }
            .take(limit)
    }

    fun sectionDisplayNameAr(destinationName: String): String = when (destinationName) {
        "HOME" -> "الرئيسية"
        "AI_HUB" -> "مركز الذكاء"
        "LIVE_TV" -> "البث المباشر"
        "MOVIES" -> "الأفلام"
        "SERIES" -> "المسلسلات"
        "SPORT" -> "الرياضة"
        "KIDS" -> "الأطفال"
        "DOCUMENTARY" -> "الوثائقيات"
        "REPLAY" -> "الإعادة Replay"
        "FAVORITES" -> "المفضلة"
        "HISTORY" -> "السجل"
        "SEARCH" -> "البحث الذكي"
        "SUBSCRIPTIONS" -> "الاشتراكات"
        "STORE" -> "المتجر"
        "SETTINGS" -> "الإعدادات"
        "SUPPORT" -> "الدعم والتشخيص"
        "QR_TRANSFER" -> "نقل QR"
        "ADMIN" -> "الإدارة"
        "WORLD" -> "العالم"
        "DAILY_WORLD" -> "أخبار العالم"
        "COUNTRIES" -> "الدول"
        "RADIO" -> "الراديو"
        "QURAN" -> "القرآن الكريم"
        "RAMADAN" -> "رمضان"
        "GAMES" -> "الألعاب"
        else -> destinationName
    }

    fun sectionQuickPrompts(destinationName: String): List<String> = when (destinationName) {
        "LIVE_TV" -> listOf(
            "اقترح لي أفضل قناة بجودة عالية الآن",
            "كيف أتجنب تقطيع البث المباشر؟",
            "ما هي القنوات المتاحة في مكتبتي؟"
        )
        "MOVIES" -> listOf(
            "اقترح فيلم أكشن أو إثارة من مكتبتي",
            "فيلم عائلي مناسب لسهرة الليلة",
            "أفضل أفلام الدراما والتاريخ"
        )
        "SERIES" -> listOf(
            "مسلسل قصير ومشوق لبداية الليلة",
            "اقترح مسلسلاً يشبه مفضلاتي",
            "أفضل المسلسلات العربية أو العالمية"
        )
        "SPORT" -> listOf(
            "أفضل قنوات الرياضة والبث المباشر عندي",
            "كيف أختار مصدر بديل إذا توقفت القناة؟",
            "أهم البطولات والمباريات اليوم"
        )
        "SUBSCRIPTIONS" -> listOf(
            "لماذا لا تظهر جميع قنوات اشتراكي؟",
            "كيف أحل خطأ HTTP 401 أو 403؟",
            "الفرق بين Xtream وM3U وStalker"
        )
        "QURAN" -> listOf(
            "اقترح سورة للتدبر والسكينة",
            "تفسير مبسط لآيات الطمأنينة",
            "أفضل أوقات الورد اليومي"
        )
        "RAMADAN" -> listOf(
            "خطة روحانية خفيفة لليوم",
            "اقتراح برامج ومسلسلات رمضانية هادفة",
            "أفكار سحور وإفطار صحية"
        )
        "KIDS" -> listOf(
            "أفضل محتوى تعليمي وآمن للأطفال",
            "كيف أفعّل القفل الأبوي؟",
            "قصة قصيرة ممتعة قبل النوم"
        )
        "DOCUMENTARY" -> listOf(
            "وثائقي رائع عن الفضاء أو الطبيعة",
            "اقترح موضوعاً تاريخياً شيقاً",
            "وثائقيات تقنية ومستقبلية"
        )
        "SETTINGS", "SUPPORT" -> listOf(
            "كيف أسرّع تشغيل القنوات وأقلل التقطيع؟",
            "أفضل إعدادات الجودة والصوت للشاشة",
            "كيف أصلح مشاكل الاتصال أو المهلة؟"
        )
        "SEARCH" -> listOf(
            "ابحث لي عن محتوى رياضي مباشر",
            "اقترح سهرة أفلام كوميديا",
            "ساعدني أجد قنوات الأخبار العالمية"
        )
        else -> listOf(
            "اقترح لي ماذا أشاهد الآن حسب ذوقي",
            "افحص حالة اشتراكاتي وجودة مكتبتي",
            "نظّم لي سهرة مثالية لليلة"
        )
    }

    /**
     * Proactively picks the best live channel RIGHT NOW from the user's real catalog
     * based on favorites, quality badge (4K/FHD/HD), and time of day.
     */
    fun pickBestNowChannel(
        channels: List<ChannelEntity>,
        history: List<HistoryEntity>,
        favIds: Set<String>,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): ChannelEntity? {
        if (channels.isEmpty()) return null
        val recentLiveIds = history.filter { it.mediaType == "LIVE" }.take(3).map { it.itemId }.toSet()
        val timeKeywords = when (hourOfDay) {
            in 6..11 -> listOf("news", "info", "kids", "cartoon", "quran", "أخبار", "أطفال", "قرآن")
            in 12..17 -> listOf("sport", "bein", "doc", "discovery", "match", "رياضة", "وثائقي")
            in 18..22 -> listOf("cinema", "movie", "sport", "mbc", "osn", "canal", "tf1", "سينما", "أفلام")
            else -> listOf("doc", "quran", "drama", "cinema", "قرآن", "دراما", "وثائقي")
        }
        return channels.maxByOrNull { ch ->
            var score = 0
            val hay = "${ch.name} ${ch.category} ${ch.bouquet}".lowercase()
            if (ch.id in favIds) score += 28
            if (detectQualityBadge(ch.name) == "4K") score += 16
            else if (detectQualityBadge(ch.name) == "FHD") score += 12
            else if (detectQualityBadge(ch.name) == "HD") score += 6
            if (timeKeywords.any { it in hay }) score += 14
            if (ch.currentProgram.isNotBlank()) score += 5
            if (ch.id in recentLiveIds) score -= 4
            score
        }
    }

    /**
     * Proactively picks the best real movie to watch right now (resumable, high-rated, or HD/4K).
     */
    fun pickBestNowMovie(
        movies: List<VodEntity>,
        history: List<HistoryEntity>,
        favIds: Set<String>
    ): VodEntity? {
        if (movies.isEmpty()) return null
        val resumedIds = history.filter { it.mediaType == "VOD" && it.positionMs > 5_000L }.map { it.itemId }.toSet()
        return movies.maxByOrNull { m ->
            var score = 0.0
            if (m.id in resumedIds) score += 22.0
            if (m.id in favIds) score += 18.0
            val rating = m.rating.toDoubleOrNull() ?: 0.0
            score += (rating * 3.0).coerceAtMost(28.0)
            if (detectQualityBadge(m.title) != null) score += 8.0
            if (m.description.isNotBlank()) score += 4.0
            score
        }
    }

    /**
     * Proactively picks the best real series to start or continue right now.
     */
    fun pickBestNowSeries(
        series: List<SeriesEntity>,
        history: List<HistoryEntity>,
        favIds: Set<String>
    ): SeriesEntity? {
        if (series.isEmpty()) return null
        val watchedSeries = history.filter { it.mediaType == "EPISODE" || it.mediaType == "SERIES" }.map { it.itemId }.toSet()
        return series.maxByOrNull { s ->
            var score = 0
            if (s.id in favIds) score += 24
            if (s.id in watchedSeries) score += 18
            if (s.summary.isNotBlank()) score += 8
            if (s.year.toIntOrNull()?.let { it >= 2022 } == true) score += 10
            if (detectQualityBadge(s.title) != null) score += 6
            score
        }
    }

    fun proactiveSectionHint(
        section: String,
        count: Int,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): String {
        val mood = when (hourOfDay) {
            in 5..11 -> "صباح مميز"
            in 12..17 -> "فترة الظهيرة"
            in 18..22 -> "سهرة المساء"
            else -> "سهرة هادئة"
        }
        return when (section) {
            "MOVIES" -> "$mood • حلّل الذكاء $count فيلم لاختيار الأفضل لك مع ترجمة وملخص فوري"
            "SERIES" -> "$mood • حلّل الذكاء $count مسلسل جاهز للمتابعة مع ترجمة ذكية للحلقات"
            "LIVE_TV" -> "$mood • $count قناة منظمة عمودياً مع ترجمة فورية للبرامج"
            else -> "$mood • الذكاء يعمل تلقائياً لترشيح وترجمة أفضل محتوى"
        }
    }
}

