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
    ROYAL_GLASS("Verre Royal Sapphire", "Royal Sapphire Glass", "زجاج رويال سافير"),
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
    val gameWinsCount: Int = 0,
    val economyMode: Boolean = false,
    val pinnedAppPackagesCsv: String = "",
    val hiddenAppPackagesCsv: String = "",
    val recentAppPackagesCsv: String = "",
    val userProfilesCsv: String = "Principal,Famille,Kids",
    val introDurationSec: Int = 10,
    val screensaverEnabled: Boolean = true,
    val screensaverTimeoutMin: Int = 5,
    val fontScaleFactor: Float = 1.0f,
    val reduceEffects: Boolean = false,
    val appSortMode: String = "ALPHA",
    val appFoldersJson: String = "",
    val manualAppOrderCsv: String = "",
    val appUsageCountsJson: String = "",
    val lockedAppPackagesCsv: String = "",
    val weatherCity: String = "",
    val watchLaterKeysCsv: String = "",
    val smartSuggestionsEnabled: Boolean = true,
    val newEpisodeRemindersEnabled: Boolean = true,
    val episodeCountsJson: String = "",
    val showChannelsSection: Boolean = true,
    val showMoviesSection: Boolean = true,
    val showSeriesSection: Boolean = true
) {
    val pinnedAppPackages: List<String>
        get() = pinnedAppPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    val hiddenAppPackages: Set<String>
        get() = hiddenAppPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    val recentAppPackages: List<String>
        get() = recentAppPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    val manualAppOrder: List<String>
        get() = manualAppOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    val lockedAppPackages: Set<String>
        get() = lockedAppPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    val watchLaterKeys: Set<String>
        get() = watchLaterKeysCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    val userProfiles: List<String>
        get() = userProfilesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().ifEmpty { listOf("Principal") }
}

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
        val ECONOMY_MODE = booleanPreferencesKey("economy_mode")
        val PINNED_APPS_CSV = stringPreferencesKey("pinned_apps_csv")
        val HIDDEN_APPS_CSV = stringPreferencesKey("hidden_apps_csv")
        val RECENT_APPS_CSV = stringPreferencesKey("recent_apps_csv")
        val USER_PROFILES_CSV = stringPreferencesKey("user_profiles_csv")
        val INTRO_DURATION_SEC = intPreferencesKey("intro_duration_sec")
        val SCREENSAVER_ENABLED = booleanPreferencesKey("screensaver_enabled")
        val SCREENSAVER_TIMEOUT_MIN = intPreferencesKey("screensaver_timeout_min")
        val FONT_SCALE_FACTOR = intPreferencesKey("font_scale_pct")
        val REDUCE_EFFECTS = booleanPreferencesKey("reduce_effects")
        val APP_SORT_MODE = stringPreferencesKey("app_sort_mode")
        val APP_FOLDERS_JSON = stringPreferencesKey("app_folders_json")
        val MANUAL_APP_ORDER_CSV = stringPreferencesKey("manual_app_order_csv")
        val APP_USAGE_COUNTS_JSON = stringPreferencesKey("app_usage_counts_json")
        val LOCKED_APPS_CSV = stringPreferencesKey("locked_apps_csv")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WATCH_LATER_KEYS_CSV = stringPreferencesKey("watch_later_keys_csv")
        val SMART_SUGGESTIONS_ENABLED = booleanPreferencesKey("smart_suggestions_enabled")
        val NEW_EPISODE_REMINDERS_ENABLED = booleanPreferencesKey("new_episode_reminders_enabled")
        val EPISODE_COUNTS_JSON = stringPreferencesKey("episode_counts_json")
        val SHOW_CHANNELS_SECTION = booleanPreferencesKey("show_channels_section")
        val SHOW_MOVIES_SECTION = booleanPreferencesKey("show_movies_section")
        val SHOW_SERIES_SECTION = booleanPreferencesKey("show_series_section")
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
            gameWinsCount = prefs[Keys.GAME_WINS_COUNT] ?: 0,
            economyMode = prefs[Keys.ECONOMY_MODE] ?: false,
            pinnedAppPackagesCsv = prefs[Keys.PINNED_APPS_CSV] ?: "",
            hiddenAppPackagesCsv = prefs[Keys.HIDDEN_APPS_CSV] ?: "",
            recentAppPackagesCsv = prefs[Keys.RECENT_APPS_CSV] ?: "",
            userProfilesCsv = prefs[Keys.USER_PROFILES_CSV]?.takeIf { it.isNotBlank() } ?: "Principal,Famille,Kids",
            introDurationSec = (prefs[Keys.INTRO_DURATION_SEC] ?: 10).coerceIn(3, 15),
            screensaverEnabled = prefs[Keys.SCREENSAVER_ENABLED] ?: true,
            screensaverTimeoutMin = (prefs[Keys.SCREENSAVER_TIMEOUT_MIN] ?: 5).coerceIn(1, 30),
            fontScaleFactor = ((prefs[Keys.FONT_SCALE_FACTOR] ?: 100).coerceIn(85, 125)) / 100f,
            reduceEffects = prefs[Keys.REDUCE_EFFECTS] ?: false,
            appSortMode = prefs[Keys.APP_SORT_MODE] ?: "ALPHA",
            appFoldersJson = prefs[Keys.APP_FOLDERS_JSON] ?: "",
            manualAppOrderCsv = prefs[Keys.MANUAL_APP_ORDER_CSV] ?: "",
            appUsageCountsJson = prefs[Keys.APP_USAGE_COUNTS_JSON] ?: "",
            lockedAppPackagesCsv = prefs[Keys.LOCKED_APPS_CSV] ?: "",
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "",
            watchLaterKeysCsv = prefs[Keys.WATCH_LATER_KEYS_CSV] ?: "",
            smartSuggestionsEnabled = prefs[Keys.SMART_SUGGESTIONS_ENABLED] ?: true,
            newEpisodeRemindersEnabled = prefs[Keys.NEW_EPISODE_REMINDERS_ENABLED] ?: true,
            episodeCountsJson = prefs[Keys.EPISODE_COUNTS_JSON] ?: "",
            showChannelsSection = prefs[Keys.SHOW_CHANNELS_SECTION] ?: true,
            showMoviesSection = prefs[Keys.SHOW_MOVIES_SECTION] ?: true,
            showSeriesSection = prefs[Keys.SHOW_SERIES_SECTION] ?: true
        )
    }

    suspend fun updateCatalogSectionVisibility(channels: Boolean, movies: Boolean, series: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_CHANNELS_SECTION] = channels
            prefs[Keys.SHOW_MOVIES_SECTION] = movies
            prefs[Keys.SHOW_SERIES_SECTION] = series
        }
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
            it[Keys.SHOW_CHANNELS_SECTION] = settings.showChannelsSection
            it[Keys.SHOW_MOVIES_SECTION] = settings.showMoviesSection
            it[Keys.SHOW_SERIES_SECTION] = settings.showSeriesSection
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

    suspend fun updateEconomyMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ECONOMY_MODE] = enabled
        }
    }

    suspend fun togglePinnedApp(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_APPS_CSV].orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
            if (!current.remove(pkg)) {
                current.add(pkg)
            }
            prefs[Keys.PINNED_APPS_CSV] = current.distinct().joinToString(",")
        }
    }

    suspend fun toggleHiddenApp(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_APPS_CSV].orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (!current.add(pkg)) {
                current.remove(pkg)
            }
            prefs[Keys.HIDDEN_APPS_CSV] = current.sorted().joinToString(",")
        }
    }

    suspend fun recordRecentApp(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_APPS_CSV].orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() && it != pkg }.toMutableList()
            current.add(0, pkg)
            prefs[Keys.RECENT_APPS_CSV] = current.take(12).joinToString(",")
        }
    }

    suspend fun addUserProfile(name: String) {
        val clean = name.replace(",", " ").trim().take(28)
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.USER_PROFILES_CSV]?.takeIf { it.isNotBlank() } ?: "Principal,Famille,Kids")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
            if (current.none { it.equals(clean, ignoreCase = true) } && current.size < 8) {
                current.add(clean)
            }
            prefs[Keys.USER_PROFILES_CSV] = current.joinToString(",")
            prefs[Keys.PROFILE_NAME] = clean
        }
    }

    suspend fun removeUserProfile(name: String) {
        val clean = name.trim()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.USER_PROFILES_CSV]?.takeIf { it.isNotBlank() } ?: "Principal,Famille,Kids")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
            if (current.size <= 1) return@edit
            current.removeAll { it.equals(clean, ignoreCase = true) }
            if (current.isEmpty()) current.add("Principal")
            prefs[Keys.USER_PROFILES_CSV] = current.joinToString(",")
            if (prefs[Keys.PROFILE_NAME].equals(clean, ignoreCase = true)) {
                prefs[Keys.PROFILE_NAME] = current.first()
            }
        }
    }

    suspend fun updateIntroDurationSec(sec: Int) {
        context.dataStore.edit { it[Keys.INTRO_DURATION_SEC] = sec.coerceIn(3, 15) }
    }

    suspend fun updateScreensaver(enabled: Boolean, timeoutMin: Int? = null) {
        context.dataStore.edit {
            it[Keys.SCREENSAVER_ENABLED] = enabled
            if (timeoutMin != null) it[Keys.SCREENSAVER_TIMEOUT_MIN] = timeoutMin.coerceIn(1, 30)
        }
    }

    suspend fun updateFontScaleFactor(scale: Float) {
        val pct = (scale * 100f).toInt().coerceIn(85, 125)
        context.dataStore.edit { it[Keys.FONT_SCALE_FACTOR] = pct }
    }

    suspend fun updateReduceEffects(reduce: Boolean) {
        context.dataStore.edit { it[Keys.REDUCE_EFFECTS] = reduce }
    }

    suspend fun updateAppSortMode(mode: String) {
        context.dataStore.edit { it[Keys.APP_SORT_MODE] = mode }
    }

    suspend fun updateAppFoldersJson(json: String) {
        context.dataStore.edit { it[Keys.APP_FOLDERS_JSON] = json }
    }

    suspend fun updateManualAppOrder(packages: List<String>) {
        context.dataStore.edit { it[Keys.MANUAL_APP_ORDER_CSV] = packages.distinct().joinToString(",") }
    }

    suspend fun incrementAppUsage(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val map = com.example.data.launcher.AppFolderDefaults
                .parseUsageCounts(prefs[Keys.APP_USAGE_COUNTS_JSON].orEmpty())
                .toMutableMap()
            map[pkg] = (map[pkg] ?: 0) + 1
            prefs[Keys.APP_USAGE_COUNTS_JSON] = com.example.data.launcher.AppFolderDefaults.serializeUsageCounts(map)
        }
    }

    suspend fun toggleLockedApp(packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val set = prefs[Keys.LOCKED_APPS_CSV].orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (!set.add(pkg)) set.remove(pkg)
            prefs[Keys.LOCKED_APPS_CSV] = set.sorted().joinToString(",")
        }
    }

    suspend fun updateWeatherCity(city: String) {
        context.dataStore.edit { it[Keys.WEATHER_CITY] = city.trim().take(60) }
    }

    suspend fun toggleWatchLater(mediaType: String, itemId: String) {
        val cleanId = itemId.trim()
        if (cleanId.isEmpty()) return
        val key = "${mediaType.uppercase()}:$cleanId"
        context.dataStore.edit { prefs ->
            val set = prefs[Keys.WATCH_LATER_KEYS_CSV].orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (!set.add(key)) set.remove(key)
            // Keep bounded to avoid unbounded preference growth.
            val trimmed = if (set.size > 300) set.toList().takeLast(300) else set.toList()
            prefs[Keys.WATCH_LATER_KEYS_CSV] = trimmed.joinToString(",")
        }
    }

    suspend fun updateSmartSuggestionsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SMART_SUGGESTIONS_ENABLED] = enabled }
    }

    suspend fun updateNewEpisodeRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NEW_EPISODE_REMINDERS_ENABLED] = enabled }
    }

    /**
     * Records the observed episode count for a series and returns the previously stored count
     * (or -1 if this series has not been recorded before).
     */
    suspend fun recordSeriesEpisodeCount(seriesId: String, currentCount: Int): Int {
        if (seriesId.isBlank() || currentCount <= 0) return -1
        var previous = -1
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EPISODE_COUNTS_JSON].orEmpty()
            val obj = runCatching { if (raw.isBlank()) org.json.JSONObject() else org.json.JSONObject(raw) }
                .getOrElse { org.json.JSONObject() }
            if (obj.has(seriesId)) {
                previous = obj.optInt(seriesId, -1)
            }
            obj.put(seriesId, currentCount)
            // Keep bounded to last 200 tracked series.
            while (obj.length() > 200) {
                val firstKey = obj.keys().asSequence().firstOrNull() ?: break
                obj.remove(firstKey)
            }
            prefs[Keys.EPISODE_COUNTS_JSON] = obj.toString()
        }
        return previous
    }

    suspend fun applyLauncherConfigBackup(
        pinnedCsv: String,
        hiddenCsv: String,
        manualOrderCsv: String,
        foldersJson: String,
        profilesCsv: String,
        wallpaperId: String,
        sortMode: String,
        introSec: Int,
        screensaverEnabled: Boolean,
        screensaverTimeoutMin: Int,
        weatherCity: String,
        watchLaterKeysCsv: String? = null,
        smartSuggestionsEnabled: Boolean? = null,
        newEpisodeRemindersEnabled: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PINNED_APPS_CSV] = pinnedCsv
            prefs[Keys.HIDDEN_APPS_CSV] = hiddenCsv
            prefs[Keys.MANUAL_APP_ORDER_CSV] = manualOrderCsv
            prefs[Keys.APP_FOLDERS_JSON] = foldersJson
            if (profilesCsv.isNotBlank()) prefs[Keys.USER_PROFILES_CSV] = profilesCsv
            if (wallpaperId.isNotBlank()) prefs[Keys.SELECTED_WALLPAPER_ID] = wallpaperId
            if (sortMode.isNotBlank()) prefs[Keys.APP_SORT_MODE] = sortMode
            prefs[Keys.INTRO_DURATION_SEC] = introSec.coerceIn(3, 15)
            prefs[Keys.SCREENSAVER_ENABLED] = screensaverEnabled
            prefs[Keys.SCREENSAVER_TIMEOUT_MIN] = screensaverTimeoutMin.coerceIn(1, 30)
            prefs[Keys.WEATHER_CITY] = weatherCity.trim().take(60)
            if (watchLaterKeysCsv != null) prefs[Keys.WATCH_LATER_KEYS_CSV] = watchLaterKeysCsv
            if (smartSuggestionsEnabled != null) prefs[Keys.SMART_SUGGESTIONS_ENABLED] = smartSuggestionsEnabled
            if (newEpisodeRemindersEnabled != null) prefs[Keys.NEW_EPISODE_REMINDERS_ENABLED] = newEpisodeRemindersEnabled
        }
    }

    /**
     * Resets UI & player preferences to safe defaults without touching subscriptions,
     * Room catalogs, favorites, history, or parental control PIN.
     */
    suspend fun resetSafeSettings() {
        context.dataStore.edit { prefs ->
            prefs[Keys.LIGHT_IVORY_THEME] = false
            prefs[Keys.BACKDROP_STYLE] = BackdropStyle.ORIGINAL_DEFAULT.name
            prefs[Keys.SELECTED_WALLPAPER_ID] = BackdropStyle.AUTO_BY_RUBRIC.name
            prefs[Keys.AUTO_ROTATE_WALLPAPER] = false
            prefs[Keys.INTERFACE_MODE] = InterfaceMode.AUTO.name
            prefs[Keys.INTRO_ANIMATION] = true
            prefs[Keys.INTRO_DURATION_SEC] = 10
            prefs[Keys.SCREENSAVER_ENABLED] = true
            prefs[Keys.SCREENSAVER_TIMEOUT_MIN] = 5
            prefs[Keys.FONT_SCALE_FACTOR] = 100
            prefs[Keys.REDUCE_EFFECTS] = false
            prefs[Keys.ECONOMY_MODE] = false
            prefs[Keys.VIDEO_QUALITY] = VideoQualityPref.AUTO.name
            prefs[Keys.PLAYER_ENGINE] = PlayerEnginePref.MEDIA3_EXO.name
            prefs[Keys.AUDIO_LANG] = AudioLangPref.AUTO.name
            prefs[Keys.SUBTITLE_LANG] = SubtitleLangPref.OFF.name
            prefs[Keys.NETWORK_TIMEOUT_SEC] = 15
            prefs[Keys.AUTO_RECONNECT] = true
            prefs[Keys.ALLOW_METERED] = true
            prefs[Keys.NOTIFICATIONS_ENABLED] = true
            prefs[Keys.SMART_SUGGESTIONS_ENABLED] = true
            prefs[Keys.NEW_EPISODE_REMINDERS_ENABLED] = true
        }
    }
}
