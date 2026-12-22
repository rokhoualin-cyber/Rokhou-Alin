package com.example

import com.example.ai.SmartPreferenceEngine
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.findAlternativeChannels
import com.example.data.iptv.normalizeChannelMatchKey
import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartIntelligenceEngineTest {

    @Test
    fun xtreamM3uFallbackUrlsEncodeSpecialCharacters() {
        val urls = XtreamClient().buildM3uFallbackUrls(
            baseUrl = "http://panel.example.com:8080/",
            user = "user name",
            pass = "p@ss&word=1"
        )
        assertTrue(urls.isNotEmpty())
        assertTrue(urls.any { it.contains("type=m3u_plus") })
        assertTrue(urls.all { !it.contains("user name") })
        assertTrue(urls.all { it.contains("p%40ss%26word%3D1") })
    }

    @Test
    fun backupChannelMatcherNormalizesAndPrefersOtherVerifiedSubscription() {
        assertEquals(
            normalizeChannelMatchKey("[AR] beIN Sports 1 4K VIP"),
            normalizeChannelMatchKey("beIN Sports 1 FHD (Backup)")
        )
        val target = ChannelEntity(
            id = "1_live_1",
            subscriptionId = 1L,
            streamId = "1",
            name = "[AR] beIN Sports 1 4K",
            streamUrl = "http://a/1.ts",
            category = "Sport"
        )
        val unavailableSameSub = ChannelEntity(
            id = "1_live_2",
            subscriptionId = 1L,
            streamId = "2",
            name = "beIN Sports 1 SD",
            streamUrl = "http://a/2.ts",
            category = "Sport",
            isAvailableVerified = false
        )
        val verifiedOtherSub = ChannelEntity(
            id = "2_live_9",
            subscriptionId = 2L,
            streamId = "9",
            name = "beIN Sports 1 FHD",
            streamUrl = "http://b/9.ts",
            category = "Sport",
            isAvailableVerified = true
        )
        val alts = findAlternativeChannels(target, listOf(target, unavailableSameSub, verifiedOtherSub))
        assertEquals(2, alts.size)
        assertEquals("2_live_9", alts.first().id)
    }

    @Test
    fun smartPreferenceEngineDetectsQualityBadges() {
        assertEquals("4K", SmartPreferenceEngine.detectQualityBadge("MBC 1 UHD 4K"))
        assertEquals("FHD", SmartPreferenceEngine.detectQualityBadge("Canal+ FHD 1080p"))
        assertEquals("HEVC", SmartPreferenceEngine.detectQualityBadge("Sky Sport H265 HEVC"))
        assertEquals("HD", SmartPreferenceEngine.detectQualityBadge("Al Jazeera HD"))
        assertEquals(null, SmartPreferenceEngine.detectQualityBadge("Classic TV"))
    }

    @Test
    fun smartPreferenceEngineLearnsPreferencesAndBuildsRankedPicks() {
        val subs = listOf(
            SubscriptionEntity(id = 1L, name = "Main", type = "XTREAM", serverUrl = "http://x", isActive = true),
            SubscriptionEntity(id = 2L, name = "Backup", type = "M3U", serverUrl = "http://y", isActive = false, lastError = "HTTP 401")
        )
        val channels = listOf(
            ChannelEntity(id = "c1", subscriptionId = 1L, streamId = "1", name = "beIN Sport 1 4K", streamUrl = "http://s/1", category = "Sport"),
            ChannelEntity(id = "c2", subscriptionId = 1L, streamId = "2", name = "beIN Sport 1 FHD", streamUrl = "http://s/2", category = "Sport"),
            ChannelEntity(id = "c3", subscriptionId = 1L, streamId = "3", name = "News TV", streamUrl = "http://s/3", category = "News")
        )
        val movies = listOf(
            VodEntity(id = "m1", subscriptionId = 1L, streamId = "10", title = "Royal Chase 4K", streamUrl = "http://m/10", genre = "Action"),
            VodEntity(id = "m2", subscriptionId = 1L, streamId = "11", title = "Quiet Dawn", streamUrl = "http://m/11", genre = "Drama")
        )
        val series = listOf(
            SeriesEntity(id = "s1", subscriptionId = 1L, seriesId = "20", title = "Legend", genre = "Action")
        )
        val favs = listOf(
            FavoriteEntity(key = "VOD:m1", mediaType = "VOD", itemId = "m1", subscriptionId = 1L, title = "Royal Chase 4K", subtitle = "Action", posterUrl = "", streamUrl = "http://m/10")
        )
        val hist = listOf(
            HistoryEntity(key = "LIVE:c1", mediaType = "LIVE", itemId = "c1", subscriptionId = 1L, title = "beIN Sport 1 4K", subtitle = "Sport • Live", posterUrl = "", streamUrl = "http://s/1")
        )

        val profile = SmartPreferenceEngine.buildProfile(subs, channels, movies, series, favs, hist, hourOfDay = 20)
        assertEquals(1, profile.activeSubsCount)
        assertEquals(1, profile.issueSubsCount)
        assertEquals("سهرة المساء", profile.timeHabitLabel)
        assertTrue(profile.topCategories.contains("Action"))
        assertTrue(profile.ultraHdCount >= 2)
        assertTrue(profile.duplicateChannelCount >= 1)
        assertTrue(profile.smartHeadline.contains("1"))

        val picks = SmartPreferenceEngine.buildSmartPicks(profile, channels, movies, series, favs, limit = 5)
        assertTrue(picks.isNotEmpty())
        assertEquals("Royal Chase 4K", picks.first().title)
        assertNotNull(picks.first().reason)
    }

    @Test
    fun sectionQuickPromptsExistForMajorSections() {
        listOf("HOME", "LIVE_TV", "MOVIES", "SERIES", "SPORT", "SUBSCRIPTIONS", "QURAN", "RAMADAN", "KIDS", "DOCUMENTARY", "SETTINGS", "SEARCH").forEach { key ->
            val prompts = SmartPreferenceEngine.sectionQuickPrompts(key)
            assertFalse("Prompts must not be empty for $key", prompts.isEmpty())
        }
    }
}
