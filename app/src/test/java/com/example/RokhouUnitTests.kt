package com.example

import com.example.data.iptv.M3uParser
import com.example.data.services.AdminRepository
import com.example.i18n.AppLanguage
import com.example.i18n.StringsProvider
import com.example.security.BackupCrypto
import com.example.security.PinSecurity
import com.example.ui.theme.BlueSilver
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.RoyalBlood
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class RokhouUnitTests {

    @Test
    fun royal_blood_official_palette_matches_specification() {
        assertEquals(0xFF123B78.toInt(), RoyalBlue.value.toLong().ushr(32).toInt())
        assertEquals(0xFF123B78.toInt(), RoyalBlood.value.toLong().ushr(32).toInt())
        assertEquals(0xFFFFD36A.toInt(), RoyalGold.value.toLong().ushr(32).toInt())
        assertEquals(0xFFF4F1E9.toInt(), IvoryWhite.value.toLong().ushr(32).toInt())
        assertEquals(0xFFAEBBD0.toInt(), BlueSilver.value.toLong().ushr(32).toInt())
    }

    @Test
    fun languages_fr_ar_en_are_complete_and_arabic_is_rtl() {
        assertFalse(AppLanguage.FR.isRtl)
        assertTrue(AppLanguage.AR.isRtl)
        assertFalse(AppLanguage.EN.isRtl)

        AppLanguage.entries.forEach { lang ->
            val s = StringsProvider.get(lang)
            assertTrue(s.brandTitle.isNotBlank())
            assertTrue(s.menuHome.isNotBlank())
            assertTrue(s.menuLiveTv.isNotBlank())
            assertTrue(s.menuSettings.isNotBlank())
            assertTrue(s.menuAdmin.isNotBlank())
        }
    }

    @Test
    fun m3u_parser_classifies_live_sport_kids_adult_movies_and_series() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="tf1.fr" tvg-logo="https://example.com/tf1.png" group-title="FR| Général" catchup="default" catchup-days="7",TF1 HD
            https://stream.example.com/live/tf1.m3u8
            #EXTINF:-1 group-title="Sport",beIN Sports 1
            https://stream.example.com/live/bein1.m3u8
            #EXTINF:-1 group-title="Jeunesse",Gulli Kids HD
            https://stream.example.com/live/gulli.m3u8
            #EXTINF:-1 group-title="Adult +18",Adult Channel XXX
            https://stream.example.com/live/adult.m3u8
            #EXTINF:-1 group-title="Cinéma",Inception (2010)
            https://stream.example.com/movie/inception.mp4
            #EXTINF:-1 group-title="Séries",Atlas S01E01
            https://stream.example.com/series/atlas_s01e01.mkv
        """.trimIndent()

        val output = M3uParser().parseStream(subId = 42L, inputStream = ByteArrayInputStream(sampleM3u.toByteArray()))
        assertEquals(4, output.channels.size)
        assertEquals(1, output.movies.size)
        assertEquals(1, output.series.size)

        val tf1 = output.channels.first { it.name == "TF1 HD" }
        assertTrue(tf1.hasCatchup)
        assertEquals(7, tf1.catchupDays)
        assertEquals("FR", tf1.country)

        val bein = output.channels.first { it.name.contains("beIN") }
        assertTrue(bein.isSport)

        val gulli = output.channels.first { it.name.contains("Gulli") }
        assertTrue(gulli.isKids)

        val adult = output.channels.first { it.name.contains("Adult") }
        assertTrue(adult.isAdult)

        assertEquals("Inception (2010)", output.movies.first().title)
        assertEquals("Atlas", output.series.first().title)
    }

    @Test
    fun admin_repository_rejects_non_https_and_blank_token() = runBlocking {
        val repo = AdminRepository()
        val httpRes = repo.fetchAdminSnapshot("http://admin.example.com", "token-123")
        assertTrue(httpRes.isFailure)

        val emptyTokenRes = repo.fetchAdminSnapshot("https://admin.example.com", "   ")
        assertTrue(emptyTokenRes.isFailure)
    }
}
