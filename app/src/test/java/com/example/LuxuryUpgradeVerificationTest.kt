package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.launcher.AppFolder
import com.example.data.launcher.AppFolderDefaults
import com.example.data.launcher.AppSortMode
import com.example.data.launcher.DeviceMonitorHelper
import com.example.data.launcher.InstalledAppInfo
import com.example.data.launcher.WeatherSnapshot
import com.example.data.prefs.UserSettings
import com.example.i18n.AppLanguage
import com.example.ui.components.WallpaperCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LuxuryUpgradeVerificationTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun appNameAndManifestResourcesMatchWorldLauncher() {
        val appName = context.getString(R.string.app_name)
        assertEquals("ROKHOU WORLD LAUNCHER", appName)
        assertTrue(appName.length <= 30)

        val res = context.resources
        assertTrue(res.getIdentifier("ic_launcher_rokhou_emblem", "drawable", context.packageName) != 0)
        assertTrue(res.getIdentifier("ic_rokhou_3d_r_mark", "drawable", context.packageName) != 0)
        assertTrue(res.getIdentifier("img_splash_luxury_3d_1797931299472", "drawable", context.packageName) != 0)
        assertTrue(res.getIdentifier("img_wall_gold_obsidian_1797931298647", "drawable", context.packageName) != 0)
        assertTrue(res.getIdentifier("tv_banner", "drawable", context.packageName) != 0)
    }

    @Test
    fun userSettingsDefaultsConfigure10sIntroAndScreensaver() {
        val defaults = UserSettings()
        assertEquals(10, defaults.introDurationSec)
        assertTrue(defaults.screensaverEnabled)
        assertEquals(5, defaults.screensaverTimeoutMin)
        assertEquals(1.0f, defaults.fontScaleFactor)
        assertFalse(defaults.reduceEffects)
        assertEquals(AppSortMode.ALPHA.name, defaults.appSortMode)
    }

    @Test
    fun smartFoldersSerializeAndClassifyAppsCorrectly() {
        val initial = AppFolderDefaults.defaultFolders(AppLanguage.AR)
        assertTrue(initial.size >= 6)

        val custom = initial + AppFolder("custom_1", "My VIP", "OTHER", listOf("com.example.vip"))
        val json = AppFolderDefaults.serializeFolders(custom)
        val parsed = AppFolderDefaults.parseFolders(json, AppLanguage.AR)
        val found = parsed.firstOrNull { it.id == "custom_1" }
        assertNotNull(found)
        assertEquals("My VIP", found?.name)
        assertTrue(found?.packages?.contains("com.example.vip") == true)

        assertEquals(
            "movies",
            AppFolderDefaults.suggestFolderId(InstalledAppInfo("com.netflix.mediaclient", "Netflix", "Main", true, false))
        )
        assertEquals(
            "sport",
            AppFolderDefaults.suggestFolderId(InstalledAppInfo("com.bein.tod", "TOD Sport", "Main", true, false))
        )
        assertEquals(
            "music",
            AppFolderDefaults.suggestFolderId(InstalledAppInfo("com.spotify.music", "Spotify", "Main", false, false))
        )
    }

    @Test
    fun usageCountsRoundTripPreservesCountsAndSorting() {
        val json = AppFolderDefaults.serializeUsageCounts(mapOf("app.a" to 3, "app.b" to 12, "app.zero" to 0))
        val parsed = AppFolderDefaults.parseUsageCounts(json)
        assertEquals(12, parsed["app.b"])
        assertEquals(3, parsed["app.a"])
        assertFalse(parsed.containsKey("app.zero"))
    }

    @Test
    fun safeCleanupRemovesTempCacheOnly() {
        val tmpFile = File(context.cacheDir, "temp_probe.tmp").apply { writeText("1234567890") }
        val dbDir = File(context.filesDir, "datastore").apply { mkdirs() }
        val dbSentinel = File(dbDir, "keep.prefs").apply { writeText("precious") }

        DeviceMonitorHelper.safeCleanupTempCache(context)

        assertFalse("Temp cache file should be cleaned", tmpFile.exists())
        assertTrue("Data/prefs sentinel MUST be preserved", dbSentinel.exists())
        dbSentinel.delete()
    }

    @Test
    fun weatherSnapshotDetectsStaleDataHonestly() {
        val now = System.currentTimeMillis()
        val fresh = WeatherSnapshot("Casablanca", 22.0, 0, now - 10_000L)
        val stale = WeatherSnapshot("Casablanca", 22.0, 0, now - 3 * 3600_000L)
        assertFalse(fresh.isStale(now))
        assertTrue(stale.isStale(now))
        assertEquals("صافي", fresh.conditionLabel(AppLanguage.AR))
    }

    @Test
    fun luxuryGoldWallpaperIsRegisteredInCatalog() {
        val homeSpec = WallpaperCatalog.resolveForRubric(
            com.example.data.prefs.BackdropStyle.AUTO_BY_RUBRIC,
            com.example.data.prefs.BackdropStyle.AUTO_BY_RUBRIC.name,
            "HOME"
        )
        assertEquals(R.drawable.img_wall_gold_obsidian_1797931298647, homeSpec.drawableRes)
        assertNotNull(WallpaperCatalog.byId("wp_gold_obsidian_cinema"))
    }
}
