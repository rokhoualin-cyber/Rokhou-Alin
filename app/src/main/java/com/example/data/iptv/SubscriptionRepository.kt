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

        // A confirmed auth rejection while editing must not overwrite a working source.
        // Keep its URL/credentials/cache intact so the next sync can still use the last-good setup.
        val preserveExistingSource = existing != null && explicitlyRejected
        val entity = SubscriptionEntity(
            id = targetId,
            name = name.trim().ifBlank { existing?.name ?: "Abonnement ${type.name}" },
            type = if (preserveExistingSource) existing!!.type else type.name,
            serverUrl = if (preserveExistingSource) existing!!.serverUrl else trimmedUrl,
            username = if (preserveExistingSource) existing!!.username else trimmedUser,
            encryptedPassword = if (preserveExistingSource) existing!!.encryptedPassword else encryptedPass,
            macAddress = if (preserveExistingSource) existing!!.macAddress else normalizedMac,
            extraParamsJson = if (preserveExistingSource) existing!!.extraParamsJson else extraParams.trim(),
            isActive = nextIsActive,
            isDefault = nextIsDefault,
            status = if (preserveExistingSource) existing!!.status else test.status.name,
            expiryStatus = if (preserveExistingSource) existing!!.expiryStatus else test.expiryStatus.name,
            expiryEpochSeconds = if (preserveExistingSource) existing!!.expiryEpochSeconds else test.expiryEpochSeconds,
            createdAt = existing?.createdAt ?: now,
            lastValidatedAt = if (preserveExistingSource) existing!!.lastValidatedAt else now,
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
                    val liveTargetId = if (existingLiveCount > 0 && stagingId > 0L) stagingId else subId
                    var liveSucceeded = false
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
                            } else {
                                dao.deleteChannelsForSubscription(liveTargetId)
                            }
                        }
                        if (liveCats.isEmpty() && discoveredLiveCats.isNotEmpty()) {
                            persistGroupCategories(subId, "LIVE", discoveredLiveCats)
                        }
                        channelsCount = loadedLiveCount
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

                    // STAGE 2: Process VOD then Series sequentially to reduce peak memory, CPU and Room write contention.
                    emitProgress("Chargement des films & séries...", 0.45f)
                    coroutineScope {
                        val vodJob = async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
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
                                    } else {
                                        dao.deleteMoviesForSubscription(vodTargetId)
                                    }
                                }
                                if (vodCats.isEmpty() && discoveredVodCats.isNotEmpty()) {
                                    persistGroupCategories(subId, "VOD", discoveredVodCats)
                                }
                                moviesCount = loadedVodCount
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                                vodErrRef.set(msg)
                                stageWarnings.add("Films: $msg")
                            } finally {
                                vodDone.set(true)
                            }
                        }

                        val seriesJob = async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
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
                                    } else {
                                        dao.deleteSeriesForSubscription(seriesTargetId)
                                    }
                                }
                                if (seriesCats.isEmpty() && discoveredSeriesCats.isNotEmpty()) {
                                    persistGroupCategories(subId, "SERIES", discoveredSeriesCats)
                                }
                                seriesCount = loadedSeriesCount
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                                seriesErrRef.set(msg)
                                stageWarnings.add("Séries: $msg")
                            } finally {
                                seriesDone.set(true)
                            }
                        }
                        vodJob.start()
                        vodJob.await()
                        seriesJob.start()
                        seriesJob.await()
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

                    // Live TV first with progressive batch persistence.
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
                            } else {
                                dao.deleteChannelsForSubscription(liveTargetId)
                            }
                        }
                        channelsCount = loadedLiveCount
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                        liveErrRef.set(msg)
                        stageWarnings.add("Live: $msg")
                    } finally {
                        liveDone.set(true)
                    }

                    // VOD & Series with immediate page flushing.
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
                            } else {
                                dao.deleteMoviesForSubscription(vodTargetId)
                            }
                        }
                        moviesCount = loadedVodCount
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                        vodErrRef.set(msg)
                        stageWarnings.add("Films: $msg")
                    } finally {
                        vodDone.set(true)
                    }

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
                            } else {
                                dao.deleteSeriesForSubscription(seriesTargetId)
                            }
                        }
                        seriesCount = loadedSeriesCount
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = redactSensitiveCredentials(classifyIptvNetworkError(e).second)
                        seriesErrRef.set(msg)
                        stageWarnings.add("Séries: $msg")
                    } finally {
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
            val shouldAutoActivate = !sub.isActive &&
                sub.status != SubscriptionStatus.DISABLED.name &&
                (channelsCount > 0 || moviesCount > 0 || seriesCount > 0)
            dao.updateSubscription(
                sub.copy(
                    isActive = if (shouldAutoActivate) true else sub.isActive,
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
                        val vodJob = async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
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
                                    if (count > 0 || existingVodCount == 0) dao.commitStagedMovies(subId, targetId)
                                    else dao.deleteMoviesForSubscription(targetId)
                                }
                                if (vodCats.isEmpty() && discovered.isNotEmpty()) persistGroupCategories(subId, "VOD", discovered)
                                moviesCount = count
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                vodErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                vodDone.set(true)
                            }
                        }
                        val seriesJob = async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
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
                                    if (count > 0 || existingSeriesCount == 0) dao.commitStagedSeries(subId, targetId)
                                    else dao.deleteSeriesForSubscription(targetId)
                                }
                                if (seriesCats.isEmpty() && discovered.isNotEmpty()) persistGroupCategories(subId, "SERIES", discovered)
                                seriesCount = count
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                seriesErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                            } finally {
                                seriesDone.set(true)
                            }
                        }
                        // Do not overlap two large Xtream catalog responses or their Room batches.
                        // Sequential execution caps peak memory on Android TV devices.
                        vodJob.start()
                        vodJob.await()
                        seriesJob.start()
                        seriesJob.await()
                    }
                }
                SubscriptionType.STALKER -> {
                    val handshake = stalkerClient.handshakeAndProfile(sub.serverUrl, sub.macAddress, timeoutSec = timeout)
                    if (!handshake.ok || handshake.token.isBlank()) {
                        val msg = redactSensitiveCredentials(handshake.message)
                        vodErrRef.set(msg)
                        seriesErrRef.set(msg)
                        vodDone.set(true)
                        seriesDone.set(true)
                    } else {
                        val portalBase = handshake.resolvedPortalUrl.ifBlank { sub.serverUrl }
                        val cookies = handshake.sessionCookies
                        val vodTargetId = if (existingVodCount > 0 && stagingId > 0L) stagingId else subId
                        try {
                            val count = stalkerClient.fetchVodBatched(
                                subId = vodTargetId,
                                portalUrl = portalBase,
                                mac = sub.macAddress,
                                token = handshake.token,
                                timeoutSec = timeout,
                                initialCookies = cookies
                            ) { batch ->
                                dao.insertCatalogBatch(movies = batch)
                                emitVodProgress("Films: ${vodLoaded.addAndGet(batch.size)}...")
                            }
                            if (vodTargetId != subId) {
                                if (count > 0 || existingVodCount == 0) dao.commitStagedMovies(subId, vodTargetId)
                                else dao.deleteMoviesForSubscription(vodTargetId)
                            }
                            moviesCount = count
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            vodErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                        } finally {
                            vodDone.set(true)
                        }
                        val seriesTargetId = if (existingSeriesCount > 0 && stagingId > 0L) stagingId else subId
                        try {
                            val count = stalkerClient.fetchSeriesBatched(
                                subId = seriesTargetId,
                                portalUrl = portalBase,
                                mac = sub.macAddress,
                                token = handshake.token,
                                timeoutSec = timeout,
                                initialCookies = cookies
                            ) { batch ->
                                dao.insertCatalogBatch(series = batch)
                                emitVodProgress("Films: ${vodLoaded.get()} • Séries: ${seriesLoaded.addAndGet(batch.size)}")
                            }
                            if (seriesTargetId != subId) {
                                if (count > 0 || existingSeriesCount == 0) dao.commitStagedSeries(subId, seriesTargetId)
                                else dao.deleteSeriesForSubscription(seriesTargetId)
                            }
                            seriesCount = count
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            seriesErrRef.set(redactSensitiveCredentials(classifyIptvNetworkError(e).second))
                        } finally {
                            seriesDone.set(true)
                        }
                    }
                }
                else -> {}
            }
            if (stagingId > 0L) {
                discardM3uStagingSubscription(stagingId)
                stagingId = 0L
            }
            val nowMs = System.currentTimeMillis()
            dao.updateSubscription(
                sub.copy(
                    moviesCount = moviesCount,
                    seriesCount = seriesCount,
                    lastSyncAt = nowMs,
                    lastError = listOfNotNull(
                        vodErrRef.get().takeIf { it.isNotBlank() }?.let { "Films: $it" },
                        seriesErrRef.get().takeIf { it.isNotBlank() }?.let { "Séries: $it" }
                    ).joinToString(" • ")
                )
            )
            _syncProgress.value = SyncProgress(
                subscriptionId = subId,
                isSyncing = false,
                stageMessage = if (vodErrRef.get().isBlank() && seriesErrRef.get().isBlank()) "Films & Séries prêts" else "Actualisation partielle",
                progressFraction = 1f,
                channelsLoaded = sub.channelsCount,
                moviesLoaded = moviesCount,
                seriesLoaded = seriesCount,
                liveStageDone = true,
                vodStageDone = true,
                seriesStageDone = true,
                vodError = vodErrRef.get(),
                seriesError = seriesErrRef.get(),
                elapsedMs = nowMs - syncStartMs
            )
            Result.success("$moviesCount films • $seriesCount séries")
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

