package com.example.ui.viewmodel

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.RokhouApplication
import com.example.data.iptv.ConnectionTestReport
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.SmartIptvEngine
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.redactSensitiveCredentials
import com.example.data.local.AppNotificationEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.LicenseRecordEntity
import com.example.data.local.RadioStationEntity
import com.example.data.local.RokhouDao
import com.example.data.local.SeriesEntity
import com.example.data.local.StremioAddonEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.InterfaceMode
import com.example.data.prefs.PlayerEnginePref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoQualityPref
import com.example.data.services.AdminDashboardSnapshot
import com.example.data.services.AdminRepository
import com.example.data.services.BackupManager
import com.example.data.services.CommercialOffer
import com.example.data.services.CreatedRelaySession
import com.example.data.services.DailyWorldService
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.InternetQrSessionState
import com.example.data.services.OpenPublicPlaylistPreset
import com.example.data.services.OpenWorldStream
import com.example.data.services.PendingInternetQrTransfer
import com.example.data.services.PodcastEpisode
import com.example.data.services.PodcastRssService
import com.example.data.services.QrPhoneSender
import com.example.data.services.QrSessionState
import com.example.data.services.QrTransferPayload
import com.example.data.services.QrTransferServer
import com.example.data.services.QuranReciter
import com.example.data.services.QuranService
import com.example.data.services.QuranVerse
import com.example.data.services.RadioDirectoryService
import com.example.data.services.RamadanNotificationHelper
import com.example.data.services.RelayPollOutcome
import com.example.data.services.SportLeagueSpec
import com.example.data.services.SportMatchEvent
import com.example.data.services.SportsScheduleService
import com.example.data.services.StoreAndLicenseRepository
import com.example.data.services.StreamingPlatformEntry
import com.example.data.services.StremioMetaItem
import com.example.data.services.StremioStreamOption
import com.example.data.services.UpdateCheckResult
import com.example.data.services.UpdateManager
import com.example.data.services.WorldNewsItem
import com.example.data.services.WorldStremioService
import com.example.i18n.AppLanguage
import com.example.player.PlaybackRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DiagnosticsReport(
    val isOnline: Boolean = false,
    val transportLabel: String = "",
    val cacheSizeKb: Long = 0L,
    val memoryUsedMb: Long = 0L,
    val memoryMaxMb: Long = 0L,
    val httpLatencyMs: Long? = null,
    val httpProbeStatus: String = "Non testé"
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    private val dao: RokhouDao,
    private val prefsRepo: UserPreferencesRepository,
    private val subRepo: SubscriptionRepository,
    private val backupManager: BackupManager,
    private val storeRepo: StoreAndLicenseRepository,
    private val adminRepo: AdminRepository,
    private val updateManager: UpdateManager,
    private val worldStremioService: WorldStremioService = WorldStremioService(),
    private val radioDirectoryService: RadioDirectoryService = RadioDirectoryService(),
    private val quranService: QuranService = QuranService(),
    private val internetQrRelayClient: InternetQrRelayClient = InternetQrRelayClient(),
    private val dailyWorldService: DailyWorldService = DailyWorldService(),
    private val podcastRssService: PodcastRssService = PodcastRssService(),
    private val sportsScheduleService: SportsScheduleService = SportsScheduleService()
) : ViewModel() {

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    private val _parentalUnlocked = MutableStateFlow(false)
    val parentalUnlocked: StateFlow<Boolean> = _parentalUnlocked.asStateFlow()

    private val includeAdultFlow = combine(settings, _parentalUnlocked) { s, unlocked ->
        !s.blockAdultContent || unlocked
    }

    val subscriptions: StateFlow<List<SubscriptionEntity>> = dao.observeSubscriptions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val channels: StateFlow<List<ChannelEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveChannels(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val movies: StateFlow<List<VodEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveMovies(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val series: StateFlow<List<SeriesEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveSeries(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("LIVE")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vodCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("VOD")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val seriesCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("SERIES")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val replayPrograms: StateFlow<List<EpgProgramEntity>> = dao.observeReplayPrograms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val epgPrograms: StateFlow<List<EpgProgramEntity>> = dao.observeAllActiveEpg()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favorites: StateFlow<List<FavoriteEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val history: StateFlow<List<HistoryEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val licenses: StateFlow<List<LicenseRecordEntity>> = dao.observeLicenses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val diagnosticLogs: StateFlow<List<DiagnosticLogEntity>> = dao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotificationEntity>> = dao.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncProgress: StateFlow<SyncProgress> = subRepo.syncProgress

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    private val _selectedSeries = MutableStateFlow<SeriesEntity?>(null)
    val selectedSeries: StateFlow<SeriesEntity?> = _selectedSeries.asStateFlow()

    private val _selectedSeriesEpisodes = MutableStateFlow<List<EpisodeEntity>>(emptyList())
    val selectedSeriesEpisodes: StateFlow<List<EpisodeEntity>> = _selectedSeriesEpisodes.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _updateResult = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.NotConfigured)
    val updateResult: StateFlow<UpdateCheckResult> = _updateResult.asStateFlow()

    private val _adminSnapshot = MutableStateFlow<AdminDashboardSnapshot?>(null)
    val adminSnapshot: StateFlow<AdminDashboardSnapshot?> = _adminSnapshot.asStateFlow()

    private val _diagnostics = MutableStateFlow(DiagnosticsReport())
    val diagnostics: StateFlow<DiagnosticsReport> = _diagnostics.asStateFlow()

    val radioStations: StateFlow<List<RadioStationEntity>> = dao.observeRadioStations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _radioLoading = MutableStateFlow(false)
    val radioLoading: StateFlow<Boolean> = _radioLoading.asStateFlow()

    private val _radioError = MutableStateFlow<String?>(null)
    val radioError: StateFlow<String?> = _radioError.asStateFlow()

    val stremioAddons: StateFlow<List<StremioAddonEntity>> = dao.observeStremioAddons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _stremioCatalogItems = MutableStateFlow<List<StremioMetaItem>>(emptyList())
    val stremioCatalogItems: StateFlow<List<StremioMetaItem>> = _stremioCatalogItems.asStateFlow()

    private val _stremioStreams = MutableStateFlow<List<StremioStreamOption>>(emptyList())
    val stremioStreams: StateFlow<List<StremioStreamOption>> = _stremioStreams.asStateFlow()

    private val _stremioLoading = MutableStateFlow(false)
    val stremioLoading: StateFlow<Boolean> = _stremioLoading.asStateFlow()

    private val _stremioError = MutableStateFlow<String?>(null)
    val stremioError: StateFlow<String?> = _stremioError.asStateFlow()

    private val _quranVerses = MutableStateFlow<List<QuranVerse>>(emptyList())
    val quranVerses: StateFlow<List<QuranVerse>> = _quranVerses.asStateFlow()

    private val _quranLoading = MutableStateFlow(false)
    val quranLoading: StateFlow<Boolean> = _quranLoading.asStateFlow()

    private val _quranError = MutableStateFlow<String?>(null)
    val quranError: StateFlow<String?> = _quranError.asStateFlow()

    private val _worldNews = MutableStateFlow<List<WorldNewsItem>>(emptyList())
    val worldNews: StateFlow<List<WorldNewsItem>> = _worldNews.asStateFlow()

    private val _worldNewsLoading = MutableStateFlow(false)
    val worldNewsLoading: StateFlow<Boolean> = _worldNewsLoading.asStateFlow()

    private val _worldNewsError = MutableStateFlow<String?>(null)
    val worldNewsError: StateFlow<String?> = _worldNewsError.asStateFlow()

    private val _podcastEpisodes = MutableStateFlow<List<PodcastEpisode>>(emptyList())
    val podcastEpisodes: StateFlow<List<PodcastEpisode>> = _podcastEpisodes.asStateFlow()

    private val _podcastError = MutableStateFlow<String?>(null)
    val podcastError: StateFlow<String?> = _podcastError.asStateFlow()

    private val _sportMatches = MutableStateFlow<List<SportMatchEvent>>(emptyList())
    val sportMatches: StateFlow<List<SportMatchEvent>> = _sportMatches.asStateFlow()

    private val _sportMatchesLoading = MutableStateFlow(false)
    val sportMatchesLoading: StateFlow<Boolean> = _sportMatchesLoading.asStateFlow()

    private val _sportMatchesError = MutableStateFlow<String?>(null)
    val sportMatchesError: StateFlow<String?> = _sportMatchesError.asStateFlow()

    private val _openWorldStreams = MutableStateFlow<List<OpenWorldStream>>(emptyList())
    val openWorldStreams: StateFlow<List<OpenWorldStream>> = _openWorldStreams.asStateFlow()

    private val _openWorldLoading = MutableStateFlow(false)
    val openWorldLoading: StateFlow<Boolean> = _openWorldLoading.asStateFlow()

    private val _openWorldError = MutableStateFlow<String?>(null)
    val openWorldError: StateFlow<String?> = _openWorldError.asStateFlow()

    val supportedSportLeagues: List<SportLeagueSpec>
        get() = sportsScheduleService.supportedLeagues

    val openPublicPlaylists: List<OpenPublicPlaylistPreset>
        get() = worldStremioService.openPublicPlaylists

    // One orchestration entry point for subscription diagnostics and catalog sync.
    private val smartIptvEngine = SmartIptvEngine(subRepo)

    private val activeSyncJobs = ConcurrentHashMap<Long, Job>()

    private fun launchSyncJob(
        subId: Long,
        activateIfNewAndSuccess: Boolean = false,
        onComplete: ((Result<String>) -> Unit)? = null
    ) {
        val existing = activeSyncJobs[subId]
        if (existing?.isActive == true) {
            _statusBanner.value = "Synchronisation déjà en cours pour cet abonnement."
            return
        }
        val job = viewModelScope.launch {
            try {
                val res = smartIptvEngine.synchronize(subId)
                if (activateIfNewAndSuccess && res.isSuccess) {
                    subRepo.activateAndSetDefaultPreservingOthers(subId)
                }
                onComplete?.invoke(res)
            } finally {
                activeSyncJobs.remove(subId)
            }
        }
        activeSyncJobs[subId] = job
    }

    private val qrServer = QrTransferServer(viewModelScope) { payload ->
        val dup = subRepo.findDuplicateSubscription(
            type = payload.type,
            serverUrl = payload.serverUrl,
            username = payload.username,
            macAddress = payload.macAddress
        )
        val id = subRepo.saveSubscription(
            existingId = dup?.id ?: 0L,
            name = payload.name,
            type = payload.type,
            serverUrl = payload.serverUrl,
            username = payload.username,
            password = payload.password,
            macAddress = payload.macAddress,
            verifyBeforeSave = false
        )
        dao.insertNotification(
            AppNotificationEntity(
                title = "Abonnement reçu par QR",
                body = if (dup != null) "${payload.name} (${payload.type.name}) mis à jour sur la TV." else "${payload.name} (${payload.type.name}) ajouté à la TV.",
                category = "SYNC"
            )
        )
        launchSyncJob(subId = id, activateIfNewAndSuccess = (dup == null)) { res ->
            _statusBanner.value = res.fold(
                onSuccess = { "QR LAN synchronisé : $it" },
                onFailure = { "QR LAN ajouté (sync différée) : ${redactSensitiveCredentials(it.localizedMessage ?: "")}" }
            )
        }
    }
    val qrSessionState: StateFlow<QrSessionState> = qrServer.state

    private val qrPhoneSender = QrPhoneSender()
    private val _internetQrState = MutableStateFlow(InternetQrSessionState())
    val internetQrState: StateFlow<InternetQrSessionState> = _internetQrState.asStateFlow()
    private val _pendingInternetQrTransfer = MutableStateFlow<PendingInternetQrTransfer?>(null)
    val pendingInternetQrTransfer: StateFlow<PendingInternetQrTransfer?> = _pendingInternetQrTransfer.asStateFlow()
    private var activeInternetRelaySession: CreatedRelaySession? = null
    private var internetQrPollJob: Job? = null

    val storeOffers: List<CommercialOffer> = storeRepo.defaultOffers

    private val connectivityCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }
    }

    init {
        registerConnectivityListener()
        viewModelScope.launch {
            val s = prefsRepo.settingsFlow.first()
            if (s.autoCheckUpdates && s.updateManifestUrl.isNotBlank()) {
                checkUpdates()
            }
        }
    }

    private fun registerConnectivityListener() {
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(connectivityCallback)
        } catch (_: Exception) {
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    // Playback & Favorites & History
    fun playChannel(channel: ChannelEntity) {
        launchPlayback(
            PlaybackRequest(
                mediaType = "LIVE",
                itemId = channel.id,
                subscriptionId = channel.subscriptionId,
                title = channel.name,
                subtitle = channel.category,
                posterUrl = channel.logoUrl,
                streamUrl = channel.streamUrl,
                programInfo = buildString {
                    if (channel.currentProgram.isNotBlank()) append("En cours: ${channel.currentProgram}\n")
                    if (channel.nextProgram.isNotBlank()) append("À suivre: ${channel.nextProgram}")
                }.trim()
            )
        )
    }

    fun playMovie(movie: VodEntity, resumeMs: Long? = null) {
        viewModelScope.launch {
            val saved = resumeMs ?: dao.getHistoryByKey("VOD:${movie.id}")?.positionMs ?: 0L
            launchPlayback(
                PlaybackRequest(
                    mediaType = "VOD",
                    itemId = movie.id,
                    subscriptionId = movie.subscriptionId,
                    title = movie.title,
                    subtitle = listOf(movie.genre, movie.year).filter { it.isNotBlank() }.joinToString(" • "),
                    posterUrl = movie.posterUrl,
                    streamUrl = movie.streamUrl,
                    resumePositionMs = saved,
                    programInfo = movie.description
                )
            )
        }
    }

    fun playEpisode(series: SeriesEntity, episode: EpisodeEntity, resumeMs: Long? = null) {
        viewModelScope.launch {
            val saved = resumeMs ?: dao.getHistoryByKey("EPISODE:${episode.id}")?.positionMs ?: 0L
            launchPlayback(
                PlaybackRequest(
                    mediaType = "EPISODE",
                    itemId = episode.id,
                    subscriptionId = episode.subscriptionId,
                    title = "${series.title} • S${episode.seasonNumber}E${episode.episodeNumber}",
                    subtitle = episode.title,
                    posterUrl = episode.posterUrl.ifBlank { series.posterUrl },
                    streamUrl = episode.streamUrl,
                    resumePositionMs = saved,
                    seriesDbId = series.id,
                    seasonNumber = episode.seasonNumber,
                    episodeNumber = episode.episodeNumber,
                    programInfo = episode.summary.ifBlank { series.summary }
                )
            )
        }
    }

    fun playReplay(program: EpgProgramEntity) {
        if (program.archiveUrl.isBlank()) {
            _statusBanner.value = "URL Replay non fournie par l'abonnement."
            return
        }
        launchPlayback(
            PlaybackRequest(
                mediaType = "REPLAY",
                itemId = program.id,
                subscriptionId = program.subscriptionId,
                title = program.title,
                subtitle = "Replay • ${program.channelName}",
                streamUrl = program.archiveUrl,
                programInfo = program.description
            )
        )
    }

    fun resumeHistory(item: HistoryEntity) {
        launchPlayback(
            PlaybackRequest(
                mediaType = item.mediaType,
                itemId = item.itemId,
                subscriptionId = item.subscriptionId,
                title = item.title,
                subtitle = item.subtitle,
                posterUrl = item.posterUrl,
                streamUrl = item.streamUrl,
                resumePositionMs = if (item.mediaType == "LIVE") 0L else item.positionMs,
                seriesDbId = item.seriesDbId,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber
            )
        )
    }

    private fun launchPlayback(request: PlaybackRequest) {
        if (request.mediaType == "EPISODE" && request.seriesDbId.isNotBlank() &&
            _selectedSeriesEpisodes.value.none { it.seriesDbId == request.seriesDbId }
        ) {
            viewModelScope.launch {
                val cached = dao.getEpisodesForSeriesOnce(request.seriesDbId)
                if (cached.isNotEmpty()) {
                    _selectedSeriesEpisodes.value = cached
                } else {
                    dao.getSeriesById(request.seriesDbId)?.let { ser ->
                        _selectedSeriesEpisodes.value = subRepo.loadEpisodesForSeries(ser)
                    }
                }
            }
        }
        viewModelScope.launch {
            val resolvedRequest = if (request.subscriptionId > 0L) {
                val (resolvedUrl, resolvedHeaders) = subRepo.resolvePlaybackTarget(
                    subscriptionId = request.subscriptionId,
                    rawUrl = request.streamUrl,
                    mediaType = request.mediaType
                )
                val mergedHeaders = if (resolvedHeaders.isEmpty()) request.headers else (resolvedHeaders + request.headers)
                request.copy(streamUrl = resolvedUrl, headers = mergedHeaders)
            } else {
                request
            }
            if (resolvedRequest.streamUrl.isBlank()) {
                _statusBanner.value = "URL de lecture introuvable pour ce média."
                return@launch
            }
            if (settings.value.playerEngine == PlayerEnginePref.EXTERNAL_PLAYER) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(resolvedRequest.streamUrl), "video/*")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    savePlaybackProgress(resolvedRequest, resolvedRequest.resumePositionMs, 0L)
                    return@launch
                } catch (_: Exception) {
                    _statusBanner.value = "Aucun lecteur externe compatible, bascule sur Media3."
                }
            }
            _activePlayback.value = resolvedRequest
            savePlaybackProgress(resolvedRequest, resolvedRequest.resumePositionMs, 0L)
        }
    }

    suspend fun resolvePreviewTarget(channel: ChannelEntity): Pair<String, Map<String, String>> =
        subRepo.resolvePlaybackTarget(
            subscriptionId = channel.subscriptionId,
            rawUrl = channel.streamUrl,
            mediaType = "LIVE"
        )

    fun closePlayer() {
        _activePlayback.value = null
    }

    fun switchChannel(delta: Int) {
        val current = _activePlayback.value ?: return
        if (current.mediaType != "LIVE") return
        val list = channels.value
        val idx = list.indexOfFirst { it.id == current.itemId }
        if (idx < 0) return
        val target = list.getOrNull(idx + delta) ?: return
        playChannel(target)
    }

    fun playNextEpisode() {
        val current = _activePlayback.value ?: return
        if (current.mediaType != "EPISODE" || current.seriesDbId.isBlank()) return
        viewModelScope.launch {
            val eps = dao.getEpisodesForSeriesOnce(current.seriesDbId)
            val idx = eps.indexOfFirst { it.id == current.itemId }
            val next = eps.getOrNull(idx + 1) ?: return@launch
            val ser = dao.getSeriesById(current.seriesDbId) ?: return@launch
            playEpisode(ser, next, 0L)
        }
    }

    fun hasNextEpisode(request: PlaybackRequest): Boolean {
        if (request.mediaType != "EPISODE" || request.seriesDbId.isBlank()) return false
        val eps = _selectedSeriesEpisodes.value
        val idx = eps.indexOfFirst { it.id == request.itemId }
        return idx >= 0 && idx + 1 < eps.size
    }

    fun savePlaybackProgress(request: PlaybackRequest, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            dao.upsertHistory(
                HistoryEntity(
                    key = "${request.mediaType}:${request.itemId}",
                    mediaType = request.mediaType,
                    itemId = request.itemId,
                    subscriptionId = request.subscriptionId,
                    title = request.title,
                    subtitle = request.subtitle,
                    posterUrl = request.posterUrl,
                    streamUrl = request.streamUrl,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    seriesDbId = request.seriesDbId,
                    seasonNumber = request.seasonNumber,
                    episodeNumber = request.episodeNumber,
                    watchedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleFavorite(
        mediaType: String,
        itemId: String,
        subscriptionId: Long,
        title: String,
        subtitle: String,
        posterUrl: String,
        streamUrl: String
    ) {
        viewModelScope.launch {
            val key = "$mediaType:$itemId"
            val exists = favorites.value.any { it.key == key }
            if (exists) {
                dao.removeFavorite(key)
            } else {
                dao.upsertFavorite(
                    FavoriteEntity(
                        key = key,
                        mediaType = mediaType,
                        itemId = itemId,
                        subscriptionId = subscriptionId,
                        title = title,
                        subtitle = subtitle,
                        posterUrl = posterUrl,
                        streamUrl = streamUrl
                    )
                )
            }
        }
    }

    fun openSeriesDetails(seriesEntity: SeriesEntity) {
        _selectedSeries.value = seriesEntity
        _selectedSeriesEpisodes.value = emptyList()
        viewModelScope.launch {
            val res = subRepo.loadEpisodesForSeriesResult(seriesEntity)
            res.fold(
                onSuccess = { _selectedSeriesEpisodes.value = it },
                onFailure = { e ->
                    _selectedSeriesEpisodes.value = emptyList()
                    _statusBanner.value = "Épisodes : ${redactSensitiveCredentials(e.localizedMessage ?: "chargement impossible")}"
                }
            )
        }
    }

    fun closeSeriesDetails() {
        _selectedSeries.value = null
        _selectedSeriesEpisodes.value = emptyList()
    }

    fun deleteHistoryItem(key: String) {
        viewModelScope.launch { dao.deleteHistoryItem(key) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { dao.clearHistory() }
    }

    // Subscriptions
    suspend fun testSubscriptionConnection(
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String
    ): ConnectionTestReport = subRepo.testConnection(type, serverUrl, username, password, macAddress)

    fun saveAndSyncSubscription(
        existingId: Long = 0L,
        name: String,
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String,
        extraParams: String,
        setDefault: Boolean,
        autoFullSync: Boolean = true,
        verifyBeforeSave: Boolean = true
    ) {
        viewModelScope.launch {
            val savedId = subRepo.saveSubscription(
                existingId = existingId,
                name = name,
                type = type,
                serverUrl = serverUrl,
                username = username,
                password = password,
                macAddress = macAddress,
                extraParams = extraParams,
                setDefault = setDefault,
                verifyBeforeSave = verifyBeforeSave
            )
            if (autoFullSync) {
                launchSyncJob(subId = savedId, activateIfNewAndSuccess = (existingId == 0L)) { res ->
                    _statusBanner.value = res.fold(
                        onSuccess = { "Synchronisé : $it" },
                        onFailure = { "Enregistré (sync différée) : ${redactSensitiveCredentials(it.localizedMessage ?: "")}" }
                    )
                }
            } else {
                _statusBanner.value = "Abonnement enregistré localement."
            }
        }
    }

    fun importM3uLocalFile(name: String, fileUri: Uri) {
        viewModelScope.launch {
            val subId = subRepo.saveSubscription(
                name = name.ifBlank { "Playlist M3U Locale" },
                type = SubscriptionType.M3U,
                serverUrl = fileUri.toString(),
                setDefault = true,
                verifyBeforeSave = false
            )
            val res = subRepo.importM3uFile(subId, fileUri)
            _statusBanner.value = res.fold(
                onSuccess = { "$it éléments importés depuis le fichier" },
                onFailure = { "Erreur import M3U : ${it.localizedMessage}" }
            )
        }
    }

    fun verifySubscriptionSample(subId: Long) {
        viewModelScope.launch {
            val res = smartIptvEngine.diagnose(subId)
            _statusBanner.value = res.getOrElse { "Vérification : ${it.localizedMessage}" }
        }
    }

    fun syncSubscriptionFull(subId: Long) {
        launchSyncJob(subId = subId, activateIfNewAndSuccess = false) { res ->
            _statusBanner.value = res.fold(
                onSuccess = { "Synchronisation terminée : $it" },
                onFailure = { "Échec sync : ${it.localizedMessage}" }
            )
        }
    }

    fun toggleSubscriptionActive(sub: SubscriptionEntity) {
        viewModelScope.launch { subRepo.toggleActive(sub) }
    }

    fun activateOnlySubscription(subId: Long) {
        viewModelScope.launch {
            subRepo.activateOnly(subId)
            _statusBanner.value = "Abonnement actif sélectionné."
        }
    }

    fun setDefaultSubscription(subId: Long) {
        viewModelScope.launch { subRepo.setDefault(subId) }
    }

    fun deleteSubscription(subId: Long) {
        viewModelScope.launch {
            subRepo.deleteSubscription(subId)
            _statusBanner.value = "Abonnement supprimé."
        }
    }

    // QR Code Transfer (LAN + Relais HTTPS Internet)
    fun startQrReceiverSession() = qrServer.startSession()
    fun stopQrReceiverSession() = qrServer.stopSession()

    fun updateQrRelayUrl(rawUrl: String) {
        viewModelScope.launch {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) {
                prefsRepo.updateQrRelayUrl("")
                _internetQrState.value = InternetQrSessionState()
                _statusBanner.value = "URL du serveur relais HTTPS effacée."
                return@launch
            }
            val normalized = internetQrRelayClient.normalizeHttpsRelayUrl(trimmed)
            normalized.fold(
                onSuccess = { httpsUrl ->
                    prefsRepo.updateQrRelayUrl(httpsUrl)
                    _internetQrState.value = _internetQrState.value.copy(
                        isConfigured = true,
                        relayBaseUrl = httpsUrl,
                        errorMessage = null,
                        statusMessage = "Relais HTTPS configuré : $httpsUrl"
                    )
                    _statusBanner.value = "Serveur relais HTTPS enregistré."
                },
                onFailure = { e ->
                    _internetQrState.value = _internetQrState.value.copy(
                        errorMessage = e.localizedMessage
                    )
                    _statusBanner.value = e.localizedMessage ?: "URL HTTPS invalide"
                }
            )
        }
    }

    fun startInternetQrRelaySession(rawUrlOverride: String? = null) {
        viewModelScope.launch {
            val candidate = (rawUrlOverride ?: settings.value.qrRelayUrl).trim()
            val normalized = internetQrRelayClient.normalizeHttpsRelayUrl(candidate)
            val relayBase = normalized.getOrElse { e ->
                _internetQrState.value = InternetQrSessionState(
                    isConfigured = false,
                    relayBaseUrl = candidate,
                    errorMessage = e.localizedMessage
                )
                _statusBanner.value = e.localizedMessage ?: "Aucun serveur relais HTTPS configuré."
                return@launch
            }

            if (candidate != settings.value.qrRelayUrl) {
                prefsRepo.updateQrRelayUrl(relayBase)
            }

            stopInternetQrRelaySession(clearConfirmed = true)
            _internetQrState.value = InternetQrSessionState(
                isConfigured = true,
                relayBaseUrl = relayBase,
                isConnecting = true,
                statusMessage = "Création de session éphémère sur le relais HTTPS..."
            )

            val created = internetQrRelayClient.createSession(relayBase)
            created.fold(
                onSuccess = { session ->
                    activeInternetRelaySession = session
                    _internetQrState.value = InternetQrSessionState(
                        isConfigured = true,
                        relayBaseUrl = session.relayBaseUrl,
                        isRunning = true,
                        isConnecting = false,
                        sessionId = session.sessionId,
                        singleUseToken = session.singleUseToken,
                        pairingUrl = session.pairingUrl,
                        expiresAtMs = session.expiresAtMs,
                        statusMessage = "QR Internet actif (usage unique • expire dans 5 min • ajout uniquement)"
                    )
                    startInternetQrPolling(session)
                },
                onFailure = { e ->
                    _internetQrState.value = InternetQrSessionState(
                        isConfigured = true,
                        relayBaseUrl = relayBase,
                        isRunning = false,
                        isConnecting = false,
                        errorMessage = e.localizedMessage ?: "Connexion au relais HTTPS impossible"
                    )
                }
            )
        }
    }

    private fun startInternetQrPolling(session: CreatedRelaySession) {
        internetQrPollJob?.cancel()
        internetQrPollJob = viewModelScope.launch {
            while (System.currentTimeMillis() <= session.expiresAtMs) {
                delay(2500L)
                when (val outcome = internetQrRelayClient.pollSession(session)) {
                    RelayPollOutcome.Pending -> Unit
                    is RelayPollOutcome.Submitted -> {
                        _pendingInternetQrTransfer.value = outcome.pending
                        _internetQrState.value = _internetQrState.value.copy(
                            isRunning = false,
                            statusMessage = "Abonnement reçu — confirmation requise sur la TV."
                        )
                        return@launch
                    }
                    RelayPollOutcome.ExpiredOrConsumed -> {
                        activeInternetRelaySession = null
                        _internetQrState.value = _internetQrState.value.copy(
                            isRunning = false,
                            pairingUrl = "",
                            statusMessage = "Session QR expirée ou déjà consommée."
                        )
                        return@launch
                    }
                    is RelayPollOutcome.Error -> {
                        _internetQrState.value = _internetQrState.value.copy(
                            errorMessage = outcome.message
                        )
                    }
                }
            }
            internetQrRelayClient.markTokenConsumedLocally(
                session.relayBaseUrl,
                session.sessionId,
                session.singleUseToken
            )
            activeInternetRelaySession = null
            _internetQrState.value = _internetQrState.value.copy(
                isRunning = false,
                pairingUrl = "",
                statusMessage = "Session QR expirée (délai de 5 min dépassé)."
            )
        }
    }

    fun stopInternetQrRelaySession(clearConfirmed: Boolean = true) {
        internetQrPollJob?.cancel()
        internetQrPollJob = null
        val active = activeInternetRelaySession
        activeInternetRelaySession = null
        if (active != null) {
            viewModelScope.launch {
                internetQrRelayClient.consumeOrRejectSession(
                    relayBaseUrl = active.relayBaseUrl,
                    sessionId = active.sessionId,
                    singleUseToken = active.singleUseToken,
                    accepted = false
                )
            }
        }
        val currentRelay = settings.value.qrRelayUrl
        _internetQrState.value = InternetQrSessionState(
            isConfigured = currentRelay.isNotBlank(),
            relayBaseUrl = currentRelay,
            confirmedSubscriptionName = if (clearConfirmed) null else _internetQrState.value.confirmedSubscriptionName
        )
    }

    fun confirmInternetQrTransfer() {
        val pending = _pendingInternetQrTransfer.value ?: return
        _pendingInternetQrTransfer.value = null
        activeInternetRelaySession = null
        if (System.currentTimeMillis() > pending.expiresAtMs) {
            viewModelScope.launch {
                internetQrRelayClient.consumeOrRejectSession(
                    relayBaseUrl = pending.relayBaseUrl,
                    sessionId = pending.sessionId,
                    singleUseToken = pending.singleUseToken,
                    accepted = false
                )
            }
            _internetQrState.value = _internetQrState.value.copy(
                isRunning = false,
                pairingUrl = "",
                statusMessage = "Session QR expirée avant confirmation — jeton révoqué."
            )
            _statusBanner.value = "Transfert QR Internet expiré."
            return
        }
        viewModelScope.launch {
            val dup = subRepo.findDuplicateSubscription(
                type = pending.payload.type,
                serverUrl = pending.payload.serverUrl,
                username = pending.payload.username,
                macAddress = pending.payload.macAddress
            )
            val id = subRepo.saveSubscription(
                existingId = dup?.id ?: 0L,
                name = pending.payload.name,
                type = pending.payload.type,
                serverUrl = pending.payload.serverUrl,
                username = pending.payload.username,
                password = pending.payload.password,
                macAddress = pending.payload.macAddress,
                verifyBeforeSave = false
            )
            dao.insertNotification(
                AppNotificationEntity(
                    title = "Abonnement QR Internet validé",
                    body = "${pending.payload.name} (${pending.payload.type.name}) confirmé sur la TV.",
                    category = "SYNC"
                )
            )
            internetQrRelayClient.consumeOrRejectSession(
                relayBaseUrl = pending.relayBaseUrl,
                sessionId = pending.sessionId,
                singleUseToken = pending.singleUseToken,
                accepted = true
            )
            _internetQrState.value = _internetQrState.value.copy(
                isRunning = false,
                pairingUrl = "",
                confirmedSubscriptionName = pending.payload.name,
                errorMessage = null,
                statusMessage = "Abonnement « ${pending.payload.name} » validé et ajouté (jeton consommé)."
            )
            launchSyncJob(subId = id, activateIfNewAndSuccess = (dup == null)) { syncRes ->
                _statusBanner.value = syncRes.fold(
                    onSuccess = { "QR Internet confirmé et synchronisé : $it" },
                    onFailure = { "QR Internet ajouté (sync différée) : ${redactSensitiveCredentials(it.localizedMessage ?: "")}" }
                )
            }
        }
    }

    fun rejectInternetQrTransfer() {
        val pending = _pendingInternetQrTransfer.value ?: return
        _pendingInternetQrTransfer.value = null
        activeInternetRelaySession = null
        viewModelScope.launch {
            internetQrRelayClient.consumeOrRejectSession(
                relayBaseUrl = pending.relayBaseUrl,
                sessionId = pending.sessionId,
                singleUseToken = pending.singleUseToken,
                accepted = false
            )
            _internetQrState.value = _internetQrState.value.copy(
                isRunning = false,
                pairingUrl = "",
                statusMessage = "Demande refusée sur la TV — jeton invalidé."
            )
            _statusBanner.value = "Transfert QR Internet refusé et jeton révoqué."
        }
    }

    fun sendSubscriptionToTv(transferUrl: String, payload: QrTransferPayload) {
        viewModelScope.launch {
            val trimmed = transferUrl.trim()
            val res = if (trimmed.startsWith("https://", ignoreCase = true)) {
                internetQrRelayClient.submitViaRelay(trimmed, payload)
            } else {
                qrPhoneSender.pushToTv(trimmed, payload)
            }
            _statusBanner.value = res.getOrElse { "Erreur transfert QR : ${it.localizedMessage}" }
        }
    }

    // Parental PIN & Settings
    fun updateLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsRepo.updateLanguage(lang) }
    }

    fun updateLightTheme(isLight: Boolean) {
        viewModelScope.launch { prefsRepo.updateLightTheme(isLight) }
    }

    fun updateBackdrop(style: BackdropStyle) {
        viewModelScope.launch { prefsRepo.updateBackdrop(style) }
    }

    fun updateWallpaperSelection(style: BackdropStyle, wallpaperId: String) {
        viewModelScope.launch { prefsRepo.updateWallpaperSelection(style, wallpaperId) }
    }

    fun resetBackdropToDefault() {
        viewModelScope.launch {
            prefsRepo.resetBackdropToDefault()
            _statusBanner.value = "Fond d'écran d'origine restauré."
        }
    }

    fun updateAutoRotateWallpaper(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateAutoRotateWallpaper(enabled)
            _statusBanner.value = if (enabled) {
                "Rotation automatique des fonds activée (60 s)."
            } else {
                "Rotation automatique des fonds désactivée."
            }
        }
    }

    fun updateInterfaceMode(mode: InterfaceMode) {
        viewModelScope.launch { prefsRepo.updateInterfaceMode(mode) }
    }

    fun updateIntroAnimation(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateIntroAnimation(enabled) }
    }

    fun updateVideoQuality(q: VideoQualityPref) {
        viewModelScope.launch { prefsRepo.updateVideoQuality(q) }
    }

    fun updatePlayerEngine(engine: PlayerEnginePref) {
        viewModelScope.launch { prefsRepo.updatePlayerEngine(engine) }
    }

    fun updateAudioLang(audio: AudioLangPref) {
        viewModelScope.launch { prefsRepo.updateAudioLang(audio) }
    }

    fun updateSubtitleLang(sub: SubtitleLangPref) {
        viewModelScope.launch { prefsRepo.updateSubtitleLang(sub) }
    }

    fun updateNetworkTimeout(seconds: Int) {
        viewModelScope.launch { prefsRepo.updateNetworkTimeout(seconds) }
    }

    fun updateAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateAutoReconnect(enabled) }
    }

    fun updateAllowMetered(allowed: Boolean) {
        viewModelScope.launch { prefsRepo.updateAllowMetered(allowed) }
    }

    fun updateProfileName(name: String) {
        viewModelScope.launch { prefsRepo.updateProfileName(name) }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateNotificationsEnabled(enabled) }
    }

    fun updateAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateAutoCheckUpdates(enabled) }
    }

    fun updateBlockAdult(block: Boolean) {
        viewModelScope.launch { prefsRepo.updateBlockAdult(block) }
    }

    fun updateProtectSensitiveSettings(protect: Boolean) {
        viewModelScope.launch { prefsRepo.updateProtectSettings(protect) }
    }

    fun updateManifestUrl(url: String) {
        viewModelScope.launch { prefsRepo.updateManifestUrl(url) }
    }

    fun updateAdminApiUrl(url: String) {
        viewModelScope.launch { prefsRepo.updateAdminApiUrl(url) }
    }

    suspend fun setOrChangePin(newPin: String) {
        prefsRepo.setParentalPin(newPin)
        _parentalUnlocked.value = true
    }

    fun removeParentalPin() {
        viewModelScope.launch {
            prefsRepo.clearParentalPin()
            _parentalUnlocked.value = true
            _statusBanner.value = "Code PIN parental supprimé."
        }
    }

    suspend fun searchEpg(query: String): List<EpgProgramEntity> =
        if (query.isBlank()) emptyList() else dao.searchEpg(query)

    fun clearDiagnosticLogs() {
        viewModelScope.launch {
            dao.clearLogs()
            _statusBanner.value = "Journal de diagnostic vidé."
        }
    }

    suspend fun verifyPinAndUnlock(pin: String): Boolean {
        val ok = prefsRepo.verifyParentalPin(pin)
        if (ok) _parentalUnlocked.value = true
        return ok
    }

    fun lockParentalSession() {
        _parentalUnlocked.value = false
    }

    // Backup & Restore
    fun exportBackup(destUri: Uri, passphrase: String, includeHistory: Boolean) {
        viewModelScope.launch {
            val res = backupManager.exportEncryptedBackup(destUri, passphrase, includeHistory)
            _statusBanner.value = res.getOrElse { "Erreur sauvegarde : ${it.localizedMessage}" }
        }
    }

    fun importBackup(srcUri: Uri, passphrase: String) {
        viewModelScope.launch {
            val res = backupManager.importEncryptedBackup(srcUri, passphrase)
            _statusBanner.value = res.getOrElse { "Échec restauration : ${it.localizedMessage}" }
        }
    }

    // Store & Admin & Updates & Diagnostics
    fun activateLicenseCode(code: String) {
        viewModelScope.launch {
            val res = storeRepo.activateWithCode(code)
            _statusBanner.value = res.fold(
                onSuccess = { "Licence ${it.planName} activée (${it.receiptRef})" },
                onFailure = { it.localizedMessage ?: "Code invalide" }
            )
        }
    }

    fun requestOfferCheckout(offer: CommercialOffer) {
        val res = storeRepo.paymentGateway.requestCheckout(offer)
        _statusBanner.value = res.getOrElse { it.localizedMessage ?: "Passerelle de paiement requise" }
    }

    fun connectAdminConsole(adminUrl: String, bearerToken: String) {
        viewModelScope.launch {
            prefsRepo.updateAdminApiUrl(adminUrl)
            val res = adminRepo.fetchAdminSnapshot(adminUrl, bearerToken)
            res.fold(
                onSuccess = {
                    _adminSnapshot.value = it
                    _statusBanner.value = it.serverMessage
                },
                onFailure = {
                    _adminSnapshot.value = null
                    _statusBanner.value = it.localizedMessage ?: "Échec connexion Admin"
                }
            )
        }
    }

    fun checkUpdates() {
        viewModelScope.launch {
            val url = settings.value.updateManifestUrl
            val res = updateManager.checkForUpdates(url)
            _updateResult.value = res
            prefsRepo.markUpdateCheck()
            if (res is UpdateCheckResult.Available) {
                dao.insertNotification(
                    AppNotificationEntity(
                        title = "Nouvelle mise à jour disponible",
                        body = "Version ${res.info.versionName} prête au téléchargement.",
                        category = "UPDATE"
                    )
                )
            }
        }
    }

    fun deferUpdate(versionCode: Int) {
        viewModelScope.launch {
            prefsRepo.markUpdateCheck(versionDeferred = versionCode)
            _statusBanner.value = "Mise à jour reportée."
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { dao.markAllNotificationsRead() }
    }

    fun clearCatalogCache() {
        viewModelScope.launch {
            dao.purgeAllChannels()
            dao.purgeAllMovies()
            dao.purgeAllSeries()
            dao.purgeAllEpisodes()
            dao.purgeAllEpg()
            dao.purgeAllCategories()
            withContext(Dispatchers.IO) {
                appContext.cacheDir.deleteRecursively()
                appContext.cacheDir.mkdirs()
            }
            _statusBanner.value = "Cache média et images vidé."
            runDiagnostics()
        }
    }

    fun runDiagnostics() {
        viewModelScope.launch {
            val online = checkCurrentConnectivity()
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            val transport = when {
                caps == null -> "Aucun réseau"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellulaire"
                else -> "Réseau actif"
            }

            val cacheKb = withContext(Dispatchers.IO) { dirSize(appContext.cacheDir) / 1024L }
            val rt = Runtime.getRuntime()
            val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
            val maxMb = rt.maxMemory() / (1024L * 1024L)

            var latency: Long? = null
            var probeStatus = "Hors ligne"
            if (online) {
                withContext(Dispatchers.IO) {
                    val sub = subscriptions.value.firstOrNull { it.isActive }
                    val subUrl = sub?.serverUrl?.takeIf { it.startsWith("http") }
                    val targetUrl = subUrl ?: "https://connectivitycheck.gstatic.com/generate_204"
                    try {
                        val t0 = System.currentTimeMillis()
                        val client = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).build()
                        client.newCall(Request.Builder().url(targetUrl).head().build()).execute().use { resp ->
                            latency = System.currentTimeMillis() - t0
                            probeStatus = if (subUrl != null) {
                                "Serveur actif HTTP ${resp.code} (${latency} ms)"
                            } else {
                                "Connectivité Internet OK (HTTP ${resp.code}, ${latency} ms • ne valide pas l'abonnement IPTV)"
                            }
                        }
                    } catch (e: Exception) {
                        probeStatus = redactSensitiveCredentials("Erreur: ${e.localizedMessage}")
                    }
                }
            }

            _diagnostics.value = DiagnosticsReport(
                isOnline = online,
                transportLabel = transport,
                cacheSizeKb = cacheKb,
                memoryUsedMb = usedMb,
                memoryMaxMb = maxMb,
                httpLatencyMs = latency,
                httpProbeStatus = probeStatus
            )
            dao.insertLog(
                DiagnosticLogEntity(
                    level = "INFO",
                    source = "Diagnostics",
                    message = redactSensitiveCredentials("Net=$transport | Cache=${cacheKb}KB | RAM=${usedMb}/${maxMb}MB | Probe=$probeStatus")
                )
            )
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    fun playDirectStream(
        title: String,
        subtitle: String,
        streamUrl: String,
        mediaType: String = "LIVE",
        posterUrl: String = ""
    ) {
        if (streamUrl.isBlank()) {
            _statusBanner.value = "Aucun flux direct disponible pour cet élément."
            return
        }
        launchPlayback(
            PlaybackRequest(
                mediaType = mediaType,
                itemId = "direct_${streamUrl.hashCode()}",
                subscriptionId = 0L,
                title = title,
                subtitle = subtitle,
                posterUrl = posterUrl,
                streamUrl = streamUrl
            )
        )
    }

    // World Stremio & Compatible Platforms
    fun connectStremioAddon(rawUrl: String) {
        if (rawUrl.isBlank()) {
            _stremioError.value = "Veuillez saisir l'URL d'un manifeste Stremio."
            return
        }
        viewModelScope.launch {
            _stremioLoading.value = true
            _stremioError.value = null
            val res = worldStremioService.fetchAddonManifest(rawUrl)
            res.fold(
                onSuccess = { summary ->
                    val arr = JSONArray()
                    summary.catalogs.forEach { c ->
                        arr.put(
                            JSONObject().apply {
                                put("type", c.type)
                                put("id", c.id)
                                put("name", c.name)
                            }
                        )
                    }
                    dao.upsertStremioAddon(
                        StremioAddonEntity(
                            addonId = summary.addonId,
                            name = summary.name,
                            version = summary.version,
                            description = summary.description,
                            manifestUrl = summary.manifestUrl,
                            baseUrl = summary.baseUrl,
                            catalogsJson = arr.toString(),
                            typesCsv = summary.types.joinToString(",")
                        )
                    )
                    _statusBanner.value = "Extension Stremio ajoutée : ${summary.name}"
                },
                onFailure = { e ->
                    _stremioError.value = e.localizedMessage ?: "Impossible de charger le manifeste Stremio."
                }
            )
            _stremioLoading.value = false
        }
    }

    fun deleteStremioAddon(addonId: String) {
        viewModelScope.launch {
            dao.deleteStremioAddon(addonId)
            _statusBanner.value = "Extension Stremio supprimée."
        }
    }

    fun browseStremioCatalog(baseUrl: String, type: String, catalogId: String) {
        viewModelScope.launch {
            _stremioLoading.value = true
            _stremioError.value = null
            val res = worldStremioService.fetchCatalog(baseUrl, type, catalogId)
            res.fold(
                onSuccess = { items -> _stremioCatalogItems.value = items },
                onFailure = { e -> _stremioError.value = e.localizedMessage ?: "Catalogue indisponible." }
            )
            _stremioLoading.value = false
        }
    }

    fun loadStremioStreams(baseUrl: String, type: String, itemId: String) {
        viewModelScope.launch {
            _stremioLoading.value = true
            _stremioError.value = null
            val res = worldStremioService.fetchStreams(baseUrl, type, itemId)
            res.fold(
                onSuccess = { streams -> _stremioStreams.value = streams },
                onFailure = { e -> _stremioError.value = e.localizedMessage ?: "Flux indisponibles." }
            )
            _stremioLoading.value = false
        }
    }

    fun clearStremioStreams() {
        _stremioStreams.value = emptyList()
    }

    fun inspectCompatiblePlatforms(): List<StreamingPlatformEntry> =
        worldStremioService.inspectCompatiblePlatforms(appContext)

    fun inspectStreamingPlatformShortcuts(): List<StreamingPlatformEntry> =
        worldStremioService.inspectStreamingPlatformShortcuts(appContext)

    fun launchCompatiblePlatform(entry: StreamingPlatformEntry) {
        val res = worldStremioService.launchOrOpenPlatform(appContext, entry)
        _statusBanner.value = res.getOrElse { "Impossible d'ouvrir ${entry.name}" }
    }

    // Radio & Quran Radios
    fun loadQuranRadios() {
        viewModelScope.launch {
            _radioLoading.value = true
            _radioError.value = null
            val res = radioDirectoryService.fetchQuranRadios(settings.value.language.code)
            res.fold(
                onSuccess = { list ->
                    if (list.isNotEmpty()) {
                        dao.upsertRadioStations(list)
                        _statusBanner.value = "${list.size} radios du Coran chargées."
                    } else {
                        _radioError.value = "Aucune station reçue depuis l'annuaire."
                    }
                },
                onFailure = { e ->
                    _radioError.value = e.localizedMessage ?: "Annuaire Radios Coran inaccessible hors ligne."
                }
            )
            _radioLoading.value = false
        }
    }

    fun searchWorldRadios(query: String, countryCode: String? = null) {
        if (query.isBlank() && countryCode.isNullOrBlank()) {
            _radioError.value = "Saisissez un nom de radio ou un code pays."
            return
        }
        viewModelScope.launch {
            _radioLoading.value = true
            _radioError.value = null
            val res = radioDirectoryService.searchWorldRadios(query, countryCode)
            res.fold(
                onSuccess = { list ->
                    if (list.isNotEmpty()) {
                        dao.upsertRadioStations(list)
                        _statusBanner.value = "${list.size} stations trouvées et ajoutées."
                    } else {
                        _radioError.value = "Aucune station trouvée pour \"$query\"."
                    }
                },
                onFailure = { e ->
                    _radioError.value = e.localizedMessage ?: "Recherche Radio Mondiale impossible."
                }
            )
            _radioLoading.value = false
        }
    }

    fun addCustomRadioStation(
        name: String,
        streamUrl: String,
        country: String,
        category: String,
        isQuran: Boolean
    ) {
        val cleanName = name.trim()
        val cleanUrl = streamUrl.trim()
        if (cleanName.isBlank() || !cleanUrl.startsWith("http", ignoreCase = true)) {
            _statusBanner.value = "Nom et URL HTTP/HTTPS valides requis."
            return
        }
        viewModelScope.launch {
            dao.upsertRadioStation(
                RadioStationEntity(
                    id = "custom_radio_${System.currentTimeMillis()}",
                    name = cleanName,
                    streamUrl = cleanUrl,
                    country = country.trim().uppercase(),
                    category = category.trim().ifBlank { if (isQuran) "Coran" else "Radio" },
                    isQuranRadio = isQuran,
                    isFavorite = false
                )
            )
            _statusBanner.value = "Station ajoutée : $cleanName"
        }
    }

    fun toggleRadioFavorite(stationId: String) {
        viewModelScope.launch { dao.toggleRadioFavorite(stationId) }
    }

    fun deleteRadioStation(stationId: String) {
        viewModelScope.launch { dao.deleteRadioStation(stationId) }
    }

    fun loadPodcastFeed(rssUrl: String) {
        viewModelScope.launch {
            _radioLoading.value = true
            _podcastError.value = null
            val res = podcastRssService.fetchPodcastFeed(rssUrl)
            res.fold(
                onSuccess = { list ->
                    _podcastEpisodes.value = list
                    _statusBanner.value = "${list.size} épisode(s) de podcast chargé(s)."
                },
                onFailure = { e ->
                    _podcastEpisodes.value = emptyList()
                    _podcastError.value = e.localizedMessage ?: "Flux podcast RSS inaccessible."
                }
            )
            _radioLoading.value = false
        }
    }

    fun loadDailyWorldFeed(rssUrl: String, sourceLabel: String) {
        viewModelScope.launch {
            _worldNewsLoading.value = true
            _worldNewsError.value = null
            val res = dailyWorldService.fetchNewsFeed(rssUrl, sourceLabel)
            res.fold(
                onSuccess = { items ->
                    _worldNews.value = items
                    _statusBanner.value = "${items.size} dépêche(s) chargée(s)."
                },
                onFailure = { e ->
                    _worldNews.value = emptyList()
                    _worldNewsError.value = e.localizedMessage ?: "Flux actualités RSS inaccessible."
                }
            )
            _worldNewsLoading.value = false
        }
    }

    fun loadSportMatches(leagueKey: String) {
        viewModelScope.launch {
            _sportMatchesLoading.value = true
            _sportMatchesError.value = null
            val res = sportsScheduleService.fetchScoreboard(leagueKey)
            res.fold(
                onSuccess = { events ->
                    _sportMatches.value = events
                    _statusBanner.value = "${events.size} rencontre(s) chargée(s)."
                },
                onFailure = { e ->
                    _sportMatches.value = emptyList()
                    _sportMatchesError.value = e.localizedMessage ?: "Programme sportif inaccessible hors ligne."
                }
            )
            _sportMatchesLoading.value = false
        }
    }

    fun loadOpenWorldStreams(playlistUrl: String) {
        viewModelScope.launch {
            _openWorldLoading.value = true
            _openWorldError.value = null
            val res = worldStremioService.fetchOpenPublicStreams(playlistUrl)
            res.fold(
                onSuccess = { streams ->
                    _openWorldStreams.value = streams
                    _statusBanner.value = "${streams.size} chaîne(s) ouverte(s) chargée(s)."
                },
                onFailure = { e ->
                    _openWorldStreams.value = emptyList()
                    _openWorldError.value = e.localizedMessage ?: "Annuaire public inaccessible hors ligne."
                }
            )
            _openWorldLoading.value = false
        }
    }

    // Coran numérique & récitations
    fun loadQuranSurah(surahNumber: Int, reciter: QuranReciter) {
        viewModelScope.launch {
            prefsRepo.updateLastQuranSurah(surahNumber)
            _quranLoading.value = true
            _quranError.value = null
            val res = quranService.fetchSurahWithRecitation(
                surahNumber = surahNumber,
                reciter = reciter,
                translationLangCode = settings.value.language.code
            )
            res.fold(
                onSuccess = { verses -> _quranVerses.value = verses },
                onFailure = { e ->
                    _quranVerses.value = emptyList()
                    _quranError.value = e.localizedMessage ?: "Texte et audio indisponibles hors ligne."
                }
            )
            _quranLoading.value = false
        }
    }

    fun toggleQuranBookmark(surahNumber: Int) {
        viewModelScope.launch { prefsRepo.toggleQuranBookmark(surahNumber) }
    }

    // Ramadan
    fun updateRamadanCity(cityId: String) {
        viewModelScope.launch { prefsRepo.updateRamadanCity(cityId) }
    }

    fun updateRamadanNotifications(imsak: Boolean, iftar: Boolean) {
        viewModelScope.launch { prefsRepo.updateRamadanNotifications(imsak, iftar) }
    }

    fun triggerRamadanNotification(title: String, message: String) {
        viewModelScope.launch {
            val posted = RamadanNotificationHelper.postAlert(appContext, title, message)
            dao.insertNotification(
                AppNotificationEntity(
                    title = title,
                    body = message,
                    category = "RAMADAN"
                )
            )
            _statusBanner.value = if (posted) {
                "Notification Ramadan envoyée : $title"
            } else {
                "Alerte enregistrée dans l'application (autorisation système requise pour la barre d'état)."
            }
        }
    }

    // Mini-Jeux
    fun recordQuizBestScore(score: Int) {
        viewModelScope.launch { prefsRepo.recordQuizBestScore(score) }
    }

    fun recordMemoryBestMoves(moves: Int) {
        viewModelScope.launch { prefsRepo.recordMemoryBestMoves(moves) }
    }

    fun incrementGameWins() {
        viewModelScope.launch { prefsRepo.incrementGameWins() }
    }

    override fun onCleared() {
        super.onCleared()
        qrServer.stopSession()
        internetQrPollJob?.cancel()
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.unregisterNetworkCallback(connectivityCallback)
        } catch (_: Exception) {
        }
    }

    companion object {
        fun factory(app: RokhouApplication): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(
                    appContext = app.applicationContext,
                    dao = app.database.dao(),
                    prefsRepo = app.preferencesRepository,
                    subRepo = app.subscriptionRepository,
                    backupManager = app.backupManager,
                    storeRepo = app.storeRepository,
                    adminRepo = app.adminRepository,
                    updateManager = app.updateManager,
                    worldStremioService = app.worldStremioService,
                    radioDirectoryService = app.radioDirectoryService,
                    quranService = app.quranService,
                    internetQrRelayClient = app.internetQrRelayClient
                ) as T
            }
        }
    }
}
