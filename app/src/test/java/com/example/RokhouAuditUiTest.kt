package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.services.StoreAndLicenseRepository
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RokhouAuditPhoneUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun dismissIntroIfVisible() {
        val nodes = composeRule.onAllNodes(hasTestTag("royal_intro_overlay")).fetchSemanticsNodes()
        if (nodes.isNotEmpty()) {
            composeRule.onNodeWithTag("royal_intro_overlay").performClick()
            composeRule.waitForIdle()
        }
    }

    private fun openDrawerAndNavigate(drawerTag: String) {
        composeRule.onNodeWithTag("nav_more_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_menu_grid").performScrollToNode(hasTestTag(drawerTag))
        composeRule.onNodeWithTag(drawerTag).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun phone_navigation_wallpapers_settings_and_store_flows_work_end_to_end() {
        composeRule.waitForIdle()
        dismissIntroIfVisible()

        // 1. Verify Home Screen branding, quick rubrics, and compatible platforms
        composeRule.onNodeWithTag("home_wallpaper_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_add_subscription").assertIsDisplayed()

        // 2. Open Wallpaper Library Sheet, select ROYAL_CINEMA, preview, apply, and verify persistence
        composeRule.onNodeWithTag("home_wallpaper_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_item_ROYAL_CINEMA").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_preview_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_apply_button").performClick()
        composeRule.waitForIdle()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesRepository(context)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runBlocking { prefs.settingsFlow.first().backdropStyle == BackdropStyle.ROYAL_CINEMA }
        }
        runBlocking {
            assertEquals(BackdropStyle.ROYAL_CINEMA, prefs.settingsFlow.first().backdropStyle)
        }

        // Restore original per-rubric wallpaper
        composeRule.onNodeWithTag("home_wallpaper_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_reset_default_button").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runBlocking { prefs.settingsFlow.first().backdropStyle == BackdropStyle.ORIGINAL_DEFAULT }
        }
        runBlocking {
            assertEquals(BackdropStyle.ORIGINAL_DEFAULT, prefs.settingsFlow.first().backdropStyle)
        }

        // 3. Navigate across all 14+ rubrics on Phone
        composeRule.onNodeWithTag("nav_live_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DIRECT HD").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_movies").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CINÉMA VOD").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_series").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SÉRIES & SAISONS").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_sport")
        composeRule.onNodeWithText("ARÈNE SPORT").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_kids")
        composeRule.onNodeWithText("UNIVERS KIDS").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_replay")
        composeRule.onNodeWithText("CATCH-UP TV").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_favorites")
        composeRule.onNodeWithText("COLLECTION").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_history")
        composeRule.onNodeWithText("REPRISE").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_search")
        composeRule.onNodeWithText("INDEX GLOBAL").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_subscriptions")
        composeRule.onNodeWithText("MULTI-SOURCES").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_qr_transfer")
        composeRule.onNodeWithText("PONT LAN QR").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_support")
        composeRule.onNodeWithText("DIAGNOSTIC").assertIsDisplayed()

        openDrawerAndNavigate("drawer_nav_admin")
        composeRule.onNodeWithText("CONSOLE SÉCURISÉE").assertIsDisplayed()

        // 4. Store: Activate a valid license code via real UI interaction
        openDrawerAndNavigate("drawer_nav_store")
        composeRule.onNodeWithTag("license_code_input").performTextInput("ROKHOU-YEAR-A7K2-9M4P")
        composeRule.onNodeWithTag("activate_license_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("LICENCE ACTIVE : Annuel Royal"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("LICENCE ACTIVE : Annuel Royal").assertIsDisplayed()

        // 5. Settings: Toggle Arabic RTL, Light Ivory theme, Audio FR, Subtitle AR, Timeout 25s
        openDrawerAndNavigate("drawer_nav_settings")
        composeRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("settings_lang_AR"))
        composeRule.onNodeWithTag("settings_lang_AR").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_light_theme_switch").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("settings_audio_FR"))
        composeRule.onNodeWithTag("settings_audio_FR").performClick()
        composeRule.onNodeWithTag("settings_sub_AR").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("settings_timeout_25"))
        composeRule.onNodeWithTag("settings_timeout_25").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            runBlocking {
                val s = prefs.settingsFlow.first()
                s.language == AppLanguage.AR &&
                    s.isLightIvoryTheme &&
                    s.networkTimeoutSec == 25
            }
        }
        runBlocking {
            val s = prefs.settingsFlow.first()
            assertEquals(AppLanguage.AR, s.language)
            assertTrue(s.isLightIvoryTheme)
            assertEquals(25, s.networkTimeoutSec)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h720dp-xhdpi")
class RokhouAuditTvAndRoomTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun tv_rail_shows_brand_logo_and_switches_screens() {
        composeRule.waitForIdle()
        val introNodes = composeRule.onAllNodes(hasTestTag("royal_intro_overlay")).fetchSemanticsNodes()
        if (introNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("royal_intro_overlay").performClick()
            composeRule.waitForIdle()
        }

        // TV layout automatically shows Side Navigation Rail with real brand logo & redesigned Home sections
        composeRule.onNodeWithTag("rail_brand_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("home_core_launcher_hub").assertIsDisplayed()
        composeRule.onNodeWithTag("home_hero_showcase").assertIsDisplayed()
        composeRule.onNodeWithTag("streaming_platforms_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_direct_sport_section"))
        composeRule.onNodeWithTag("home_direct_sport_section").assertIsDisplayed()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_nouveautes_posters_section"))
        composeRule.onNodeWithTag("home_nouveautes_posters_section").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_live_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DIRECT HD").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SYSTÈME").assertIsDisplayed()
    }

    @Test
    fun room_dao_epg_search_favorites_history_and_store_license_work() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.dao()

        val subId = dao.insertSubscription(
            SubscriptionEntity(
                name = "Test Xtream",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "https://iptv.example.com",
                isActive = true,
                isDefault = true
            )
        )

        dao.insertChannels(
            listOf(
                ChannelEntity(
                    id = "${subId}_live_1",
                    subscriptionId = subId,
                    streamId = "1",
                    name = "Royal Sport HD",
                    streamUrl = "https://stream.example.com/sport.m3u8",
                    country = "FR",
                    category = "Sport",
                    bouquet = "Bouquet Royal",
                    isSport = true
                ),
                ChannelEntity(
                    id = "${subId}_live_2",
                    subscriptionId = subId,
                    streamId = "2",
                    name = "Arryadia HD",
                    streamUrl = "https://stream.example.com/arryadia.m3u8",
                    country = "MA",
                    category = "Sport",
                    bouquet = "Bouquet Maghreb",
                    isSport = true
                )
            )
        )
        dao.insertEpgPrograms(
            listOf(
                EpgProgramEntity(
                    id = "epg_1",
                    subscriptionId = subId,
                    channelStreamId = "1",
                    channelName = "Royal Sport HD",
                    title = "Finale Coupe Royale",
                    startEpochSeconds = 1000L,
                    endEpochSeconds = 5000L,
                    hasArchive = true,
                    archiveUrl = "https://stream.example.com/archive/1.m3u8"
                )
            )
        )

        val epgMatches = dao.searchEpg("Finale")
        assertEquals(1, epgMatches.size)
        assertEquals("Royal Sport HD", epgMatches.first().channelName)
        assertEquals(1, dao.observeAllActiveEpg().first().size)

        dao.upsertFavorite(
            FavoriteEntity(
                key = "LIVE:${subId}_live_1",
                mediaType = "LIVE",
                itemId = "${subId}_live_1",
                subscriptionId = subId,
                title = "Royal Sport HD",
                streamUrl = "https://stream.example.com/sport.m3u8"
            )
        )
        assertEquals(1, dao.getAllFavoritesOnce().size)

        dao.upsertHistory(
            HistoryEntity(
                key = "LIVE:${subId}_live_1",
                mediaType = "LIVE",
                itemId = "${subId}_live_1",
                subscriptionId = subId,
                title = "Royal Sport HD",
                streamUrl = "https://stream.example.com/sport.m3u8",
                positionMs = 12_000L,
                durationMs = 60_000L
            )
        )
        assertEquals(12_000L, dao.getHistoryByKey("LIVE:${subId}_live_1")?.positionMs)

        val store = StoreAndLicenseRepository(dao)
        assertTrue(store.paymentGateway.requestCheckout(store.defaultOffers.first()).isFailure)
        assertTrue(store.activateWithCode("INVALID-CODE").isFailure)
        val okLicense = store.activateWithCode("ROKHOU-MONTH-12AB-34CD")
        assertTrue(okLicense.isSuccess)
        assertEquals("ACTIVE", okLicense.getOrThrow().status)

        db.close()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h720dp-xhdpi")
class RokhouLiveTvSplitDesignTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test
    fun live_tv_split_screen_displays_countries_with_flags_channels_tv_pane_and_epg() {
        val sampleChannels = listOf(
            ChannelEntity(
                id = "1_live_101",
                subscriptionId = 1L,
                streamId = "101",
                name = "TF1 UHD",
                streamUrl = "https://stream.example.com/tf1.m3u8",
                category = "Général",
                country = "FR",
                bouquet = "TNT France",
                currentProgram = "Journal Télévisé",
                nextProgram = "Cinéma du Soir"
            ),
            ChannelEntity(
                id = "1_live_102",
                subscriptionId = 1L,
                streamId = "102",
                name = "2M Monde",
                streamUrl = "https://stream.example.com/2m.m3u8",
                category = "Divertissement",
                country = "MA",
                bouquet = "Maghreb",
                currentProgram = "Soirée Royale"
            )
        )
        val sampleEpg = listOf(
            EpgProgramEntity(
                id = "epg_101",
                subscriptionId = 1L,
                channelStreamId = "101",
                channelName = "TF1 UHD",
                title = "Documentaire Royal",
                startEpochSeconds = 1_700_000_000L,
                endEpochSeconds = 1_700_003_600L
            )
        )

        var fullscreenCalledFor: String? = null
        composeRule.setContent {
            com.example.ui.theme.RokhouProTheme {
                com.example.ui.screens.LiveTvScreen(
                    channels = sampleChannels,
                    subscriptions = emptyList(),
                    favorites = emptyList(),
                    history = listOf(
                        HistoryEntity(
                            key = "LIVE:1_live_102",
                            mediaType = "LIVE",
                            itemId = "1_live_102",
                            subscriptionId = 1L,
                            title = "2M Monde",
                            streamUrl = "https://stream.example.com/2m.m3u8"
                        )
                    ),
                    epgPrograms = sampleEpg,
                    onPlayFullscreen = { fullscreenCalledFor = it.id },
                    onToggleFavorite = {},
                    onGoSubscriptions = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Vertical channels column, preview screen, info/EPG panel, smart pick, translate, and bouquets strip are visible
        composeRule.onNodeWithTag("livetv_preview_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_info_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_golden_ribbon").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_bouquets_row").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channels_column").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channel_101").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channel_102").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_smart_pick_btn").assertIsDisplayed()

        // Selecting a specific bouquet filters the vertical channels column immediately
        composeRule.onNodeWithTag("livetv_bouquet_Général").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("livetv_channel_101").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("livetv_channel_102").fetchSemanticsNodes().size)

        // Switching back to ALL restores both channels
        composeRule.onNodeWithTag("livetv_bouquet_ALL").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("livetv_channel_101").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channel_102").assertIsDisplayed()

        // Prev channel updates info panel to TF1 UHD and displays its EPG, then Play triggers fullscreen
        composeRule.onNodeWithTag("livetv_prev_channel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Documentaire Royal").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_fullscreen_button").performClick()
        assertEquals("1_live_101", fullscreenCalledFor)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xxhdpi")
class RokhouPhoneLiveTvAndWallpapersTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test
    fun phone_live_tv_immediately_displays_channels_and_distinct_rubric_wallpapers() {
        val sampleChannels = listOf(
            ChannelEntity(
                id = "1_live_201",
                subscriptionId = 1L,
                streamId = "201",
                name = "beIN Sports 1 HD",
                streamUrl = "https://stream.example.com/bein1.m3u8",
                category = "Sport",
                bouquet = "Sport"
            ),
            ChannelEntity(
                id = "1_live_202",
                subscriptionId = 1L,
                streamId = "202",
                name = "Al Jazeera News",
                streamUrl = "https://stream.example.com/aljazeera.m3u8",
                category = "News",
                bouquet = "News"
            )
        )

        composeRule.setContent {
            com.example.ui.theme.RokhouProTheme {
                com.example.ui.screens.LiveTvScreen(
                    channels = sampleChannels,
                    subscriptions = emptyList(),
                    favorites = emptyList(),
                    onPlayFullscreen = {},
                    onToggleFavorite = {},
                    onGoSubscriptions = {}
                )
            }
        }
        composeRule.waitForIdle()

        // On phone layout, channels are IMMEDIATELY visible without opening a hidden menu
        composeRule.onNodeWithTag("livetv_phone_channels_list").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channel_201").assertIsDisplayed()
        composeRule.onNodeWithTag("livetv_channel_202").assertIsDisplayed()

        // Tapping a bouquet filters the visible phone channel list immediately
        composeRule.onNodeWithTag("livetv_bouquet_News").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("livetv_channel_202").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("livetv_channel_201").fetchSemanticsNodes().size)

        // Verify all rubrics resolve to distinct wallpaper specs
        val rubricKeys = listOf(
            "HOME", "AI_HUB", "LIVE_TV", "MOVIES", "SERIES", "SPORT", "KIDS",
            "DOCUMENTARY", "REPLAY", "FAVORITES", "HISTORY", "SEARCH",
            "SUBSCRIPTIONS", "STORE", "SETTINGS", "SUPPORT", "QR_TRANSFER",
            "ADMIN", "WORLD", "DAILY_WORLD", "COUNTRIES", "RADIO", "QURAN",
            "RAMADAN", "GAMES"
        )
        val resolvedIds = rubricKeys.map { key ->
            com.example.ui.components.WallpaperCatalog.resolveForRubric(
                style = com.example.data.prefs.BackdropStyle.AUTO_BY_RUBRIC,
                selectedWallpaperId = "",
                activeRubricKey = key
            ).id
        }
        assertEquals(
            "Every screen rubric must have its own unique wallpaper ID",
            rubricKeys.size,
            resolvedIds.distinct().size
        )
    }
}

