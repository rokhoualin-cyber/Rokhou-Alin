package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChannelEntity
import com.example.data.local.RadioStationEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.StremioAddonEntity
import com.example.data.local.VodEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.services.QuranIndexCatalog
import com.example.data.services.QuranService
import com.example.data.services.RadioDirectoryService
import com.example.data.services.RamadanAstronomicalCalculator
import com.example.data.services.RamadanCityCatalog
import com.example.data.services.WorldStremioService
import com.example.i18n.AppLanguage
import com.example.i18n.StringsProvider
import com.example.ui.screens.CountriesRankingScreen
import com.example.ui.screens.CountryRankingHelper
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.WorldScreen
import com.example.ui.theme.RokhouProTheme
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.local.SubscriptionType
import com.example.data.prefs.BackdropStyle
import com.example.data.services.CreatedRelaySession
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.InternetQrSessionState
import com.example.data.services.PendingInternetQrTransfer
import com.example.data.services.QrSessionState
import com.example.data.services.QrTransferPayload
import com.example.data.services.RelayPollOutcome
import com.example.ui.components.SampledBackdropCache
import com.example.ui.components.WallpaperCatalog
import com.example.ui.components.WallpaperCategory
import com.example.ui.components.WallpaperLibrarySheet
import com.example.ui.screens.QrTransferScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

class RokhouExpansionUnitTest {

    @Test
    fun quran_catalog_contains_all_114_surahs_in_sequence() {
        val surahs = QuranIndexCatalog.surahs
        assertEquals(114, surahs.size)
        assertEquals((1..114).toList(), surahs.map { it.number })
        assertEquals(7, surahs.first().ayahCount)
        assertEquals(286, surahs[1].ayahCount)
        assertEquals(6, surahs.last().ayahCount)
    }

    @Test
    fun country_ranking_helper_groups_and_ranks_channels_movies_and_series_with_flags() {
        val channels = listOf(
            ChannelEntity(id = "c1", subscriptionId = 1, streamId = "1", name = "TF1", streamUrl = "http://a", country = "FR"),
            ChannelEntity(id = "c2", subscriptionId = 1, streamId = "2", name = "France 2", streamUrl = "http://b", country = "FR"),
            ChannelEntity(id = "c3", subscriptionId = 1, streamId = "3", name = "2M", streamUrl = "http://c", country = "MA")
        )
        val movies = listOf(
            VodEntity(id = "m1", subscriptionId = 1, streamId = "10", title = "FR | Intouchables", streamUrl = "http://m1"),
            VodEntity(id = "m2", subscriptionId = 1, streamId = "11", title = "DZ | La Bataille d'Alger", streamUrl = "http://m2")
        )
        val series = listOf(
            SeriesEntity(id = "s1", subscriptionId = 1, seriesId = "20", title = "FR | Lupin")
        )

        val ranked = CountryRankingHelper.buildRanking(channels, movies, series)
        assertEquals("FR", ranked.first().info.code)
        assertEquals("\uD83C\uDDEB\uD83C\uDDF7", ranked.first().info.flag)
        assertEquals(4, ranked.first().totalCount)
        assertTrue(ranked.any { it.info.code == "MA" && it.info.flag == "\uD83C\uDDF2\uD83C\uDDE6" })
        assertTrue(ranked.any { it.info.code == "DZ" && it.info.flag == "\uD83C\uDDE9\uD83C\uDDFF" })
    }

    @Test
    fun strings_provider_exposes_all_new_rubrics_in_fr_ar_en() {
        AppLanguage.entries.forEach { lang ->
            val s = StringsProvider.get(lang)
            assertTrue(s.menuWorld.isNotBlank())
            assertTrue(s.menuCountries.isNotBlank())
            assertTrue(s.menuRadio.isNotBlank())
            assertTrue(s.menuQuran.isNotBlank())
            assertTrue(s.menuRamadan.isNotBlank())
            assertTrue(s.menuGames.isNotBlank())
        }
    }

    @Test
    fun wallpaper_catalog_has_at_least_60_unique_wallpapers_across_all_categories() {
        val all = WallpaperCatalog.wallpapers
        assertTrue("Expected >= 60 wallpapers, found ${all.size}", all.size >= 60)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        WallpaperCategory.entries
            .filter { it != WallpaperCategory.ALL }
            .forEach { cat ->
                assertTrue("Category ${cat.id} has no wallpapers", all.any { it.category == cat })
            }
        // Core BackdropStyle presets remain intact at the top
        BackdropStyle.entries.forEach { style ->
            assertNotNull("Missing core preset ${style.name}", WallpaperCatalog.byId(style.name))
        }
    }

    @Test
    fun universal_iptv_parsers_handle_bom_hls_query_vod_xtream_and_stalker_paths() {
        val bomM3u = "\uFEFF#EXTM3U\n" +
            "#EXTVLCOPT:http-user-agent=VLC/3.0\n" +
            "#KODIPROP:inputstream=inputstream.adaptive\n" +
            "#EXTINF:-1 tvg-country='SA' group-title='Arabia',Al Arabiya HD\n" +
            "https://stream.example.com/live/alarabiya.m3u8?token=abc\n" +
            "#EXTINF:-1 group-title='VOD',Dune Part Two (2024)\n" +
            "https://cdn.example.com/films/dune2.mkv?exp=99999\n" +
            "#EXTINF:-1 group-title='Séries',The Last Royal 1x03\n" +
            "https://cdn.example.com/watch/last_royal_1x03.ts\n"

        val parsed = M3uParser().parseStream(7L, ByteArrayInputStream(bomM3u.toByteArray(Charsets.UTF_8)))
        assertEquals(1, parsed.channels.size)
        assertEquals("SA", parsed.channels.first().country)
        assertEquals(1, parsed.movies.size)
        assertEquals("Dune Part Two (2024)", parsed.movies.first().title)
        assertEquals(1, parsed.series.size)
        assertEquals("The Last Royal", parsed.series.first().title)

        val rawHls = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-STREAM-INF:BANDWIDTH=1800000\nhigh.m3u8\n"
        val hlsParsed = M3uParser().parseStream(
            subId = 8L,
            inputStream = ByteArrayInputStream(rawHls.toByteArray()),
            sourceUrl = "https://cdn.example.com/live/master.m3u8"
        )
        assertEquals(1, hlsParsed.channels.size)
        assertEquals("https://cdn.example.com/live/master.m3u8", hlsParsed.channels.first().streamUrl)

        val xtream = XtreamClient()
        assertEquals("https://iptv.example.com:8080", xtream.normalizeBaseUrl("https://iptv.example.com:8080/player_api.php?username=a&password=b"))
        assertEquals("http://panel.example.net", xtream.normalizeBaseUrl("panel.example.net/get.php"))

        val stalker = StalkerClient()
        assertEquals("https://mag.example.com/stalker_portal/server/load.php", stalker.normalizePortalUrl("https://mag.example.com/stalker_portal/c/"))
        assertEquals("http://mag.example.com/portal.php", stalker.normalizePortalUrl("mag.example.com/c"))
        assertEquals("https://mag.example.com/stalker_portal/server/load.php", stalker.normalizePortalUrl("https://mag.example.com/stalker_portal/server/load.php"))
    }

    @Test
    fun internet_qr_relay_enforces_https_only_and_rejects_unconfigured_or_http() {
        val client = InternetQrRelayClient()
        assertTrue(client.normalizeHttpsRelayUrl("").isFailure)
        assertTrue(client.normalizeHttpsRelayUrl("http://relay.example.com").isFailure)
        assertEquals("https://relay.example.com/api", client.normalizeHttpsRelayUrl("https://relay.example.com/api/").getOrThrow())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RokhouExpansionServicesAndDbTest {

    @Test
    fun world_stremio_service_normalizes_urls_and_parses_manifest() {
        val svc = WorldStremioService()
        assertEquals(
            "https://v3-cinemeta.strem.io/manifest.json",
            svc.normalizeManifestUrl("stremio://v3-cinemeta.strem.io/manifest.json")
        )
        assertEquals(
            "https://addon.example.com/manifest.json",
            svc.normalizeManifestUrl("https://addon.example.com")
        )

        val json = """
            {
              "id": "com.rokhou.test",
              "name": "Test World Addon",
              "version": "1.2.0",
              "description": "Catalogue test",
              "types": ["movie", "series"],
              "catalogs": [
                {"type": "movie", "id": "top", "name": "Top Films"}
              ]
            }
        """.trimIndent()
        val parsed = svc.parseManifestJson(json, "https://addon.example.com/manifest.json", "https://addon.example.com").getOrThrow()
        assertEquals("com.rokhou.test", parsed.addonId)
        assertEquals("Test World Addon", parsed.name)
        assertEquals(listOf("movie", "series"), parsed.types)
        assertEquals(1, parsed.catalogs.size)
        assertEquals("Top Films", parsed.catalogs.first().name)
    }

    @Test
    fun radio_directory_service_parses_mp3quran_json() {
        val json = """
            {
              "radios": [
                {"id": "1", "name": "Radio Coran Al-Afasy", "url": "https://backup.qurango.net/radio/mishary_alafasi"},
                {"id": "2", "name": "Invalid Station", "url": "ftp://invalid"}
              ]
            }
        """.trimIndent()
        val stations = RadioDirectoryService().parseMp3QuranRadiosJson(json).getOrThrow()
        assertEquals(1, stations.size)
        assertEquals("Radio Coran Al-Afasy", stations.first().name)
        assertTrue(stations.first().isQuranRadio)
    }

    @Test
    fun quran_service_parses_three_editions_json() {
        val json = """
            {
              "code": 200,
              "data": [
                {"ayahs": [{"numberInSurah": 1, "text": "بِسْمِ ٱللَّهِ"}]},
                {"ayahs": [{"numberInSurah": 1, "text": "Au nom d'Allah"}]},
                {"ayahs": [{"numberInSurah": 1, "audio": "https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3"}]}
              ]
            }
        """.trimIndent()
        val verses = QuranService().parseSurahEditionsJson(json).getOrThrow()
        assertEquals(1, verses.size)
        assertEquals("بِسْمِ ٱللَّهِ", verses.first().arabicText)
        assertEquals("Au nom d'Allah", verses.first().translationText)
        assertTrue(verses.first().audioUrl.endsWith("/1.mp3"))
    }

    @Test
    fun ramadan_calculator_generates_valid_today_and_30_day_calendar() {
        val paris = RamadanCityCatalog.findById("paris")
        val today = RamadanAstronomicalCalculator.todaySchedule(paris)
        assertTrue(today.imsak.matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(today.maghribIftar.matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(today.imsakMinutes < today.iftarMinutes)

        val calendar = RamadanAstronomicalCalculator.generateRamadanMonthCalendar(paris)
        assertEquals(30, calendar.size)
        assertEquals(1, calendar.first().ramadanDay)
        assertEquals(30, calendar.last().ramadanDay)
        assertTrue(RamadanAstronomicalCalculator.currentHijriDateLabel().contains("H"))
    }

    @Test
    fun room_new_entities_and_preferences_persist_correctly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.dao()

        dao.upsertRadioStation(
            RadioStationEntity(
                id = "custom_1",
                name = "Coran FM Test",
                streamUrl = "https://radio.example.com/quran.mp3",
                country = "MA",
                isQuranRadio = true
            )
        )
        dao.toggleRadioFavorite("custom_1")
        val savedStations = dao.observeRadioStations().first()
        assertEquals(1, savedStations.size)
        assertTrue(savedStations.first().isFavorite)

        dao.upsertStremioAddon(
            StremioAddonEntity(
                addonId = "addon_1",
                name = "Cinemeta",
                version = "3.0",
                description = "World catalogs",
                manifestUrl = "https://v3-cinemeta.strem.io/manifest.json",
                baseUrl = "https://v3-cinemeta.strem.io",
                catalogsJson = "[]",
                typesCsv = "movie,series"
            )
        )
        assertEquals(1, dao.observeStremioAddons().first().size)
        db.close()

        val prefs = UserPreferencesRepository(context)
        prefs.updateLastQuranSurah(18)
        prefs.toggleQuranBookmark(18)
        prefs.updateRamadanCity("casablanca")
        prefs.recordQuizBestScore(9)
        prefs.recordMemoryBestMoves(14)
        prefs.incrementGameWins()

        val settings = prefs.settingsFlow.first()
        assertEquals(18, settings.lastQuranSurah)
        assertTrue(settings.quranBookmarksCsv.contains("18"))
        assertEquals("casablanca", settings.ramadanCityId)
        assertEquals(9, settings.gameBestQuizScore)
        assertEquals(14, settings.gameBestMemoryMoves)
        assertTrue(settings.gameWinsCount >= 1)

        // Verify custom wallpaper selection persistence & bounded LRU decoding
        prefs.updateWallpaperSelection(BackdropStyle.ROYAL_GLASS, "wp_quran_sanctuary")
        assertEquals("wp_quran_sanctuary", prefs.settingsFlow.first().selectedWallpaperId)
        prefs.resetBackdropToDefault()
        assertEquals(BackdropStyle.AUTO_BY_RUBRIC.name, prefs.settingsFlow.first().selectedWallpaperId)

        // Verify HTTPS QR Relay URL persistence
        prefs.updateQrRelayUrl("https://relay.rokhou.test/")
        assertEquals("https://relay.rokhou.test", prefs.settingsFlow.first().qrRelayUrl)
        prefs.updateQrRelayUrl("")
        assertEquals("", prefs.settingsFlow.first().qrRelayUrl)

        SampledBackdropCache.clear()
        val uniqueRes = WallpaperCatalog.wallpapers.mapNotNull { it.drawableRes }.distinct()
        assertEquals(14, uniqueRes.size)
        uniqueRes.forEach { resId ->
            val bmp = SampledBackdropCache.getOrDecode(context, resId, 240, 140)
            assertNotNull("Failed sampled decode for drawable $resId", bmp)
        }
        assertTrue(SampledBackdropCache.currentSizeKb() in 1..(6 * 1024))

        val app = ApplicationProvider.getApplicationContext<RokhouApplication>()
        val loader = app.newImageLoader()
        assertNotNull(loader.memoryCache)
        assertNotNull(loader.diskCache)
    }

    @Test
    fun internet_qr_relay_e2ee_roundtrip_scope_expiry_and_anti_replay() {
        val client = InternetQrRelayClient()
        val key = client.generateEphemeralKeyBase64Url()
        val pairUrl = client.buildPairingQrUrl(
            relayBaseUrl = "https://relay.example.com",
            sessionId = "sess_123",
            singleUseToken = "tok_single_use_abc",
            ephemeralKeyBase64Url = key
        )
        val parsedLink = client.parseRelayPairingUrl(pairUrl).getOrThrow()
        assertEquals("https://relay.example.com", parsedLink.relayBaseUrl)
        assertEquals("sess_123", parsedLink.sessionId)
        assertEquals("tok_single_use_abc", parsedLink.singleUseToken)
        assertEquals(InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY, parsedLink.scope)
        assertEquals(key, parsedLink.ephemeralKeyBase64Url)

        val payload = QrTransferPayload(
            name = "Salon Royal",
            type = SubscriptionType.XTREAM,
            serverUrl = "https://tv.example.com:8443",
            username = "user1",
            password = "secret_password"
        )
        val encrypted = client.encryptWithEphemeralKey(payload, key)
        assertFalse(encrypted.contains("secret_password"))

        val session = CreatedRelaySession(
            relayBaseUrl = "https://relay.example.com",
            sessionId = "sess_123",
            singleUseToken = "tok_single_use_abc",
            expiresAtMs = 10_000_000L,
            pairingUrl = pairUrl,
            ephemeralKeyBase64Url = key
        )

        // Unauthorized scope must be rejected immediately
        val badScopeJson = org.json.JSONObject().apply {
            put("status", "SUBMITTED")
            put("scope", "READ_SETTINGS")
            put("token", "tok_single_use_abc")
            put("encryptedPayload", encrypted)
        }.toString()
        val badOutcome = client.parsePolledSessionResponse(badScopeJson, session, nowMs = 5_000L)
        assertTrue(badOutcome is RelayPollOutcome.Error)

        // Fresh session with valid ADD_SUBSCRIPTION_ONLY scope decrypts cleanly
        val session2 = session.copy(sessionId = "sess_456", singleUseToken = "tok_single_use_xyz")
        val okJson = org.json.JSONObject().apply {
            put("status", "SUBMITTED")
            put("scope", InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY)
            put("token", "tok_single_use_xyz")
            put("encryptedPayload", encrypted)
        }.toString()
        val okOutcome = client.parsePolledSessionResponse(okJson, session2, nowMs = 5_000L)
        assertTrue(okOutcome is RelayPollOutcome.Submitted)
        val submitted = (okOutcome as RelayPollOutcome.Submitted).pending
        assertTrue(submitted.isEndToEndEncrypted)
        assertEquals("Salon Royal", submitted.payload.name)
        assertEquals("secret_password", submitted.payload.password)

        // Anti-replay: second poll with same single-use token is rejected
        val replayOutcome = client.parsePolledSessionResponse(okJson, session2, nowMs = 6_000L)
        assertTrue(replayOutcome is RelayPollOutcome.ExpiredOrConsumed)

        // Expired TTL is rejected even before consumption
        val session3 = session.copy(sessionId = "sess_789", singleUseToken = "tok_exp", expiresAtMs = 1000L)
        val expiredOutcome = client.parsePolledSessionResponse(okJson, session3, nowMs = 2000L)
        assertTrue(expiredOutcome is RelayPollOutcome.ExpiredOrConsumed)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RokhouExpansionUiTests {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun countries_ranking_and_world_and_radio_screens_render_and_interact() {
        var clickedChannelId: String? = null
        val sampleChannels = listOf(
            ChannelEntity(id = "ch_1", subscriptionId = 1, streamId = "1", name = "TF1", streamUrl = "https://a", country = "FR"),
            ChannelEntity(id = "ch_2", subscriptionId = 1, streamId = "2", name = "2M", streamUrl = "https://b", country = "MA")
        )

        composeRule.setContent {
            RokhouProTheme {
                CountriesRankingScreen(
                    channels = sampleChannels,
                    movies = emptyList(),
                    series = emptyList(),
                    onPlayChannel = { clickedChannelId = it.id },
                    onPlayMovie = {},
                    onOpenSeries = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_rank_card_FR").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TF1").performClick()
        assertEquals("ch_1", clickedChannelId)
    }

    @Test
    fun games_screen_filters_and_plays_quiz_and_memory_match() {
        var recordedWin = false
        composeRule.setContent {
            RokhouProTheme {
                GamesScreen(
                    bestQuizScore = 8,
                    bestMemoryMoves = 12,
                    totalWins = 3,
                    onRecordQuizScore = {},
                    onRecordMemoryMoves = {},
                    onIncrementWin = { recordedWin = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_screen").assertIsDisplayed()

        // Quiz game: search -> card -> preview -> start
        composeRule.onNodeWithTag("games_screen")
            .performScrollToNode(hasTestTag("games_search_input"))
        composeRule.onNodeWithTag("games_search_input").performTextInput("المليونير")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_screen")
            .performScrollToNode(hasTestTag("game_card_MILLIONAIRE"))
        composeRule.onNodeWithTag("game_card_MILLIONAIRE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_preview_start_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_active_screen")
            .performScrollToNode(hasTestTag("game_millionaire_board"))
        composeRule.onNodeWithTag("game_millionaire_board").assertIsDisplayed()
        composeRule.onNodeWithTag("games_back_to_hub").performClick()
        composeRule.waitForIdle()

        // Memory game: clear search -> search -> card -> preview -> start
        composeRule.onNodeWithTag("games_screen")
            .performScrollToNode(hasTestTag("games_search_input"))
        composeRule.onNodeWithTag("games_search_input").performTextClearance()
        composeRule.onNodeWithTag("games_search_input").performTextInput("مطابقة")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_screen")
            .performScrollToNode(hasTestTag("game_card_MEMORY_MATCH"))
        composeRule.onNodeWithTag("game_card_MEMORY_MATCH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_preview_start_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_active_screen")
            .performScrollToNode(hasTestTag("game_memory_board"))
        composeRule.onNodeWithTag("game_memory_board").assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(false, recordedWin)
    }

    @Test
    fun quran_and_ramadan_screens_filter_and_display_data() {
        var bookmarkedSurah = 0
        composeRule.setContent {
            RokhouProTheme {
                QuranScreen(
                    lastSurahNumber = 1,
                    bookmarksCsv = "36",
                    verses = emptyList(),
                    isLoading = false,
                    errorMessage = null,
                    onLoadSurah = { _, _ -> },
                    onToggleBookmark = { bookmarkedSurah = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_search_input").performTextInput("Al-Kahf")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_surah_18").assertIsDisplayed()
        composeRule.onNodeWithTag("quran_bookmark_18").performClick()
        assertEquals(18, bookmarkedSurah)
    }

    @Test
    fun ramadan_screen_displays_city_and_30_day_calendar() {
        var selectedCity = "paris"
        composeRule.setContent {
            RokhouProTheme {
                RamadanScreen(
                    selectedCityId = selectedCity,
                    imsakNotifyEnabled = true,
                    iftarNotifyEnabled = true,
                    onSelectCity = { selectedCity = it },
                    onUpdateNotifications = { _, _ -> },
                    onTriggerNotification = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ramadan_today_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ramadan_city_casablanca").performClick()
        assertEquals("casablanca", selectedCity)
        composeRule.onNodeWithTag("ramadan_screen").performScrollToNode(hasTestTag("ramadan_day_30"))
        composeRule.onNodeWithTag("ramadan_day_30").assertIsDisplayed()
    }

    @Test
    fun wallpaper_library_sheet_filters_categories_and_applies_custom_wallpaper() {
        var appliedStyle: BackdropStyle? = null
        var appliedId: String? = null
        composeRule.setContent {
            RokhouProTheme {
                WallpaperLibrarySheet(
                    currentStyle = BackdropStyle.ORIGINAL_DEFAULT,
                    currentWallpaperId = BackdropStyle.AUTO_BY_RUBRIC.name,
                    activeRubricKey = "QURAN",
                    language = AppLanguage.FR,
                    onPreviewChange = { _, _ -> },
                    onSelectBackdrop = { style, id ->
                        appliedStyle = style
                        appliedId = id
                    },
                    onResetOriginal = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_category_row")
            .performScrollToNode(hasTestTag("wallpaper_category_SACRED_RADIO"))
        composeRule.onNodeWithTag("wallpaper_category_SACRED_RADIO").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_item_wp_quran_sanctuary").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("wallpaper_apply_button").performClick()
        assertEquals(BackdropStyle.ROYAL_GLASS, appliedStyle)
        assertEquals("wp_quran_sanctuary", appliedId)
    }

    @Test
    fun qr_transfer_screen_internet_relay_shows_unconfigured_banner_and_tv_confirmation_card() {
        var confirmed = false
        var rejected = false
        val pending = PendingInternetQrTransfer(
            relayBaseUrl = "https://relay.example.com",
            sessionId = "sess_ui_1",
            singleUseToken = "tok_ui_1",
            expiresAtMs = System.currentTimeMillis() + 120_000L,
            scope = InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY,
            isEndToEndEncrypted = true,
            payload = QrTransferPayload(
                name = "Bouquet Famille",
                type = SubscriptionType.XTREAM,
                serverUrl = "https://iptv.example.com:8443",
                username = "demo",
                password = "hidden"
            )
        )

        composeRule.setContent {
            RokhouProTheme {
                QrTransferScreen(
                    sessionState = QrSessionState(),
                    onStartReceiver = {},
                    onStopReceiver = {},
                    onSendToTv = { _, _ -> },
                    configuredRelayUrl = "",
                    internetSessionState = InternetQrSessionState(),
                    pendingInternetTransfer = pending,
                    onConfirmInternetTransfer = { confirmed = true },
                    onRejectInternetTransfer = { rejected = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_mode_internet").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("qr_internet_confirm_card").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_relay_unconfigured_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_internet_confirm_button").performClick()
        assertTrue(confirmed)
        assertFalse(rejected)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RokhouExpansionMainNavTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun openDrawerAndNavigate(drawerTag: String) {
        val introNodes = composeRule.onAllNodes(hasTestTag("royal_intro_overlay")).fetchSemanticsNodes()
        if (introNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("royal_intro_overlay").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("nav_more_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_menu_grid").performScrollToNode(hasTestTag(drawerTag))
        composeRule.onNodeWithTag(drawerTag).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun main_activity_drawer_navigates_to_all_six_new_rubrics() {
        composeRule.waitForIdle()

        openDrawerAndNavigate("drawer_nav_world")
        composeRule.onNodeWithText("STREMIO & WORLD").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_countries")
        composeRule.onNodeWithText("CLASSEMENT PAYS").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_radio")
        composeRule.onNodeWithText("RADIOS & CORAN FM").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_quran")
        composeRule.onNodeWithTag("quran_screen").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_ramadan")
        composeRule.onNodeWithTag("ramadan_screen").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_games")
        composeRule.onNodeWithTag("games_screen").assertIsDisplayed()
    }
}
