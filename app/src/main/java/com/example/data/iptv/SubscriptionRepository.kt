package com.example.data.iptv

import android.content.Context
import android.net.Uri
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.ExpiryStatus
import com.example.data.local.RokhouDao
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.security.CredentialVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale

data class SyncProgress(
    val subscriptionId: Long = 0L,
    val isSyncing: Boolean = false,
    val stageMessage: String = "",
    val progressFraction: Float = 0f
)

data class ConnectionTestReport(
    val success: Boolean,
    val status: SubscriptionStatus,
    val expiryEpochSeconds: Long?,
    val message: String,
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val trace: IptvHttpTrace? = null
)

class SubscriptionRepository(
    private val context: Context,
    private val dao: RokhouDao,
    private val xtreamClient: XtreamClient = XtreamClient(),
    private val m3uParser: M3uParser = M3uParser(),
    private val stalkerClient: StalkerClient = StalkerClient(),
    private val timeoutSecondsProvider: () -> Int = { 60 }
) {
    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    @Volatile
    private var legacyMigrationChecked = false

    suspend fun migrateLegacySharedPreferencesIfNeeded() {
        if (legacyMigrationChecked) return
        legacyMigrationChecked = true
        runCatching {
            val prefs = context.getSharedPreferences("rokhou_subscriptions", Context.MODE_PRIVATE)
            if (prefs.getBoolean("migrated_to_room", false)) return
            val rawJson = prefs.getString("subscriptions", null)
                ?: prefs.getString("subscriptions_json", null)
                ?: prefs.getString("items", null)
            if (rawJson.isNullOrBlank()) {
                prefs.edit().putBoolean("migrated_to_room", true).apply()
                return
            }
            val arr = runCatching { JSONArray(rawJson) }.getOrNull()
            if (arr == null) {
                prefs.edit().putBoolean("migrated_to_room", true).apply()
                return
            }
            val existingSubs = dao.getAllSubscriptionsOnce()
            var hasDefault = existingSubs.any { it.isDefault }
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("serverUrl").ifBlank { obj.optString("url") }.trim()
                val rawType = obj.optString("type", "XTREAM")
                val parsedType = SubscriptionType.fromStringOrNull(rawType) ?: continue
                if (url.isBlank()) continue
                val user = obj.optString("username", obj.optString("user", "")).trim()
                val pass = obj.optString("password", obj.optString("pass", ""))
                val mac = obj.optString("macAddress", obj.optString("mac", "")).trim()
                if (findDuplicateSubscription(parsedType, url, user, mac) != null) continue
                val name = obj.optString("name", "Abonnement ${parsedType.name}").trim()
                    .ifBlank { "Abonnement ${parsedType.name}" }
                val now = System.currentTimeMillis()
                val makeDefault = !hasDefault
                dao.insertSubscription(
                    SubscriptionEntity(
                        name = name,
                        type = parsedType.name,
                        serverUrl = url,
                        username = user,
                        encryptedPassword = CredentialVault.encrypt(pass),
                        macAddress = if (parsedType == SubscriptionType.STALKER) stalkerClient.normalizeMacAddress(mac) else mac.uppercase(Locale.ROOT),
                        isActive = existingSubs.isEmpty() && makeDefault,
                        isDefault = makeDefault,
                        status = SubscriptionStatus.UNKNOWN_EXPIRY.name,
                        expiryStatus = ExpiryStatus.UNKNOWN.name,
                        createdAt = now
                    )
                )
                if (makeDefault) hasDefault = true
            }
            prefs.edit().putBoolean("migrated_to_room", true).apply()
        }
    }

    suspend fun findDuplicateSubscription(
        type: SubscriptionType,
        serverUrl: String,
        username: String = "",
        macAddress: String = ""
    ): SubscriptionEntity? {
        val normUrl = when (type) {
            SubscriptionType.XTREAM -> xtreamClient.normalizeBaseUrl(serverUrl)
            SubscriptionType.STALKER -> stalkerClient.normalizePortalUrl(serverUrl)
            SubscriptionType.M3U, SubscriptionType.M3U8 -> serverUrl.trim().trimEnd('/')
        }
        val normUser = username.trim()
        val normMac = if (type == SubscriptionType.STALKER) stalkerClient.normalizeMacAddress(macAddress) else macAddress.trim().uppercase(Locale.ROOT)
        return dao.getAllSubscriptionsOnce().firstOrNull { sub ->
            if (sub.type != type.name) return@firstOrNull false
            val existingNormUrl = when (type) {
                SubscriptionType.XTREAM -> xtreamClient.normalizeBaseUrl(sub.serverUrl)
                SubscriptionType.STALKER -> stalkerClient.normalizePortalUrl(sub.serverUrl)
                SubscriptionType.M3U, SubscriptionType.M3U8 -> sub.serverUrl.trim().trimEnd('/')
            }
            when (type) {
                SubscriptionType.XTREAM -> existingNormUrl.equals(normUrl, ignoreCase = true) && sub.username == normUser
                SubscriptionType.STALKER -> existingNormUrl.equals(normUrl, ignoreCase = true) &&
                    stalkerClient.normalizeMacAddress(sub.macAddress).equals(normMac, ignoreCase = true)
                SubscriptionType.M3U, SubscriptionType.M3U8 -> existingNormUrl.equals(normUrl, ignoreCase = true)
            }
        }
    }

    suspend fun testConnection(
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String
    ): ConnectionTestReport {
        val timeout = timeoutSecondsProvider()
        val report = when (type) {
            SubscriptionType.XTREAM -> {
                val res = xtreamClient.authenticate(serverUrl, username, password, timeoutSec = timeout)
                ConnectionTestReport(res.ok, res.status, res.expiryEpochSeconds, redactSensitiveCredentials(res.serverMessage), res.expiryStatus, res.trace)
            }
            SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                val res = m3uParser.testM3uUrlForensic(serverUrl, timeoutSec = timeout)
                ConnectionTestReport(res.ok, res.status, null, redactSensitiveCredentials(res.message), ExpiryStatus.UNKNOWN, res.trace)
            }
            SubscriptionType.STALKER -> {
                val res = stalkerClient.handshakeAndProfile(serverUrl, macAddress, timeoutSec = timeout)
                ConnectionTestReport(res.ok, res.status, res.expiryEpochSeconds, redactSensitiveCredentials(res.message), res.expiryStatus, res.trace)
            }
        }
        val traceSuffix = report.trace?.let { " | ${it.formatCompact()}" }.orEmpty()
        log(if (report.success) "INFO" else "WARN", "SubscriptionTest", "${type.name}: ${report.message}$traceSuffix")
        return report
    }

    suspend fun saveSubscription(
        existingId: Long = 0L,
        name: String,
        type: SubscriptionType,
        serverUrl: String,
        username: String = "",
        password: String = "",
        macAddress: String = "",
        extraParams: String = "",
        setDefault: Boolean = false,
        verifyBeforeSave: Boolean = true
    ): Long {
        migrateLegacySharedPreferencesIfNeeded()
        val allExisting = dao.getAllSubscriptionsOnce()
        val existing = if (existingId > 0L) dao.getSubscriptionById(existingId) else null
        val trimmedUrl = serverUrl.trim()
        val trimmedUser = username.trim()
        val normalizedMac = if (type == SubscriptionType.STALKER) {
            stalkerClient.normalizeMacAddress(macAddress)
        } else {
            macAddress.trim().uppercase(Locale.ROOT)
        }
        val effectivePassword = if (password.isEmpty() && existing != null) {
            CredentialVault.decrypt(existing.encryptedPassword)
        } else {
            password
        }
        val test = if (verifyBeforeSave) {
            testConnection(type, trimmedUrl, trimmedUser, effectivePassword, normalizedMac)
        } else {
            ConnectionTestReport(
                success = false,
                status = SubscriptionStatus.UNKNOWN_EXPIRY,
                expiryEpochSeconds = existing?.expiryEpochSeconds,
                message = "",
                expiryStatus = ExpiryStatus.fromStringOrDefault(existing?.expiryStatus)
            )
        }
        val encryptedPass = CredentialVault.encrypt(effectivePassword)

        val sourceIdentityChanged = existing != null && (
            existing.type != type.name ||
                !existing.serverUrl.equals(trimmedUrl, ignoreCase = true) ||
                existing.username != trimmedUser ||
                !existing.macAddress.equals(normalizedMac, ignoreCase = true)
            )
        // Keep the previously imported catalog until a sync from the changed source succeeds.
        // Updating credentials or a URL must never erase the user's working cache on save.
        val now = System.currentTimeMillis()
        // Temporary network failures do not block adding/selecting a source. A confirmed
        // provider authentication rejection is saved for correction, but stays inactive.
        val explicitlyRejected = test.status == SubscriptionStatus.AUTH_FAILED ||
            test.expiryStatus == ExpiryStatus.REJECTED
        val nextIsActive = existing?.isActive ?: !explicitlyRejected
        val nextIsDefault = if (existing != null) {
            setDefault || existing.isDefault
        } else {
            !explicitlyRejected
        }

        val entity = SubscriptionEntity(
            id = existingId,
            name = name.trim().ifBlank { "Abonnement ${type.name}" },
            type = type.name,
            serverUrl = trimmedUrl,
            username = trimmedUser,
            encryptedPassword = encryptedPass,
            macAddress = normalizedMac,
            extraParamsJson = extraParams.trim(),
            isActive = nextIsActive,
            isDefault = nextIsDefault,
            status = test.status.name,
            expiryStatus = test.expiryStatus.name,
            expiryEpochSeconds = test.expiryEpochSeconds,
            createdAt = existing?.createdAt ?: now,
            lastValidatedAt = now,
            lastConnectedAt = if (test.success) now else (existing?.lastConnectedAt ?: 0L),
            channelsCount = existing?.channelsCount ?: 0,
            moviesCount = existing?.moviesCount ?: 0,
            seriesCount = existing?.seriesCount ?: 0,
            lastSyncAt = existing?.lastSyncAt ?: 0L,
            lastError = if (test.success) "" else redactSensitiveCredentials(test.message)
        )
        val savedId = dao.insertSubscription(entity)
        if (entity.isDefault) {
            dao.setDefaultSubscription(savedId)
        }
        log("INFO", "SubscriptionSave", "Saved subscription #$savedId (${entity.name})")
        return savedId
    }

    suspend fun importM3uFile(subId: Long, fileUri: Uri): Result<Int> {
        var stagingId = 0L
        var committed = false
        return try {
            _syncProgress.value = SyncProgress(subId, true, "Lecture du fichier M3U...", 0.12f)
            val stream = context.contentResolver.openInputStream(fileUri)
                ?: return Result.failure(IllegalStateException("Impossible d'ouvrir le fichier"))
            val original = dao.getSubscriptionById(subId)
                ?: return Result.failure(IllegalStateException("Abonnement introuvable"))
            stagingId = createM3uStagingSubscription(original)
            val liveCats = LinkedHashSet<String>()
            val vodCats = LinkedHashSet<String>()
            val seriesCats = LinkedHashSet<String>()
            val counts = stream.use { input ->
                m3uParser.parseStreamChunked(stagingId, input, batchSize = 800) { batch ->
                    liveCats.addAll(batch.liveCategories)
                    vodCats.addAll(batch.vodCategories)
                    seriesCats.addAll(batch.seriesCategories)
                    if (batch.channels.isNotEmpty()) batch.channels.chunked(400).forEach { dao.insertChannels(it) }
                    if (batch.movies.isNotEmpty()) batch.movies.chunked(400).forEach { dao.insertMovies(it) }
                    if (batch.series.isNotEmpty()) batch.series.chunked(400).forEach { dao.insertSeries(it) }
                    if (batch.episodes.isNotEmpty()) batch.episodes.chunked(400).forEach { dao.insertEpisodes(it) }
                }
            }
            liveCats.addAll(counts.liveCategories)
            vodCats.addAll(counts.vodCategories)
            seriesCats.addAll(counts.seriesCategories)
            persistGroupCategories(stagingId, "LIVE", liveCats.toList())
            persistGroupCategories(stagingId, "VOD", vodCats.toList())
            persistGroupCategories(stagingId, "SERIES", seriesCats.toList())

            val totalImported = counts.channelsCount + counts.moviesCount + counts.seriesCount
            if (totalImported <= 0) {
                throw IllegalStateException("Playlist vide : ancien catalogue conservé, aucun remplacement effectué")
            }

            dao.commitStagedM3uCatalog(subId, stagingId)
            committed = true
            stagingId = 0L

            val sub = dao.getSubscriptionById(subId)
            val now = System.currentTimeMillis()
            if (sub != null) {
                dao.updateSubscription(
                    sub.copy(
                        isActive = true,
                        status = SubscriptionStatus.UNKNOWN_EXPIRY.name,
                        expiryStatus = ExpiryStatus.UNKNOWN.name,
                        channelsCount = counts.channelsCount,
                        moviesCount = counts.moviesCount,
                        seriesCount = counts.seriesCount,
                        lastValidatedAt = now,
                        lastConnectedAt = now,
                        lastSyncAt = now,
                        lastError = ""
                    )
                )
                dao.activateAndSetDefaultPreservingOthers(subId)
            }
            _syncProgress.value = SyncProgress(subId, false, "Import terminé", 1f)
            Result.success(totalImported)
        } catch (e: CancellationException) {
            if (stagingId > 0L && !committed) discardM3uStagingSubscription(stagingId)
            throw e
        } catch (e: Exception) {
            if (stagingId > 0L && !committed) discardM3uStagingSubscription(stagingId)
            _syncProgress.value = SyncProgress()
            Result.failure(e)
        }
    }

    /**
     * Operation A: Lightweight check testing a small sample without downloading full video streams.
     */
    suspend fun verifySample(subId: Long): Result<String> {
        val sub = dao.getSubscriptionById(subId) ?: return Result.failure(IllegalStateException("Abonnement introuvable"))
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        val timeout = timeoutSecondsProvider()

        return try {
            _syncProgress.value = SyncProgress(subId, true, "Vérification légère...", 0.25f)
            val report = testConnection(type, sub.serverUrl, sub.username, pass, sub.macAddress)
            val now = System.currentTimeMillis()
            if (!report.success) {
                dao.updateSubscription(
                    sub.copy(
                        status = report.status.name,
                        expiryStatus = report.expiryStatus.name,
                        expiryEpochSeconds = report.expiryEpochSeconds,
                        lastValidatedAt = now,
                        lastError = redactSensitiveCredentials(report.message)
                    )
                )
                _syncProgress.value = SyncProgress()
                return Result.failure(IllegalStateException(report.message))
            }

            val sampleChannels: List<ChannelEntity> = when (type) {
                SubscriptionType.XTREAM -> {
                    val cats = xtreamClient.fetchLiveCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                    xtreamClient.fetchLiveChannels(subId, sub.serverUrl, sub.username, pass, cats, limit = 5, timeoutSec = timeout)
                }
                SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                    m3uParser.parseFromUrl(subId, sub.serverUrl, limit = 5, timeoutSec = timeout).channels
                }
                SubscriptionType.STALKER -> {
                    val res = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                    if (res.token.isNotBlank()) {
                        stalkerClient.fetchItvChannels(subId, sub.serverUrl, sub.macAddress, res.token, limit = 5, timeoutSec = timeout)
                    } else emptyList()
                }
            }

            var verifiedCount = 0
            sampleChannels.take(3).forEach { ch ->
                val ok = m3uParser.verifyStreamReachability(ch.streamUrl)
                if (ok) verifiedCount++
                dao.updateChannelAvailability(ch.id, ok, now)
            }

            dao.updateSubscription(
                sub.copy(
                    status = report.status.name,
                    expiryStatus = report.expiryStatus.name,
                    expiryEpochSeconds = report.expiryEpochSeconds,
                    lastValidatedAt = now,
                    lastConnectedAt = now,
                    lastError = ""
                )
            )
            _syncProgress.value = SyncProgress(subId, false, "Vérification terminée", 1f)
            Result.success("${report.message} • $verifiedCount/${sampleChannels.take(3).size} flux échantillons joignables")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncProgress.value = SyncProgress()
            val (_, msg) = classifyIptvNetworkError(e)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Operation B: Full catalog synchronization with incremental stage-by-stage DB persistence.
     */
    suspend fun syncFull(subId: Long): Result<String> {
        val sub = dao.getSubscriptionById(subId) ?: return Result.failure(IllegalStateException("Abonnement introuvable"))
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        val timeout = timeoutSecondsProvider()

        var channelsCount = sub.channelsCount
        var moviesCount = sub.moviesCount
        var seriesCount = sub.seriesCount
        var emptyM3uPreserved = false
        val stageWarnings = mutableListOf<String>()
        var m3uStagingId = 0L

        return try {
            _syncProgress.value = SyncProgress(subId, true, "Connexion au serveur...", 0.08f)

            val now = System.currentTimeMillis()
            var verifiedStatus: SubscriptionStatus
            var verifiedExpiryStatus: ExpiryStatus
            var verifiedExpiry: Long?

            when (type) {
                SubscriptionType.XTREAM -> {
                    val authRes = xtreamClient.authenticate(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                    if (!authRes.ok) {
                        val traceText = authRes.trace?.formatCompact()?.let { " | $it" }.orEmpty()
                        log("ERROR", "SubscriptionSync", "Xtream auth failed (${sub.name}): ${authRes.serverMessage}$traceText")
                        dao.updateSubscription(
                            sub.copy(
                                status = authRes.status.name,
                                expiryStatus = authRes.expiryStatus.name,
                                expiryEpochSeconds = authRes.expiryEpochSeconds,
                                lastValidatedAt = now,
                                lastError = redactSensitiveCredentials(authRes.serverMessage)
                            )
                        )
                        _syncProgress.value = SyncProgress()
                        return Result.failure(IllegalStateException(authRes.serverMessage))
                    }
                    verifiedStatus = authRes.status
                    verifiedExpiryStatus = authRes.expiryStatus
                    verifiedExpiry = authRes.expiryEpochSeconds

                    _syncProgress.value = SyncProgress(subId, true, "Chargement des chaînes Live TV...", 0.22f)
                    val fetchedChannels = try {
                        val liveCats = xtreamClient.fetchLiveCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                        persistCategoryMap(subId, "LIVE", liveCats)
                        val loaded = xtreamClient.fetchLiveChannels(
                            subId, sub.serverUrl, sub.username, pass, liveCats,
                            liveExtension = authRes.preferredLiveExtension,
                            timeoutSec = timeout
                        )
                        if (liveCats.isEmpty() && loaded.isNotEmpty()) {
                            persistGroupCategories(subId, "LIVE", loaded.map { it.category }.distinct())
                        }
                        loaded
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Live: ${classifyIptvNetworkError(e).second}")
                        null
                    }

                    if (fetchedChannels != null) {
                        _syncProgress.value = SyncProgress(subId, true, "Enregistrement Live TV (${fetchedChannels.size})...", 0.36f)
                        dao.replaceChannelsForSubscription(subId, fetchedChannels)
                        channelsCount = fetchedChannels.size
                    }

                    _syncProgress.value = SyncProgress(subId, true, "Chargement des films VOD...", 0.50f)
                    try {
                        val vodCats = xtreamClient.fetchVodCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                        persistCategoryMap(subId, "VOD", vodCats)
                        val movies = xtreamClient.fetchMovies(subId, sub.serverUrl, sub.username, pass, vodCats, timeoutSec = timeout)
                        if (vodCats.isEmpty() && movies.isNotEmpty()) {
                            persistGroupCategories(subId, "VOD", movies.map { it.genre }.distinct())
                        }
                        dao.replaceMoviesForSubscription(subId, movies)
                        moviesCount = movies.size
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Films: ${classifyIptvNetworkError(e).second}")
                    }

                    _syncProgress.value = SyncProgress(subId, true, "Chargement des séries...", 0.70f)
                    try {
                        val seriesCats = xtreamClient.fetchSeriesCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                        persistCategoryMap(subId, "SERIES", seriesCats)
                        val seriesList = xtreamClient.fetchSeries(subId, sub.serverUrl, sub.username, pass, seriesCats, timeoutSec = timeout)
                        if (seriesCats.isEmpty() && seriesList.isNotEmpty()) {
                            persistGroupCategories(subId, "SERIES", seriesList.map { it.genre }.distinct())
                        }
                        dao.replaceSeriesForSubscription(subId, seriesList)
                        seriesCount = seriesList.size
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Séries: ${classifyIptvNetworkError(e).second}")
                    }

                    if (!fetchedChannels.isNullOrEmpty()) {
                        _syncProgress.value = SyncProgress(subId, true, "EPG & Replay...", 0.88f)
                        val epgCandidates = (fetchedChannels.filter { it.hasCatchup } +
                            fetchedChannels.filter { it.epgChannelId.isNotBlank() })
                            .distinctBy { it.id }
                            .take(30)
                        val epgList = mutableListOf<EpgProgramEntity>()
                        val updatedChannels = fetchedChannels.toMutableList()
                        epgCandidates.forEach { ch ->
                            val programs = xtreamClient.fetchShortEpgForChannel(subId, ch, sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                            epgList.addAll(programs)
                            val nowSec = System.currentTimeMillis() / 1000L
                            val current = programs.firstOrNull { nowSec in it.startEpochSeconds..it.endEpochSeconds }
                            val next = programs.firstOrNull { it.startEpochSeconds > nowSec }
                            val idx = updatedChannels.indexOfFirst { it.id == ch.id }
                            if (idx >= 0 && (current != null || next != null)) {
                                updatedChannels[idx] = updatedChannels[idx].copy(
                                    currentProgram = current?.title.orEmpty(),
                                    nextProgram = next?.title.orEmpty()
                                )
                            }
                        }
                        if (epgList.isNotEmpty()) {
                            dao.replaceEpgForSubscription(subId, epgList)
                            dao.replaceChannelsForSubscription(subId, updatedChannels)
                        }
                    }
                }

                SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                    val probe = m3uParser.testM3uUrlForensic(sub.serverUrl, timeoutSec = timeout)
                    val ok = probe.ok
                    val testStatus = probe.status
                    val testMsg = probe.message
                    if (!ok) {
                        val traceText = probe.trace?.formatCompact()?.let { " | $it" }.orEmpty()
                        log("ERROR", "SubscriptionSync", "M3U probe failed (${sub.name}): $testMsg$traceText")
                        dao.updateSubscription(
                            sub.copy(
                                status = testStatus.name,
                                expiryStatus = ExpiryStatus.UNKNOWN.name,
                                lastValidatedAt = now,
                                lastError = redactSensitiveCredentials(testMsg)
                            )
                        )
                        _syncProgress.value = SyncProgress()
                        return Result.failure(IllegalStateException(testMsg))
                    }
                    verifiedStatus = testStatus
                    verifiedExpiryStatus = ExpiryStatus.UNKNOWN
                    verifiedExpiry = null

                    _syncProgress.value = SyncProgress(subId, true, "Chargement & sauvegarde du catalogue M3U/M3U8...", 0.45f)
                    m3uStagingId = createM3uStagingSubscription(sub)
                    val liveCats = LinkedHashSet<String>()
                    val vodCats = LinkedHashSet<String>()
                    val seriesCats = LinkedHashSet<String>()
                    val counts = m3uParser.parseFromUrlChunked(
                        subId = m3uStagingId,
                        url = sub.serverUrl,
                        timeoutSec = timeout,
                        batchSize = 800,
                        cacheDir = context.cacheDir
                    ) { batch ->
                        liveCats.addAll(batch.liveCategories)
                        vodCats.addAll(batch.vodCategories)
                        seriesCats.addAll(batch.seriesCategories)
                        if (batch.channels.isNotEmpty()) batch.channels.chunked(400).forEach { dao.insertChannels(it) }
                        if (batch.movies.isNotEmpty()) batch.movies.chunked(400).forEach { dao.insertMovies(it) }
                        if (batch.series.isNotEmpty()) batch.series.chunked(400).forEach { dao.insertSeries(it) }
                        if (batch.episodes.isNotEmpty()) batch.episodes.chunked(400).forEach { dao.insertEpisodes(it) }
                    }
                    liveCats.addAll(counts.liveCategories)
                    vodCats.addAll(counts.vodCategories)
                    seriesCats.addAll(counts.seriesCategories)
                    persistGroupCategories(m3uStagingId, "LIVE", liveCats.toList())
                    persistGroupCategories(m3uStagingId, "VOD", vodCats.toList())
                    persistGroupCategories(m3uStagingId, "SERIES", seriesCats.toList())
                    val importedTotal = counts.channelsCount + counts.moviesCount + counts.seriesCount
                    if (importedTotal > 0) {
                        dao.commitStagedM3uCatalog(subId, m3uStagingId)
                        m3uStagingId = 0L
                        channelsCount = counts.channelsCount
                        moviesCount = counts.moviesCount
                        seriesCount = counts.seriesCount
                    } else {
                        // A valid but empty playlist is not a network failure. Discard staging
                        // data and retain the previous live catalog and its counts.
                        discardM3uStagingSubscription(m3uStagingId)
                        m3uStagingId = 0L
                        emptyM3uPreserved = true
                    }
                }

                SubscriptionType.STALKER -> {
                    var handshake = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                    if (!handshake.ok || handshake.token.isBlank()) {
                        val traceText = handshake.trace?.formatCompact()?.let { " | $it" }.orEmpty()
                        log("ERROR", "SubscriptionSync", "Stalker handshake failed (${sub.name}): ${handshake.message}$traceText")
                        dao.updateSubscription(
                            sub.copy(
                                status = handshake.status.name,
                                expiryStatus = handshake.expiryStatus.name,
                                expiryEpochSeconds = handshake.expiryEpochSeconds,
                                lastValidatedAt = now,
                                lastError = redactSensitiveCredentials(handshake.message)
                            )
                        )
                        _syncProgress.value = SyncProgress()
                        return Result.failure(IllegalStateException(handshake.message))
                    }
                    verifiedStatus = handshake.status
                    verifiedExpiryStatus = handshake.expiryStatus
                    verifiedExpiry = handshake.expiryEpochSeconds
                    var currentToken = handshake.token

                    suspend fun <T> withStalkerTokenRetry(block: suspend (String) -> T): T {
                        return try {
                            block(currentToken)
                        } catch (_: IptvAuthException) {
                            val refreshed = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                            if (refreshed.ok && refreshed.token.isNotBlank()) {
                                currentToken = refreshed.token
                                block(currentToken)
                            } else {
                                throw IptvAuthException(refreshed.message)
                            }
                        }
                    }

                    runCatching {
                        val (liveGenres, vodCats, seriesCats) = withStalkerTokenRetry { tok ->
                            stalkerClient.fetchAllCategories(sub.serverUrl, sub.macAddress, tok, timeoutSec = timeout)
                        }
                        persistCategoryMap(subId, "LIVE", liveGenres)
                        persistCategoryMap(subId, "VOD", vodCats)
                        persistCategoryMap(subId, "SERIES", seriesCats)
                    }

                    _syncProgress.value = SyncProgress(subId, true, "Chargement chaînes Stalker...", 0.28f)
                    try {
                        val ch = withStalkerTokenRetry { tok ->
                            stalkerClient.fetchItvChannels(subId, sub.serverUrl, sub.macAddress, tok, timeoutSec = timeout)
                        }
                        dao.replaceChannelsForSubscription(subId, ch)
                        channelsCount = ch.size
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Live: ${classifyIptvNetworkError(e).second}")
                    }

                    _syncProgress.value = SyncProgress(subId, true, "Chargement VOD Stalker...", 0.56f)
                    try {
                        val vod = withStalkerTokenRetry { tok ->
                            stalkerClient.fetchVod(subId, sub.serverUrl, sub.macAddress, tok, timeoutSec = timeout)
                        }
                        dao.replaceMoviesForSubscription(subId, vod)
                        moviesCount = vod.size
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Films: ${classifyIptvNetworkError(e).second}")
                    }

                    _syncProgress.value = SyncProgress(subId, true, "Chargement Séries Stalker...", 0.80f)
                    try {
                        val ser = withStalkerTokenRetry { tok ->
                            stalkerClient.fetchSeries(subId, sub.serverUrl, sub.macAddress, tok, timeoutSec = timeout)
                        }
                        dao.replaceSeriesForSubscription(subId, ser)
                        seriesCount = ser.size
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stageWarnings.add("Séries: ${classifyIptvNetworkError(e).second}")
                    }
                }
            }

            val hasPartialWarning = stageWarnings.isNotEmpty()
            val isEmptyCatalog = !hasPartialWarning && channelsCount == 0 && moviesCount == 0 && seriesCount == 0
            val finalStatus = when {
                hasPartialWarning && (channelsCount > 0 || moviesCount > 0 || seriesCount > 0) -> SubscriptionStatus.PARTIAL.name
                hasPartialWarning -> SubscriptionStatus.NETWORK_ERROR.name
                isEmptyCatalog && verifiedStatus == SubscriptionStatus.EXPIRED -> SubscriptionStatus.EXPIRED.name
                isEmptyCatalog -> SubscriptionStatus.EMPTY_CATALOG.name
                else -> verifiedStatus.name
            }
            val finalError = when {
                hasPartialWarning -> redactSensitiveCredentials("Chargement partiel : ${stageWarnings.joinToString(" • ")}")
                isEmptyCatalog -> "Connexion valide mais catalogue vide (0 chaîne, 0 film, 0 série)"
                emptyM3uPreserved -> "Playlist vide : ancien catalogue conservé"
                else -> ""
            }
            val finishTime = System.currentTimeMillis()
            dao.updateSubscription(
                sub.copy(
                    status = finalStatus,
                    expiryStatus = verifiedExpiryStatus.name,
                    expiryEpochSeconds = verifiedExpiry,
                    channelsCount = channelsCount,
                    moviesCount = moviesCount,
                    seriesCount = seriesCount,
                    lastValidatedAt = finishTime,
                    lastConnectedAt = finishTime,
                    lastSyncAt = finishTime,
                    lastError = finalError
                )
            )
            _syncProgress.value = SyncProgress(
                subId,
                false,
                when {
                    hasPartialWarning -> "Chargement partiel"
                    isEmptyCatalog -> "Catalogue vide"
                    else -> "Synchronisation complète"
                },
                1f
            )
            val summary = "$channelsCount chaînes • $moviesCount films • $seriesCount séries"
            if (hasPartialWarning && channelsCount == 0 && moviesCount == 0 && seriesCount == 0) {
                log("ERROR", "SubscriptionSync", "Failed ${sub.name}: $finalError")
                Result.failure(IllegalStateException(finalError))
            } else {
                log("INFO", "SubscriptionSync", "Synced ${sub.name}: $summary")
                Result.success(
                    when {
                        hasPartialWarning -> "$summary (partiel)"
                        isEmptyCatalog -> "$summary (catalogue vide)"
                        else -> summary
                    }
                )
            }
        } catch (e: CancellationException) {
            if (m3uStagingId > 0L) discardM3uStagingSubscription(m3uStagingId)
            throw e
        } catch (e: Exception) {
            if (m3uStagingId > 0L) discardM3uStagingSubscription(m3uStagingId)
            val (errStatus, errMsg) = classifyIptvNetworkError(e)
            val effectiveStatus = if (channelsCount > 0 || moviesCount > 0 || seriesCount > 0) {
                SubscriptionStatus.PARTIAL
            } else {
                errStatus
            }
            val safeMsg = redactSensitiveCredentials(errMsg)
            log("ERROR", "SubscriptionSync", "Failed ${sub.name}: $safeMsg")
            dao.updateSubscription(
                sub.copy(
                    status = effectiveStatus.name,
                    channelsCount = channelsCount,
                    moviesCount = moviesCount,
                    seriesCount = seriesCount,
                    lastValidatedAt = System.currentTimeMillis(),
                    lastError = safeMsg
                )
            )
            _syncProgress.value = SyncProgress()
            Result.failure(IllegalStateException(safeMsg, e))
        }
    }

    suspend fun loadEpisodesForSeries(series: SeriesEntity): List<EpisodeEntity> =
        loadEpisodesForSeriesResult(series).getOrDefault(emptyList())

    suspend fun loadEpisodesForSeriesResult(series: SeriesEntity): Result<List<EpisodeEntity>> {
        val existing = dao.getEpisodesForSeriesOnce(series.id)
        if (existing.isNotEmpty()) return Result.success(existing)
        val sub = dao.getSubscriptionById(series.subscriptionId)
            ?: return Result.failure(IllegalStateException("Abonnement introuvable pour cette série"))
        val timeout = timeoutSecondsProvider()
        return try {
            val fetched = when (sub.type) {
                SubscriptionType.XTREAM.name -> {
                    val pass = CredentialVault.decrypt(sub.encryptedPassword)
                    xtreamClient.fetchSeriesEpisodes(
                        subId = sub.id,
                        seriesDbId = series.id,
                        seriesId = series.seriesId,
                        baseUrl = sub.serverUrl,
                        user = sub.username,
                        pass = pass,
                        timeoutSec = timeout
                    )
                }
                SubscriptionType.STALKER.name -> {
                    val res = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                    if (res.ok && res.token.isNotBlank()) {
                        stalkerClient.fetchSeriesEpisodes(
                            subId = sub.id,
                            seriesDbId = series.id,
                            seriesId = series.seriesId,
                            portalUrl = sub.serverUrl,
                            mac = sub.macAddress,
                            token = res.token,
                            timeoutSec = timeout
                        )
                    } else {
                        throw IllegalStateException(res.message.ifBlank { "Connexion Stalker impossible pour charger les épisodes" })
                    }
                }
                else -> emptyList()
            }
            if (fetched.isNotEmpty()) {
                dao.insertEpisodes(fetched)
            }
            Result.success(fetched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val (_, msg) = classifyIptvNetworkError(e)
            log("ERROR", "SeriesEpisodes", "Failed loading episodes for ${series.title}: $msg")
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun toggleActive(sub: SubscriptionEntity) {
        val nextActive = !sub.isActive
        val expiryState = ExpiryStatus.fromStringOrDefault(sub.expiryStatus)
        val restoredStatus = when {
            !nextActive -> SubscriptionStatus.DISABLED.name
            expiryState == ExpiryStatus.REJECTED -> SubscriptionStatus.AUTH_FAILED.name
            sub.expiryEpochSeconds != null && sub.expiryEpochSeconds < System.currentTimeMillis() / 1000L ->
                SubscriptionStatus.EXPIRED.name
            sub.lastSyncAt > 0L && sub.channelsCount == 0 && sub.moviesCount == 0 && sub.seriesCount == 0 ->
                SubscriptionStatus.EMPTY_CATALOG.name
            sub.expiryEpochSeconds != null -> SubscriptionStatus.ACTIVE.name
            else -> SubscriptionStatus.UNKNOWN_EXPIRY.name
        }
        dao.updateSubscription(
            sub.copy(
                isActive = nextActive,
                status = restoredStatus
            )
        )
    }

    suspend fun activateOnly(subId: Long) {
        dao.activateOnlySubscription(subId)
        log("INFO", "SubscriptionSwitch", "Activated only subscription #$subId")
    }

    suspend fun activateAndSetDefaultPreservingOthers(subId: Long) {
        dao.activateAndSetDefaultPreservingOthers(subId)
        log("INFO", "SubscriptionSwitch", "Activated and set default subscription #$subId (preserving existing active subscriptions)")
    }

    suspend fun setDefault(subId: Long) {
        dao.setDefaultSubscription(subId)
    }

    suspend fun deleteSubscription(subId: Long) {
        dao.clearSubscriptionCache(subId)
        dao.deleteSubscriptionById(subId)
        log("INFO", "SubscriptionDelete", "Deleted subscription #$subId")
    }

    suspend fun resolvePlaybackTarget(
        subscriptionId: Long,
        rawUrl: String,
        mediaType: String
    ): Pair<String, Map<String, String>> {
        if (subscriptionId <= 0L) return rawUrl to emptyMap()
        val sub = dao.getSubscriptionById(subscriptionId) ?: return rawUrl to emptyMap()
        return when (sub.type) {
            SubscriptionType.STALKER.name -> {
                val timeout = timeoutSecondsProvider()
                stalkerClient.resolvePlayableTargetWithHeaders(
                    portalUrl = sub.serverUrl,
                    mac = sub.macAddress,
                    rawCmd = rawUrl,
                    mediaType = mediaType,
                    timeoutSec = timeout
                )
            }
            SubscriptionType.XTREAM.name -> {
                val base = xtreamClient.normalizeBaseUrl(sub.serverUrl)
                rawUrl to resolvedHeadersForHost(base)
            }
            else -> rawUrl to emptyMap()
        }
    }

    private fun resolvedHeadersForHost(base: String): Map<String, String> = mapOf("Referer" to "$base/")

    private suspend fun persistCategoryMap(subId: Long, mediaType: String, map: Map<String, String>) {
        if (map.isEmpty()) return
        val entities = map.entries.mapIndexed { idx, (catId, name) ->
            CategoryEntity(
                id = "${subId}_${mediaType}_$catId",
                subscriptionId = subId,
                mediaType = mediaType,
                categoryId = catId,
                name = name.trim().ifBlank { "Catégorie #$catId" },
                sortOrder = idx
            )
        }
        dao.replaceCategoriesForSubscription(subId, mediaType, entities)
    }

    private suspend fun createM3uStagingSubscription(original: SubscriptionEntity): Long {
        val staging = original.copy(
            id = 0L,
            name = "TEMP_M3U_STAGE_${original.id}",
            isActive = false,
            isDefault = false,
            channelsCount = 0,
            moviesCount = 0,
            seriesCount = 0,
            lastSyncAt = 0L,
            lastError = ""
        )
        return dao.insertSubscription(staging)
    }

    private suspend fun discardM3uStagingSubscription(stagingId: Long) {
        runCatching {
            dao.clearSubscriptionCache(stagingId)
            dao.deleteSubscriptionById(stagingId)
        }
    }

    private suspend fun persistGroupCategories(subId: Long, mediaType: String, groups: List<String>) {
        if (groups.isEmpty()) return
        val entities = groups.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .mapIndexed { idx, name ->
                CategoryEntity(
                    id = "${subId}_${mediaType}_grp_${name.lowercase(Locale.ROOT).hashCode()}",
                    subscriptionId = subId,
                    mediaType = mediaType,
                    categoryId = name.lowercase(Locale.ROOT).hashCode().toString(),
                    name = name,
                    sortOrder = idx
                )
            }
        dao.replaceCategoriesForSubscription(subId, mediaType, entities)
    }

    private suspend fun log(level: String, source: String, msg: String) {
        dao.insertLog(
            DiagnosticLogEntity(
                level = level,
                source = source,
                message = redactSensitiveCredentials(msg)
            )
        )
    }
}

