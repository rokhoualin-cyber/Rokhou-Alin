package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.launcher.InstalledAppInfo
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.UserPreferencesRepository
import com.example.i18n.AppLanguage
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.theme.RokhouProTheme
import com.example.ui.viewmodel.DiagnosticsReport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RokhouWorldLauncherTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun brand_identity_play_policy_and_home_launcher_manifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ROKHOU WORLD LAUNCHER", appName)
        assertTrue("App name must stay <= 30 chars for Play policy", appName.length <= 30)

        // Verify Home Launcher intent filter is registered on MainActivity
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homeActivities = pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(
            "MainActivity should declare CATEGORY_HOME",
            homeActivities.any { it.activityInfo.packageName == context.packageName }
        )

        // Verify QUERY_ALL_PACKAGES is NOT requested
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(
            "Must use <queries> instead of QUERY_ALL_PACKAGES",
            perms.contains("android.permission.QUERY_ALL_PACKAGES")
        )

        // Verify navigation includes APPS and DIAGNOSTICS
        assertTrue(AppDestination.mainMenuRubrics.contains(AppDestination.APPS))
        assertTrue(AppDestination.mainMenuRubrics.contains(AppDestination.DIAGNOSTICS))
    }

    @Test
    fun launcher_preferences_profiles_and_safe_reset_preserve_user_data() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)

        repo.togglePinnedApp("com.example.video")
        repo.togglePinnedApp("com.example.music")
        repo.toggleHiddenApp("com.example.hidden")
        repo.recordRecentApp("com.example.first")
        repo.recordRecentApp("com.example.second")
        repo.recordRecentApp("com.example.first") // moves to front without duplicating
        repo.updateEconomyMode(true)
        repo.updateBackdrop(BackdropStyle.ROYAL_STADIUM)
        repo.addUserProfile("Cinema Room")
        repo.setParentalPin("1357")

        val saved = repo.settingsFlow.first()
        assertEquals(listOf("com.example.video", "com.example.music"), saved.pinnedAppPackages)
        assertTrue(saved.hiddenAppPackages.contains("com.example.hidden"))
        assertEquals(listOf("com.example.first", "com.example.second"), saved.recentAppPackages)
        assertTrue(saved.economyMode)
        assertEquals("Cinema Room", saved.profileName)
        assertTrue(saved.userProfiles.contains("Cinema Room"))
        assertTrue(saved.parentalPinConfigured)

        // Safe reset resets visual/performance prefs while preserving profiles, PIN, and pinned apps
        repo.resetSafeSettings()
        val afterSafeReset = repo.settingsFlow.first()
        assertFalse(afterSafeReset.economyMode)
        assertEquals(BackdropStyle.ORIGINAL_DEFAULT, afterSafeReset.backdropStyle)
        assertEquals("Cinema Room", afterSafeReset.profileName)
        assertTrue(afterSafeReset.userProfiles.contains("Cinema Room"))
        assertEquals(listOf("com.example.video", "com.example.music"), afterSafeReset.pinnedAppPackages)
        assertTrue(afterSafeReset.parentalPinConfigured)

        // Clean up profile & toggles
        repo.removeUserProfile("Cinema Room")
        repo.togglePinnedApp("com.example.video")
        repo.togglePinnedApp("com.example.music")
        repo.toggleHiddenApp("com.example.hidden")
        repo.clearParentalPin()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun apps_screen_renders_filters_and_invokes_launcher_actions() {
        var homeSettingsClicked = false
        var launchedPkg: String? = null
        var toggledPinPkg: String? = null
        val sampleApps = listOf(
            InstalledAppInfo("org.videolan.vlc", "VLC Player", ".StartActivity", isTvApp = true, isSystemApp = false),
            InstalledAppInfo("com.example.browser", "Web Browser", ".MainActivity", isTvApp = false, isSystemApp = false)
        )

        composeRule.setContent {
            RokhouProTheme {
                AppsScreen(
                    language = AppLanguage.EN,
                    installedApps = sampleApps,
                    pinnedPackages = listOf("org.videolan.vlc"),
                    hiddenPackages = emptySet(),
                    recentPackages = listOf("org.videolan.vlc"),
                    isDefaultLauncher = false,
                    onRefreshApps = {},
                    onOpenHomeSettings = { homeSettingsClicked = true },
                    onLaunchApp = { launchedPkg = it.packageName },
                    onTogglePin = { toggledPinPkg = it },
                    onToggleHide = {},
                    onOpenAppInfo = {}
                )
            }
        }

        composeRule.onNodeWithTag("set_default_launcher_button").assertIsDisplayed().performClick()
        assertTrue(homeSettingsClicked)

        composeRule.onNodeWithTag("apps_search_input").performTextInput("vlc")
        composeRule.onNodeWithTag("installed_app_org.videolan.vlc").assertIsDisplayed().performClick()
        assertEquals("org.videolan.vlc", launchedPkg)

        composeRule.onNodeWithTag("apps_grid")
            .performScrollToNode(hasTestTag("pin_app_org.videolan.vlc"))
        composeRule.waitForIdle()
        // The card itself is clickable (merges descendants), so target the real action
        // node in the unmerged tree to verify pin is reachable without launching the app.
        composeRule.onNodeWithTag("pin_app_org.videolan.vlc", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("org.videolan.vlc", toggledPinPkg)
    }

    @Test
    fun diagnostics_screen_shows_health_and_safe_reset_dialog() {
        var resetCalled = false
        var cacheCleared = false
        var economyToggled = false
        val subs = listOf(
            SubscriptionEntity(
                id = 1L,
                name = "Main IPTV",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://iptv.example",
                isActive = true,
                status = "ACTIVE"
            )
        )
        val logs = listOf(
            DiagnosticLogEntity(level = "INFO", source = "Probe", message = "Network OK")
        )

        composeRule.setContent {
            RokhouProTheme {
                DiagnosticsScreen(
                    language = AppLanguage.AR,
                    diagnostics = DiagnosticsReport(
                        isOnline = true,
                        transportLabel = "Wi-Fi",
                        cacheSizeKb = 1024L,
                        memoryUsedMb = 64L,
                        memoryMaxMb = 512L,
                        httpLatencyMs = 42L,
                        httpProbeStatus = "HTTP 200 (42 ms)"
                    ),
                    subscriptions = subs,
                    logs = logs,
                    isDefaultLauncher = true,
                    economyMode = false,
                    onRunDiagnostics = {},
                    onClearCache = { cacheCleared = true },
                    onResetSettingsPreserveSubs = { resetCalled = true },
                    onToggleEconomyMode = { economyToggled = it }
                )
            }
        }

        composeRule.onNodeWithTag("diagnostics_screen")
            .performScrollToNode(hasTestTag("diag_economy_mode_toggle"))
        composeRule.onNodeWithTag("diag_economy_mode_toggle").performClick()
        assertTrue(economyToggled)

        composeRule.onNodeWithTag("diagnostics_screen")
            .performScrollToNode(hasTestTag("diag_clear_cache_button"))
        composeRule.onNodeWithTag("diag_clear_cache_button").performClick()
        composeRule.onNodeWithTag("confirm_clear_cache_button").assertIsDisplayed().performClick()
        assertTrue(cacheCleared)

        composeRule.onNodeWithTag("diagnostics_screen")
            .performScrollToNode(hasTestTag("diag_reset_settings_button"))
        composeRule.onNodeWithTag("diag_reset_settings_button").performClick()
        composeRule.onNodeWithTag("confirm_reset_settings_button").assertIsDisplayed().performClick()
        assertTrue(resetCalled)
    }
}
