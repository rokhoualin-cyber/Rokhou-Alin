package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.InterfaceMode
import com.example.data.prefs.PlayerEnginePref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.VideoQualityPref
import com.example.data.services.QrCodeGenerator
import com.example.i18n.AppLanguage
import com.example.ui.components.CompatiblePlatform
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.resolveBackdropDrawable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun app_name_and_royal_drawables_exist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ROKHOU WORLD LAUNCHER", appName)

        // Verify all wallpapers and rubric banners resolve to valid drawable resources
        BackdropStyle.entries.forEach { style ->
            RubricVisualSpec.entries.forEach { rubric ->
                val resId = resolveBackdropDrawable(style, rubric.key)
                if (style == BackdropStyle.ROYAL_MINIMAL) {
                    assertNull(resId)
                } else {
                    assertNotNull("Missing backdrop for $style / ${rubric.key}", resId)
                    assertNotNull(context.getDrawable(resId!!))
                }
            }
        }
        // Main brand logo
        assertNotNull(context.getDrawable(R.drawable.ic_rokhou_royal_1797342858333))
        // All rubric emblems (16 core + 6 expansion) have valid banner drawables
        assertTrue(RubricVisualSpec.entries.size >= 16)
        assertEquals(6, CompatiblePlatform.entries.size)
    }

    @Test
    fun preferences_persist_across_repository_recreation_and_pin_verifies() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = UserPreferencesRepository(context)

        repo1.updateLanguage(AppLanguage.AR)
        repo1.updateLightTheme(true)
        repo1.updateBackdrop(BackdropStyle.ROYAL_CINEMA)
        repo1.updateInterfaceMode(InterfaceMode.TV_DPAD)
        repo1.updateIntroAnimation(false)
        repo1.updateVideoQuality(VideoQualityPref.FHD_1080)
        repo1.updatePlayerEngine(PlayerEnginePref.EXTERNAL_PLAYER)
        repo1.updateAudioLang(AudioLangPref.FR)
        repo1.updateSubtitleLang(SubtitleLangPref.AR)
        repo1.updateNetworkTimeout(25)
        repo1.updateAutoReconnect(false)
        repo1.updateAllowMetered(false)
        repo1.updateProfileName("Salon 4K")
        repo1.updateNotificationsEnabled(false)
        repo1.updateAutoCheckUpdates(false)
        repo1.updateBlockAdult(false)
        repo1.setParentalPin("2580")
        repo1.updateProtectSettings(true)

        // Simulate reading from a fresh repository instance after app restart
        val repo2 = UserPreferencesRepository(context)
        val saved = repo2.settingsFlow.first()

        assertEquals(AppLanguage.AR, saved.language)
        assertTrue(saved.isLightIvoryTheme)
        assertEquals(BackdropStyle.ROYAL_CINEMA, saved.backdropStyle)
        assertEquals(InterfaceMode.TV_DPAD, saved.interfaceMode)
        assertFalse(saved.introAnimationEnabled)
        assertEquals(VideoQualityPref.FHD_1080, saved.videoQuality)
        assertEquals(PlayerEnginePref.EXTERNAL_PLAYER, saved.playerEngine)
        assertEquals(AudioLangPref.FR, saved.audioLangPref)
        assertEquals(SubtitleLangPref.AR, saved.subtitleLangPref)
        assertEquals(25, saved.networkTimeoutSec)
        assertFalse(saved.autoReconnectStream)
        assertFalse(saved.allowMeteredPlayback)
        assertEquals("Salon 4K", saved.profileName)
        assertFalse(saved.notificationsEnabled)
        assertFalse(saved.autoCheckUpdates)
        assertFalse(saved.blockAdultContent)
        assertTrue(saved.parentalPinConfigured)
        assertTrue(saved.protectSensitiveSettings)

        assertTrue(repo2.verifyParentalPin("2580"))
        assertFalse(repo2.verifyParentalPin("0000"))

        // Reset all preferences cleanly so subsequent Robolectric UI tests start in default AUTO phone/TV mode
        repo2.updateLanguage(AppLanguage.FR)
        repo2.updateLightTheme(false)
        repo2.updateInterfaceMode(InterfaceMode.AUTO)
        repo2.updateIntroAnimation(true)
        repo2.updateBlockAdult(true)
        repo2.resetBackdropToDefault()
        repo2.clearParentalPin()
        val afterReset = repo2.settingsFlow.first()
        assertEquals(BackdropStyle.ORIGINAL_DEFAULT, afterReset.backdropStyle)
        assertEquals(InterfaceMode.AUTO, afterReset.interfaceMode)
        assertFalse(afterReset.parentalPinConfigured)
        assertFalse(afterReset.protectSensitiveSettings)
    }

    @Test
    fun qr_code_generator_produces_valid_bitmap() {
        val bmp = QrCodeGenerator.generate("http://192.168.1.15:9090/transfer?token=abc123", sizePx = 128)
        assertNotNull(bmp)
        assertEquals(128, bmp!!.width)
        assertEquals(128, bmp.height)
    }

    @Test
    fun pin_security_and_backup_crypto_roundtrip() {
        val salt = com.example.security.PinSecurity.generateSalt()
        val hash = com.example.security.PinSecurity.hashPin("4826", salt)
        assertTrue(com.example.security.PinSecurity.verifyPin("4826", salt, hash))
        assertFalse(com.example.security.PinSecurity.verifyPin("9999", salt, hash))

        val secretPayload = """{"subscriptions":[{"name":"Test","password":"s3cr3tPassword!"}]}"""
        val encrypted = com.example.security.BackupCrypto.encryptWithPassphrase(secretPayload, "RokhouPass!2026")
        assertTrue(encrypted.startsWith("ROKHOU_ENC_V3:"))
        assertFalse(encrypted.contains("s3cr3tPassword!"))

        val decrypted = com.example.security.BackupCrypto.decryptWithPassphrase(encrypted, "RokhouPass!2026")
        assertEquals(secretPayload, decrypted)
    }
}
