package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.services.AdhkarCatalog
import com.example.data.services.FreeChannelCategory
import com.example.data.services.FreeChannelContinent
import com.example.data.services.FreeChannelsService
import com.example.data.services.QiblaCalculator
import com.example.data.services.UpdateCheckResult
import com.example.data.services.UpdateManager
import com.example.data.services.WorldStremioService
import com.example.games.GameId
import com.example.games.GamesQuestionBank
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorldLauncherNineFeaturesTest {

    @Test
    fun streamingPlatforms_includeRequiredServicesWithHttpsUrls() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val platforms = WorldStremioService().inspectStreamingPlatformShortcuts(context)
        val ids = platforms.map { it.id }.toSet()

        val required = listOf(
            "netflix",
            "prime_video",
            "disney_plus",
            "shahid",
            "starzplay",
            "osn_plus",
            "tod",
            "crunchyroll"
        )
        required.forEach { id ->
            assertTrue("Missing platform $id", id in ids)
        }
        platforms.forEach { entry ->
            assertTrue(
                "Platform ${entry.id} officialUrl must use HTTPS: ${entry.officialUrl}",
                entry.officialUrl.startsWith("https://")
            )
            assertTrue(
                "Platform ${entry.id} should list at least one package name",
                entry.packageNames.isNotEmpty()
            )
        }
    }

    @Test
    fun freeChannelsService_parsesDeduplicatesAndClassifies() {
        val service = FreeChannelsService()
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="alj" tvg-logo="https://example.com/a.png" tvg-country="QA" tvg-language="Arabic" group-title="News",الجزيرة الإخبارية
            https://stream.example.com/news1.m3u8
            #EXTINF:-1 tvg-id="dup" tvg-country="QA" group-title="News",Duplicate URL
            https://stream.example.com/news1.m3u8
            #EXTINF:-1 tvg-id="fr_sp" tvg-country="FR" tvg-language="French" group-title="Sports",Sport Open FR
            https://stream.example.com/sport.m3u8
            #EXTINF:-1 tvg-id="dz_doc" tvg-country="DZ" group-title="Documentary",وثائقية الجزائر
            https://stream.example.com/doc.m3u8
        """.trimIndent()

        val channels = service.parseOpenM3u(m3u)
        assertEquals(3, channels.size)

        assertEquals(FreeChannelCategory.NEWS, channels[0].category)
        assertEquals(FreeChannelContinent.MIDDLE_EAST, channels[0].continent)

        assertEquals(FreeChannelCategory.SPORTS, channels[1].category)
        assertEquals(FreeChannelContinent.EUROPE, channels[1].continent)

        assertEquals(FreeChannelCategory.DOCUMENTARY, channels[2].category)
        assertEquals(FreeChannelContinent.AFRICA, channels[2].continent)
    }

    @Test
    fun qiblaCalculator_computesReasonableBearingsAndDirections() {
        // Algiers (36.7538, 3.0588) -> East-Southeast (~105 deg)
        val algiersBearing = QiblaCalculator.bearingToKaabaDegrees(36.7538, 3.0588)
        assertTrue("Algiers bearing out of range: $algiersBearing", algiersBearing in 95.0..115.0)
        assertEquals("الشرق", QiblaCalculator.directionLabelAr(algiersBearing))

        // Paris (48.8566, 2.3522) -> Southeast (~119 deg)
        val parisBearing = QiblaCalculator.bearingToKaabaDegrees(48.8566, 2.3522)
        assertTrue("Paris bearing out of range: $parisBearing", parisBearing in 110.0..130.0)
        assertEquals("الجنوب الشرقي", QiblaCalculator.directionLabelAr(parisBearing))

        // Cairo (30.0444, 31.2357) -> Southeast (~136 deg)
        val cairoBearing = QiblaCalculator.bearingToKaabaDegrees(30.0444, 31.2357)
        assertTrue("Cairo bearing out of range: $cairoBearing", cairoBearing in 125.0..145.0)
        assertEquals("الجنوب الشرقي", QiblaCalculator.directionLabelAr(cairoBearing))
    }

    @Test
    fun adhkarCatalog_hasAllCategoriesPopulated() {
        assertTrue(AdhkarCatalog.categories.isNotEmpty())
        AdhkarCatalog.categories.forEach { cat ->
            val matching = AdhkarCatalog.items.filter { it.category == cat }
            assertTrue("Category '$cat' should have items", matching.isNotEmpty())
            matching.forEach { item ->
                assertTrue(item.arabicText.isNotBlank())
                assertTrue(item.repeatCount >= 1)
                assertTrue(item.reference.isNotBlank())
            }
        }
    }

    @Test
    fun gamesCatalogAndQuestionBank_integrityChecksPass() {
        assertEquals(15, GameId.entries.size)
        assertEquals(15, GamesQuestionBank.millionaireLadder.size)

        val allSets = listOf(
            "trivia" to GamesQuestionBank.trivia,
            "synonymsAntonyms" to GamesQuestionBank.synonymsAntonyms,
            "oddOneOut" to GamesQuestionBank.oddOneOut,
            "logicRiddles" to GamesQuestionBank.logicRiddles
        )
        allSets.forEach { (name, list) ->
            assertTrue("$name should not be empty", list.isNotEmpty())
            list.forEach { q ->
                assertTrue("$name prompt blank", q.promptAr.isNotBlank())
                assertTrue("$name options should have at least 2 entries", q.options.size >= 2)
                assertTrue(
                    "$name correctIndex out of bounds for '${q.promptAr}'",
                    q.correctIndex in q.options.indices
                )
            }
        }
        assertTrue(GamesQuestionBank.scrambleWords.isNotEmpty())
    }

    @Test
    fun updateManager_enforcesNotConfiguredAndHttpsOnly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = UpdateManager(context)

        val blank = manager.checkForUpdates("   ")
        assertTrue(blank is UpdateCheckResult.NotConfigured)

        val http = manager.checkForUpdates("http://example.com/update.json")
        assertTrue(http is UpdateCheckResult.Error)
    }
}
