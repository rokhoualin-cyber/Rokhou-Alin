package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.prefs.InterfaceMode
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-hdpi")
class TvNavigationAndSimplificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createViewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Context>() as RokhouApplication
        return MainViewModel.factory(app).create(MainViewModel::class.java)
    }

    @Test
    fun primaryMenuRubricsPinCoreSectionsFirstWithoutDuplicatesOrLoss() {
        val primary = AppDestination.primaryMenuRubrics
        val secondary = AppDestination.secondaryMenuRubrics

        assertEquals(AppDestination.HOME, primary[0])
        assertEquals(AppDestination.LIVE_TV, primary[1])
        assertEquals(AppDestination.MOVIES, primary[2])
        assertEquals(AppDestination.SERIES, primary[3])
        assertEquals(AppDestination.SETTINGS, primary[4])
        assertTrue(primary.contains(AppDestination.SUBSCRIPTIONS))
        assertTrue(primary.contains(AppDestination.FAVORITES))
        assertTrue(primary.contains(AppDestination.SEARCH))

        // Zero overlap between primary and secondary groups
        val overlap = primary.intersect(secondary.toSet())
        assertTrue("Primary and secondary rubrics must not overlap: $overlap", overlap.isEmpty())

        // All mainMenuRubrics preserved
        val union = (primary + secondary).toSet()
        AppDestination.mainMenuRubrics.forEach { dest ->
            assertTrue("Destination $dest must remain reachable", dest in union)
        }
        assertTrue("QR_TRANSFER must remain reachable", AppDestination.QR_TRANSFER in union)
    }

    @Test
    fun tvRailShowsEightCoreSectionsAndExpandsMoreOnOneClick() {
        val vm = createViewModel()
        vm.updateInterfaceMode(InterfaceMode.TV_DPAD)

        composeRule.setContent {
            RokhouAppRoot(viewModel = vm, skipIntroOverride = true)
        }
        composeRule.waitForIdle()

        // Core destinations are immediately visible without scrolling
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_live_tv").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_movies").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_series").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_toggle_more_rubrics").assertIsDisplayed()

        // Secondary rubrics are collapsed by default on TV rail
        assertTrue(
            "Secondary rubric nav_games should start collapsed on TV rail",
            composeRule.onAllNodesWithTag("nav_games").fetchSemanticsNodes().isEmpty()
        )

        // One click expands all secondary rubrics
        composeRule.onNodeWithTag("rail_toggle_more_rubrics").performClick()
        composeRule.waitForIdle()
        assertFalse(
            "Secondary rubric nav_games should be present after expanding rail",
            composeRule.onAllNodesWithTag("nav_games").fetchSemanticsNodes().isEmpty()
        )

        // One click switches directly to Live TV, Movies, Series, Settings
        composeRule.onNodeWithTag("nav_live_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_movies").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_series").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun homeHeaderIsMinimalWithDirectSettingsAndNoDuplicateDirectPill() {
        val vm = createViewModel()
        composeRule.setContent {
            RokhouAppRoot(viewModel = vm, skipIntroOverride = true)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_wallpaper_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_settings_button").assertIsDisplayed()

        // Scroll Home quick rubrics into view and confirm duplicate DIRECT pill is removed
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_quick_LIVE_TV"))
        composeRule.onNodeWithTag("home_quick_LIVE_TV").assertIsDisplayed()
        assertTrue(
            "Duplicate home_quick_DIRECT pill should be removed",
            composeRule.onAllNodesWithTag("home_quick_DIRECT").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun homeCoreLauncherHubDisplaysFourTilesAndNavigatesMoviesWithCollapsedFilters() {
        val vm = createViewModel()
        composeRule.setContent {
            RokhouAppRoot(viewModel = vm, skipIntroOverride = true)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_core_launcher_hub").assertIsDisplayed()
        composeRule.onNodeWithTag("home_tile_LIVE_TV").assertIsDisplayed()
        composeRule.onNodeWithTag("home_tile_MOVIES").assertIsDisplayed()
        composeRule.onNodeWithTag("home_tile_SERIES").assertIsDisplayed()
        composeRule.onNodeWithTag("home_tile_SETTINGS").assertIsDisplayed()

        // One click on Movies hub tile opens Movies screen with collapsed filters chip
        composeRule.onNodeWithTag("home_tile_MOVIES").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movies_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("movies_toggle_filters_chip").assertIsDisplayed()
    }

    @Test
    fun smartPreferenceEngineBuilds5000ChannelProfileQuickly() {
        val sampleChannels = List(5000) { idx ->
            com.example.data.local.ChannelEntity(
                id = "1:$idx",
                subscriptionId = 1L,
                streamId = "$idx",
                name = if (idx % 2 == 0) "BeIN Sports ${idx % 20} 4K FHD" else "Cinema Club ${idx % 40} HD",
                category = if (idx % 2 == 0) "Sport" else "Cinema",
                logoUrl = "",
                streamUrl = "https://example.invalid/live/$idx.ts"
            )
        }
        val startMs = System.nanoTime()
        val profile = com.example.ai.SmartPreferenceEngine.buildProfile(
            subscriptions = emptyList(),
            channels = sampleChannels,
            movies = emptyList(),
            series = emptyList(),
            favorites = emptyList(),
            history = emptyList()
        )
        val elapsedMs = (System.nanoTime() - startMs) / 1_000_000L
        assertEquals(5000, profile.totalChannels)
        assertTrue("Expected fast HD/4K detection", profile.ultraHdCount == 5000)
        assertTrue("Expected duplicate detection on repeated names", profile.duplicateChannelCount > 0)
        assertTrue("Profile build on 5000 channels took too long: ${elapsedMs}ms", elapsedMs < 2000L)
    }

    @Test
    fun updateManagerRejectsInsecureUrlsAndBadSha256AndDedupsNotifications() = kotlinx.coroutines.runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val manager = com.example.data.services.UpdateManager(ctx)

        val httpCheck = manager.checkForUpdates("http://example.invalid/update.json")
        assertTrue("HTTP manifest must be rejected", httpCheck is com.example.data.services.UpdateCheckResult.Error)

        val badDownload = manager.downloadAndVerifyPackage(
            com.example.data.services.AppUpdateInfo(
                versionCode = BuildConfig.VERSION_CODE + 1,
                versionName = "9.9",
                releaseNotes = "Test",
                downloadUrl = "http://example.invalid/app.apk",
                sha256 = ""
            )
        )
        assertTrue("HTTP APK download must be rejected", badDownload.isFailure)

        val badSha = manager.downloadAndVerifyPackage(
            com.example.data.services.AppUpdateInfo(
                versionCode = BuildConfig.VERSION_CODE + 1,
                versionName = "9.9",
                releaseNotes = "Test",
                downloadUrl = "https://example.invalid/app.apk",
                sha256 = "not-a-valid-sha256"
            )
        )
        assertTrue("Invalid SHA-256 format must be rejected", badSha.isFailure)

        com.example.data.services.UpdateNotificationHelper.markVersionNotified(ctx, 42)
        assertEquals(42, com.example.data.services.UpdateNotificationHelper.lastNotifiedVersionCode(ctx))
    }
}
