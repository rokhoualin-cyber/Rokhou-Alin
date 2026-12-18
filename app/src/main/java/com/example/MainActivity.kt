package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.InterfaceMode
import com.example.i18n.LocalStrings
import com.example.i18n.RokhouStrings
import com.example.i18n.StringsProvider
import com.example.player.PlaybackRequest
import com.example.player.RokhouPlayerScreen
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.RokhouGoldenCrownIcon
import com.example.ui.components.RokhouRoyalLogo
import com.example.ui.components.RoyalBackdropLayer
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RoyalIntroOverlay
import com.example.ui.components.WallpaperCatalog
import com.example.ui.components.WallpaperLibrarySheet
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CountriesRankingScreen
import com.example.ui.screens.DailyWorldScreen
import com.example.ui.screens.DocumentaryScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KidsScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.QrTransferScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.ReplayScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SportScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WorldScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRich
import com.example.ui.theme.RokhouProTheme
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleGold
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppDestination(val icon: ImageVector, val testTag: String) {
    HOME(Icons.Default.Home, "nav_home"),
    LIVE_TV(Icons.Default.LiveTv, "nav_live_tv"),
    MOVIES(Icons.Default.Movie, "nav_movies"),
    SERIES(Icons.Default.Tv, "nav_series"),
    SPORT(Icons.Default.SportsSoccer, "nav_sport"),
    KIDS(Icons.Default.ChildCare, "nav_kids"),
    REPLAY(Icons.Default.Replay, "nav_replay"),
    FAVORITES(Icons.Default.Favorite, "nav_favorites"),
    HISTORY(Icons.Default.History, "nav_history"),
    SEARCH(Icons.Default.Search, "nav_search"),
    SUBSCRIPTIONS(Icons.Default.Subscriptions, "nav_subscriptions"),
    STORE(Icons.Default.ShoppingBag, "nav_store"),
    SETTINGS(Icons.Default.Settings, "nav_settings"),
    SUPPORT(Icons.Default.SupportAgent, "nav_support"),
    QR_TRANSFER(Icons.Default.QrCode2, "nav_qr_transfer"),
    ADMIN(Icons.Default.AdminPanelSettings, "nav_admin"),
    WORLD(Icons.Default.Public, "nav_world"),
    DAILY_WORLD(Icons.Default.Newspaper, "nav_daily_world"),
    COUNTRIES(Icons.Default.Flag, "nav_countries"),
    RADIO(Icons.Default.Radio, "nav_radio"),
    QURAN(Icons.Default.AutoStories, "nav_quran"),
    RAMADAN(Icons.Default.NightsStay, "nav_ramadan"),
    GAMES(Icons.Default.SportsEsports, "nav_games"),
    DOCUMENTARY(Icons.Default.Explore, "nav_documentary");

    fun label(strings: RokhouStrings): String = when (this) {
        HOME -> strings.menuHome
        LIVE_TV -> strings.menuLiveTv
        MOVIES -> strings.menuMovies
        SERIES -> strings.menuSeries
        SPORT -> strings.menuSport
        KIDS -> strings.menuKids
        REPLAY -> strings.menuReplay
        FAVORITES -> strings.menuFavorites
        HISTORY -> strings.menuHistory
        SEARCH -> strings.menuSearch
        SUBSCRIPTIONS -> strings.menuSubscriptions
        STORE -> strings.menuStore
        SETTINGS -> strings.menuSettings
        SUPPORT -> strings.menuSupport
        QR_TRANSFER -> strings.qrTransferTitle
        ADMIN -> strings.menuAdmin
        WORLD -> strings.menuWorld
        DAILY_WORLD -> strings.menuDailyWorld
        COUNTRIES -> strings.menuCountries
        RADIO -> strings.menuRadio
        QURAN -> strings.menuQuran
        RAMADAN -> strings.menuRamadan
        GAMES -> strings.menuGames
        DOCUMENTARY -> strings.menuDocumentary
    }

    companion object {
        val mainMenuRubrics = listOf(
            HOME, LIVE_TV, MOVIES, SERIES, SPORT, KIDS, DOCUMENTARY, REPLAY,
            DAILY_WORLD, WORLD, COUNTRIES, RADIO, QURAN, RAMADAN, GAMES,
            FAVORITES, HISTORY, SEARCH, SUBSCRIPTIONS, STORE, SETTINGS, SUPPORT
        )
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val rokhouApp = application as RokhouApplication
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory(rokhouApp))
            RokhouAppRoot(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RokhouAppRoot(
    viewModel: MainViewModel,
    skipIntroOverride: Boolean = false
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val parentalUnlocked by viewModel.parentalUnlocked.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val movies by viewModel.movies.collectAsStateWithLifecycle()
    val series by viewModel.series.collectAsStateWithLifecycle()
    val liveCategories by viewModel.liveCategories.collectAsStateWithLifecycle()
    val vodCategories by viewModel.vodCategories.collectAsStateWithLifecycle()
    val seriesCategories by viewModel.seriesCategories.collectAsStateWithLifecycle()
    val replayPrograms by viewModel.replayPrograms.collectAsStateWithLifecycle()
    val epgPrograms by viewModel.epgPrograms.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val licenses by viewModel.licenses.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val selectedSeries by viewModel.selectedSeries.collectAsStateWithLifecycle()
    val selectedSeriesEpisodes by viewModel.selectedSeriesEpisodes.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val updateResult by viewModel.updateResult.collectAsStateWithLifecycle()
    val adminSnapshot by viewModel.adminSnapshot.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val qrSessionState by viewModel.qrSessionState.collectAsStateWithLifecycle()
    val internetQrState by viewModel.internetQrState.collectAsStateWithLifecycle()
    val pendingInternetQrTransfer by viewModel.pendingInternetQrTransfer.collectAsStateWithLifecycle()
    val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()
    val radioLoading by viewModel.radioLoading.collectAsStateWithLifecycle()
    val radioError by viewModel.radioError.collectAsStateWithLifecycle()
    val stremioAddons by viewModel.stremioAddons.collectAsStateWithLifecycle()
    val stremioCatalogItems by viewModel.stremioCatalogItems.collectAsStateWithLifecycle()
    val stremioStreams by viewModel.stremioStreams.collectAsStateWithLifecycle()
    val stremioLoading by viewModel.stremioLoading.collectAsStateWithLifecycle()
    val stremioError by viewModel.stremioError.collectAsStateWithLifecycle()
    val quranVerses by viewModel.quranVerses.collectAsStateWithLifecycle()
    val quranLoading by viewModel.quranLoading.collectAsStateWithLifecycle()
    val quranError by viewModel.quranError.collectAsStateWithLifecycle()
    val worldNews by viewModel.worldNews.collectAsStateWithLifecycle()
    val worldNewsLoading by viewModel.worldNewsLoading.collectAsStateWithLifecycle()
    val worldNewsError by viewModel.worldNewsError.collectAsStateWithLifecycle()
    val podcastEpisodes by viewModel.podcastEpisodes.collectAsStateWithLifecycle()
    val podcastError by viewModel.podcastError.collectAsStateWithLifecycle()
    val sportMatches by viewModel.sportMatches.collectAsStateWithLifecycle()
    val sportMatchesLoading by viewModel.sportMatchesLoading.collectAsStateWithLifecycle()
    val sportMatchesError by viewModel.sportMatchesError.collectAsStateWithLifecycle()
    val openWorldStreams by viewModel.openWorldStreams.collectAsStateWithLifecycle()
    val openWorldLoading by viewModel.openWorldLoading.collectAsStateWithLifecycle()
    val openWorldError by viewModel.openWorldError.collectAsStateWithLifecycle()

    val strings = remember(settings.language) { StringsProvider.get(settings.language) }
    val layoutDirection = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showAllMenuSheet by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var previewBackdrop by remember { mutableStateOf<Pair<BackdropStyle, String>?>(null) }
    var showParentalUnlockDialog by remember { mutableStateOf(false) }
    var parentalPinError by remember { mutableStateOf<String?>(null) }
    var introDone by rememberSaveable { mutableStateOf(skipIntroOverride) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val isSensitiveLocked = settings.parentalPinConfigured && settings.protectSensitiveSettings && !parentalUnlocked

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(settings.autoRotateWallpaper, showWallpaperSheet, previewBackdrop) {
        if (settings.autoRotateWallpaper && !showWallpaperSheet && previewBackdrop == null) {
            while (true) {
                delay(60_000L)
                val list = WallpaperCatalog.wallpapers
                if (list.isNotEmpty()) {
                    val curIdx = list.indexOfFirst { it.id == settings.selectedWallpaperId }
                    val nextSpec = list[(curIdx + 1) % list.size]
                    viewModel.updateWallpaperSelection(nextSpec.legacyStyle, nextSpec.id)
                }
            }
        }
    }

    LaunchedEffect(destination) {
        if (destination == AppDestination.SUPPORT || destination == AppDestination.SETTINGS) {
            viewModel.runDiagnostics()
        }
    }

    if (destination != AppDestination.HOME && activePlayback == null) {
        BackHandler {
            destination = AppDestination.HOME
        }
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        RokhouProTheme(isLightIvoryTheme = settings.isLightIvoryTheme) {
            Box(modifier = Modifier.fillMaxSize()) {
                RoyalBackdropLayer(
                    backdropStyle = previewBackdrop?.first ?: settings.backdropStyle,
                    selectedWallpaperId = previewBackdrop?.second ?: settings.selectedWallpaperId,
                    activeRubricKey = destination.name,
                    isLightTheme = settings.isLightIvoryTheme
                )

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 840.dp || settings.interfaceMode == InterfaceMode.TV_DPAD
                    val isExpandedSidebar = maxWidth >= 1020.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = {
                            SnackbarHost(snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = CinemaSurface,
                                    contentColor = SilverCrisp,
                                    actionColor = SubtleGold,
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        },
                        bottomBar = {
                            if (!useRail && activePlayback == null) {
                                RokhouBottomNavBar(
                                    current = destination,
                                    strings = strings,
                                    onSelect = { destination = it },
                                    onOpenMoreMenu = { showAllMenuSheet = true }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail && activePlayback == null) {
                                RokhouSideNavigationRail(
                                    current = destination,
                                    strings = strings,
                                    expanded = isExpandedSidebar,
                                    onSelect = { destination = it }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                when (destination) {
                                    AppDestination.HOME -> HomeScreen(
                                        settings = settings,
                                        isOnline = isOnline,
                                        subscriptions = subscriptions,
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        favorites = favorites,
                                        history = history,
                                        notifications = notifications,
                                        onNavigateSearch = { destination = AppDestination.SEARCH },
                                        onNavigateSubscriptions = { destination = AppDestination.SUBSCRIPTIONS },
                                        onNavigateQrTransfer = { destination = AppDestination.QR_TRANSFER },
                                        onNavigateSettings = { destination = AppDestination.SETTINGS },
                                        onOpenWallpapers = { showWallpaperSheet = true },
                                        onNavigateRubricKey = { key ->
                                            val mapped = if (key == "DIRECT") {
                                                AppDestination.LIVE_TV
                                            } else {
                                                enumValues<AppDestination>().firstOrNull { it.name == key }
                                            }
                                            mapped?.let { destination = it }
                                        },
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onResumeHistory = viewModel::resumeHistory,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onMarkNotificationsRead = viewModel::markAllNotificationsRead,
                                        streamingPlatforms = remember { viewModel.inspectStreamingPlatformShortcuts() },
                                        onLaunchStreamingPlatform = viewModel::launchCompatiblePlatform
                                    )

                                    AppDestination.LIVE_TV -> LiveTvScreen(
                                        channels = channels,
                                        subscriptions = subscriptions,
                                        favorites = favorites,
                                        history = history,
                                        epgPrograms = epgPrograms,
                                        persistedCategories = liveCategories,
                                        networkTimeoutSec = settings.networkTimeoutSec,
                                        isFullscreenPlayerActive = activePlayback != null,
                                        onResolvePreviewTarget = viewModel::resolvePreviewTarget,
                                        onPlayFullscreen = viewModel::playChannel,
                                        onToggleFavorite = { ch ->
                                            viewModel.toggleFavorite(
                                                "LIVE", ch.id, ch.subscriptionId,
                                                ch.name, ch.category, ch.logoUrl, ch.streamUrl
                                            )
                                        },
                                        onGoSubscriptions = { destination = AppDestination.SUBSCRIPTIONS }
                                    )

                                    AppDestination.MOVIES -> MoviesScreen(
                                        movies = movies,
                                        subscriptions = subscriptions,
                                        persistedCategories = vodCategories,
                                        favorites = favorites,
                                        history = history,
                                        onPlayMovie = viewModel::playMovie,
                                        onToggleFavorite = { m ->
                                            viewModel.toggleFavorite(
                                                "VOD", m.id, m.subscriptionId,
                                                m.title, m.genre, m.posterUrl, m.streamUrl
                                            )
                                        }
                                    )

                                    AppDestination.SERIES -> SeriesScreen(
                                        series = series,
                                        subscriptions = subscriptions,
                                        persistedCategories = seriesCategories,
                                        selectedSeries = selectedSeries,
                                        episodes = selectedSeriesEpisodes,
                                        favorites = favorites,
                                        history = history,
                                        onOpenSeries = viewModel::openSeriesDetails,
                                        onCloseSeries = viewModel::closeSeriesDetails,
                                        onPlayEpisode = { s, ep -> viewModel.playEpisode(s, ep) },
                                        onToggleFavorite = { s ->
                                            viewModel.toggleFavorite(
                                                "SERIES", s.id, s.subscriptionId,
                                                s.title, s.genre, s.posterUrl, ""
                                            )
                                        }
                                    )

                                    AppDestination.SPORT -> SportScreen(
                                        channels = channels,
                                        favorites = favorites,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavorite = { ch ->
                                            viewModel.toggleFavorite(
                                                "LIVE", ch.id, ch.subscriptionId,
                                                ch.name, ch.category, ch.logoUrl, ch.streamUrl
                                            )
                                        },
                                        sportLeagues = viewModel.supportedSportLeagues,
                                        sportMatches = sportMatches,
                                        matchesLoading = sportMatchesLoading,
                                        matchesError = sportMatchesError,
                                        onLoadMatches = viewModel::loadSportMatches
                                    )

                                    AppDestination.KIDS -> KidsScreen(
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        favorites = favorites,
                                        parentalLocked = settings.parentalPinConfigured && settings.blockAdultContent && !parentalUnlocked,
                                        onUnlockParental = { showParentalUnlockDialog = true },
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite
                                    )

                                    AppDestination.DOCUMENTARY -> DocumentaryScreen(
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        favorites = favorites,
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onOpenSubscriptions = { destination = AppDestination.SUBSCRIPTIONS },
                                        onOpenWorldDocs = { destination = AppDestination.WORLD }
                                    )

                                    AppDestination.REPLAY -> ReplayScreen(
                                        replayPrograms = replayPrograms,
                                        onPlayReplay = viewModel::playReplay
                                    )

                                    AppDestination.FAVORITES -> FavoritesScreen(
                                        favorites = favorites,
                                        onOpenFavorite = { fav ->
                                            when (fav.mediaType) {
                                                "LIVE" -> {
                                                    val ch = channels.firstOrNull { it.id == fav.itemId }
                                                    if (ch != null) viewModel.playChannel(ch)
                                                    else if (fav.streamUrl.isNotBlank()) {
                                                        viewModel.resumeHistory(
                                                            com.example.data.local.HistoryEntity(
                                                                key = fav.key,
                                                                mediaType = "LIVE",
                                                                itemId = fav.itemId,
                                                                subscriptionId = fav.subscriptionId,
                                                                title = fav.title,
                                                                subtitle = fav.subtitle,
                                                                posterUrl = fav.posterUrl,
                                                                streamUrl = fav.streamUrl
                                                            )
                                                        )
                                                    }
                                                }
                                                "VOD" -> {
                                                    val m = movies.firstOrNull { it.id == fav.itemId }
                                                    if (m != null) viewModel.playMovie(m)
                                                    else if (fav.streamUrl.isNotBlank()) {
                                                        viewModel.resumeHistory(
                                                            com.example.data.local.HistoryEntity(
                                                                key = fav.key,
                                                                mediaType = "VOD",
                                                                itemId = fav.itemId,
                                                                subscriptionId = fav.subscriptionId,
                                                                title = fav.title,
                                                                subtitle = fav.subtitle,
                                                                posterUrl = fav.posterUrl,
                                                                streamUrl = fav.streamUrl
                                                            )
                                                        )
                                                    }
                                                }
                                                "SERIES" -> series.firstOrNull { it.id == fav.itemId }?.let {
                                                    viewModel.openSeriesDetails(it)
                                                    destination = AppDestination.SERIES
                                                }
                                            }
                                        },
                                        onRemoveFavorite = { fav ->
                                            viewModel.toggleFavorite(
                                                fav.mediaType, fav.itemId, fav.subscriptionId,
                                                fav.title, fav.subtitle, fav.posterUrl, fav.streamUrl
                                            )
                                        }
                                    )

                                    AppDestination.HISTORY -> HistoryScreen(
                                        history = history,
                                        onResume = viewModel::resumeHistory,
                                        onDeleteItem = viewModel::deleteHistoryItem,
                                        onClearAll = viewModel::clearAllHistory
                                    )

                                    AppDestination.SEARCH -> SearchScreen(
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        subscriptions = subscriptions,
                                        onSearchEpg = viewModel::searchEpg,
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onPlayReplay = viewModel::playReplay
                                    )

                                    AppDestination.SUBSCRIPTIONS -> SubscriptionsScreen(
                                        subscriptions = subscriptions,
                                        syncProgress = syncProgress,
                                        isSensitiveLocked = isSensitiveLocked,
                                        onRequestUnlock = { showParentalUnlockDialog = true },
                                        onTestConnection = viewModel::testSubscriptionConnection,
                                        onSaveSubscription = { id, name, type, url, user, pass, mac, extra, isDef ->
                                            viewModel.saveAndSyncSubscription(id, name, type, url, user, pass, mac, extra, isDef)
                                        },
                                        onImportM3uFile = viewModel::importM3uLocalFile,
                                        onVerifySample = viewModel::verifySubscriptionSample,
                                        onSyncFull = viewModel::syncSubscriptionFull,
                                        onToggleActive = viewModel::toggleSubscriptionActive,
                                        onActivateOnly = viewModel::activateOnlySubscription,
                                        onSetDefault = viewModel::setDefaultSubscription,
                                        onDelete = viewModel::deleteSubscription,
                                        onOpenQrTransfer = { destination = AppDestination.QR_TRANSFER },
                                        onSaveWithoutTest = { id, name, type, url, user, pass, mac, extra, isDef ->
                                            viewModel.saveAndSyncSubscription(
                                                existingId = id,
                                                name = name,
                                                type = type,
                                                serverUrl = url,
                                                username = user,
                                                password = pass,
                                                macAddress = mac,
                                                extraParams = extra,
                                                setDefault = isDef,
                                                autoFullSync = false,
                                                verifyBeforeSave = false
                                            )
                                        }
                                    )

                                    AppDestination.STORE -> StoreScreen(
                                        offers = viewModel.storeOffers,
                                        licenses = licenses,
                                        onActivateCode = viewModel::activateLicenseCode,
                                        onSelectOffer = viewModel::requestOfferCheckout,
                                        onOpenSupport = { destination = AppDestination.SUPPORT }
                                    )

                                    AppDestination.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        parentalUnlocked = parentalUnlocked,
                                        updateResult = updateResult,
                                        diagnostics = diagnostics,
                                        totalCatalogItems = channels.size + movies.size + series.size,
                                        onUpdateLanguage = viewModel::updateLanguage,
                                        onUpdateLightTheme = viewModel::updateLightTheme,
                                        onOpenWallpaperLibrary = { showWallpaperSheet = true },
                                        onResetOriginalBackdrop = viewModel::resetBackdropToDefault,
                                        onUpdateAutoRotateWallpaper = viewModel::updateAutoRotateWallpaper,
                                        onUpdateInterfaceMode = viewModel::updateInterfaceMode,
                                        onUpdateIntroAnim = viewModel::updateIntroAnimation,
                                        onUpdateVideoQuality = viewModel::updateVideoQuality,
                                        onUpdatePlayerEngine = viewModel::updatePlayerEngine,
                                        onUpdateAudioLang = viewModel::updateAudioLang,
                                        onUpdateSubtitleLang = viewModel::updateSubtitleLang,
                                        onUpdateNetworkTimeout = viewModel::updateNetworkTimeout,
                                        onUpdateAutoReconnect = viewModel::updateAutoReconnect,
                                        onUpdateAllowMetered = viewModel::updateAllowMetered,
                                        onUpdateProfileName = viewModel::updateProfileName,
                                        onUpdateNotifications = viewModel::updateNotificationsEnabled,
                                        onUpdateAutoUpdates = viewModel::updateAutoCheckUpdates,
                                        onUpdateBlockAdult = viewModel::updateBlockAdult,
                                        onUpdateProtectSensitive = viewModel::updateProtectSensitiveSettings,
                                        onSetPin = viewModel::setOrChangePin,
                                        onVerifyPin = viewModel::verifyPinAndUnlock,
                                        onLockParental = viewModel::lockParentalSession,
                                        onRemovePin = viewModel::removeParentalPin,
                                        onClearCache = viewModel::clearCatalogCache,
                                        onExportBackup = viewModel::exportBackup,
                                        onImportBackup = viewModel::importBackup,
                                        onUpdateManifestUrl = viewModel::updateManifestUrl,
                                        onCheckUpdates = viewModel::checkUpdates,
                                        onDeferUpdate = viewModel::deferUpdate,
                                        onOpenSubscriptions = { destination = AppDestination.SUBSCRIPTIONS },
                                        onOpenQrTransfer = { destination = AppDestination.QR_TRANSFER },
                                        onOpenSupport = { destination = AppDestination.SUPPORT },
                                        onOpenAdmin = { destination = AppDestination.ADMIN }
                                    )

                                    AppDestination.SUPPORT -> SupportScreen(
                                        diagnostics = diagnostics,
                                        logs = diagnosticLogs,
                                        onRunDiagnostics = viewModel::runDiagnostics,
                                        onClearCache = viewModel::clearCatalogCache,
                                        onClearLogs = viewModel::clearDiagnosticLogs
                                    )

                                    AppDestination.QR_TRANSFER -> QrTransferScreen(
                                        sessionState = qrSessionState,
                                        savedSubscriptions = subscriptions,
                                        onStartReceiver = viewModel::startQrReceiverSession,
                                        onStopReceiver = viewModel::stopQrReceiverSession,
                                        onSendToTv = viewModel::sendSubscriptionToTv,
                                        configuredRelayUrl = settings.qrRelayUrl,
                                        internetSessionState = internetQrState,
                                        pendingInternetTransfer = pendingInternetQrTransfer,
                                        onSaveRelayUrl = viewModel::updateQrRelayUrl,
                                        onStartInternetRelay = viewModel::startInternetQrRelaySession,
                                        onStopInternetRelay = { viewModel.stopInternetQrRelaySession(clearConfirmed = true) },
                                        onConfirmInternetTransfer = viewModel::confirmInternetQrTransfer,
                                        onRejectInternetTransfer = viewModel::rejectInternetQrTransfer
                                    )

                                    AppDestination.ADMIN -> AdminScreen(
                                        initialAdminUrl = settings.adminApiUrl,
                                        snapshot = adminSnapshot,
                                        onConnect = viewModel::connectAdminConsole
                                    )

                                    AppDestination.WORLD -> WorldScreen(
                                        addons = stremioAddons,
                                        catalogItems = stremioCatalogItems,
                                        streams = stremioStreams,
                                        isLoading = stremioLoading,
                                        errorMessage = stremioError,
                                        platforms = remember { viewModel.inspectCompatiblePlatforms() },
                                        onConnectAddon = viewModel::connectStremioAddon,
                                        onDeleteAddon = viewModel::deleteStremioAddon,
                                        onBrowseCatalog = viewModel::browseStremioCatalog,
                                        onLoadStreams = viewModel::loadStremioStreams,
                                        onClearStreams = viewModel::clearStremioStreams,
                                        onPlayStream = { title, sub, url, poster ->
                                            viewModel.playDirectStream(title, sub, url, "VOD", poster)
                                        },
                                        onLaunchPlatform = viewModel::launchCompatiblePlatform,
                                        openPlaylists = viewModel.openPublicPlaylists,
                                        openStreams = openWorldStreams,
                                        openStreamsLoading = openWorldLoading,
                                        openStreamsError = openWorldError,
                                        onLoadOpenStreams = viewModel::loadOpenWorldStreams
                                    )

                                    AppDestination.DAILY_WORLD -> DailyWorldScreen(
                                        channels = channels,
                                        newsItems = worldNews,
                                        isLoading = worldNewsLoading,
                                        errorMessage = worldNewsError,
                                        onLoadNewsFeed = viewModel::loadDailyWorldFeed,
                                        onPlayChannel = viewModel::playChannel
                                    )

                                    AppDestination.COUNTRIES -> CountriesRankingScreen(
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        }
                                    )

                                    AppDestination.RADIO -> RadioScreen(
                                        stations = radioStations,
                                        isLoading = radioLoading,
                                        errorMessage = radioError,
                                        onLoadQuranRadios = viewModel::loadQuranRadios,
                                        onSearchWorldRadios = viewModel::searchWorldRadios,
                                        onAddCustomStation = viewModel::addCustomRadioStation,
                                        onToggleFavorite = viewModel::toggleRadioFavorite,
                                        onDeleteStation = viewModel::deleteRadioStation,
                                        podcastEpisodes = podcastEpisodes,
                                        podcastError = podcastError,
                                        onLoadPodcastFeed = viewModel::loadPodcastFeed
                                    )

                                    AppDestination.QURAN -> QuranScreen(
                                        lastSurahNumber = settings.lastQuranSurah,
                                        bookmarksCsv = settings.quranBookmarksCsv,
                                        verses = quranVerses,
                                        isLoading = quranLoading,
                                        errorMessage = quranError,
                                        onLoadSurah = viewModel::loadQuranSurah,
                                        onToggleBookmark = viewModel::toggleQuranBookmark
                                    )

                                    AppDestination.RAMADAN -> RamadanScreen(
                                        selectedCityId = settings.ramadanCityId,
                                        imsakNotifyEnabled = settings.ramadanImsakNotify,
                                        iftarNotifyEnabled = settings.ramadanIftarNotify,
                                        onSelectCity = viewModel::updateRamadanCity,
                                        onUpdateNotifications = viewModel::updateRamadanNotifications,
                                        onTriggerNotification = viewModel::triggerRamadanNotification,
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onOpenQuran = { destination = AppDestination.QURAN }
                                    )

                                    AppDestination.GAMES -> GamesScreen(
                                        bestQuizScore = settings.gameBestQuizScore,
                                        bestMemoryMoves = settings.gameBestMemoryMoves,
                                        totalWins = settings.gameWinsCount,
                                        onRecordQuizScore = viewModel::recordQuizBestScore,
                                        onRecordMemoryMoves = viewModel::recordMemoryBestMoves,
                                        onIncrementWin = viewModel::incrementGameWins
                                    )
                                }
                            }
                        }
                    }
                }

                // Fullscreen Media3 Player Overlay
                activePlayback?.let { req ->
                    val currentIdx = if (req.mediaType == "LIVE") channels.indexOfFirst { it.id == req.itemId } else -1
                    val hasNextEp = remember(req, selectedSeriesEpisodes) {
                        if (req.mediaType != "EPISODE" || req.seriesDbId.isBlank()) {
                            false
                        } else {
                            val eps = selectedSeriesEpisodes.filter { it.seriesDbId == req.seriesDbId }
                            val idx = eps.indexOfFirst { it.id == req.itemId }
                            idx >= 0 && idx + 1 < eps.size
                        }
                    }
                    RokhouPlayerScreen(
                        request = req,
                        preferredQuality = settings.videoQuality,
                        preferredAudio = settings.audioLangPref,
                        preferredSubtitle = settings.subtitleLangPref,
                        networkTimeoutSec = settings.networkTimeoutSec,
                        autoReconnect = settings.autoReconnectStream,
                        hasPreviousChannel = currentIdx > 0,
                        hasNextChannel = currentIdx in 0 until channels.lastIndex,
                        hasNextEpisode = hasNextEp,
                        onPreviousChannel = { viewModel.switchChannel(-1) },
                        onNextChannel = { viewModel.switchChannel(1) },
                        onNextEpisode = viewModel::playNextEpisode,
                        onSaveProgress = { pos, dur -> viewModel.savePlaybackProgress(req, pos, dur) },
                        onBack = viewModel::closePlayer
                    )
                }

                // Wallpaper Library & Live Preview Sheet
                if (showWallpaperSheet) {
                    WallpaperLibrarySheet(
                        currentStyle = settings.backdropStyle,
                        currentWallpaperId = settings.selectedWallpaperId,
                        autoRotateWallpaper = settings.autoRotateWallpaper,
                        activeRubricKey = destination.name,
                        language = settings.language,
                        onPreviewChange = { style, wallpaperId ->
                            previewBackdrop = if (style != null && wallpaperId != null) {
                                style to wallpaperId
                            } else {
                                null
                            }
                        },
                        onSelectBackdrop = { style, wallpaperId ->
                            viewModel.updateWallpaperSelection(style, wallpaperId)
                            val title = WallpaperCatalog.byId(wallpaperId)
                                ?.title(settings.language) ?: style.label(settings.language)
                            viewModel.showBanner("Fond d'écran enregistré : $title")
                        },
                        onToggleAutoRotate = viewModel::updateAutoRotateWallpaper,
                        onResetOriginal = {
                            viewModel.resetBackdropToDefault()
                            showWallpaperSheet = false
                        },
                        onDismiss = {
                            previewBackdrop = null
                            showWallpaperSheet = false
                        }
                    )
                }

                // Complete Rubric Menu Sheet for Compact Mobile Navigation
                if (showAllMenuSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showAllMenuSheet = false },
                        containerColor = CinemaObsidian,
                        contentColor = SilverCrisp,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RokhouGoldenCrownIcon(size = 20.dp)
                                    Text(
                                        text = "${strings.brandTitle} • Menu Complet",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = CrimsonDeep.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = destination.label(strings),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            val allItems = AppDestination.mainMenuRubrics + listOf(
                                AppDestination.QR_TRANSFER,
                                AppDestination.ADMIN
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(148.dp),
                                modifier = Modifier
                                    .height(380.dp)
                                    .testTag("all_menu_grid"),
                                contentPadding = PaddingValues(bottom = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(allItems) { dest ->
                                    val isCurrent = destination == dest
                                    RoyalGlassCard(
                                        highlightCrimson = isCurrent,
                                        onClick = {
                                            destination = dest
                                            showAllMenuSheet = false
                                        },
                                        contentPadding = PaddingValues(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("drawer_${dest.testTag}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isCurrent) CrimsonDeep else CinemaNoir.copy(alpha = 0.75f))
                                                    .border(
                                                        1.dp,
                                                        if (isCurrent) SubtleGold.copy(alpha = 0.75f) else SilverBorder,
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = dest.icon,
                                                    contentDescription = dest.label(strings),
                                                    tint = if (isCurrent) SubtleGold else SilverText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = dest.label(strings),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isCurrent) SilverCrisp else SilverText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showParentalUnlockDialog) {
                    ParentalPinDialog(
                        title = strings.parentalLockedTitle,
                        isCreateMode = false,
                        errorMessage = parentalPinError,
                        onConfirmPin = { pin ->
                            scope.launch {
                                if (viewModel.verifyPinAndUnlock(pin)) {
                                    parentalPinError = null
                                    showParentalUnlockDialog = false
                                } else {
                                    parentalPinError = strings.wrongPin
                                }
                            }
                        },
                        onDismiss = {
                            parentalPinError = null
                            showParentalUnlockDialog = false
                        }
                    )
                }

                // Short skippable Royal Blood startup intro
                RoyalIntroOverlay(
                    visible = settings.introAnimationEnabled && !introDone,
                    onFinish = { introDone = true }
                )
            }
        }
    }
}

@Composable
private fun RokhouSideNavigationRail(
    current: AppDestination,
    strings: RokhouStrings,
    expanded: Boolean = true,
    onSelect: (AppDestination) -> Unit
) {
    val sidebarShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    Surface(
        color = Color.Transparent,
        shape = sidebarShape,
        modifier = Modifier
            .fillMaxHeight()
            .width(if (expanded) 216.dp else 86.dp)
            .padding(vertical = 8.dp)
            .clip(sidebarShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CinemaNoir.copy(alpha = 0.96f),
                        CinemaObsidian.copy(alpha = 0.94f),
                        Color(0xFF13090E).copy(alpha = 0.95f)
                    )
                )
            )
            .border(1.dp, SilverBorder, sidebarShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 14.dp, horizontal = if (expanded) 10.dp else 6.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (expanded) {
                RokhouRoyalLogo(
                    compact = true,
                    showSubtitle = true,
                    onClick = { onSelect(AppDestination.HOME) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("rail_brand_logo")
                )
            } else {
                var logoFocused by remember { mutableStateOf(false) }
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .padding(bottom = 6.dp)
                        .onFocusChanged { logoFocused = it.isFocused }
                        .clickable { onSelect(AppDestination.HOME) }
                        .testTag("rail_brand_logo")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_rokhou_royal_1797342858333),
                        contentDescription = strings.brandTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(
                                if (logoFocused) 2.dp else 1.5.dp,
                                if (logoFocused) CrimsonGlow else SubtleGold.copy(alpha = 0.90f),
                                CircleShape
                            )
                    )
                    RokhouGoldenCrownIcon(size = 18.dp)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp, horizontal = 4.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(CrimsonDeep.copy(alpha = 0.85f), SubtleGold.copy(alpha = 0.35f), Color.Transparent)
                        )
                    )
            )

            (AppDestination.mainMenuRubrics + AppDestination.QR_TRANSFER).forEach { dest ->
                val selected = current == dest
                var isFocused by remember { mutableStateOf(false) }
                val itemShape = RoundedCornerShape(16.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(itemShape)
                        .background(
                            when {
                                selected -> Brush.horizontalGradient(
                                    listOf(CrimsonDeep.copy(alpha = 0.92f), CrimsonRich.copy(alpha = 0.58f))
                                )
                                isFocused -> Brush.horizontalGradient(
                                    listOf(CinemaSurface.copy(alpha = 0.95f), CrimsonRich.copy(alpha = 0.25f))
                                )
                                else -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .then(
                            when {
                                isFocused -> Modifier.border(1.6.dp, SubtleGold, itemShape)
                                selected -> Modifier.border(1.dp, CrimsonGlow.copy(alpha = 0.65f), itemShape)
                                else -> Modifier
                            }
                        )
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable { onSelect(dest) }
                        .padding(horizontal = if (expanded) 10.dp else 4.dp, vertical = 8.dp)
                        .testTag(dest.testTag)
                ) {
                    if (selected || isFocused) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isFocused) SilverCrisp else SubtleGold)
                        )
                    } else if (expanded) {
                        Spacer(Modifier.width(3.5.dp))
                    }
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label(strings),
                        tint = when {
                            isFocused -> SubtleGold
                            selected -> SilverCrisp
                            else -> SilverMuted
                        },
                        modifier = Modifier.size(21.dp)
                    )
                    if (expanded) {
                        Text(
                            text = dest.label(strings),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected || isFocused) SilverCrisp else SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RokhouBottomNavBar(
    current: AppDestination,
    strings: RokhouStrings,
    onSelect: (AppDestination) -> Unit,
    onOpenMoreMenu: () -> Unit
) {
    val primaryTabs = listOf(
        AppDestination.HOME,
        AppDestination.LIVE_TV,
        AppDestination.MOVIES,
        AppDestination.SERIES
    )
    val isMoreSelected = current !in primaryTabs

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, CrimsonDeep.copy(alpha = 0.65f), SubtleGold.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
        )
        NavigationBar(
            containerColor = CinemaNoir.copy(alpha = 0.96f),
            contentColor = SilverCrisp
        ) {
            primaryTabs.forEach { dest ->
                NavigationBarItem(
                    selected = current == dest,
                    onClick = { onSelect(dest) },
                    icon = { Icon(dest.icon, contentDescription = dest.label(strings)) },
                    label = {
                        Text(
                            text = dest.label(strings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = SubtleGold,
                        selectedTextColor = SilverCrisp,
                        indicatorColor = CrimsonDeep,
                        unselectedIconColor = SilverMuted,
                        unselectedTextColor = SilverMuted
                    ),
                    modifier = Modifier.testTag(dest.testTag)
                )
            }
            NavigationBarItem(
                selected = isMoreSelected,
                onClick = onOpenMoreMenu,
                icon = { Icon(Icons.Default.Menu, contentDescription = "Menu") },
                label = { Text("Menu", maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SubtleGold,
                    selectedTextColor = SilverCrisp,
                    indicatorColor = CrimsonDeep,
                    unselectedIconColor = SilverMuted,
                    unselectedTextColor = SilverMuted
                ),
                modifier = Modifier.testTag("nav_more_menu")
            )
        }
    }
}
