package com.example.data.services

import android.content.Context
import android.net.Uri
import com.example.data.iptv.optCleanString
import com.example.data.iptv.sanitizeIptvCredential
import com.example.data.local.ExpiryStatus
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.RokhouDao
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.InterfaceMode
import com.example.data.prefs.PlayerEnginePref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoQualityPref
import com.example.i18n.AppLanguage
import com.example.security.BackupCrypto
import com.example.security.CredentialVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(
    private val context: Context,
    private val dao: RokhouDao,
    private val prefsRepo: UserPreferencesRepository
) {
    suspend fun exportEncryptedBackup(
        destUri: Uri,
        passphrase: String,
        includeHistory: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (passphrase.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Mot de passe trop court (6 caractères minimum)"))
            }
            val subs = dao.getAllSubscriptionsOnce()
            val favs = dao.getAllFavoritesOnce()
            val settings = prefsRepo.settingsFlow.first()
            val history = if (includeHistory) dao.getAllHistoryOnce() else emptyList()

            val subsArr = JSONArray()
            subs.forEach { s ->
                subsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("type", s.type)
                        put("serverUrl", s.serverUrl)
                        put("username", s.username)
                        // Decrypted inside memory only and re-encrypted immediately with user passphrase
                        put("password", CredentialVault.decrypt(s.encryptedPassword))
                        put("macAddress", s.macAddress)
                        put("extraParamsJson", s.extraParamsJson)
                        put("isActive", s.isActive)
                        put("isDefault", s.isDefault)
                        put("showLive", s.showLive)
                        put("showMovies", s.showMovies)
                        put("showSeries", s.showSeries)
                    }
                )
            }

            val favsArr = JSONArray()
            favs.forEach { f ->
                favsArr.put(
                    JSONObject().apply {
                        put("key", f.key)
                        put("mediaType", f.mediaType)
                        put("itemId", f.itemId)
                        put("subscriptionId", f.subscriptionId)
                        put("title", f.title)
                        put("subtitle", f.subtitle)
                        put("posterUrl", f.posterUrl)
                        put("streamUrl", f.streamUrl)
                    }
                )
            }

            val histArr = JSONArray()
            history.forEach { h ->
                histArr.put(
                    JSONObject().apply {
                        put("key", h.key)
                        put("mediaType", h.mediaType)
                        put("itemId", h.itemId)
                        put("subscriptionId", h.subscriptionId)
                        put("title", h.title)
                        put("subtitle", h.subtitle)
                        put("posterUrl", h.posterUrl)
                        put("streamUrl", h.streamUrl)
                        put("positionMs", h.positionMs)
                        put("durationMs", h.durationMs)
                        put("seriesDbId", h.seriesDbId)
                        put("seasonNumber", h.seasonNumber)
                        put("episodeNumber", h.episodeNumber)
                        put("watchedAt", h.watchedAt)
                    }
                )
            }

            val root = JSONObject().apply {
                put("version", 3)
                put("exportedAt", System.currentTimeMillis())
                put("subscriptions", subsArr)
                put("favorites", favsArr)
                put("history", histArr)
                put(
                    "settings",
                    JSONObject().apply {
                        put("language", settings.language.name)
                        put("isLightIvoryTheme", settings.isLightIvoryTheme)
                        put("backdropStyle", settings.backdropStyle.name)
                        put("selectedWallpaperId", settings.selectedWallpaperId)
                        put("autoRotateWallpaper", settings.autoRotateWallpaper)
                        put("interfaceMode", settings.interfaceMode.name)
                        put("introAnimationEnabled", settings.introAnimationEnabled)
                        put("videoQuality", settings.videoQuality.name)
                        put("playerEngine", settings.playerEngine.name)
                        put("audioLangPref", settings.audioLangPref.name)
                        put("subtitleLangPref", settings.subtitleLangPref.name)
                        put("networkTimeoutSec", settings.networkTimeoutSec)
                        put("autoReconnectStream", settings.autoReconnectStream)
                        put("allowMeteredPlayback", settings.allowMeteredPlayback)
                        put("profileName", settings.profileName)
                        put("notificationsEnabled", settings.notificationsEnabled)
                        put("autoCheckUpdates", settings.autoCheckUpdates)
                        put("blockAdultContent", settings.blockAdultContent)
                    }
                )
            }

            val encryptedText = BackupCrypto.encryptWithPassphrase(root.toString(), passphrase)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(encryptedText.toByteArray(Charsets.UTF_8))
            } ?: return@withContext Result.failure(IllegalStateException("Impossible d'écrire le fichier"))

            Result.success("${subs.size} abonnements et ${favs.size} favoris sauvegardés (chiffrés AES-256)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importEncryptedBackup(
        srcUri: Uri,
        passphrase: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (passphrase.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Mot de passe trop court (6 caractères minimum)"))
            }
            val archiveText = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalStateException("Fichier illisible"))
            val decryptedJson = BackupCrypto.decryptWithPassphrase(archiveText, passphrase)
            val root = JSONObject(decryptedJson)

            val subsArr = root.optJSONArray("subscriptions") ?: JSONArray()
            val validSubs = mutableListOf<Pair<Long, SubscriptionEntity>>()
            for (i in 0 until subsArr.length()) {
                val obj = subsArr.optJSONObject(i) ?: continue
                val type = SubscriptionType.fromStringOrNull(obj.optCleanString("type", "XTREAM")) ?: continue
                val serverUrl = sanitizeIptvCredential(obj.optCleanString("serverUrl"))
                if (serverUrl.isBlank()) continue
                val oldId = obj.optLong("id", 0L)
                val sub = SubscriptionEntity(
                    name = obj.optCleanString("name", "Abonnement restauré").trim().ifBlank { "Abonnement restauré" },
                    type = type.name,
                    serverUrl = serverUrl,
                    username = sanitizeIptvCredential(obj.optCleanString("username")),
                    encryptedPassword = CredentialVault.encrypt(sanitizeIptvCredential(obj.optCleanString("password"))),
                    macAddress = sanitizeIptvCredential(obj.optCleanString("macAddress")),
                    extraParamsJson = obj.optCleanString("extraParamsJson"),
                    isActive = obj.optBoolean("isActive", true),
                    isDefault = obj.optBoolean("isDefault", validSubs.isEmpty()),
                    status = SubscriptionStatus.UNKNOWN_EXPIRY.name,
                    expiryStatus = ExpiryStatus.UNKNOWN.name,
                    createdAt = System.currentTimeMillis(),
                    showLive = obj.optBoolean("showLive", true),
                    showMovies = obj.optBoolean("showMovies", true),
                    showSeries = obj.optBoolean("showSeries", true)
                )
                validSubs.add(oldId to sub)
            }

            // Abort before wiping existing data if the backup declared subscriptions but none were valid.
            if (subsArr.length() > 0 && validSubs.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Aucun abonnement valide trouvé dans la sauvegarde"))
            }

            // Replace subscriptions & re-encrypt credentials in Keystore only after validating backup content
            val existingSubs = dao.getAllSubscriptionsOnce()
            existingSubs.forEach {
                dao.clearSubscriptionCache(it.id)
                dao.deleteSubscriptionById(it.id)
            }

            val subIdMap = mutableMapOf<Long, Long>()
            validSubs.forEach { (oldId, sub) ->
                val newId = dao.insertSubscription(sub)
                if (oldId > 0L) {
                    subIdMap[oldId] = newId
                }
            }

            dao.clearFavorites()
            val favsArr = root.optJSONArray("favorites") ?: JSONArray()
            for (i in 0 until favsArr.length()) {
                val obj = favsArr.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                val mediaType = obj.optString("mediaType").trim()
                val itemId = obj.optString("itemId").trim()
                if (key.isBlank() || mediaType.isBlank() || itemId.isBlank()) continue
                val oldSubId = obj.optLong("subscriptionId", 0L)
                dao.upsertFavorite(
                    FavoriteEntity(
                        key = key,
                        mediaType = mediaType,
                        itemId = itemId,
                        subscriptionId = subIdMap[oldSubId] ?: oldSubId,
                        title = obj.optString("title"),
                        subtitle = obj.optString("subtitle"),
                        posterUrl = obj.optString("posterUrl"),
                        streamUrl = obj.optString("streamUrl")
                    )
                )
            }

            val histArr = root.optJSONArray("history") ?: JSONArray()
            if (histArr.length() > 0) {
                dao.clearHistory()
                for (i in 0 until histArr.length()) {
                    val obj = histArr.optJSONObject(i) ?: continue
                    val key = obj.optString("key").trim()
                    val mediaType = obj.optString("mediaType").trim()
                    val itemId = obj.optString("itemId").trim()
                    if (key.isBlank() || mediaType.isBlank() || itemId.isBlank()) continue
                    val oldSubId = obj.optLong("subscriptionId", 0L)
                    dao.upsertHistory(
                        HistoryEntity(
                            key = key,
                            mediaType = mediaType,
                            itemId = itemId,
                            subscriptionId = subIdMap[oldSubId] ?: oldSubId,
                            title = obj.optString("title"),
                            subtitle = obj.optString("subtitle"),
                            posterUrl = obj.optString("posterUrl"),
                            streamUrl = obj.optString("streamUrl"),
                            positionMs = obj.optLong("positionMs", 0L),
                            durationMs = obj.optLong("durationMs", 0L),
                            seriesDbId = obj.optString("seriesDbId"),
                            seasonNumber = obj.optInt("seasonNumber", 0),
                            episodeNumber = obj.optInt("episodeNumber", 0),
                            watchedAt = obj.optLong("watchedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            root.optJSONObject("settings")?.let { s ->
                prefsRepo.applyRestoredSettings(
                    UserSettings(
                        language = enumValues<AppLanguage>().firstOrNull { it.name == s.optString("language") } ?: AppLanguage.FR,
                        isLightIvoryTheme = s.optBoolean("isLightIvoryTheme", false),
                        backdropStyle = enumValues<BackdropStyle>().firstOrNull { it.name == s.optString("backdropStyle") }
                            ?: BackdropStyle.ORIGINAL_DEFAULT,
                        selectedWallpaperId = s.optString("selectedWallpaperId", s.optString("backdropStyle", BackdropStyle.AUTO_BY_RUBRIC.name))
                            .ifBlank { BackdropStyle.AUTO_BY_RUBRIC.name },
                        autoRotateWallpaper = s.optBoolean("autoRotateWallpaper", false),
                        interfaceMode = enumValues<InterfaceMode>().firstOrNull { it.name == s.optString("interfaceMode") }
                            ?: InterfaceMode.AUTO,
                        introAnimationEnabled = s.optBoolean("introAnimationEnabled", true),
                        videoQuality = enumValues<VideoQualityPref>().firstOrNull { it.name == s.optString("videoQuality") }
                            ?: VideoQualityPref.AUTO,
                        playerEngine = enumValues<PlayerEnginePref>().firstOrNull { it.name == s.optString("playerEngine") }
                            ?: PlayerEnginePref.MEDIA3_EXO,
                        audioLangPref = enumValues<AudioLangPref>().firstOrNull { it.name == s.optString("audioLangPref") }
                            ?: AudioLangPref.AUTO,
                        subtitleLangPref = enumValues<SubtitleLangPref>().firstOrNull { it.name == s.optString("subtitleLangPref") }
                            ?: SubtitleLangPref.OFF,
                        networkTimeoutSec = s.optInt("networkTimeoutSec", 15).coerceIn(5, 45),
                        autoReconnectStream = s.optBoolean("autoReconnectStream", true),
                        allowMeteredPlayback = s.optBoolean("allowMeteredPlayback", true),
                        profileName = s.optString("profileName", "Utilisateur Pro"),
                        notificationsEnabled = s.optBoolean("notificationsEnabled", true),
                        autoCheckUpdates = s.optBoolean("autoCheckUpdates", true),
                        blockAdultContent = s.optBoolean("blockAdultContent", true)
                    )
                )
            }

            Result.success("Sauvegarde restaurée (${validSubs.size} abonnements)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Exports ONLY non-sensitive launcher layout & preferences JSON.
     * STRICTLY excludes passwords, tokens, PIN hashes, and IPTV credentials.
     */
    suspend fun exportLauncherConfigJson(): String = withContext(Dispatchers.IO) {
        val s = prefsRepo.settingsFlow.first()
        JSONObject().apply {
            put("type", "rokhou_launcher_config")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("pinnedAppPackagesCsv", s.pinnedAppPackagesCsv)
            put("hiddenAppPackagesCsv", s.hiddenAppPackagesCsv)
            put("manualAppOrderCsv", s.manualAppOrderCsv)
            put("appFoldersJson", s.appFoldersJson)
            put("userProfilesCsv", s.userProfilesCsv)
            put("selectedWallpaperId", s.selectedWallpaperId)
            put("appSortMode", s.appSortMode)
            put("introDurationSec", s.introDurationSec)
            put("screensaverEnabled", s.screensaverEnabled)
            put("screensaverTimeoutMin", s.screensaverTimeoutMin)
            put("weatherCity", s.weatherCity)
            put("watchLaterKeysCsv", s.watchLaterKeysCsv)
            put("smartSuggestionsEnabled", s.smartSuggestionsEnabled)
            put("newEpisodeRemindersEnabled", s.newEpisodeRemindersEnabled)
        }.toString(2)
    }

    suspend fun importLauncherConfigJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JSONObject(rawJson)
            require(obj.optString("type") == "rokhou_launcher_config") {
                "Invalid launcher configuration file"
            }
            prefsRepo.applyLauncherConfigBackup(
                pinnedCsv = obj.optString("pinnedAppPackagesCsv"),
                hiddenCsv = obj.optString("hiddenAppPackagesCsv"),
                manualOrderCsv = obj.optString("manualAppOrderCsv"),
                foldersJson = obj.optString("appFoldersJson"),
                profilesCsv = obj.optString("userProfilesCsv", "Principal,Famille,Kids"),
                wallpaperId = obj.optString("selectedWallpaperId"),
                sortMode = obj.optString("appSortMode", "ALPHA"),
                introSec = obj.optInt("introDurationSec", 10),
                screensaverEnabled = obj.optBoolean("screensaverEnabled", true),
                screensaverTimeoutMin = obj.optInt("screensaverTimeoutMin", 5),
                weatherCity = obj.optString("weatherCity"),
                watchLaterKeysCsv = if (obj.has("watchLaterKeysCsv")) obj.optString("watchLaterKeysCsv") else null,
                smartSuggestionsEnabled = if (obj.has("smartSuggestionsEnabled")) obj.optBoolean("smartSuggestionsEnabled", true) else null,
                newEpisodeRemindersEnabled = if (obj.has("newEpisodeRemindersEnabled")) obj.optBoolean("newEpisodeRemindersEnabled", true) else null
            )
            "تم استيراد إعدادات المشغّل بنجاح (بدون كلمات مرور)."
        }
    }
}
