package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.security.PinSecurity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rokhou_pro_prefs")

enum class BackdropStyle(val labelFr: String, val labelEn: String, val labelAr: String) {
    AUTO_BY_RUBRIC("Cinéma par Rubrique (Origine)", "Per-Rubric Cinema (Original)", "خلفيات مخصصة لكل قسم"),
    ROYAL_GLASS("Verre Royal Blood", "Royal Blood Glass", "زجاج رويال بلود"),
    ROYAL_CINEMA("Salle Cinéma Royale", "Royal Cinema Hall", "صالة السينما الملكية"),
    ROYAL_STADIUM("Arène Sport Royale", "Royal Sport Arena", "ملعب الرياضة الملكي"),
    ROYAL_THEATER("Univers Jeunesse Royal", "Royal Kids Theater", "عالم الأطفال الملكي"),
    ROYAL_LOUNGE("Salon Verre & Or", "Royal Glass & Gold", "الصالة الذهبية الملكية"),
    ROYAL_MINIMAL("Dégradé Royal Pur", "Pure Royal Gradient", "تدرج ملكي نقي");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
        AppLanguage.AR -> labelAr
    }

    companion object {
        val ORIGINAL_DEFAULT = AUTO_BY_RUBRIC
    }
}

enum class InterfaceMode { AUTO, TOUCH, TV_DPAD }
enum class VideoQualityPref { AUTO, FHD_1080, HD_720, SD_480 }
enum class PlayerEnginePref { MEDIA3_EXO, EXTERNAL_PLAYER }

enum class AudioLangPref(val code: String?, val labelFr: String, val labelEn: String, val labelAr: String) {
    AUTO(null, "Auto (Flux)", "Auto (Stream)", "تلقائي"),
    FR("fr", "Français", "French", "الفرنسية"),
    AR("ar", "Arabe", "Arabic", "العربية"),
    EN("en", "Anglais", "English", "الإنجليزية");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
        AppLanguage.AR -> labelAr
    }
}

enum class SubtitleLangPref(val code: String?, val labelFr: String, val labelEn: String, val labelAr: String) {
    OFF(null, "Désactivés", "Off", "معطلة"),
    FR("fr", "Français", "French", "الفرنسية"),
    AR("ar", "Arabe", "Arabic", "العربية"),
    EN("en", "Anglais", "English", "الإنجليزية");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
        AppLanguage.AR -> labelAr
    }
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.FR,
    val isLightIvoryTheme: Boolean = false,
    val backdropStyle: BackdropStyle = BackdropStyle.ORIGINAL_DEFAULT,
    val selectedWallpaperId: String = BackdropStyle.AUTO_BY_RUBRIC.name,
    val autoRotateWallpaper: Boolean = false,
    val interfaceMode: InterfaceMode = InterfaceMode.AUTO,
    val introAnimationEnabled: Boolean = true,
    val videoQuality: VideoQualityPref = VideoQualityPref.AUTO,
    val playerEngine: PlayerEnginePref = PlayerEnginePref.MEDIA3_EXO,
    val audioLangPref: AudioLangPref = AudioLangPref.AUTO,
    val subtitleLangPref: SubtitleLangPref = SubtitleLangPref.OFF,
    val networkTimeoutSec: Int = 15,
    val autoReconnectStream: Boolean = true,
    val allowMeteredPlayback: Boolean = true,
    val profileName: String = "Utilisateur Pro",
    val notificationsEnabled: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val parentalPinConfigured: Boolean = false,
    val blockAdultContent: Boolean = true,
    val protectSensitiveSettings: Boolean = false,
    val updateManifestUrl: String = "",
    val adminApiUrl: String = "",
    val qrRelayUrl: String = "",
    val lastUpdateCheckAt: Long = 0L,
    val deferredVersionCode: Int = 0,
    val lastQuranSurah: Int = 1,
    val quranBookmarksCsv: String = "",
    val ramadanCityId: String = "paris",
    val ramadanImsakNotify: Boolean = true,
    val ramadanIftarNotify: Boolean = true,
    val gameBestQuizScore: Int = 0,
    val gameBestMemoryMoves: Int = 0,
    val gameWinsCount: Int = 0
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val LIGHT_IVORY_THEME = booleanPreferencesKey("light_ivory_theme")
        val BACKDROP_STYLE = stringPreferencesKey("backdrop_style")
        val SELECTED_WALLPAPER_ID = stringPreferencesKey("selected_wallpaper_id")
        val AUTO_ROTATE_WALLPAPER = booleanPreferencesKey("auto_rotate_wallpaper")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode")
        val INTRO_ANIMATION = booleanPreferencesKey("intro_animation")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val PLAYER_ENGINE = stringPreferencesKey("player_engine")
        val AUDIO_LANG = stringPreferencesKey("audio_lang")
        val SUBTITLE_LANG = stringPreferencesKey("subtitle_lang")
        val NETWORK_TIMEOUT_SEC = intPreferencesKey("network_timeout_sec")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val ALLOW_METERED = booleanPreferencesKey("allow_metered")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val PIN_SALT = stringPreferencesKey("parental_pin_salt")
        val BLOCK_ADULT = booleanPreferencesKey("block_adult")
        val PROTECT_SETTINGS = booleanPreferencesKey("protect_settings")
        val UPDATE_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        val ADMIN_API_URL = stringPreferencesKey("admin_api_url")
        val QR_RELAY_URL = stringPreferencesKey("qr_relay_url")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val DEFERRED_VERSION_CODE = stringPreferencesKey("deferred_version_code")
        val LAST_QURAN_SURAH = intPreferencesKey("last_quran_surah")
        val QURAN_BOOKMARKS_CSV = stringPreferencesKey("quran_bookmarks_csv")
        val RAMADAN_CITY_ID = stringPreferencesKey("ramadan_city_id")
        val RAMADAN_IMSAK_NOTIFY = booleanPreferencesKey("ramadan_imsak_notify")
        val RAMADAN_IFTAR_NOTIFY = booleanPreferencesKey("ramadan_iftar_notify")
        val GAME_BEST_QUIZ_SCORE = intPreferencesKey("game_best_quiz_score")
        val GAME_BEST_MEMORY_MOVES = intPreferencesKey("game_best_memory_moves")
        val GAME_WINS_COUNT = intPreferencesKey("game_wins_count")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            language = enumValues<AppLanguage>().firstOrNull { it.name == prefs[Keys.LANGUAGE] } ?: AppLanguage.FR,
            isLightIvoryTheme = prefs[Keys.LIGHT_IVORY_THEME] ?: false,
            backdropStyle = enumValues<BackdropStyle>().firstOrNull { it.name == prefs[Keys.BACKDROP_STYLE] }
                ?: BackdropStyle.ORIGINAL_DEFAULT,
            selectedWallpaperId = prefs[Keys.SELECTED_WALLPAPER_ID]?.takeIf { it.isNotBlank() }
                ?: (prefs[Keys.BACKDROP_STYLE] ?: BackdropStyle.AUTO_BY_RUBRIC.name),
            autoRotateWallpaper = prefs[Keys.AUTO_ROTATE_WALLPAPER] ?: false,
            interfaceMode = enumValues<InterfaceMode>().firstOrNull { it.name == prefs[Keys.INTERFACE_MODE] }
                ?: InterfaceMode.AUTO,
            introAnimationEnabled = prefs[Keys.INTRO_ANIMATION] ?: true,
            videoQuality = enumValues<VideoQualityPref>().firstOrNull { it.name == prefs[Keys.VIDEO_QUALITY] }
                ?: VideoQualityPref.AUTO,
            playerEngine = enumValues<PlayerEnginePref>().firstOrNull { it.name == prefs[Keys.PLAYER_ENGINE] }
                ?: PlayerEnginePref.MEDIA3_EXO,
            audioLangPref = enumValues<AudioLangPref>().firstOrNull { it.name == prefs[Keys.AUDIO_LANG] }
                ?: AudioLangPref.AUTO,
            subtitleLangPref = enumValues<SubtitleLangPref>().firstOrNull { it.name == prefs[Keys.SUBTITLE_LANG] }
                ?: SubtitleLangPref.OFF,
            networkTimeoutSec = (prefs[Keys.NETWORK_TIMEOUT_SEC] ?: 15).coerceIn(5, 45),
            autoReconnectStream = prefs[Keys.AUTO_RECONNECT] ?: true,
            allowMeteredPlayback = prefs[Keys.ALLOW_METERED] ?: true,
            profileName = prefs[Keys.PROFILE_NAME] ?: "Utilisateur Pro",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            parentalPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            blockAdultContent = prefs[Keys.BLOCK_ADULT] ?: true,
            protectSensitiveSettings = prefs[Keys.PROTECT_SETTINGS] ?: false,
            updateManifestUrl = prefs[Keys.UPDATE_MANIFEST_URL] ?: "",
            adminApiUrl = prefs[Keys.ADMIN_API_URL] ?: "",
            qrRelayUrl = prefs[Keys.QR_RELAY_URL] ?: "",
            lastUpdateCheckAt = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L,
            deferredVersionCode = prefs[Keys.DEFERRED_VERSION_CODE]?.toIntOrNull() ?: 0,
            lastQuranSurah = (prefs[Keys.LAST_QURAN_SURAH] ?: 1).coerceIn(1, 114),
            quranBookmarksCsv = prefs[Keys.QURAN_BOOKMARKS_CSV] ?: "",
            ramadanCityId = prefs[Keys.RAMADAN_CITY_ID] ?: "paris",
            ramadanImsakNotify = prefs[Keys.RAMADAN_IMSAK_NOTIFY] ?: true,
            ramadanIftarNotify = prefs[Keys.RAMADAN_IFTAR_NOTIFY] ?: true,
            gameBestQuizScore = prefs[Keys.GAME_BEST_QUIZ_SCORE] ?: 0,
            gameBestMemoryMoves = prefs[Keys.GAME_BEST_MEMORY_MOVES] ?: 0,
            gameWinsCount = prefs[Keys.GAME_WINS_COUNT] ?: 0
        )
    }

    suspend fun updateLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.name }
    }

    suspend fun updateLightTheme(isLight: Boolean) {
        context.dataStore.edit { it[Keys.LIGHT_IVORY_THEME] = isLight }
    }

    suspend fun updateBackdrop(style: BackdropStyle) {
        context.dataStore.edit {
            it[Keys.BACKDROP_STYLE] = style.name
            it[Keys.SELECTED_WALLPAPER_ID] = style.name
        }
    }

    suspend fun updateWallpaperSelection(style: BackdropStyle, wallpaperId: String) {
        context.dataStore.edit {
            it[Keys.BACKDROP_STYLE] = style.name
            it[Keys.SELECTED_WALLPAPER_ID] = wallpaperId
        }
    }

    suspend fun resetBackdropToDefault() {
        context.dataStore.edit {
            it[Keys.BACKDROP_STYLE] = BackdropStyle.ORIGINAL_DEFAULT.name
            it[Keys.SELECTED_WALLPAPER_ID] = BackdropStyle.AUTO_BY_RUBRIC.name
            it[Keys.AUTO_ROTATE_WALLPAPER] = false
        }
    }

    suspend fun updateAutoRotateWallpaper(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ROTATE_WALLPAPER] = enabled }
    }

    suspend fun updateInterfaceMode(mode: InterfaceMode) {
        context.dataStore.edit { it[Keys.INTERFACE_MODE] = mode.name }
    }

    suspend fun updateIntroAnimation(enabled: Boolean) {
        context.dataStore.edit { it[Keys.INTRO_ANIMATION] = enabled }
    }

    suspend fun updateVideoQuality(quality: VideoQualityPref) {
        context.dataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun updatePlayerEngine(engine: PlayerEnginePref) {
        context.dataStore.edit { it[Keys.PLAYER_ENGINE] = engine.name }
    }

    suspend fun updateAudioLang(audio: AudioLangPref) {
        context.dataStore.edit { it[Keys.AUDIO_LANG] = audio.name }
    }

    suspend fun updateSubtitleLang(sub: SubtitleLangPref) {
        context.dataStore.edit { it[Keys.SUBTITLE_LANG] = sub.name }
    }

    suspend fun updateNetworkTimeout(seconds: Int) {
        context.dataStore.edit { it[Keys.NETWORK_TIMEOUT_SEC] = seconds.coerceIn(5, 45) }
    }

    suspend fun updateAutoReconnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun updateAllowMetered(allowed: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_METERED] = allowed }
    }

    suspend fun updateProfileName(name: String) {
        context.dataStore.edit { it[Keys.PROFILE_NAME] = name.trim().take(40).ifBlank { "Utilisateur Pro" } }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setParentalPin(pin: String) {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin(pin, salt)
        context.dataStore.edit {
            it[Keys.PIN_SALT] = salt
            it[Keys.PIN_HASH] = hash
        }
    }

    suspend fun verifyParentalPin(pin: String): Boolean {
        val prefs = context.dataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val hash = prefs[Keys.PIN_HASH] ?: return false
        return PinSecurity.verifyPin(pin, salt, hash)
    }

    suspend fun clearParentalPin() {
        context.dataStore.edit {
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_HASH)
            it[Keys.PROTECT_SETTINGS] = false
        }
    }

    suspend fun updateBlockAdult(block: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_ADULT] = block }
    }

    suspend fun updateProtectSettings(protect: Boolean) {
        context.dataStore.edit { it[Keys.PROTECT_SETTINGS] = protect }
    }

    suspend fun updateManifestUrl(url: String) {
        context.dataStore.edit { it[Keys.UPDATE_MANIFEST_URL] = url.trim() }
    }

    suspend fun updateAdminApiUrl(url: String) {
        context.dataStore.edit { it[Keys.ADMIN_API_URL] = url.trim() }
    }

    suspend fun updateQrRelayUrl(url: String) {
        context.dataStore.edit { it[Keys.QR_RELAY_URL] = url.trim().trimEnd('/') }
    }

    suspend fun markUpdateCheck(versionDeferred: Int? = null) {
        context.dataStore.edit {
            it[Keys.LAST_UPDATE_CHECK] = System.currentTimeMillis()
            if (versionDeferred != null) {
                it[Keys.DEFERRED_VERSION_CODE] = versionDeferred.toString()
            }
        }
    }

    suspend fun applyRestoredSettings(settings: UserSettings) {
        context.dataStore.edit {
            it[Keys.LANGUAGE] = settings.language.name
            it[Keys.LIGHT_IVORY_THEME] = settings.isLightIvoryTheme
            it[Keys.BACKDROP_STYLE] = settings.backdropStyle.name
            it[Keys.SELECTED_WALLPAPER_ID] = settings.selectedWallpaperId
            it[Keys.AUTO_ROTATE_WALLPAPER] = settings.autoRotateWallpaper
            it[Keys.INTERFACE_MODE] = settings.interfaceMode.name
            it[Keys.INTRO_ANIMATION] = settings.introAnimationEnabled
            it[Keys.VIDEO_QUALITY] = settings.videoQuality.name
            it[Keys.PLAYER_ENGINE] = settings.playerEngine.name
            it[Keys.AUDIO_LANG] = settings.audioLangPref.name
            it[Keys.SUBTITLE_LANG] = settings.subtitleLangPref.name
            it[Keys.NETWORK_TIMEOUT_SEC] = settings.networkTimeoutSec
            it[Keys.AUTO_RECONNECT] = settings.autoReconnectStream
            it[Keys.ALLOW_METERED] = settings.allowMeteredPlayback
            it[Keys.PROFILE_NAME] = settings.profileName
            it[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
            it[Keys.AUTO_CHECK_UPDATES] = settings.autoCheckUpdates
            it[Keys.BLOCK_ADULT] = settings.blockAdultContent
            it[Keys.PROTECT_SETTINGS] = settings.protectSensitiveSettings
            if (settings.qrRelayUrl.isNotBlank()) {
                it[Keys.QR_RELAY_URL] = settings.qrRelayUrl
            }
        }
    }

    suspend fun updateLastQuranSurah(surahNumber: Int) {
        context.dataStore.edit { it[Keys.LAST_QURAN_SURAH] = surahNumber.coerceIn(1, 114) }
    }

    suspend fun toggleQuranBookmark(surahNumber: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.QURAN_BOOKMARKS_CSV]
                .orEmpty()
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toMutableSet()
            if (!current.add(surahNumber)) {
                current.remove(surahNumber)
            }
            prefs[Keys.QURAN_BOOKMARKS_CSV] = current.sorted().joinToString(",")
        }
    }

    suspend fun updateRamadanCity(cityId: String) {
        context.dataStore.edit { it[Keys.RAMADAN_CITY_ID] = cityId }
    }

    suspend fun updateRamadanNotifications(imsak: Boolean, iftar: Boolean) {
        context.dataStore.edit {
            it[Keys.RAMADAN_IMSAK_NOTIFY] = imsak
            it[Keys.RAMADAN_IFTAR_NOTIFY] = iftar
        }
    }

    suspend fun recordQuizBestScore(score: Int) {
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.GAME_BEST_QUIZ_SCORE] ?: 0
            if (score > prev) prefs[Keys.GAME_BEST_QUIZ_SCORE] = score
        }
    }

    suspend fun recordMemoryBestMoves(moves: Int) {
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.GAME_BEST_MEMORY_MOVES] ?: 0
            if (prev == 0 || moves < prev) prefs[Keys.GAME_BEST_MEMORY_MOVES] = moves
        }
    }

    suspend fun incrementGameWins() {
        context.dataStore.edit { prefs ->
            prefs[Keys.GAME_WINS_COUNT] = (prefs[Keys.GAME_WINS_COUNT] ?: 0) + 1
        }
    }
}
