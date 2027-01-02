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
import com.example.ai.AiChatMessage
import com.example.ai.AiDoctorDiagnosis
import com.example.ai.AiLoadState
import com.example.ai.AiRecommendationItem
import com.example.ai.RokhouAiEngine
import com.example.data.iptv.ConnectionTestReport
import com.example.data.iptv.SubscriptionDoctorReport
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.SmartIptvEngine
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.redactSensitiveCredentials
import com.example.data.launcher.InstalledAppInfo
import com.example.data.launcher.InstalledAppsRepository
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
import com.example.player.ChannelNumberZap
import com.example.player.PlaybackRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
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
    private val sportsScheduleService: SportsScheduleService = SportsScheduleService(),
    private val aiEngine: RokhouAiEngine = RokhouAiEngine()
) : ViewModel() {

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    private val _parentalUnlocked = MutableStateFlow(false)
    val parentalUnlocked: StateFlow<Boolean> = _parentalUnlocked.asStateFlow()

    private val includeAdultFlow = combine(settings, _parentalUnlocked) { s, unlocked ->
        !s.blockAdultContent || unlocked
    }.distinctUntilChanged()

    val syncProgress: StateFlow<SyncProgress> = subRepo.syncProgress

    /**
     * Prevents UI freezes / ANRs during large catalog syncs by throttling Room table
     * re-emissions to at most once every 900ms while a sync is actively writing rows,
     * while emitting immediately when idle.
     */
    private fun <T> Flow<T>.throttleDuringSync(intervalMs: Long = 900L): Flow<T> =
        this.conflate()
            .transformLatest { value ->
                emit(value)
                if (subRepo.syncProgress.value.isSyncing) {
                    delay(intervalMs)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    val subscriptions: StateFlow<List<SubscriptionEntity>> = dao.observeSubscriptions()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val channels: StateFlow<List<ChannelEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveChannels(it) }
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val movies: StateFlow<List<VodEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveMovies(it) }
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val series: StateFlow<List<SeriesEntity>> = includeAdultFlow
        .flatMapLatest { dao.observeActiveSeries(it) }
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("LIVE")
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vodCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("VOD")
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val seriesCategories: StateFlow<List<CategoryEntity>> = dao.observeActiveCategories("SERIES")
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val replayPrograms: StateFlow<List<EpgProgramEntity>> = dao.observeReplayPrograms()
        .throttleDuringSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val epgPrograms: StateFlow<List<EpgProgramEntity>> = dao.observeAllActiveEpg()
        .throttleDuringSync()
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

    private val _updateInstallState = MutableStateFlow(com.example.data.services.UpdateInstallState())
    val updateInstallState: StateFlow<com.example.data.services.UpdateInstallState> = _updateInstallState.asStateFlow()

    private val _updateDialogDismissed = MutableStateFlow(false)
    val updateDialogDismissed: StateFlow<Boolean> = _updateDialogDismissed.asStateFlow()

    val smartProfile: StateFlow<com.example.ai.SmartUserProfile> = combine(
        subscriptions,
        channels,
        movies,
        series,
        favorites,
        history
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subs = values[0] as List<SubscriptionEntity>
        @Suppress("UNCHECKED_CAST")
        val chs = values[1] as List<ChannelEntity>
        @Suppress("UNCHECKED_CAST")
        val mvs = values[2] as List<VodEntity>
        @Suppress("UNCHECKED_CAST")
        val srs = values[3] as List<SeriesEntity>
        @Suppress("UNCHECKED_CAST")
        val favs = values[4] as List<FavoriteEntity>
        @Suppress("UNCHECKED_CAST")
        val hist = values[5] as List<HistoryEntity>
        com.example.ai.SmartPreferenceEngine.buildProfile(
            subscriptions = subs,
            channels = chs,
            movies = mvs,
            series = srs,
            favorites = favs,
            history = hist
        )
    }
        .conflate()
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            com.example.ai.SmartPreferenceEngine.buildProfile(
                subscriptions = emptyList(),
                channels = emptyList(),
                movies = emptyList(),
                series = emptyList(),
                favorites = emptyList(),
                history = emptyList()
            )
        )

    private val _streamingPlatforms = MutableStateFlow<List<StreamingPlatformEntry>>(emptyList())
    val streamingPlatforms: StateFlow<List<StreamingPlatformEntry>> = _streamingPlatforms.asStateFlow()

    private val freeChannelsService = com.example.data.services.FreeChannelsService()
    val freeChannelPresets: List<com.example.data.services.FreeTvSourcePreset> = freeChannelsService.sourcePresets

    private val _freeChannels = MutableStateFlow<List<com.example.data.services.FreeWorldChannel>>(emptyList())
    val freeChannels: StateFlow<List<com.example.data.services.FreeWorldChannel>> = _freeChannels.asStateFlow()

    private val _freeChannelsLoading = MutableStateFlow(false)
    val freeChannelsLoading: StateFlow<Boolean> = _freeChannelsLoading.asStateFlow()

    private val _freeChannelsError = MutableStateFlow<String?>(null)
    val freeChannelsError: StateFlow<String?> = _freeChannelsError.asStateFlow()

    private val freeFavPrefs = appContext.getSharedPreferences("rokhou_free_channels_favs", Context.MODE_PRIVATE)
    private val _freeChannelFavoriteIds = MutableStateFlow<Set<String>>(
        freeFavPrefs.getStringSet("fav_ids", emptySet()).orEmpty().toSet()
    )
    val freeChannelFavoriteIds: StateFlow<Set<String>> = _freeChannelFavoriteIds.asStateFlow()

    private val _adminSnapshot = MutableStateFlow<AdminDashboardSnapshot?>(null)
    val adminSnapshot: StateFlow<AdminDashboardSnapshot?> = _adminSnapshot.asStateFlow()

    private val _diagnostics = MutableStateFlow(DiagnosticsReport())
    val diagnostics: StateFlow<DiagnosticsReport> = _diagnostics.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isDefaultLauncher = MutableStateFlow(false)
    val isDefaultLauncher: StateFlow<Boolean> = _isDefaultLauncher.asStateFlow()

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
        val job = viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = smartIptvEngine.synchronize(subId)
                if (activateIfNewAndSuccess && res.isSuccess) {
                    subRepo.activateAndSetDefaultPreservingOthers(subId)
                }
                onComplete?.invoke(res)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) {
                    com.example.ui.components.SampledBackdropCache.clear()
                    RokhouApplication.trimCoilMemoryCache(appContext, fullClear = true)
                }
                val safeMsg = redactSensitiveCredentials(t.localizedMessage ?: "Erreur technique lors de la lecture")
                onComplete?.invoke(Result.failure(IllegalStateException(safeMsg, t)))
            } finally {
                activeSyncJobs.remove(subId)
            }
        }
        activeSyncJobs[subId] = job
    }

    private fun smartValidateThenSync(
        subId: Long,
        labelPrefix: String,
        activateIfNewAndSuccess: Boolean
    ) {
        val existing = activeSyncJobs[subId]
        if (existing?.isActive == true) {
            _statusBanner.value = "Validation ou synchronisation déjà en cours pour cet abonnement."
            return
        }
        val job = viewModelScope.launch(Dispatchers.IO) {
            try {
                val quickCheck = smartIptvEngine.diagnose(subId)
                quickCheck.onSuccess { msg ->
                    _statusBanner.value = "$labelPrefix prêt : $msg — chargement complet en arrière-plan..."
                }.onFailure { err ->
                    _statusBanner.value = "$labelPrefix enregistré : ${redactSensitiveCredentials(err.localizedMessage ?: "serveur à vérifier")}"
                }
            } finally {
                activeSyncJobs.remove(subId)
            }
            if (dao.getSubscriptionById(subId) == null) return@launch
            launchSyncJob(subId = subId, activateIfNewAndSuccess = activateIfNewAndSuccess) { res ->
                _statusBanner.value = res.fold(
                    onSuccess = { "$labelPrefix synchronisé : $it" },
                    onFailure = { "$labelPrefix ajouté (sync différée) : ${redactSensitiveCredentials(it.localizedMessage ?: "")}" }
                )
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
            setDefault = (dup?.isDefault ?: true),
            verifyBeforeSave = false,
            showLive = payload.showLive,
            showMovies = payload.showMovies,
            showSeries = payload.showSeries
        )
        dao.insertNotification(
            AppNotificationEntity(
                title = "Abonnement reçu par QR",
                body = if (dup != null) "${payload.name} (${payload.type.name}) mis à jour sur la TV." else "${payload.name} (${payload.type.name}) ajouté à la TV.",
                category = "SYNC"
            )
        )
        smartValidateThenSync(subId = id, labelPrefix = "QR LAN", activateIfNewAndSuccess = (dup == null))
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
        viewModelScope.launch(Dispatchers.IO) {
            _streamingPlatforms.value = worldStremioService.inspectStreamingPlatformShortcuts(appContext)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val s = prefsRepo.settingsFlow.first()
            if (s.autoCheckUpdates && s.updateManifestUrl.isNotBlank() && checkCurrentConnectivity()) {
                checkUpdates(manifestUrlOverride = s.updateManifestUrl, manual = false)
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
                val (resolvedUrl, resolvedHeaders) = try {
                    subRepo.resolvePlaybackTarget(
                        subscriptionId = request.subscriptionId,
                        rawUrl = request.streamUrl,
                        mediaType = request.mediaType
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusBanner.value = "Impossible de préparer la lecture : ${redactSensitiveCredentials(e.localizedMessage ?: "erreur réseau")}"
                    return@launch
                }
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

    /**
     * TiviMate-style numeric zapping: channel numbers are 1-based positions in the active
     * live list. Returns the resolved channel name, or null when the number is unknown.
     */
    fun zapChannelByNumber(channelNumber: Int): String? {
        val list = channels.value
        val index = ChannelNumberZap.resolveIndex(channelNumber.toString(), list.size) ?: return null
        val target = list[index]
        clearPlaybackHelp()
        playChannel(target)
        return target.name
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
                onSuccess = { eps ->
                    _selectedSeriesEpisodes.value = eps
                    if (eps.isNotEmpty() && settings.value.newEpisodeRemindersEnabled) {
                        val prevCount = prefsRepo.recordSeriesEpisodeCount(seriesEntity.id, eps.size)
                        if (prevCount in 1 until eps.size) {
                            val diff = eps.size - prevCount
                            val alertTitle = "حلقات جديدة: ${seriesEntity.title}"
                            val alertBody = "تم اكتشاف $diff حلقة جديدة (الإجمالي: ${eps.size})."
                            dao.insertNotification(
                                AppNotificationEntity(
                                    title = alertTitle,
                                    body = alertBody,
                                    category = "EPISODE"
                                )
                            )
                            _statusBanner.value = "$alertTitle • $alertBody"
                        }
                    }
                },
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
        verifyBeforeSave: Boolean = true,
        showLive: Boolean? = null,
        showMovies: Boolean? = null,
        showSeries: Boolean? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Skip redundant pre-auth on NEW subscriptions when autoFullSync runs immediately
                // (avoids double-auth / 429 & halves save latency). Always verify first when editing
                // an existing subscription so bad credentials never overwrite a working one.
                val shouldVerifyFirst = verifyBeforeSave && (!autoFullSync || existingId > 0L)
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
                    verifyBeforeSave = shouldVerifyFirst,
                    showLive = showLive,
                    showMovies = showMovies,
                    showSeries = showSeries
                )
                if (autoFullSync) {
                    if (existingId == 0L && verifyBeforeSave) {
                        smartValidateThenSync(subId = savedId, labelPrefix = "Abonnement", activateIfNewAndSuccess = true)
                    } else {
                        launchSyncJob(subId = savedId, activateIfNewAndSuccess = (existingId == 0L)) { res ->
                            _statusBanner.value = res.fold(
                                onSuccess = { "Synchronisé : $it" },
                                onFailure = { "Enregistré (sync différée) : ${redactSensitiveCredentials(it.localizedMessage ?: "")}" }
                            )
                        }
                    }
                } else {
                    _statusBanner.value = "Abonnement enregistré localement."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) {
                    com.example.ui.components.SampledBackdropCache.clear()
                    RokhouApplication.trimCoilMemoryCache(appContext, fullClear = true)
                }
                _statusBanner.value = "Erreur enregistrement : ${redactSensitiveCredentials(t.localizedMessage ?: "")}"
            }
        }
    }

    fun importM3uLocalFile(name: String, fileUri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(fileUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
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
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) {
                    com.example.ui.components.SampledBackdropCache.clear()
                    RokhouApplication.trimCoilMemoryCache(appContext, fullClear = true)
                }
                _statusBanner.value = "Erreur import M3U : ${redactSensitiveCredentials(t.localizedMessage ?: "")}"
            }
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

    fun cancelSync(subId: Long) {
        val job = activeSyncJobs.remove(subId)
        if (job != null) {
            job.cancel()
            _statusBanner.value = "Synchronisation annulée."
        } else if (subId == 0L && activeSyncJobs.isNotEmpty()) {
            activeSyncJobs.values.forEach { it.cancel() }
            activeSyncJobs.clear()
            _statusBanner.value = "Synchronisation annulée."
        }
    }

    fun syncMoviesAndSeriesOnly(subId: Long) {
        activeSyncJobs.remove(subId)?.cancel()
        val job = viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = subRepo.syncMoviesAndSeriesOnly(subId)
                _statusBanner.value = res.fold(
                    onSuccess = { "Actualisation Films & Séries : $it" },
                    onFailure = { "Échec Films & Séries : ${it.localizedMessage}" }
                )
            } finally {
                activeSyncJobs.remove(subId)
            }
        }
        activeSyncJobs[subId] = job
    }

    fun toggleSubscriptionActive(sub: SubscriptionEntity) {
        viewModelScope.launch { subRepo.toggleActive(sub) }
    }

    fun updateSubscriptionSections(
        subId: Long,
        showLive: Boolean,
        showMovies: Boolean,
        showSeries: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            subRepo.updateSubscriptionSections(subId, showLive, showMovies, showSeries)
        }
    }

    fun activateOnlySubscription(subId: Long) {
        // Cancel stale sync requests belonging to other subscriptions before switching active source.
        val staleIds = activeSyncJobs.keys.filter { it != subId }
        staleIds.forEach { oldId ->
            activeSyncJobs.remove(oldId)?.cancel()
        }
        viewModelScope.launch {
            subRepo.activateOnly(subId)
            _statusBanner.value = "Abonnement actif sélectionné."
        }
    }

    fun setDefaultSubscription(subId: Long) {
        viewModelScope.launch { subRepo.setDefault(subId) }
    }

    fun deleteSubscription(subId: Long) {
        activeSyncJobs.remove(subId)?.cancel()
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
            val id = try {
                subRepo.saveSubscription(
                    existingId = dup?.id ?: 0L,
                    name = pending.payload.name,
                    type = pending.payload.type,
                    serverUrl = pending.payload.serverUrl,
                    username = pending.payload.username,
                    password = pending.payload.password,
                    macAddress = pending.payload.macAddress,
                    setDefault = (dup?.isDefault ?: true),
                    verifyBeforeSave = false,
                    showLive = pending.payload.showLive,
                    showMovies = pending.payload.showMovies,
                    showSeries = pending.payload.showSeries
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Save failed: restore pending state and do NOT consume the relay token
                _pendingInternetQrTransfer.value = pending
                _internetQrState.value = _internetQrState.value.copy(
                    errorMessage = "Échec d'enregistrement local — jeton non consommé."
                )
                _statusBanner.value = "Erreur sauvegarde QR : ${redactSensitiveCredentials(e.localizedMessage ?: "erreur interne")}"
                return@launch
            }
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
            smartValidateThenSync(subId = id, labelPrefix = "QR Internet", activateIfNewAndSuccess = (dup == null))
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

    fun addUserProfile(name: String) {
        viewModelScope.launch { prefsRepo.addUserProfile(name) }
    }

    fun removeUserProfile(name: String) {
        viewModelScope.launch { prefsRepo.removeUserProfile(name) }
    }

    fun updateEconomyMode(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateEconomyMode(enabled) }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val defaultHome = withContext(Dispatchers.IO) {
                InstalledAppsRepository.isDefaultHomeLauncher(appContext)
            }
            _isDefaultLauncher.value = defaultHome
            val apps = InstalledAppsRepository.loadInstalledApps(appContext)
            _installedApps.value = apps
        }
    }

    fun refreshDefaultLauncherStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            _isDefaultLauncher.value = InstalledAppsRepository.isDefaultHomeLauncher(appContext)
        }
    }

    fun openHomeSettings() {
        val opened = InstalledAppsRepository.openHomeSettings(appContext)
        if (!opened) {
            _statusBanner.value = "Paramètres d'écran d'accueil indisponibles sur cet appareil."
        }
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        val ok = InstalledAppsRepository.launchApp(appContext, app.packageName, preferTv = app.isTvApp)
        if (ok) {
            viewModelScope.launch {
                prefsRepo.recordRecentApp(app.packageName)
                prefsRepo.incrementAppUsage(app.packageName)
            }
        } else {
            _statusBanner.value = "Impossible d'ouvrir ${app.label}."
        }
    }

    fun togglePinApp(packageName: String) {
        viewModelScope.launch { prefsRepo.togglePinnedApp(packageName) }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch { prefsRepo.toggleHiddenApp(packageName) }
    }

    fun toggleLockedApp(packageName: String) {
        viewModelScope.launch { prefsRepo.toggleLockedApp(packageName) }
    }

    fun updateAppSortMode(mode: String) {
        viewModelScope.launch { prefsRepo.updateAppSortMode(mode) }
    }

    fun updateAppFoldersJson(json: String) {
        viewModelScope.launch { prefsRepo.updateAppFoldersJson(json) }
    }

    fun updateManualAppOrder(packages: List<String>) {
        viewModelScope.launch { prefsRepo.updateManualAppOrder(packages) }
    }

    fun updateIntroDurationSec(sec: Int) {
        viewModelScope.launch { prefsRepo.updateIntroDurationSec(sec) }
    }

    fun updateScreensaver(enabled: Boolean, timeoutMin: Int? = null) {
        viewModelScope.launch { prefsRepo.updateScreensaver(enabled, timeoutMin) }
    }

    fun updateFontScaleFactor(scale: Float) {
        viewModelScope.launch { prefsRepo.updateFontScaleFactor(scale) }
    }

    fun updateReduceEffects(reduce: Boolean) {
        viewModelScope.launch { prefsRepo.updateReduceEffects(reduce) }
    }

    private val _weatherSnapshot = MutableStateFlow<com.example.data.launcher.WeatherSnapshot?>(null)
    val weatherSnapshot: StateFlow<com.example.data.launcher.WeatherSnapshot?> = _weatherSnapshot.asStateFlow()

    fun updateWeatherCityAndFetch(city: String) {
        viewModelScope.launch {
            prefsRepo.updateWeatherCity(city)
            if (city.isBlank()) {
                _weatherSnapshot.value = null
                return@launch
            }
            com.example.data.launcher.WeatherService.fetchForCity(city).fold(
                onSuccess = { snap -> _weatherSnapshot.value = snap },
                onFailure = {
                    _statusBanner.value = "تعذر تحديث الطقس حالياً — سيتم عرض اسم المدينة فقط."
                }
            )
        }
    }

    suspend fun exportLauncherConfigJson(): String = backupManager.exportLauncherConfigJson()

    fun importLauncherConfigJson(rawJson: String) {
        viewModelScope.launch {
            val res = backupManager.importLauncherConfigJson(rawJson)
            _statusBanner.value = res.getOrElse { "ملف الإعدادات غير صالح." }
        }
    }

    fun toggleWatchLater(mediaType: String, itemId: String) {
        viewModelScope.launch {
            prefsRepo.toggleWatchLater(mediaType, itemId)
        }
    }

    fun updateSmartSuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateSmartSuggestionsEnabled(enabled)
        }
    }

    fun updateNewEpisodeRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateNewEpisodeRemindersEnabled(enabled)
        }
    }

    fun openAppInfo(packageName: String) {
        if (!InstalledAppsRepository.openAppInfo(appContext, packageName)) {
            _statusBanner.value = "Informations de l'application indisponibles."
        }
    }

    fun resetSafeSettingsPreserveSubs() {
        viewModelScope.launch {
            prefsRepo.resetSafeSettings()
            _statusBanner.value = "Paramètres d'interface réinitialisés (abonnements conservés)."
        }
    }

    fun clearAllCachesPreserveCatalog() {
        viewModelScope.launch {
            val freedKb = withContext(Dispatchers.IO) {
                com.example.data.launcher.DeviceMonitorHelper.safeCleanupTempCache(appContext)
            }
            _statusBanner.value = if (freedKb > 0L) {
                "تم تنظيف $freedKb KB من الكاش المؤقت (تم الحفاظ على جميع الاشتراكات والمفضلة)."
            } else {
                "تم تنظيف الكاش والذاكرة المؤقتة (الاشتراكات والمفضلة محفوظة)."
            }
            runDiagnostics()
        }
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

    fun checkUpdates(manifestUrlOverride: String? = null, manual: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val latestSettings = prefsRepo.settingsFlow.first()
            val url = (manifestUrlOverride ?: latestSettings.updateManifestUrl).trim()
            if (url.isBlank()) {
                _updateResult.value = UpdateCheckResult.NotConfigured
                if (manual) {
                    _statusBanner.value = when (latestSettings.language) {
                        AppLanguage.AR -> "أضف رابط بيان التحديث الرسمي (HTTPS) أولاً."
                        AppLanguage.EN -> "Enter an official HTTPS update manifest URL first."
                        AppLanguage.FR -> "Renseignez d'abord l'URL HTTPS du manifeste officiel."
                    }
                }
                return@launch
            }
            if (!manual && !checkCurrentConnectivity()) {
                return@launch
            }
            if (manual) {
                _updateDialogDismissed.value = false
            }
            val res = updateManager.checkForUpdates(url)
            _updateResult.value = res
            prefsRepo.markUpdateCheck()
            when (res) {
                is UpdateCheckResult.Available -> {
                    val cached = updateManager.findVerifiedCachedApk(res.info)
                    if (cached != null && _updateInstallState.value.verifiedApk?.absolutePath != cached.absolutePath) {
                        _updateInstallState.value = com.example.data.services.UpdateInstallState(
                            isDownloading = false,
                            progressPercent = 100,
                            verifiedApk = cached,
                            needsInstallPermission = !updateManager.canRequestPackageInstalls()
                        )
                    }
                    val alreadyNotified = com.example.data.services.UpdateNotificationHelper
                        .lastNotifiedVersionCode(appContext) == res.info.versionCode
                    if (!alreadyNotified || manual) {
                        dao.insertNotification(
                            AppNotificationEntity(
                                title = "Nouvelle mise à jour disponible",
                                body = "Actuelle : ${BuildConfig.VERSION_NAME} → Nouvelle : ${res.info.versionName}",
                                category = "UPDATE"
                            )
                        )
                        com.example.data.services.UpdateNotificationHelper.showUpdateAvailableNotification(
                            context = appContext,
                            info = res.info,
                            language = latestSettings.language,
                            force = manual
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> if (manual) {
                    _statusBanner.value = when (latestSettings.language) {
                        AppLanguage.AR -> "تطبيقك محدث على آخر إصدار (${BuildConfig.VERSION_NAME})."
                        AppLanguage.EN -> "Your app is up to date (${BuildConfig.VERSION_NAME})."
                        AppLanguage.FR -> "L'application est à jour (${BuildConfig.VERSION_NAME})."
                    }
                }
                is UpdateCheckResult.Error -> if (manual) {
                    _statusBanner.value = res.message
                }
                UpdateCheckResult.NotConfigured -> Unit
            }
        }
    }

    fun requestOpenUpdateDialog() {
        _updateDialogDismissed.value = false
    }

    fun deferUpdate(versionCode: Int) {
        viewModelScope.launch {
            _updateDialogDismissed.value = true
            prefsRepo.markUpdateCheck(versionDeferred = versionCode)
            _statusBanner.value = when (settings.value.language) {
                AppLanguage.AR -> "تم تأجيل التحديث لوقت لاحق."
                AppLanguage.EN -> "Update postponed for later."
                AppLanguage.FR -> "Mise à jour reportée à plus tard."
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateDialogDismissed.value = true
    }

    fun downloadAndInstallUpdate(info: com.example.data.services.AppUpdateInfo) {
        if (_updateInstallState.value.isDownloading) return
        viewModelScope.launch {
            _updateInstallState.value = com.example.data.services.UpdateInstallState(
                isDownloading = true,
                progressPercent = 0
            )
            val res = updateManager.downloadAndVerifyPackage(info) { pct ->
                _updateInstallState.value = _updateInstallState.value.copy(progressPercent = pct)
            }
            res.fold(
                onSuccess = { file ->
                    val needsPerm = !updateManager.canRequestPackageInstalls()
                    _updateInstallState.value = com.example.data.services.UpdateInstallState(
                        isDownloading = false,
                        progressPercent = 100,
                        verifiedApk = file,
                        needsInstallPermission = needsPerm
                    )
                    if (!needsPerm) {
                        val launched = updateManager.launchApkInstaller(file)
                        if (launched.isFailure) {
                            _updateInstallState.value = _updateInstallState.value.copy(
                                errorMessage = "APK vérifié, mais impossible d'ouvrir l'installeur Android."
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _updateInstallState.value = com.example.data.services.UpdateInstallState(
                        isDownloading = false,
                        errorMessage = err.localizedMessage ?: "Échec du téléchargement ou de la vérification de sécurité."
                    )
                }
            )
        }
    }

    fun openUnknownSourcesSettings() {
        runCatching {
            appContext.startActivity(updateManager.buildUnknownSourcesSettingsIntent())
        }
    }

    fun retryLaunchVerifiedApk() {
        val apk = _updateInstallState.value.verifiedApk ?: return
        val needsPerm = !updateManager.canRequestPackageInstalls()
        _updateInstallState.value = _updateInstallState.value.copy(needsInstallPermission = needsPerm)
        if (!needsPerm) {
            updateManager.launchApkInstaller(apk).onFailure {
                _updateInstallState.value = _updateInstallState.value.copy(
                    errorMessage = "تعذر تشغيل مثبت النظام لهذا الملف."
                )
            }
        }
    }

    fun loadFreeChannelsPreset(preset: com.example.data.services.FreeTvSourcePreset) {
        viewModelScope.launch {
            _freeChannelsLoading.value = true
            _freeChannelsError.value = null
            val res = freeChannelsService.fetchChannelsFromPreset(preset)
            res.fold(
                onSuccess = { list ->
                    _freeChannels.value = list
                },
                onFailure = { err ->
                    _freeChannels.value = emptyList()
                    _freeChannelsError.value = err.localizedMessage ?: "تعذر تحميل القنوات المجانية حالياً."
                }
            )
            _freeChannelsLoading.value = false
        }
    }

    fun toggleFreeChannelFavorite(ch: com.example.data.services.FreeWorldChannel) {
        val next = _freeChannelFavoriteIds.value.toMutableSet()
        if (!next.add(ch.id)) next.remove(ch.id)
        _freeChannelFavoriteIds.value = next
        freeFavPrefs.edit().putStringSet("fav_ids", next).apply()
    }

    fun playFreeChannel(ch: com.example.data.services.FreeWorldChannel) {
        playDirectStream(
            title = ch.name,
            subtitle = listOf(ch.category.labelAr, ch.country, ch.language).filter { it.isNotBlank() }.joinToString(" • "),
            streamUrl = ch.streamUrl,
            mediaType = "LIVE",
            posterUrl = ch.logoUrl
        )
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
                        val client = com.example.data.iptv.IptvNetworkPool.deriveClient(
                            connectTimeoutSec = 5L,
                            readTimeoutSec = 8L,
                            writeTimeoutSec = 5L,
                            callTimeoutSec = 10L
                        )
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

    // ==================== AI Hub & Smart Subscription Doctor ====================
    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

    private val _aiChatLoading = MutableStateFlow(false)
    val aiChatLoading: StateFlow<Boolean> = _aiChatLoading.asStateFlow()

    private val _aiChatError = MutableStateFlow<String?>(null)
    val aiChatError: StateFlow<String?> = _aiChatError.asStateFlow()

    private val _aiRecsState = MutableStateFlow<AiLoadState<List<AiRecommendationItem>>>(AiLoadState.Idle)
    val aiRecsState: StateFlow<AiLoadState<List<AiRecommendationItem>>> = _aiRecsState.asStateFlow()

    private val _doctorReport = MutableStateFlow<SubscriptionDoctorReport?>(null)
    val doctorReport: StateFlow<SubscriptionDoctorReport?> = _doctorReport.asStateFlow()

    private val _doctorRunning = MutableStateFlow(false)
    val doctorRunning: StateFlow<Boolean> = _doctorRunning.asStateFlow()

    private val _doctorAiState = MutableStateFlow<AiLoadState<AiDoctorDiagnosis>>(AiLoadState.Idle)
    val doctorAiState: StateFlow<AiLoadState<AiDoctorDiagnosis>> = _doctorAiState.asStateFlow()

    private val _smartSearchIntentState = MutableStateFlow<AiLoadState<com.example.ai.SmartSearchIntent>>(AiLoadState.Idle)
    val smartSearchIntentState: StateFlow<AiLoadState<com.example.ai.SmartSearchIntent>> = _smartSearchIntentState.asStateFlow()

    private val _playbackHelpState = MutableStateFlow<AiLoadState<com.example.ai.PlaybackTroubleshootingAdvice>>(AiLoadState.Idle)
    val playbackHelpState: StateFlow<AiLoadState<com.example.ai.PlaybackTroubleshootingAdvice>> = _playbackHelpState.asStateFlow()

    private val _mediaTranslationState = MutableStateFlow<AiLoadState<com.example.ai.AiMediaTranslation>>(AiLoadState.Idle)
    val mediaTranslationState: StateFlow<AiLoadState<com.example.ai.AiMediaTranslation>> = _mediaTranslationState.asStateFlow()

    private val _epgTranslationState = MutableStateFlow<AiLoadState<com.example.ai.AiMediaTranslation>>(AiLoadState.Idle)
    val epgTranslationState: StateFlow<AiLoadState<com.example.ai.AiMediaTranslation>> = _epgTranslationState.asStateFlow()

    private val _playerCaptionState = MutableStateFlow<AiLoadState<String>>(AiLoadState.Idle)
    val playerCaptionState: StateFlow<AiLoadState<String>> = _playerCaptionState.asStateFlow()

    private val translationCache = mutableMapOf<String, com.example.ai.AiMediaTranslation>()

    private fun buildLibrarySnapshot(): String = buildString {
        val topCh = channels.value.take(20).joinToString(", ") { it.name }
        val topMov = movies.value.take(20).joinToString(", ") { it.title }
        val topSer = series.value.take(15).joinToString(", ") { it.title }
        append("Subscriptions: ${subscriptions.value.size} (active: ${subscriptions.value.count { it.isActive }}). ")
        append("Totals: ${channels.value.size} live, ${movies.value.size} movies, ${series.value.size} series. ")
        if (topCh.isNotBlank()) append("Sample Live: $topCh. ")
        if (topMov.isNotBlank()) append("Sample Movies: $topMov. ")
        if (topSer.isNotBlank()) append("Sample Series: $topSer.")
    }

    fun sendContextualAiMessage(sectionLabel: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _aiChatLoading.value) return
        val historySnapshot = _aiChatMessages.value
        val userMsg = AiChatMessage(id = "u_${System.currentTimeMillis()}", isUser = true, text = clean)
        val botId = "a_${System.currentTimeMillis() + 1}"
        _aiChatError.value = null
        _aiChatLoading.value = true
        _aiChatMessages.value = historySnapshot + userMsg + AiChatMessage(id = botId, isUser = false, text = "", isStreaming = true)

        val profileSummary = com.example.ai.SmartPreferenceEngine.buildProfile(
            subscriptions = subscriptions.value,
            channels = channels.value,
            movies = movies.value,
            series = series.value,
            favorites = favorites.value,
            history = history.value
        ).toPromptSummary()
        val libContext = buildLibrarySnapshot()

        viewModelScope.launch {
            try {
                val finalText = aiEngine.streamContextualReply(
                    sectionLabel = sectionLabel,
                    profileSummary = profileSummary,
                    libraryContext = libContext,
                    history = historySnapshot,
                    userMessage = clean,
                    onPartial = { partial ->
                        _aiChatMessages.value = _aiChatMessages.value.map {
                            if (it.id == botId) it.copy(text = partial, isStreaming = true) else it
                        }
                    }
                )
                _aiChatMessages.value = _aiChatMessages.value.map {
                    if (it.id == botId) it.copy(text = finalText, isStreaming = false) else it
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Contextual AI chat failed", e)
                _aiChatMessages.value = _aiChatMessages.value.filterNot { it.id == botId && it.text.isBlank() }
                    .map { if (it.id == botId) it.copy(isStreaming = false) else it }
                _aiChatError.value = RokhouAiEngine.readableError(e)
            } finally {
                _aiChatLoading.value = false
            }
        }
    }

    fun analyzeSmartSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2 || _smartSearchIntentState.value is AiLoadState.Loading) return
        _smartSearchIntentState.value = AiLoadState.Loading
        val sampleCats = (channels.value.map { it.category } + movies.value.map { it.genre } + series.value.map { it.genre })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(30)
        val langCode = settings.value.language.code
        viewModelScope.launch {
            try {
                val intent = aiEngine.parseSmartSearchIntent(clean, sampleCats, langCode)
                _smartSearchIntentState.value = AiLoadState.Success(intent)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Smart search intent failed", e)
                _smartSearchIntentState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun clearSmartSearchIntent() {
        _smartSearchIntentState.value = AiLoadState.Idle
    }

    fun diagnosePlaybackIssue(title: String, mediaType: String, errorDetail: String, hasBackupSource: Boolean) {
        if (_playbackHelpState.value is AiLoadState.Loading) return
        _playbackHelpState.value = AiLoadState.Loading
        val langCode = settings.value.language.code
        viewModelScope.launch {
            try {
                val advice = aiEngine.diagnosePlaybackFailure(title, mediaType, errorDetail, hasBackupSource, langCode)
                _playbackHelpState.value = AiLoadState.Success(advice)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Playback AI help failed", e)
                _playbackHelpState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun clearPlaybackHelp() {
        _playbackHelpState.value = AiLoadState.Idle
    }

    fun translateMediaItem(
        title: String,
        originalText: String,
        mediaType: String,
        category: String,
        targetLang: String
    ) {
        val key = "$mediaType|$title|${targetLang.lowercase()}"
        translationCache[key]?.let { cached ->
            _mediaTranslationState.value = AiLoadState.Success(cached)
            return
        }
        _mediaTranslationState.value = AiLoadState.Loading
        viewModelScope.launch {
            try {
                val res = aiEngine.translateAndBriefMedia(title, originalText, mediaType, category, targetLang)
                translationCache[key] = res
                _mediaTranslationState.value = AiLoadState.Success(res)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Media AI translation failed", e)
                _mediaTranslationState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun clearMediaTranslation() {
        _mediaTranslationState.value = AiLoadState.Idle
    }

    fun translateLiveEpg(
        channelName: String,
        programTitle: String,
        nextProgram: String,
        category: String,
        targetLang: String
    ) {
        val combined = buildString {
            if (programTitle.isNotBlank()) append("Now: $programTitle. ")
            if (nextProgram.isNotBlank()) append("Next: $nextProgram.")
        }.trim()
        val key = "EPG|$channelName|$programTitle|${targetLang.lowercase()}"
        translationCache[key]?.let { cached ->
            _epgTranslationState.value = AiLoadState.Success(cached)
            return
        }
        _epgTranslationState.value = AiLoadState.Loading
        viewModelScope.launch {
            try {
                val res = aiEngine.translateAndBriefMedia(
                    title = programTitle.ifBlank { channelName },
                    originalText = combined,
                    mediaType = "LIVE TV EPG",
                    category = category,
                    targetLang = targetLang
                )
                translationCache[key] = res
                _epgTranslationState.value = AiLoadState.Success(res)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "EPG AI translation failed", e)
                _epgTranslationState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun clearEpgTranslation() {
        _epgTranslationState.value = AiLoadState.Idle
    }

    fun translatePlayerCaption(text: String, targetLang: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _playerCaptionState.value = AiLoadState.Loading
        viewModelScope.launch {
            try {
                val translated = aiEngine.translateQuickLine(clean, targetLang)
                _playerCaptionState.value = AiLoadState.Success(translated)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Player AI caption failed", e)
                _playerCaptionState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun clearPlayerCaption() {
        _playerCaptionState.value = AiLoadState.Idle
    }

    fun sendAiChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _aiChatLoading.value) return
        val historySnapshot = _aiChatMessages.value
        val userMsg = AiChatMessage(id = "u_${System.currentTimeMillis()}", isUser = true, text = clean)
        val botId = "a_${System.currentTimeMillis() + 1}"
        _aiChatError.value = null
        _aiChatLoading.value = true
        _aiChatMessages.value = historySnapshot + userMsg + AiChatMessage(id = botId, isUser = false, text = "", isStreaming = true)

        val libContext = buildString {
            val topCh = channels.value.take(20).joinToString(", ") { it.name }
            val topMov = movies.value.take(20).joinToString(", ") { it.title }
            val topSer = series.value.take(15).joinToString(", ") { it.title }
            append("Subscriptions: ${subscriptions.value.size} (active: ${subscriptions.value.count { it.isActive }}). ")
            append("Totals: ${channels.value.size} live, ${movies.value.size} movies, ${series.value.size} series. ")
            if (topCh.isNotBlank()) append("Sample Live: $topCh. ")
            if (topMov.isNotBlank()) append("Sample Movies: $topMov. ")
            if (topSer.isNotBlank()) append("Sample Series: $topSer.")
        }

        viewModelScope.launch {
            try {
                val finalText = aiEngine.streamChatReply(
                    history = historySnapshot,
                    userMessage = clean,
                    libraryContext = libContext,
                    onPartial = { partial ->
                        _aiChatMessages.value = _aiChatMessages.value.map {
                            if (it.id == botId) it.copy(text = partial, isStreaming = true) else it
                        }
                    }
                )
                _aiChatMessages.value = _aiChatMessages.value.map {
                    if (it.id == botId) it.copy(text = finalText, isStreaming = false) else it
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "AI chat failed", e)
                _aiChatMessages.value = _aiChatMessages.value.filterNot { it.id == botId && it.text.isBlank() }
                    .map { if (it.id == botId) it.copy(isStreaming = false) else it }
                _aiChatError.value = RokhouAiEngine.readableError(e)
            } finally {
                _aiChatLoading.value = false
            }
        }
    }

    fun clearAiChat() {
        _aiChatMessages.value = emptyList()
        _aiChatError.value = null
    }

    fun generateAiRecommendations(mood: String) {
        if (_aiRecsState.value is AiLoadState.Loading) return
        _aiRecsState.value = AiLoadState.Loading
        val langCode = settings.value.language.code
        val sampleTitles = buildList {
            movies.value.take(22).forEach { add("[MOVIE] ${it.title} (${it.genre})") }
            series.value.take(15).forEach { add("[SERIES] ${it.title} (${it.genre})") }
            channels.value.take(8).forEach { add("[LIVE] ${it.name} (${it.category})") }
        }
        viewModelScope.launch {
            try {
                val recs = aiEngine.curateRecommendations(mood, langCode, sampleTitles)
                _aiRecsState.value = AiLoadState.Success(recs)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "AI recommendations failed", e)
                _aiRecsState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
            }
        }
    }

    fun runSmartDoctor(subId: Long) {
        if (_doctorRunning.value) return
        _doctorRunning.value = true
        _doctorReport.value = null
        _doctorAiState.value = AiLoadState.Idle
        val langCode = settings.value.language.code
        viewModelScope.launch {
            try {
                val report = subRepo.diagnoseSubscriptionSmart(subId)
                _doctorReport.value = report
                _doctorAiState.value = AiLoadState.Loading
                try {
                    val diag = aiEngine.analyzeSubscriptionReport(report, langCode)
                    _doctorAiState.value = AiLoadState.Success(diag)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("MainViewModel", "AI doctor analysis failed", e)
                    _doctorAiState.value = AiLoadState.Error(RokhouAiEngine.readableError(e))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Smart doctor probe failed", e)
                _doctorAiState.value = AiLoadState.Error(e.localizedMessage ?: "Diagnostic impossible")
            } finally {
                _doctorRunning.value = false
            }
        }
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
