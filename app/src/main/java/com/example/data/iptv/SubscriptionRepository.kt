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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class SyncProgress(
    val subscriptionId: Long = 0L,
    val isSyncing: Boolean = false,
    val stageMessage: String = "",
    val progressFraction: Float = 0f,
    val channelsLoaded: Int = 0,
    val moviesLoaded: Int = 0,
    val seriesLoaded: Int = 0,
    val liveStageDone: Boolean = false,
    val vodStageDone: Boolean = false,
    val seriesStageDone: Boolean = false,
    val liveError: String = "",
    val vodError: String = "",
    val seriesError: String = "",
    val elapsedMs: Long = 0L
)

data class ConnectionTestReport(
    val success: Boolean,
    val status: SubscriptionStatus,
    val expiryEpochSeconds: Long?,
    val message: String,
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val trace: IptvHttpTrace? = null
)

data class SmartValidationReport(
    val serverConnected: Boolean,
    val streamValidated: Boolean,
    val channelsTested: Int,
    val winningChannelName: String = "",
    val status: SubscriptionStatus = SubscriptionStatus.UNKNOWN_EXPIRY,
    val expiryStatus: ExpiryStatus = ExpiryStatus.UNKNOWN,
    val probeError: StreamProbeError = StreamProbeError.NONE,
    val message: String = ""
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

    private val syncingSubIds = ConcurrentHashMap<Long, Boolean>()

    @Volatile
    private var legacyMigrationChecked = false

    suspend fun migrateLegacySharedPreferencesIfNeeded() {
        if (legacyMigrationChecked) return
        runCatching {
            val prefs = context.getSharedPreferences("rokhou_subscriptions", Context.MODE_PRIVATE)
            if (prefs.getBoolean("migrated_to_room", false)) {
                legacyMigrationChecked = true
                return
            }
            val rawJson = prefs.getString("subscriptions", null)
                ?: prefs.getString("subscriptions_json", null)
                ?: prefs.getString("items", null)
            if (rawJson.isNullOrBlank()) {
                prefs.edit().putBoolean("migrated_to_room", true).apply()
                legacyMigrationChecked = true
                return
            }
            val arr = runCatching { JSONArray(rawJson) }.getOrNull()
            if (arr == null) {
                prefs.edit().putBoolean("migrated_to_room", true).apply()
                legacyMigrationChecked = true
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
            legacyMigrationChecked = true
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
        verifyBeforeSave: Boolean = true,
        showLive: Boolean? = null,
        showMovies: Boolean? = null,
        showSeries: Boolean? = null
    ): Long {
        migrateLegacySharedPreferencesIfNeeded()
        val allExisting = dao.getAllSubscriptionsOnce()
        val trimmedUrl = serverUrl.trim()
        val trimmedUser = username.trim()
        val normalizedMac = if (type == SubscriptionType.STALKER) {
            stalkerClient.normalizeMacAddress(macAddress)
        } else {
            macAddress.trim().uppercase(Locale.ROOT)
        }
        val existing = if (existingId > 0L) {
            dao.getSubscriptionById(existingId)
        } else {
            findDuplicateSubscription(type, trimmedUrl, trimmedUser, normalizedMac)
        }
        val targetId = existing?.id ?: existingId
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

        // Keep the previously imported catalog until a sync from the changed source succeeds.
        // Updating credentials or a URL must never erase the user's working cache on save.
        val now = System.currentTimeMillis()
        // If editing an already-working subscription and the new credentials fail verification,
        // preserve the working URL, username, password, MAC, status, and catalog cache untouched.
        if (existing != null && existing.lastConnectedAt > 0L && verifyBeforeSave && !test.success) {
            val safeError = redactSensitiveCredentials(test.message.ifBlank { "Échec de vérification de la modification" })
            dao.updateSubscription(
                existing.copy(
                    showLive = showLive ?: existing.showLive,
                    showMovies = showMovies ?: existing.showMovies,
                    showSeries = showSeries ?: existing.showSeries,
                    lastValidatedAt = now,
                    lastError = safeError
                )
            )
            log("WARN", "SubscriptionSave", "Preserved working subscription #${existing.id} after failed edit: $safeError")
            return existing.id
        }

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
            id = targetId,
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
            lastError = if (test.success) "" else redactSensitiveCredentials(test.message),
            showLive = showLive ?: existing?.showLive ?: true,
            showMovies = showMovies ?: existing?.showMovies ?: true,
            showSeries = showSeries ?: existing?.showSeries ?: true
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
        val startMs = System.currentTimeMillis()
        var loadedCh = 0
        var loadedVod = 0
        var loadedSer = 0
        return try {
            _syncProgress.value = SyncProgress(subId, true, "Lecture du fichier M3U...", 0.1f, elapsedMs = 0L)
            val stream = context.contentResolver.openInputStream(fileUri)
                ?: return Result.failure(IllegalStateException("Impossible d'ouvrir le fichier"))
            val original = dao.getSubscriptionById(subId)
                ?: return Result.failure(IllegalStateException("Abonnement introuvable"))
            stagingId = createM3uStagingSubscription(original)
            val liveCats = LinkedHashSet<String>()
            val vodCats = LinkedHashSet<String>()
            val seriesCats = LinkedHashSet<String>()
            val counts = stream.use { input ->
                m3uParser.parseStreamChunked(stagingId, input, batchSize = 600, firstBatchSize = 120) { batch ->
                    liveCats.addAll(batch.liveCategories)
                    vodCats.addAll(batch.vodCategories)
                    seriesCats.addAll(batch.seriesCategories)
                    dao.insertCatalogBatch(
                        channels = batch.channels,
                        movies = batch.movies,
                        series = batch.series,
                        episodes = batch.episodes
                    )
                    loadedCh += batch.channels.size
                    loadedVod += batch.movies.size
                    loadedSer += batch.series.size
                    _syncProgress.value = SyncProgress(
                        subscriptionId = subId,
                        isSyncing = true,
                        stageMessage = "Import du fichier M3U (${loadedCh + loadedVod + loadedSer} éléments)...",
                        progressFraction = 0f,
                        channelsLoaded = loadedCh,
                        moviesLoaded = loadedVod,
                        seriesLoaded = loadedSer,
                        elapsedMs = System.currentTimeMillis() - startMs
                    )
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
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = false,
                stageMessage = "Import terminé",
                progressFraction = 1f,
                channelsLoaded = counts.channelsCount,
                moviesLoaded = counts.moviesCount,
                seriesLoaded = counts.seriesCount,
                liveStageDone = true,
                vodStageDone = true,
                seriesStageDone = true,
                elapsedMs = System.currentTimeMillis() - startMs
            )
            Result.success(totalImported)
        } catch (e: CancellationException) {
            if (stagingId > 0L && !committed) discardM3uStagingSubscription(stagingId)
            _syncProgress.value = SyncProgress()
            throw e
        } catch (e: Exception) {
            if (stagingId > 0L && !committed) discardM3uStagingSubscription(stagingId)
            _syncProgress.value = SyncProgress()
            Result.failure(e)
        }
    }

    /**
     * Smart Fast Validation:
     * 1) Validates server connection/auth without downloading the full catalog.
     * 2) Picks at most 2 valid candidate live channels.
     * 3) Probes channel #1 first; if reachable, STOPS immediately (1/1).
     * 4) Only if channel #1 fails, probes channel #2 (max 2 channels total).
     * 5) Separates server connectivity from individual stream playback: a dead test stream
     *    never marks a reachable server as offline, expired, or unplayable.
     */
    suspend fun validateSubscriptionSmart(subId: Long): SmartValidationReport {
        val sub = dao.getSubscriptionById(subId)
            ?: return SmartValidationReport(
                serverConnected = false,
                streamValidated = false,
                channelsTested = 0,
                status = SubscriptionStatus.ERROR,
                message = "Abonnement introuvable"
            )
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        val fastTimeout = timeoutSecondsProvider().coerceIn(8, 15)

        return try {
            _syncProgress.value = SyncProgress(subId, true, "Validation rapide du serveur...", 0.25f)
            val now = System.currentTimeMillis()

            // Protocol auth/handshake (kept lightweight, reuses Stalker token/cookies when available).
            val report: ConnectionTestReport
            var stalkerToken = ""
            var stalkerPortalUrl = sub.serverUrl
            var stalkerCookies: Map<String, String> = emptyMap()
            var xtreamLiveExt = "m3u8"
            when (type) {
                SubscriptionType.XTREAM -> {
                    val res = xtreamClient.authenticate(sub.serverUrl, sub.username, pass, timeoutSec = fastTimeout)
                    xtreamLiveExt = res.preferredLiveExtension
                    report = ConnectionTestReport(res.ok, res.status, res.expiryEpochSeconds, redactSensitiveCredentials(res.serverMessage), res.expiryStatus, res.trace)
                }
                SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                    val res = m3uParser.testM3uUrlForensic(sub.serverUrl, timeoutSec = fastTimeout)
                    report = ConnectionTestReport(res.ok, res.status, null, redactSensitiveCredentials(res.message), ExpiryStatus.UNKNOWN, res.trace)
                }
                SubscriptionType.STALKER -> {
                    val res = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = fastTimeout)
                    stalkerToken = res.token
                    stalkerPortalUrl = res.resolvedPortalUrl.ifBlank { sub.serverUrl }
                    stalkerCookies = res.sessionCookies
                    report = ConnectionTestReport(res.ok, res.status, res.expiryEpochSeconds, redactSensitiveCredentials(res.message), res.expiryStatus, res.trace)
                }
            }
            val traceSuffix = report.trace?.let { " | ${it.formatCompact()}" }.orEmpty()
            log(if (report.success) "INFO" else "WARN", "SubscriptionValidate", "${type.name}: ${report.message}$traceSuffix")

            if (!report.success) {
                val latestSub = dao.getSubscriptionById(subId)
                if (latestSub != null) {
                    dao.updateSubscription(
                        latestSub.copy(
                            status = report.status.name,
                            expiryStatus = report.expiryStatus.name,
                            expiryEpochSeconds = report.expiryEpochSeconds,
                            lastValidatedAt = now,
                            lastError = redactSensitiveCredentials(report.message)
                        )
                    )
                }
                _syncProgress.value = SyncProgress()
                return SmartValidationReport(
                    serverConnected = false,
                    streamValidated = false,
                    channelsTested = 0,
                    status = report.status,
                    expiryStatus = report.expiryStatus,
                    message = report.message
                )
            }

            // Fetch at most 2 candidate live channels (never downloads full list or categories).
            _syncProgress.value = SyncProgress(subId, true, "Test rapide d'une chaîne...", 0.6f)
            val candidates: List<ChannelEntity> = runCatching {
                when (type) {
                    SubscriptionType.XTREAM -> {
                        xtreamClient.fetchLiveChannels(
                            subId = subId,
                            baseUrl = sub.serverUrl,
                            user = sub.username,
                            pass = pass,
                            categories = emptyMap(),
                            limit = 2,
                            liveExtension = xtreamLiveExt,
                            timeoutSec = fastTimeout
                        )
                    }
                    SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                        m3uParser.parseFromUrl(subId, sub.serverUrl, limit = 2, timeoutSec = fastTimeout).channels
                    }
                    SubscriptionType.STALKER -> {
                        if (stalkerToken.isNotBlank()) {
                            stalkerClient.fetchItvChannels(
                                subId = subId,
                                portalUrl = stalkerPortalUrl,
                                mac = sub.macAddress,
                                token = stalkerToken,
                                limit = 2,
                                timeoutSec = fastTimeout,
                                initialCookies = stalkerCookies,
                                preloadedGenres = emptyMap()
                            )
                        } else emptyList()
                    }
                }
            }.getOrDefault(emptyList()).filter { it.streamUrl.isNotBlank() }.take(2)

            // Probe channel #1; stop immediately if OK. Otherwise probe channel #2 ONLY.
            var testedCount = 0
            var streamValidated = false
            var winningChannelName = ""
            var lastProbeError = StreamProbeError.NONE
            var lastProbeDetail = ""

            for (ch in candidates) {
                testedCount++
                var probeUrl = ch.streamUrl
                var probeHeaders = emptyMap<String, String>()
                if (type == SubscriptionType.STALKER) {
                    val (resolvedUrl, resolvedHeaders) = runCatching {
                        stalkerClient.resolvePlayableTargetWithHeaders(
                            portalUrl = stalkerPortalUrl,
                            mac = sub.macAddress,
                            rawCmd = ch.streamUrl,
                            mediaType = "itv",
                            timeoutSec = fastTimeout
                        )
                    }.getOrDefault(ch.streamUrl to emptyMap())
                    probeUrl = resolvedUrl
                    probeHeaders = resolvedHeaders
                }
                val probe = m3uParser.verifyStreamReachabilityDetailed(probeUrl, headers = probeHeaders)
                dao.updateChannelAvailability(ch.id, probe.ok, now)
                if (probe.ok) {
                    streamValidated = true
                    winningChannelName = ch.name
                    lastProbeError = StreamProbeError.NONE
                    lastProbeDetail = probe.detail
                    break // Short-circuit immediately on first working channel!
                } else {
                    lastProbeError = probe.error
                    lastProbeDetail = probe.detail
                }
                if (testedCount >= 2) break // Hard cap: max 2 channels total
            }

            // Server connection succeeded regardless of individual sample stream result.
            val latestSub = dao.getSubscriptionById(subId)
            if (latestSub != null) {
                dao.updateSubscription(
                    latestSub.copy(
                        status = report.status.name,
                        expiryStatus = report.expiryStatus.name,
                        expiryEpochSeconds = report.expiryEpochSeconds,
                        lastValidatedAt = now,
                        lastConnectedAt = now,
                        lastError = ""
                    )
                )
            }
            val summary = when {
                candidates.isEmpty() -> "${report.message} • Serveur joignable (aucune chaîne Live d'essai trouvée)"
                streamValidated && testedCount == 1 -> "${report.message} • Flux validé rapidement (1/1 : $winningChannelName)"
                streamValidated -> "${report.message} • 1re chaîne indisponible, 2e flux validé (1/2 : $winningChannelName)"
                else -> "${report.message} • Serveur connecté mais flux d'essai indisponibles (0/$testedCount : ${lastProbeDetail.ifBlank { "flux invalide" }})"
            }
            _syncProgress.value = SyncProgress(subId, false, "Validation rapide terminée", 1f)
            SmartValidationReport(
                serverConnected = true,
                streamValidated = streamValidated,
                channelsTested = testedCount,
                winningChannelName = winningChannelName,
                status = report.status,
                expiryStatus = report.expiryStatus,
                probeError = lastProbeError,
                message = summary
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncProgress.value = SyncProgress()
            val (errStatus, msg) = classifyIptvNetworkError(e)
            SmartValidationReport(
                serverConnected = false,
                streamValidated = false,
                channelsTested = 0,
                status = errStatus,
                message = msg
            )
        }
    }

    /**
     * Operation A: Lightweight smart validation (max 2 test channels, stops on first working stream).
     */
    suspend fun verifySample(subId: Long): Result<String> {
        val report = validateSubscriptionSmart(subId)
        return if (report.serverConnected) {
            Result.success(report.message)
        } else {
            Result.failure(IllegalStateException(report.message))
        }
    }

    suspend fun diagnoseSubscriptionSmart(subId: Long): SubscriptionDoctorReport {
        val sub = dao.getSubscriptionById(subId)
            ?: return SubscriptionDoctorReport(
                subscriptionId = subId,
                subscriptionName = "Inconnu",
                subscriptionType = "UNKNOWN",
                maskedHost = "",
                overallStatus = "NOT_FOUND",
                winningStrategy = "",
                dnsOk = false,
                probes = listOf(DoctorProbe("lookup", false, detail = "Abonnement introuvable")),
                redactedSummary = "Abonnement #$subId introuvable."
            )
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        val maskedUrl = redactSensitiveCredentials(sub.serverUrl)
        val host = runCatching { java.net.URI(sub.serverUrl).host.orEmpty() }.getOrDefault("")
        val t0 = System.currentTimeMillis()
        val probes = mutableListOf<DoctorProbe>()
        val dnsOk = if (host.isNotBlank()) {
            val dnsStart = System.currentTimeMillis()
            val resolved = withContext(Dispatchers.IO) {
                runCatching { java.net.InetAddress.getByName(host); true }.getOrDefault(false)
            }
            probes.add(
                DoctorProbe(
                    stage = "DNS",
                    ok = resolved,
                    latencyMs = System.currentTimeMillis() - dnsStart,
                    detail = if (resolved) "Résolution DNS OK ($host)" else "Échec DNS ($host)"
                )
            )
            resolved
        } else {
            false
        }
        val connReport = testConnection(type, sub.serverUrl, sub.username, pass, sub.macAddress)
        probes.add(
            DoctorProbe(
                stage = "AUTH",
                ok = connReport.success,
                httpCode = connReport.trace?.httpCode,
                latencyMs = connReport.trace?.latencyMs ?: (System.currentTimeMillis() - t0),
                detail = redactSensitiveCredentials(connReport.message.ifBlank { connReport.status.name })
            )
        )
        val overall = when {
            connReport.success -> "OK"
            !dnsOk -> "DNS_ERROR"
            else -> connReport.status.name
        }
        val fallback = when {
            connReport.success -> ""
            !dnsOk -> "Vérifiez la connexion réseau ou le nom de domaine."
            type == SubscriptionType.XTREAM -> "Essayez un lien M3U Plus ou vérifiez les identifiants."
            type == SubscriptionType.STALKER -> "Vérifiez l'URL /c/ et l'adresse MAC enregistrée."
            else -> "Vérifiez que l'URL renvoie bien un fichier #EXTM3U valide."
        }
        return SubscriptionDoctorReport(
            subscriptionId = sub.id,
            subscriptionName = sub.name,
            subscriptionType = sub.type,
            maskedHost = maskedUrl,
            overallStatus = overall,
            winningStrategy = if (connReport.success) type.name else "",
            dnsOk = dnsOk,
            probes = probes,
            liveCount = sub.channelsCount,
            vodCount = sub.moviesCount,
            seriesCount = sub.seriesCount,
            suggestedFallbackMode = fallback,
            redactedSummary = redactSensitiveCredentials("${sub.name} (${sub.type}): $overall • ${connReport.message}")
        )
    }

    /**
     * Operation B: Full catalog synchronization with single-pass streaming, progressive DB persistence,
     * bounded parallelism, and non-destructive staging when refreshing existing catalogs.
     */
    suspend fun syncFull(subId: Long): Result<String> {
        if (syncingSubIds.putIfAbsent(subId, true) != null) {
            return Result.failure(IllegalStateException("Synchronisation déjà en cours pour cet abonnement"))
        }
        val sub = try {
            dao.getSubscriptionById(subId)
        } catch (e: Exception) {
            syncingSubIds.remove(subId)
            throw e
        }
        if (sub == null) {
            syncingSubIds.remove(subId)
            return Result.failure(IllegalStateException("Abonnement introuvable"))
        }
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        val timeout = timeoutSecondsProvider()
        val syncStartMs = System.currentTimeMillis()

        var channelsCount = sub.channelsCount
        var moviesCount = sub.moviesCount
        var seriesCount = sub.seriesCount
        var emptyM3uPreserved = false
        val stageWarnings = java.util.Collections.synchronizedList(mutableListOf<String>())
        var stagingId = 0L

        val liveLoaded = AtomicInteger(0)
        val vodLoaded = AtomicInteger(0)
        val seriesLoaded = AtomicInteger(0)
        val liveDone = AtomicBoolean(false)
        val vodDone = AtomicBoolean(false)
        val seriesDone = AtomicBoolean(false)
        val liveErrRef = java.util.concurrent.atomic.AtomicReference("")
        val vodErrRef = java.util.concurrent.atomic.AtomicReference("")
        val seriesErrRef = java.util.concurrent.atomic.AtomicReference("")

        fun emitProgress(message: String, fraction: Float = 0f) {
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = true,
                stageMessage = message,
                progressFraction = fraction,
                channelsLoaded = liveLoaded.get(),
                moviesLoaded = vodLoaded.get(),
                seriesLoaded = seriesLoaded.get(),
                liveStageDone = liveDone.get(),
                vodStageDone = vodDone.get(),
                seriesStageDone = seriesDone.get(),
                liveError = liveErrRef.get(),
                vodError = vodErrRef.get(),
                seriesError = seriesErrRef.get(),
                elapsedMs = System.currentTimeMillis() - syncStartMs
            )
        }

        return try {
            emitProgress("Connexion au serveur...", 0.05f)

            val now = System.currentTimeMillis()
            val existingLiveCount = dao.countChannelsForSubscription(subId)
            val existingVodCount = dao.countMoviesForSubscription(subId)
            val existingSeriesCount = dao.countSeriesForSubscription(subId)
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

                    val needsStaging = existingLiveCount > 0 || existingVodCount > 0 || existingSeriesCount > 0
                    if (needsStaging) {
                        stagingId = createM3uStagingSubscription(sub)
                    }

                    // Keep only up to 12 lightweight EPG candidates during streaming instead of holding all channels in RAM.
                    val epgCandidates = ArrayList<ChannelEntity>(12)
                    val epgCandidateIds = HashSet<String>(24)
                    fun captureEpgCandidates(batch: List<ChannelEntity>) {
                        if (epgCandidates.size >= 12) return
                        for (ch in batch) {
                            if (epgCandidates.size >= 12) break
                            if ((ch.hasCatchup || ch.epgChannelId.isNotBlank()) && epgCandidateIds.add(ch.id)) {
                                // Ensure candidate ID matches final subId even when staged
                                val finalId = if (stagingId > 0L && ch.subscriptionId == stagingId) {
                                    "$subId${ch.id.removePrefix("$stagingId")}"
                                } else {
                                    ch.id
                                }
                                epgCandidates.add(ch.copy(id = finalId, subscriptionId = subId))
                            }
                        }
                    }

                    // STAGE 1: Stream Live TV first so channels appear immediately without waiting for VOD/Series/EPG.
                    var liveSucceeded = false
                    if (sub.showLive) {
                        val liveTargetId = if (existingLiveCount > 0 && stagingId > 0L) stagingId else subId
                        emitProgress("Chargement des chaînes Live TV...", 0.12f)
                        try {
                            val liveCats = xtreamClient.fetchLiveCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                            persistCategoryMap(subId, "LIVE", liveCats)
                            val (loadedLiveCount, discoveredLiveCats) = xtreamClient.fetchLiveChannelsSmartBatched(
                                subId = liveTargetId,
                                baseUrl = sub.serverUrl,
                                user = sub.username,
                                pass = pass,
                                categories = liveCats,
                                liveExtension = authRes.preferredLiveExtension,
                                timeoutSec = timeout,
                                batchSize = 600,
                                firstBatchSize = 150
                            ) { batch ->
                                dao.insertCatalogBatch(channels = batch)
                                captureEpgCandidates(batch)
                                val countNow = liveLoaded.addAndGet(batch.size)
                                emitProgress("Live TV : $countNow chaînes...", 0f)
                            }
                            if (liveTargetId != subId) {
                                if (loadedLiveCount > 0 || existingLiveCount == 0) {
                                    dao.commitStagedChannels(subId, liveTargetId)
                                    channelsCount = loadedLiveCount
                                } else {
                                    dao.deleteChannelsForSubscription(liveTargetId)
                                    channelsCount = existingLiveCount
                                    stageWarnings.add("Live: catalogue vide reçu, cache conservé")
                                }
                            } else {
                                channelsCount = loadedLiveCount
                            }
                            if (liveCats.isEmpty() && discoveredLiveCats.isNotEmpty()) {
                                persistGroupCategories(subId, "LIVE", discoveredLiveCats)
                            }
                            liveSucceeded = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                            liveErrRef.set(msg)
                            stageWarnings.add("Live: $msg")
                        } finally {
                            liveDone.set(true)
                        }
                    } else {
                        liveDone.set(true)
                    }

                    // STAGE 2: Stream enabled VOD and Series concurrently (bounded parallelism = 2) with immediate DB batch flushes.
                    emitProgress("Chargement des films & séries...", 0.45f)
                    coroutineScope {
                        val vodJob = if (sub.showMovies) async {
                            val vodTargetId = if (existingVodCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val vodCats = xtreamClient.fetchVodCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                                persistCategoryMap(subId, "VOD", vodCats)
                                val (loadedVodCount, discoveredVodCats) = xtreamClient.fetchMoviesBatched(
                                    subId = vodTargetId,
                                    baseUrl = sub.serverUrl,
                                    user = sub.username,
                                    pass = pass,
                                    categories = vodCats,
                                    timeoutSec = timeout,
                                    batchSize = 600,
                                    firstBatchSize = 100
                                ) { batch ->
                                    dao.insertCatalogBatch(movies = batch)
                                    val countNow = vodLoaded.addAndGet(batch.size)
                                    emitProgress("Live: ${liveLoaded.get()} • Films: $countNow • Séries: ${seriesLoaded.get()}", 0f)
                                }
                                if (vodTargetId != subId) {
                                    if (loadedVodCount > 0 || existingVodCount == 0) {
                                        dao.commitStagedMovies(subId, vodTargetId)
                                        moviesCount = loadedVodCount
                                    } else {
                                        dao.deleteMoviesForSubscription(vodTargetId)
                                        moviesCount = existingVodCount
                                        stageWarnings.add("Films: catalogue vide reçu, cache conservé")
                                    }
                                } else {
                                    moviesCount = loadedVodCount
                                }
                                if (vodCats.isEmpty() && discoveredVodCats.isNotEmpty()) {
                                    persistGroupCategories(subId, "VOD", discoveredVodCats)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                                vodErrRef.set(msg)
                                stageWarnings.add("Films: $msg")
                            } finally {
                                vodDone.set(true)
                            }
                        } else {
                            vodDone.set(true)
                            null
                        }

                        val seriesJob = if (sub.showSeries) async {
                            val seriesTargetId = if (existingSeriesCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val seriesCats = xtreamClient.fetchSeriesCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                                persistCategoryMap(subId, "SERIES", seriesCats)
                                val (loadedSeriesCount, discoveredSeriesCats) = xtreamClient.fetchSeriesBatched(
                                    subId = seriesTargetId,
                                    baseUrl = sub.serverUrl,
                                    user = sub.username,
                                    pass = pass,
                                    categories = seriesCats,
                                    timeoutSec = timeout,
                                    batchSize = 600,
                                    firstBatchSize = 100
                                ) { batch ->
                                    dao.insertCatalogBatch(series = batch)
                                    val countNow = seriesLoaded.addAndGet(batch.size)
                                    emitProgress("Live: ${liveLoaded.get()} • Films: ${vodLoaded.get()} • Séries: $countNow", 0f)
                                }
                                if (seriesTargetId != subId) {
                                    if (loadedSeriesCount > 0 || existingSeriesCount == 0) {
                                        dao.commitStagedSeries(subId, seriesTargetId)
                                        seriesCount = loadedSeriesCount
                                    } else {
                                        dao.deleteSeriesForSubscription(seriesTargetId)
                                        seriesCount = existingSeriesCount
                                        stageWarnings.add("Séries: catalogue vide reçu, cache conservé")
                                    }
                                } else {
                                    seriesCount = loadedSeriesCount
                                }
                                if (seriesCats.isEmpty() && discoveredSeriesCats.isNotEmpty()) {
                                    persistGroupCategories(subId, "SERIES", discoveredSeriesCats)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                                seriesErrRef.set(msg)
                                stageWarnings.add("Séries: $msg")
                            } finally {
                                seriesDone.set(true)
                            }
                        } else {
                            seriesDone.set(true)
                            null
                        }
                        listOfNotNull(vodJob, seriesJob).awaitAll()
                    }

                    // STAGE 3: Lightweight targeted EPG (<=12 channels, bounded concurrency 3, targeted row UPDATE only).
                    if (liveSucceeded && epgCandidates.isNotEmpty()) {
                        emitProgress("EPG & Replay (rapide)...", 0.90f)
                        val epgSemaphore = Semaphore(3)
                        val epgCollected = java.util.Collections.synchronizedList(mutableListOf<EpgProgramEntity>())
                        val channelEpgUpdates = java.util.Collections.synchronizedList(mutableListOf<Triple<String, String, String>>())
                        val nowSec = System.currentTimeMillis() / 1000L
                        coroutineScope {
                            epgCandidates.map { ch ->
                                async {
                                    epgSemaphore.withPermit {
                                        val programs = runCatching {
                                            xtreamClient.fetchShortEpgForChannel(
                                                subId, ch, sub.serverUrl, sub.username, pass, timeoutSec = timeout
                                            )
                                        }.getOrDefault(emptyList())
                                        if (programs.isNotEmpty()) {
                                            epgCollected.addAll(programs)
                                            val current = programs.firstOrNull { nowSec in it.startEpochSeconds..it.endEpochSeconds }
                                            val next = programs.firstOrNull { it.startEpochSeconds > nowSec }
                                            if (current != null || next != null) {
                                                channelEpgUpdates.add(
                                                    Triple(ch.id, current?.title.orEmpty(), next?.title.orEmpty())
                                                )
                                            }
                                        }
                                    }
                                }
                            }.awaitAll()
                        }
                        if (epgCollected.isNotEmpty()) {
                            dao.replaceEpgForSubscription(subId, epgCollected)
                        }
                        if (channelEpgUpdates.isNotEmpty()) {
                            dao.updateChannelsEpgSummaries(channelEpgUpdates)
                        }
                    }

                    if (stagingId > 0L) {
                        discardM3uStagingSubscription(stagingId)
                        stagingId = 0L
                    }
                }

                SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                    // Single-pass M3U streaming: inline header validation + progressive chunked Room inserts (no double GET).
                    verifiedStatus = SubscriptionStatus.UNKNOWN_EXPIRY
                    verifiedExpiryStatus = ExpiryStatus.UNKNOWN
                    verifiedExpiry = null

                    val existingTotal = existingLiveCount + existingVodCount + existingSeriesCount
                    val useStaging = existingTotal > 0
                    val parseTargetId = if (useStaging) {
                        stagingId = createM3uStagingSubscription(sub)
                        stagingId
                    } else {
                        subId
                    }

                    emitProgress("Connexion & lecture M3U/M3U8 en flux continu...", 0f)
                    val liveCats = LinkedHashSet<String>()
                    val vodCats = LinkedHashSet<String>()
                    val seriesCats = LinkedHashSet<String>()
                    val counts = m3uParser.parseFromUrlChunked(
                        subId = parseTargetId,
                        url = sub.serverUrl,
                        timeoutSec = timeout,
                        batchSize = 600,
                        firstBatchSize = 120,
                        cacheDir = context.cacheDir,
                        validateHeaderInline = true,
                        onProgress = { totalSeen ->
                            if (totalSeen > 0 && totalSeen % 600 == 0) {
                                emitProgress("Lecture M3U : $totalSeen entrées...", 0f)
                            }
                        }
                    ) { batch ->
                        liveCats.addAll(batch.liveCategories)
                        vodCats.addAll(batch.vodCategories)
                        seriesCats.addAll(batch.seriesCategories)
                        dao.insertCatalogBatch(
                            channels = batch.channels,
                            movies = batch.movies,
                            series = batch.series,
                            episodes = batch.episodes
                        )
                        val chNow = liveLoaded.addAndGet(batch.channels.size)
                        val vodNow = vodLoaded.addAndGet(batch.movies.size)
                        val serNow = seriesLoaded.addAndGet(batch.series.size)
                        emitProgress("Import M3U : ${chNow + vodNow + serNow} éléments...", 0f)
                    }
                    liveCats.addAll(counts.liveCategories)
                    vodCats.addAll(counts.vodCategories)
                    seriesCats.addAll(counts.seriesCategories)
                    val importedTotal = counts.channelsCount + counts.moviesCount + counts.seriesCount
                    if (useStaging) {
                        persistGroupCategories(stagingId, "LIVE", liveCats.toList())
                        persistGroupCategories(stagingId, "VOD", vodCats.toList())
                        persistGroupCategories(stagingId, "SERIES", seriesCats.toList())
                        if (importedTotal > 0) {
                            dao.commitStagedM3uCatalog(subId, stagingId)
                            stagingId = 0L
                            channelsCount = counts.channelsCount
                            moviesCount = counts.moviesCount
                            seriesCount = counts.seriesCount
                        } else {
                            // A valid but empty playlist must not destroy the previous valid catalog.
                            discardM3uStagingSubscription(stagingId)
                            stagingId = 0L
                            emptyM3uPreserved = true
                        }
                    } else {
                        persistGroupCategories(subId, "LIVE", liveCats.toList())
                        persistGroupCategories(subId, "VOD", vodCats.toList())
                        persistGroupCategories(subId, "SERIES", seriesCats.toList())
                        channelsCount = counts.channelsCount
                        moviesCount = counts.moviesCount
                        seriesCount = counts.seriesCount
                    }
                    liveDone.set(true)
                    vodDone.set(true)
                    seriesDone.set(true)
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
                    var currentCookies = handshake.sessionCookies.toMap()
                    var portalBaseUrl = handshake.resolvedPortalUrl.ifBlank { sub.serverUrl }

                    suspend fun <T> withStalkerTokenRetry(block: suspend (String, Map<String, String>, String) -> T): T {
                        return try {
                            block(currentToken, currentCookies, portalBaseUrl)
                        } catch (_: IptvAuthException) {
                            val refreshed = stalkerClient.handshakeAndProfile(portalBaseUrl, sub.macAddress, timeoutSec = timeout)
                            if (refreshed.ok && refreshed.token.isNotBlank()) {
                                currentToken = refreshed.token
                                currentCookies = refreshed.sessionCookies.toMap()
                                portalBaseUrl = refreshed.resolvedPortalUrl.ifBlank { portalBaseUrl }
                                block(currentToken, currentCookies, portalBaseUrl)
                            } else {
                                throw IptvAuthException(refreshed.message)
                            }
                        }
                    }

                    val needsStaging = existingLiveCount > 0 || existingVodCount > 0 || existingSeriesCount > 0
                    if (needsStaging) {
                        stagingId = createM3uStagingSubscription(sub)
                    }

                    // Fetch all Stalker categories ONCE and reuse them across Live/VOD/Series calls (no 3x duplication).
                    var preloadedLiveGenres: Map<String, String>? = null
                    var preloadedVodCats: Map<String, String>? = null
                    var preloadedSeriesCats: Map<String, String>? = null
                    runCatching {
                        val (liveGenres, vodCats, seriesCats) = withStalkerTokenRetry { tok, cookies, url ->
                            stalkerClient.fetchAllCategories(url, sub.macAddress, tok, timeoutSec = timeout, initialCookies = cookies)
                        }
                        preloadedLiveGenres = liveGenres
                        preloadedVodCats = vodCats
                        preloadedSeriesCats = seriesCats
                        persistCategoryMap(subId, "LIVE", liveGenres)
                        persistCategoryMap(subId, "VOD", vodCats)
                        persistCategoryMap(subId, "SERIES", seriesCats)
                    }

                    // Live TV first with progressive batch persistence (skipped safely when disabled).
                    if (sub.showLive) {
                        val liveTargetId = if (existingLiveCount > 0 && stagingId > 0L) stagingId else subId
                        emitProgress("Chargement chaînes Stalker...", 0.18f)
                        try {
                            val loadedLiveCount = withStalkerTokenRetry { tok, cookies, url ->
                                stalkerClient.fetchItvChannelsBatched(
                                    subId = liveTargetId,
                                    portalUrl = url,
                                    mac = sub.macAddress,
                                    token = tok,
                                    timeoutSec = timeout,
                                    preloadedGenres = preloadedLiveGenres,
                                    initialCookies = cookies,
                                    batchSize = 250
                                ) { batch ->
                                    dao.insertCatalogBatch(channels = batch)
                                    val nowCount = liveLoaded.addAndGet(batch.size)
                                    emitProgress("Live Stalker : $nowCount chaînes...", 0f)
                                }
                            }
                            if (liveTargetId != subId) {
                                if (loadedLiveCount > 0 || existingLiveCount == 0) {
                                    dao.commitStagedChannels(subId, liveTargetId)
                                    channelsCount = loadedLiveCount
                                } else {
                                    dao.deleteChannelsForSubscription(liveTargetId)
                                    channelsCount = existingLiveCount
                                    stageWarnings.add("Live: catalogue vide reçu, cache conservé")
                                }
                            } else {
                                channelsCount = loadedLiveCount
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                            liveErrRef.set(msg)
                            stageWarnings.add("Live: $msg")
                        } finally {
                            liveDone.set(true)
                        }
                    } else {
                        liveDone.set(true)
                    }

                    // VOD & Series with immediate page flushing (each section independently optional).
                    if (sub.showMovies) {
                        val vodTargetId = if (existingVodCount > 0 && stagingId > 0L) stagingId else subId
                        emitProgress("Chargement VOD Stalker...", 0.52f)
                        try {
                            val loadedVodCount = withStalkerTokenRetry { tok, cookies, url ->
                                stalkerClient.fetchVodBatched(
                                    subId = vodTargetId,
                                    portalUrl = url,
                                    mac = sub.macAddress,
                                    token = tok,
                                    timeoutSec = timeout,
                                    preloadedCategories = preloadedVodCats,
                                    initialCookies = cookies
                                ) { pageBatch ->
                                    dao.insertCatalogBatch(movies = pageBatch)
                                    val nowCount = vodLoaded.addAndGet(pageBatch.size)
                                    emitProgress("Live: ${liveLoaded.get()} • Films: $nowCount...", 0f)
                                }
                            }
                            if (vodTargetId != subId) {
                                if (loadedVodCount > 0 || existingVodCount == 0) {
                                    dao.commitStagedMovies(subId, vodTargetId)
                                    moviesCount = loadedVodCount
                                } else {
                                    dao.deleteMoviesForSubscription(vodTargetId)
                                    moviesCount = existingVodCount
                                    stageWarnings.add("Films: catalogue vide reçu, cache conservé")
                                }
                            } else {
                                moviesCount = loadedVodCount
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                            vodErrRef.set(msg)
                            stageWarnings.add("Films: $msg")
                        } finally {
                            vodDone.set(true)
                        }
                    } else {
                        vodDone.set(true)
                    }

                    if (sub.showSeries) {
                        val seriesTargetId = if (existingSeriesCount > 0 && stagingId > 0L) stagingId else subId
                        emitProgress("Chargement Séries Stalker...", 0.78f)
                        try {
                            val loadedSeriesCount = withStalkerTokenRetry { tok, cookies, url ->
                                stalkerClient.fetchSeriesBatched(
                                    subId = seriesTargetId,
                                    portalUrl = url,
                                    mac = sub.macAddress,
                                    token = tok,
                                    timeoutSec = timeout,
                                    preloadedCategories = preloadedSeriesCats,
                                    initialCookies = cookies
                                ) { pageBatch ->
                                    dao.insertCatalogBatch(series = pageBatch)
                                    val nowCount = seriesLoaded.addAndGet(pageBatch.size)
                                    emitProgress("Live: ${liveLoaded.get()} • Films: ${vodLoaded.get()} • Séries: $nowCount", 0f)
                                }
                            }
                            if (seriesTargetId != subId) {
                                if (loadedSeriesCount > 0 || existingSeriesCount == 0) {
                                    dao.commitStagedSeries(subId, seriesTargetId)
                                    seriesCount = loadedSeriesCount
                                } else {
                                    dao.deleteSeriesForSubscription(seriesTargetId)
                                    seriesCount = existingSeriesCount
                                    stageWarnings.add("Séries: catalogue vide reçu, cache conservé")
                                }
                            } else {
                                seriesCount = loadedSeriesCount
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                            seriesErrRef.set(msg)
                            stageWarnings.add("Séries: $msg")
                        } finally {
                            seriesDone.set(true)
                        }
                    } else {
                        seriesDone.set(true)
                    }

                    if (stagingId > 0L) {
                        discardM3uStagingSubscription(stagingId)
                        stagingId = 0L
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
            val latestSub = dao.getSubscriptionById(subId)
            if (latestSub != null) {
                val shouldAutoActivate = !latestSub.isActive &&
                    latestSub.status != SubscriptionStatus.DISABLED.name &&
                    (channelsCount > 0 || moviesCount > 0 || seriesCount > 0)
                dao.updateSubscription(
                    latestSub.copy(
                        isActive = if (shouldAutoActivate) true else latestSub.isActive,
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
            }
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = false,
                stageMessage = when {
                    hasPartialWarning -> "Chargement partiel"
                    isEmptyCatalog -> "Catalogue vide"
                    else -> "Synchronisation complète"
                },
                progressFraction = 1f,
                channelsLoaded = channelsCount,
                moviesLoaded = moviesCount,
                seriesLoaded = seriesCount,
                liveStageDone = true,
                vodStageDone = true,
                seriesStageDone = true,
                liveError = liveErrRef.get(),
                vodError = vodErrRef.get(),
                seriesError = seriesErrRef.get(),
                elapsedMs = finishTime - syncStartMs
            )
            val summary = "$channelsCount chaînes • $moviesCount films • $seriesCount séries"
            if (hasPartialWarning && channelsCount == 0 && moviesCount == 0 && seriesCount == 0) {
                log("ERROR", "SubscriptionSync", "Failed ${sub.name}: $finalError")
                Result.failure(IllegalStateException(finalError))
            } else {
                log("INFO", "SubscriptionSync", "Synced ${sub.name}: $summary (${finishTime - syncStartMs}ms)")
                Result.success(
                    when {
                        hasPartialWarning -> "$summary (partiel)"
                        isEmptyCatalog -> "$summary (catalogue vide)"
                        else -> summary
                    }
                )
            }
        } catch (e: CancellationException) {
            if (stagingId > 0L) discardM3uStagingSubscription(stagingId)
            _syncProgress.value = SyncProgress()
            throw e
        } catch (e: Exception) {
            if (stagingId > 0L) discardM3uStagingSubscription(stagingId)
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
        } finally {
            syncingSubIds.remove(subId)
        }
    }

    /**
     * Refreshes ONLY Movies (VOD) and Series for the given subscription without re-downloading
     * Live TV channels, keeping Live TV intact and fast while recovering VOD/Series errors independently.
     */
    suspend fun syncMoviesAndSeriesOnly(subId: Long): Result<String> {
        if (syncingSubIds.putIfAbsent(subId, true) != null) {
            return Result.success("Synchronisation déjà en cours")
        }
        val sub = dao.getSubscriptionById(subId) ?: run {
            syncingSubIds.remove(subId)
            return Result.failure(IllegalStateException("Abonnement introuvable"))
        }
        val type = SubscriptionType.fromStringOrNull(sub.type) ?: SubscriptionType.M3U
        if (type == SubscriptionType.M3U || type == SubscriptionType.M3U8) {
            syncingSubIds.remove(subId)
            return syncFull(subId)
        }
        val pass = CredentialVault.decrypt(sub.encryptedPassword)
        val timeout = timeoutSecondsProvider()
        val syncStartMs = System.currentTimeMillis()
        var stagingId = 0L
        var moviesCount = sub.moviesCount
        var seriesCount = sub.seriesCount
        val vodLoaded = AtomicInteger(0)
        val seriesLoaded = AtomicInteger(0)
        val vodDone = AtomicBoolean(false)
        val seriesDone = AtomicBoolean(false)
        val vodErrRef = java.util.concurrent.atomic.AtomicReference("")
        val seriesErrRef = java.util.concurrent.atomic.AtomicReference("")

        fun emitVodProgress(msg: String) {
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = true,
                stageMessage = msg,
                progressFraction = if (vodDone.get() && seriesDone.get()) 1f else 0.5f,
                channelsLoaded = sub.channelsCount,
                moviesLoaded = vodLoaded.get(),
                seriesLoaded = seriesLoaded.get(),
                liveStageDone = true,
                vodStageDone = vodDone.get(),
                seriesStageDone = seriesDone.get(),
                vodError = vodErrRef.get(),
                seriesError = seriesErrRef.get(),
                elapsedMs = System.currentTimeMillis() - syncStartMs
            )
        }

        return try {
            val existingVodCount = dao.countMoviesForSubscription(subId)
            val existingSeriesCount = dao.countSeriesForSubscription(subId)
            if (existingVodCount > 0 || existingSeriesCount > 0) {
                stagingId = createM3uStagingSubscription(sub)
            }
            emitVodProgress("Actualisation Films & Séries...")
            when (type) {
                SubscriptionType.XTREAM -> {
                    coroutineScope {
                        val vodJob = if (sub.showMovies) async {
                            val targetId = if (existingVodCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val vodCats = xtreamClient.fetchVodCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                                persistCategoryMap(subId, "VOD", vodCats)
                                val (count, discovered) = xtreamClient.fetchMoviesBatched(
                                    subId = targetId,
                                    baseUrl = sub.serverUrl,
                                    user = sub.username,
                                    pass = pass,
                                    categories = vodCats,
                                    timeoutSec = timeout,
                                    batchSize = 600,
                                    firstBatchSize = 100
                                ) { batch ->
                                    dao.insertCatalogBatch(movies = batch)
                                    val now = vodLoaded.addAndGet(batch.size)
                                    emitVodProgress("Films: $now • Séries: ${seriesLoaded.get()}")
                                }
                                if (targetId != subId) {
                                    if (count > 0 || existingVodCount == 0) {
                                        dao.commitStagedMovies(subId, targetId)
                                        moviesCount = count
                                    } else {
                                        dao.deleteMoviesForSubscription(targetId)
                                        moviesCount = existingVodCount
                                    }
                                } else {
                                    moviesCount = count
                                }
                                if (vodCats.isEmpty() && discovered.isNotEmpty()) persistGroupCategories(subId, "VOD", discovered)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                vodErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                vodDone.set(true)
                            }
                        } else {
                            vodDone.set(true)
                            null
                        }
                        val seriesJob = if (sub.showSeries) async {
                            val targetId = if (existingSeriesCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val seriesCats = xtreamClient.fetchSeriesCategories(sub.serverUrl, sub.username, pass, timeoutSec = timeout)
                                persistCategoryMap(subId, "SERIES", seriesCats)
                                val (count, discovered) = xtreamClient.fetchSeriesBatched(
                                    subId = targetId,
                                    baseUrl = sub.serverUrl,
                                    user = sub.username,
                                    pass = pass,
                                    categories = seriesCats,
                                    timeoutSec = timeout,
                                    batchSize = 600,
                                    firstBatchSize = 100
                                ) { batch ->
                                    dao.insertCatalogBatch(series = batch)
                                    val now = seriesLoaded.addAndGet(batch.size)
                                    emitVodProgress("Films: ${vodLoaded.get()} • Séries: $now")
                                }
                                if (targetId != subId) {
                                    if (count > 0 || existingSeriesCount == 0) {
                                        dao.commitStagedSeries(subId, targetId)
                                        seriesCount = count
                                    } else {
                                        dao.deleteSeriesForSubscription(targetId)
                                        seriesCount = existingSeriesCount
                                    }
                                } else {
                                    seriesCount = count
                                }
                                if (seriesCats.isEmpty() && discovered.isNotEmpty()) persistGroupCategories(subId, "SERIES", discovered)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                seriesErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                seriesDone.set(true)
                            }
                        } else {
                            seriesDone.set(true)
                            null
                        }
                        listOfNotNull(vodJob, seriesJob).awaitAll()
                    }
                }
                SubscriptionType.STALKER -> {
                    val handshake = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                    if (!handshake.ok || handshake.token.isBlank()) {
                        val msg = redactSensitiveCredentials(handshake.message)
                        if (sub.showMovies) vodErrRef.set(msg)
                        if (sub.showSeries) seriesErrRef.set(msg)
                        vodDone.set(true)
                        seriesDone.set(true)
                    } else {
                        var currentToken = handshake.token
                        var currentCookies = handshake.sessionCookies.toMap()
                        var portalBase = handshake.resolvedPortalUrl.ifBlank { sub.serverUrl }
                        suspend fun <T> withStalkerRetry(block: suspend (String, Map<String, String>, String) -> T): T {
                            return try {
                                block(currentToken, currentCookies, portalBase)
                            } catch (_: IptvAuthException) {
                                val refreshed = stalkerClient.handshakeAndProfile(portalBase, sub.macAddress, timeoutSec = timeout)
                                if (refreshed.ok && refreshed.token.isNotBlank()) {
                                    currentToken = refreshed.token
                                    currentCookies = refreshed.sessionCookies.toMap()
                                    portalBase = refreshed.resolvedPortalUrl.ifBlank { portalBase }
                                    block(currentToken, currentCookies, portalBase)
                                } else {
                                    throw IptvAuthException(refreshed.message)
                                }
                            }
                        }
                        var preloadedVodCats: Map<String, String>? = null
                        var preloadedSeriesCats: Map<String, String>? = null
                        runCatching {
                            val (_, vodCats, seriesCats) = withStalkerRetry { tok, cookies, url ->
                                stalkerClient.fetchAllCategories(url, sub.macAddress, tok, timeoutSec = timeout, initialCookies = cookies)
                            }
                            preloadedVodCats = vodCats
                            preloadedSeriesCats = seriesCats
                            persistCategoryMap(subId, "VOD", vodCats)
                            persistCategoryMap(subId, "SERIES", seriesCats)
                        }
                        if (sub.showMovies) {
                            val vodTargetId = if (existingVodCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val count = withStalkerRetry { tok, cookies, url ->
                                    stalkerClient.fetchVodBatched(
                                        subId = vodTargetId,
                                        portalUrl = url,
                                        mac = sub.macAddress,
                                        token = tok,
                                        timeoutSec = timeout,
                                        preloadedCategories = preloadedVodCats,
                                        initialCookies = cookies
                                    ) { batch ->
                                        dao.insertCatalogBatch(movies = batch)
                                        emitVodProgress("Films: ${vodLoaded.addAndGet(batch.size)}...")
                                    }
                                }
                                if (vodTargetId != subId) {
                                    if (count > 0 || existingVodCount == 0) {
                                        dao.commitStagedMovies(subId, vodTargetId)
                                        moviesCount = count
                                    } else {
                                        dao.deleteMoviesForSubscription(vodTargetId)
                                        moviesCount = existingVodCount
                                    }
                                } else {
                                    moviesCount = count
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                vodErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                vodDone.set(true)
                            }
                        } else {
                            vodDone.set(true)
                        }
                        if (sub.showSeries) {
                            val seriesTargetId = if (existingSeriesCount > 0 && stagingId > 0L) stagingId else subId
                            try {
                                val count = withStalkerRetry { tok, cookies, url ->
                                    stalkerClient.fetchSeriesBatched(
                                        subId = seriesTargetId,
                                        portalUrl = url,
                                        mac = sub.macAddress,
                                        token = tok,
                                        timeoutSec = timeout,
                                        preloadedCategories = preloadedSeriesCats,
                                        initialCookies = cookies
                                    ) { batch ->
                                        dao.insertCatalogBatch(series = batch)
                                        emitVodProgress("Films: ${vodLoaded.get()} • Séries: ${seriesLoaded.addAndGet(batch.size)}")
                                    }
                                }
                                if (seriesTargetId != subId) {
                                    if (count > 0 || existingSeriesCount == 0) {
                                        dao.commitStagedSeries(subId, seriesTargetId)
                                        seriesCount = count
                                    } else {
                                        dao.deleteSeriesForSubscription(seriesTargetId)
                                        seriesCount = existingSeriesCount
                                    }
                                } else {
                                    seriesCount = count
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                seriesErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                seriesDone.set(true)
                            }
                        } else {
                            seriesDone.set(true)
                        }
                    }
                }
                SubscriptionType.M3U, SubscriptionType.M3U8 -> Unit
            }
            if (stagingId > 0L) {
                discardM3uStagingSubscription(stagingId)
                stagingId = 0L
            }
            val nowMs = System.currentTimeMillis()
            val vodErr = vodErrRef.get()
            val seriesErr = seriesErrRef.get()
            val combinedErr = listOfNotNull(
                vodErr.takeIf { it.isNotBlank() }?.let { "Films: $it" },
                seriesErr.takeIf { it.isNotBlank() }?.let { "Séries: $it" }
            ).joinToString(" • ")
            val allRequestedFailed = (sub.showMovies || sub.showSeries) &&
                (!sub.showMovies || vodErr.isNotBlank()) &&
                (!sub.showSeries || seriesErr.isNotBlank())
            val latestSub = dao.getSubscriptionById(subId)
            if (latestSub != null) {
                dao.updateSubscription(
                    latestSub.copy(
                        moviesCount = moviesCount,
                        seriesCount = seriesCount,
                        lastSyncAt = nowMs,
                        lastError = combinedErr
                    )
                )
            }
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = false,
                stageMessage = when {
                    allRequestedFailed -> "Échec Films & Séries"
                    combinedErr.isNotBlank() -> "Actualisation partielle"
                    else -> "Films & Séries prêts"
                },
                progressFraction = 1f,
                channelsLoaded = latestSub?.channelsCount ?: sub.channelsCount,
                moviesLoaded = moviesCount,
                seriesLoaded = seriesCount,
                liveStageDone = true,
                vodStageDone = true,
                seriesStageDone = true,
                vodError = vodErr,
                seriesError = seriesErr,
                elapsedMs = nowMs - syncStartMs
            )
            if (allRequestedFailed) {
                Result.failure(IllegalStateException(combinedErr))
            } else {
                val suffix = if (combinedErr.isNotBlank()) " (partiel)" else ""
                Result.success("$moviesCount films • $seriesCount séries$suffix")
            }
        } catch (e: CancellationException) {
            if (stagingId > 0L) discardM3uStagingSubscription(stagingId)
            _syncProgress.value = SyncProgress()
            throw e
        } catch (e: Exception) {
            if (stagingId > 0L) discardM3uStagingSubscription(stagingId)
            Result.failure(e)
        } finally {
            syncingSubIds.remove(subId)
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
                            portalUrl = res.resolvedPortalUrl.ifBlank { sub.serverUrl },
                            mac = sub.macAddress,
                            token = res.token,
                            timeoutSec = timeout,
                            initialCookies = res.sessionCookies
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

    suspend fun updateSubscriptionSections(
        subId: Long,
        showLive: Boolean,
        showMovies: Boolean,
        showSeries: Boolean
    ) {
        // Strictly updates visibility flags without deleting any cached channels, movies, series, or episodes.
        dao.updateSubscriptionSections(subId, showLive, showMovies, showSeries)
        log("INFO", "SubscriptionSections", "Updated sections for #$subId: live=$showLive, movies=$showMovies, series=$showSeries")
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

