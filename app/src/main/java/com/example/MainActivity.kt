package com.example

import android.app.UiModeManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.components.LocalSpectralPalette
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.ProvideAnimatedSpectralPalette
import com.example.ui.components.RokhouGoldenCrownIcon
import com.example.ui.components.RokhouRoyalLogo
import com.example.ui.components.RoyalBackdropLayer
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RoyalIntroOverlay
import com.example.ui.components.FloatingSmartAiPill
import com.example.ui.components.GlobalAiAssistantSheet
import com.example.ui.components.WallpaperCatalog
import com.example.ui.components.WallpaperLibrarySheet
import com.example.ai.configureAppCheck
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AiHubScreen
import com.example.ui.screens.AiHubTab
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.CountriesRankingScreen
import com.example.ui.screens.DailyWorldScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DocumentaryScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FreeChannelsScreen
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
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WorldScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.RokhouSapphireCrest
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.screens.StoreScreen
import com.example.ui.theme.RokhouProTheme
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBlueMid
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.theme.RoyalPurpleGlow
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppDestination(val icon: ImageVector, val testTag: String) {
    HOME(Icons.Default.Home, "nav_home"),
    AI_HUB(Icons.Default.AutoAwesome, "nav_ai_hub"),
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
    DOCUMENTARY(Icons.Default.Explore, "nav_documentary"),
    APPS(Icons.Default.Apps, "nav_apps"),
    DIAGNOSTICS(Icons.Default.Speed, "nav_diagnostics"),
    FREE_CHANNELS(Icons.Default.Public, "nav_free_channels"),
    STORE(Icons.Default.ShoppingBag, "nav_store");

    fun label(strings: RokhouStrings): String = when (this) {
        HOME -> strings.menuHome
        AI_HUB -> "الذكاء AI"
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
        APPS -> strings.menuApps
        DIAGNOSTICS -> strings.menuDiagnostics
        FREE_CHANNELS -> "قنوات مجانية"
        STORE -> strings.menuStore
    }

    companion object {
        val primaryMenuRubrics = listOf(
            HOME, LIVE_TV, MOVIES, SERIES, SETTINGS, SUBSCRIPTIONS, FAVORITES, SEARCH
        )
        val secondaryMenuRubrics = listOf(
            APPS, AI_HUB, FREE_CHANNELS, SPORT, KIDS, DOCUMENTARY, REPLAY,
            DAILY_WORLD, WORLD, COUNTRIES, RADIO, QURAN, RAMADAN, GAMES,
            HISTORY, STORE, DIAGNOSTICS, SUPPORT, QR_TRANSFER
        )
        val mainMenuRubrics = listOf(
            HOME, APPS, AI_HUB, LIVE_TV, FREE_CHANNELS, MOVIES, SERIES, SPORT, KIDS, DOCUMENTARY, REPLAY,
            DAILY_WORLD, WORLD, COUNTRIES, RADIO, QURAN, RAMADAN, GAMES,
            FAVORITES, HISTORY, SEARCH, SUBSCRIPTIONS, STORE, DIAGNOSTICS, SETTINGS, SUPPORT
        )
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val rokhouApp = application as RokhouApplication
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory(rokhouApp))
            LaunchedEffect(intent?.getBooleanExtra(com.example.data.services.UpdateNotificationHelper.EXTRA_OPEN_UPDATE_DIALOG, false)) {
                if (intent?.getBooleanExtra(com.example.data.services.UpdateNotificationHelper.EXTRA_OPEN_UPDATE_DIALOG, false) == true) {
                    viewModel.checkUpdates(manual = true)
                }
            }
            RokhouAppRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val aiChatLoading by viewModel.aiChatLoading.collectAsStateWithLifecycle()
    val aiChatError by viewModel.aiChatError.collectAsStateWithLifecycle()
    val aiRecsState by viewModel.aiRecsState.collectAsStateWithLifecycle()
    val doctorReport by viewModel.doctorReport.collectAsStateWithLifecycle()
    val doctorRunning by viewModel.doctorRunning.collectAsStateWithLifecycle()
    val doctorAiState by viewModel.doctorAiState.collectAsStateWithLifecycle()
    val smartSearchIntentState by viewModel.smartSearchIntentState.collectAsStateWithLifecycle()
    val playbackHelpState by viewModel.playbackHelpState.collectAsStateWithLifecycle()
    val mediaTranslationState by viewModel.mediaTranslationState.collectAsStateWithLifecycle()
    val epgTranslationState by viewModel.epgTranslationState.collectAsStateWithLifecycle()
    val playerCaptionState by viewModel.playerCaptionState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isDefaultLauncher by viewModel.isDefaultLauncher.collectAsStateWithLifecycle()
    val updateInstallState by viewModel.updateInstallState.collectAsStateWithLifecycle()
    val updateDialogDismissed by viewModel.updateDialogDismissed.collectAsStateWithLifecycle()
    val freeChannels by viewModel.freeChannels.collectAsStateWithLifecycle()
    val freeChannelsLoading by viewModel.freeChannelsLoading.collectAsStateWithLifecycle()
    val freeChannelsError by viewModel.freeChannelsError.collectAsStateWithLifecycle()
    val freeChannelFavoriteIds by viewModel.freeChannelFavoriteIds.collectAsStateWithLifecycle()
    val licenses by viewModel.licenses.collectAsStateWithLifecycle()
    val smartProfile by viewModel.smartProfile.collectAsStateWithLifecycle()
    val streamingPlatforms by viewModel.streamingPlatforms.collectAsStateWithLifecycle()

    val strings = remember(settings.language) { StringsProvider.get(settings.language) }
    val layoutDirection = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = androidx.compose.ui.platform.LocalContext.current

    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var navBackStack by remember { mutableStateOf(listOf(AppDestination.HOME)) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    fun navigateTo(target: AppDestination) {
        if (target == destination) return
        val updated = if (target == AppDestination.HOME) {
            listOf(AppDestination.HOME)
        } else {
            (navBackStack.filterNot { it == target } + target).takeLast(12)
        }
        navBackStack = updated
        destination = target
    }

    fun navigateBack(): Boolean {
        if (navBackStack.size > 1) {
            val popped = navBackStack.dropLast(1)
            navBackStack = popped
            destination = popped.last()
            return true
        }
        if (destination != AppDestination.HOME) {
            navBackStack = listOf(AppDestination.HOME)
            destination = AppDestination.HOME
            return true
        }
        return false
    }

    var aiInitialTab by remember { mutableStateOf(AiHubTab.CONCIERGE) }
    var aiDoctorSubId by remember { mutableStateOf<Long?>(null) }
    var showGlobalAiSheet by remember { mutableStateOf(false) }

    val isTelevisionDevice = remember(context) {
        val uiMode = context.getSystemService(UiModeManager::class.java)?.currentModeType
        uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature("android.software.leanback")
    }

    var showAllMenuSheet by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showControlCenterSheet by remember { mutableStateOf(false) }
    var showScreensaver by remember { mutableStateOf(false) }
    var lastUserActivityMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var previewBackdrop by remember { mutableStateOf<Pair<BackdropStyle, String>?>(null) }
    var showParentalUnlockDialog by remember { mutableStateOf(false) }
    var parentalPinError by remember { mutableStateOf<String?>(null) }
    var introDone by rememberSaveable { mutableStateOf(skipIntroOverride) }
    val weatherSnap by viewModel.weatherSnapshot.collectAsStateWithLifecycle()
    val weatherSummaryText = remember(weatherSnap, settings.language) {
        val snap = weatherSnap ?: return@remember null
        val staleTag = if (snap.isStale()) " (~)" else ""
        "${snap.temperatureC.toInt()}°C ${snap.conditionLabel(settings.language)}$staleTag"
    }

    // Auto-trigger luxury screensaver after configured inactivity timeout (never during playback or intro).
    LaunchedEffect(
        settings.screensaverEnabled,
        settings.screensaverTimeoutMin,
        activePlayback,
        introDone,
        showScreensaver,
        lastUserActivityMs
    ) {
        if (!settings.screensaverEnabled || activePlayback != null || !introDone || showScreensaver) {
            return@LaunchedEffect
        }
        val timeoutMs = settings.screensaverTimeoutMin.coerceIn(1, 30) * 60_000L
        val elapsed = (System.currentTimeMillis() - lastUserActivityMs).coerceAtLeast(0L)
        val remaining = (timeoutMs - elapsed).coerceAtLeast(1_000L)
        kotlinx.coroutines.delay(remaining)
        if (settings.screensaverEnabled && activePlayback == null && introDone) {
            showScreensaver = true
        }
    }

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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultLauncherStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(destination) {
        when (destination) {
            AppDestination.SUPPORT, AppDestination.SETTINGS, AppDestination.DIAGNOSTICS -> {
                viewModel.runDiagnostics()
                viewModel.refreshDefaultLauncherStatus()
            }
            AppDestination.APPS -> {
                viewModel.refreshInstalledApps()
            }
            else -> Unit
        }
    }

    if (activePlayback == null && !showGlobalAiSheet && !showAllMenuSheet && !showWallpaperSheet && !showParentalUnlockDialog) {
        BackHandler {
            if (!navigateBack()) {
                showExitConfirmDialog = true
            }
        }
    }

    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scaledDensity = remember(baseDensity, settings.fontScaleFactor) {
        androidx.compose.ui.unit.Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScaleFactor
        )
    }
    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides layoutDirection,
        androidx.compose.ui.platform.LocalDensity provides scaledDensity
    ) {
        RokhouProTheme(isLightIvoryTheme = settings.isLightIvoryTheme) {
            ProvideAnimatedSpectralPalette(activeRubricKey = destination.name) {
            Box(modifier = Modifier.fillMaxSize()) {
                RoyalBackdropLayer(
                    backdropStyle = previewBackdrop?.first ?: settings.backdropStyle,
                    selectedWallpaperId = previewBackdrop?.second ?: settings.selectedWallpaperId,
                    activeRubricKey = destination.name,
                    isLightTheme = settings.isLightIvoryTheme,
                    economyMode = settings.economyMode
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val now = System.currentTimeMillis()
                                    // Avoid invalidating the whole root composition for every pointer-move event.
                                    if (now - lastUserActivityMs >= 750L) {
                                        lastUserActivityMs = now
                                    }
                                }
                            }
                        }
                        .onPreviewKeyEvent {
                            val now = System.currentTimeMillis()
                            if (now - lastUserActivityMs >= 250L) {
                                lastUserActivityMs = now
                            }
                            false
                        }
                ) {
                    val useRail = isTelevisionDevice || maxWidth >= 840.dp || settings.interfaceMode == InterfaceMode.TV_DPAD
                    val isExpandedSidebar = maxWidth >= 1020.dp
                    val instantSwitch = isTelevisionDevice ||
                        settings.economyMode ||
                        settings.reduceEffects ||
                        settings.interfaceMode == InterfaceMode.TV_DPAD

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = {
                            SnackbarHost(snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = RoyalSurfaceElevated,
                                    contentColor = SilverCrisp,
                                    actionColor = SoftGold,
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        },
                        bottomBar = {
                            if (!useRail && activePlayback == null) {
                                RokhouBottomNavBar(
                                    current = destination,
                                    strings = strings,
                                    onSelect = { navigateTo(it) },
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
                                    onSelect = { navigateTo(it) }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Crossfade(
                                    targetState = destination,
                                    animationSpec = tween(durationMillis = if (instantSwitch) 0 else 150),
                                    label = "screen_spectral_xfade"
                                ) { activeDest ->
                                when (activeDest) {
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
                                        onNavigateSearch = { navigateTo(AppDestination.SEARCH) },
                                        onNavigateSubscriptions = { navigateTo(AppDestination.SUBSCRIPTIONS) },
                                        onNavigateQrTransfer = { navigateTo(AppDestination.QR_TRANSFER) },
                                        onNavigateSettings = { navigateTo(AppDestination.SETTINGS) },
                                        onOpenWallpapers = { showWallpaperSheet = true },
                                        onNavigateRubricKey = { key ->
                                            val mapped = if (key == "DIRECT") {
                                                AppDestination.LIVE_TV
                                            } else {
                                                enumValues<AppDestination>().firstOrNull { it.name == key }
                                            }
                                            mapped?.let { navigateTo(it) }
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
                                        streamingPlatforms = streamingPlatforms,
                                        onLaunchStreamingPlatform = viewModel::launchCompatiblePlatform,
                                        onOpenGlobalAi = { showGlobalAiSheet = true },
                                        installedApps = installedApps,
                                        onLaunchInstalledApp = { app ->
                                            if (settings.parentalPinConfigured && app.packageName in settings.lockedAppPackages && !parentalUnlocked) {
                                                showParentalUnlockDialog = true
                                            } else {
                                                viewModel.launchInstalledApp(app)
                                            }
                                        },
                                        onOpenControlCenter = { showControlCenterSheet = true },
                                        onVoiceSearchResult = { query ->
                                            viewModel.analyzeSmartSearch(query)
                                            navigateTo(AppDestination.SEARCH)
                                        },
                                        onStatusMessage = viewModel::showBanner,
                                        weatherSummary = weatherSummaryText
                                    )

                                    AppDestination.AI_HUB -> AiHubScreen(
                                        subscriptions = subscriptions,
                                        channels = channels,
                                        movies = movies,
                                        series = series,
                                        chatMessages = aiChatMessages,
                                        chatLoading = aiChatLoading,
                                        chatError = aiChatError,
                                        recsState = aiRecsState,
                                        doctorReport = doctorReport,
                                        doctorRunning = doctorRunning,
                                        doctorAiState = doctorAiState,
                                        initialTab = aiInitialTab,
                                        initialDoctorSubId = aiDoctorSubId,
                                        onSendChat = viewModel::sendAiChatMessage,
                                        onClearChat = viewModel::clearAiChat,
                                        onGenerateRecs = viewModel::generateAiRecommendations,
                                        onRunDoctor = viewModel::runSmartDoctor,
                                        onSyncSubscription = viewModel::syncSubscriptionFull,
                                        onPlayChannel = viewModel::playChannel,
                                        onPlayMovie = { m -> viewModel.playMovie(m) },
                                        onOpenSeries = { s ->
                                            viewModel.openSeriesDetails(s)
                                            destination = AppDestination.SERIES
                                        },
                                        onNavigateSubscriptions = { destination = AppDestination.SUBSCRIPTIONS }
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
                                        preferredLangCode = settings.language.code,
                                        epgTranslationState = epgTranslationState,
                                        onTranslateEpg = viewModel::translateLiveEpg,
                                        onClearEpgTranslation = viewModel::clearEpgTranslation,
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
                                        watchLaterKeys = settings.watchLaterKeys,
                                        syncProgress = syncProgress,
                                        mediaTranslationState = mediaTranslationState,
                                        onTranslateMedia = viewModel::translateMediaItem,
                                        onClearMediaTranslation = viewModel::clearMediaTranslation,
                                        onPlayMovie = viewModel::playMovie,
                                        onToggleFavorite = { m ->
                                            viewModel.toggleFavorite(
                                                "VOD", m.id, m.subscriptionId,
                                                m.title, m.genre, m.posterUrl, m.streamUrl
                                            )
                                        },
                                        onToggleWatchLater = { m ->
                                            viewModel.toggleWatchLater("VOD", m.id)
                                        },
                                        onRetryVodSeries = {
                                            val targetSub = subscriptions.firstOrNull { it.isDefault }?.id
                                                ?: subscriptions.firstOrNull { it.isActive }?.id
                                            if (targetSub != null) viewModel.syncMoviesAndSeriesOnly(targetSub)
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
                                        watchLaterKeys = settings.watchLaterKeys,
                                        syncProgress = syncProgress,
                                        mediaTranslationState = mediaTranslationState,
                                        onTranslateMedia = viewModel::translateMediaItem,
                                        onClearMediaTranslation = viewModel::clearMediaTranslation,
                                        onOpenSeries = { s ->
                                            viewModel.clearMediaTranslation()
                                            viewModel.openSeriesDetails(s)
                                        },
                                        onCloseSeries = {
                                            viewModel.clearMediaTranslation()
                                            viewModel.closeSeriesDetails()
                                        },
                                        onPlayEpisode = { s, ep -> viewModel.playEpisode(s, ep) },
                                        onToggleFavorite = { s ->
                                            viewModel.toggleFavorite(
                                                "SERIES", s.id, s.subscriptionId,
                                                s.title, s.genre, s.posterUrl, ""
                                            )
                                        },
                                        onToggleWatchLater = { s ->
                                            viewModel.toggleWatchLater("SERIES", s.id)
                                        },
                                        onRetryVodSeries = {
                                            val targetSub = subscriptions.firstOrNull { it.isDefault }?.id
                                                ?: subscriptions.firstOrNull { it.isActive }?.id
                                            if (targetSub != null) viewModel.syncMoviesAndSeriesOnly(targetSub)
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
                                        installedApps = installedApps,
                                        appFolders = remember(settings.appFoldersJson, settings.language) {
                                            com.example.data.launcher.AppFolderDefaults.parseFolders(settings.appFoldersJson, settings.language)
                                        },
                                        onLaunchApp = { app ->
                                            if (settings.parentalPinConfigured && app.packageName in settings.lockedAppPackages && !parentalUnlocked) {
                                                showParentalUnlockDialog = true
                                            } else {
                                                viewModel.launchInstalledApp(app)
                                            }
                                        },
                                        smartIntentState = smartSearchIntentState,
                                        onAnalyzeSmartSearch = viewModel::analyzeSmartSearch,
                                        onClearSmartSearchIntent = viewModel::clearSmartSearchIntent,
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
                                        onOpenSmartDoctor = { subId ->
                                            aiInitialTab = AiHubTab.DOCTOR
                                            aiDoctorSubId = subId
                                            destination = AppDestination.AI_HUB
                                        },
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
                                        },
                                        onCancelSync = viewModel::cancelSync,
                                        onUpdateSections = viewModel::updateSubscriptionSections,
                                        onSaveSubscriptionWithSections = { id, name, type, url, user, pass, mac, extra, isDef, sLive, sMovies, sSeries, verifyAndSync ->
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
                                                autoFullSync = verifyAndSync,
                                                verifyBeforeSave = verifyAndSync,
                                                showLive = sLive,
                                                showMovies = sMovies,
                                                showSeries = sSeries
                                            )
                                        }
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
                                        onOpenAdmin = { destination = AppDestination.ADMIN },
                                        isDefaultLauncher = isDefaultLauncher,
                                        onAddUserProfile = viewModel::addUserProfile,
                                        onRemoveUserProfile = viewModel::removeUserProfile,
                                        onUpdateEconomyMode = viewModel::updateEconomyMode,
                                        onOpenHomeSettings = viewModel::openHomeSettings,
                                        onOpenDiagnostics = { destination = AppDestination.DIAGNOSTICS },
                                        onReplayIntro = { introDone = false },
                                        onUpdateIntroDurationSec = viewModel::updateIntroDurationSec,
                                        onUpdateScreensaver = viewModel::updateScreensaver,
                                        onUpdateFontScale = viewModel::updateFontScaleFactor,
                                        onUpdateReduceEffects = viewModel::updateReduceEffects,
                                        onUpdateWeatherCity = viewModel::updateWeatherCityAndFetch,
                                        onUpdateSmartSuggestions = viewModel::updateSmartSuggestionsEnabled,
                                        onUpdateNewEpisodeReminders = viewModel::updateNewEpisodeRemindersEnabled,
                                        onExportLauncherConfigJson = viewModel::exportLauncherConfigJson,
                                        onImportLauncherConfigJson = viewModel::importLauncherConfigJson,
                                        onResetSafeSettings = viewModel::resetSafeSettingsPreserveSubs,
                                        updateInstallState = updateInstallState,
                                        onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                        onOpenUnknownSourcesSettings = viewModel::openUnknownSourcesSettings,
                                        onRetryLaunchVerifiedApk = viewModel::retryLaunchVerifiedApk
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
                                        onToggleBookmark = viewModel::toggleQuranBookmark,
                                        quranRadioStations = radioStations.filter { it.isQuranRadio },
                                        onLoadQuranRadios = viewModel::loadQuranRadios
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

                                    AppDestination.APPS -> AppsScreen(
                                        language = settings.language,
                                        installedApps = installedApps,
                                        pinnedPackages = settings.pinnedAppPackages,
                                        hiddenPackages = settings.hiddenAppPackages,
                                        recentPackages = settings.recentAppPackages,
                                        isDefaultLauncher = isDefaultLauncher,
                                        onRefreshApps = viewModel::refreshInstalledApps,
                                        onOpenHomeSettings = viewModel::openHomeSettings,
                                        onLaunchApp = { app ->
                                            if (settings.parentalPinConfigured && app.packageName in settings.lockedAppPackages && !parentalUnlocked) {
                                                showParentalUnlockDialog = true
                                            } else {
                                                viewModel.launchInstalledApp(app)
                                            }
                                        },
                                        onTogglePin = viewModel::togglePinApp,
                                        onToggleHide = viewModel::toggleHiddenApp,
                                        onOpenAppInfo = viewModel::openAppInfo,
                                        appSortMode = settings.appSortMode,
                                        appFoldersJson = settings.appFoldersJson,
                                        appUsageCountsJson = settings.appUsageCountsJson,
                                        manualAppOrder = settings.manualAppOrder,
                                        lockedPackages = settings.lockedAppPackages,
                                        parentalPinConfigured = settings.parentalPinConfigured,
                                        onUpdateSortMode = viewModel::updateAppSortMode,
                                        onUpdateFoldersJson = viewModel::updateAppFoldersJson,
                                        onToggleLockApp = viewModel::toggleLockedApp,
                                        onStatusMessage = viewModel::showBanner
                                    )

                                    AppDestination.DIAGNOSTICS -> DiagnosticsScreen(
                                        language = settings.language,
                                        diagnostics = diagnostics,
                                        subscriptions = subscriptions,
                                        logs = diagnosticLogs,
                                        isDefaultLauncher = isDefaultLauncher,
                                        economyMode = settings.economyMode,
                                        onRunDiagnostics = viewModel::runDiagnostics,
                                        onClearCache = viewModel::clearAllCachesPreserveCatalog,
                                        onResetSettingsPreserveSubs = viewModel::resetSafeSettingsPreserveSubs,
                                        onToggleEconomyMode = viewModel::updateEconomyMode
                                    )

                                    AppDestination.FREE_CHANNELS -> FreeChannelsScreen(
                                        presets = viewModel.freeChannelPresets,
                                        channels = freeChannels,
                                        favoriteIds = freeChannelFavoriteIds,
                                        isLoading = freeChannelsLoading,
                                        errorMessage = freeChannelsError,
                                        onLoadPreset = viewModel::loadFreeChannelsPreset,
                                        onToggleFavorite = viewModel::toggleFreeChannelFavorite,
                                        onPlayChannel = { ch, _ -> viewModel.playFreeChannel(ch) }
                                    )

                                    AppDestination.STORE -> StoreScreen(
                                        offers = viewModel.storeOffers,
                                        licenses = licenses,
                                        onActivateCode = viewModel::activateLicenseCode,
                                        onSelectOffer = viewModel::requestOfferCheckout,
                                        onOpenSupport = { navigateTo(AppDestination.SUPPORT) }
                                    )
                                }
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
                    val currentChannelObj = if (req.mediaType == "LIVE") channels.firstOrNull { it.id == req.itemId } else null
                    val backupChannel = remember(currentChannelObj, channels) {
                        if (currentChannelObj != null) {
                            com.example.data.iptv.findAlternativeChannels(currentChannelObj, channels).firstOrNull()
                        } else null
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
                        onPreviousChannel = {
                            viewModel.clearPlaybackHelp()
                            viewModel.switchChannel(-1)
                        },
                        onNextChannel = {
                            viewModel.clearPlaybackHelp()
                            viewModel.switchChannel(1)
                        },
                        onNextEpisode = {
                            viewModel.clearPlaybackHelp()
                            viewModel.playNextEpisode()
                        },
                        onSaveProgress = { pos, dur -> viewModel.savePlaybackProgress(req, pos, dur) },
                        hasBackupSource = backupChannel != null,
                        backupSourceLabel = backupChannel?.let { "بديل: ${it.name}" },
                        onSwitchBackupSource = backupChannel?.let { alt ->
                            {
                                viewModel.clearPlaybackHelp()
                                viewModel.playChannel(alt)
                            }
                        },
                        playbackHelpState = playbackHelpState,
                        onAskPlaybackHelp = { err ->
                            viewModel.diagnosePlaybackIssue(
                                title = req.title,
                                mediaType = req.mediaType,
                                errorDetail = err,
                                hasBackupSource = backupChannel != null
                            )
                        },
                        playerCaptionState = playerCaptionState,
                        onTranslateCaption = viewModel::translatePlayerCaption,
                        onClearCaption = viewModel::clearPlayerCaption,
                        onZapByNumber = { viewModel.zapChannelByNumber(it) },
                        onBack = {
                            viewModel.clearPlaybackHelp()
                            viewModel.clearPlayerCaption()
                            viewModel.closePlayer()
                        }
                    )
                }

                // App-Wide Floating Smart AI Assistant Pill (Home now has the sleek AI icon right beside ROKHOU GOLDEN EDITION)
                if (activePlayback == null && destination != AppDestination.AI_HUB && destination != AppDestination.HOME) {
                    val isLiveTv = destination == AppDestination.LIVE_TV
                    FloatingSmartAiPill(
                        hasIssueAlert = smartProfile.issueSubsCount > 0,
                        onClick = { showGlobalAiSheet = true },
                        modifier = if (isLiveTv) {
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 12.dp)
                        } else {
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 92.dp)
                        }
                    )
                }

                if (showGlobalAiSheet) {
                    GlobalAiAssistantSheet(
                        sectionKey = destination.name,
                        profile = smartProfile,
                        messages = aiChatMessages,
                        isLoading = aiChatLoading,
                        errorMessage = aiChatError,
                        onSendPrompt = viewModel::sendContextualAiMessage,
                        onClearChat = viewModel::clearAiChat,
                        onOpenFullAiHub = {
                            showGlobalAiSheet = false
                            aiInitialTab = AiHubTab.CONCIERGE
                            destination = AppDestination.AI_HUB
                        },
                        onOpenSmartDoctor = {
                            showGlobalAiSheet = false
                            aiInitialTab = AiHubTab.DOCTOR
                            aiDoctorSubId = subscriptions.firstOrNull { it.lastError.isNotBlank() }?.id
                                ?: subscriptions.firstOrNull()?.id
                            destination = AppDestination.AI_HUB
                        },
                        onDismiss = { showGlobalAiSheet = false }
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
                        containerColor = RoyalCanvas,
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
                                    color = RoyalBluePrimary.copy(alpha = 0.90f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(0.8.dp, SkyBlueBright.copy(alpha = 0.55f), RoundedCornerShape(50))
                                ) {
                                    Text(
                                        text = destination.label(strings),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftGold,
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
                                    var tileFocused by remember { mutableStateOf(false) }
                                    RoyalGlassCard(
                                        highlightAccent = isCurrent,
                                        onClick = {
                                            navigateTo(dest)
                                            showAllMenuSheet = false
                                        },
                                        contentPadding = PaddingValues(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { tileFocused = it.isFocused }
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
                                                    .background(
                                                        when {
                                                            tileFocused -> RokhouIconColors.Focused.copy(alpha = 0.16f)
                                                            isCurrent -> RokhouIconColors.SelectedDeep.copy(alpha = 0.24f)
                                                            else -> RokhouIconColors.Normal.copy(alpha = 0.14f)
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = dest.icon,
                                                    contentDescription = dest.label(strings),
                                                    tint = RokhouIconColors.tint(focused = tileFocused, selected = isCurrent),
                                                    modifier = Modifier.size(19.dp)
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

                // Exit Confirmation Dialog (Phone Back button/gesture & Android TV remote D-pad)
                if (showExitConfirmDialog) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showExitConfirmDialog = false },
                        containerColor = RoyalCanvas,
                        shape = RoundedCornerShape(24.dp),
                        title = {
                            Text(
                                text = "هل تريد الخروج من التطبيق؟",
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Text(
                                text = "سيتم إغلاق ROKHOU WORLD LAUNCHER مع حفظ جميع بياناتك واشتراكاتك.",
                                color = SilverText
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.Button(
                                onClick = {
                                    showExitConfirmDialog = false
                                    (context as? ComponentActivity)?.finish()
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = RoyalBluePrimary,
                                    contentColor = SilverCrisp
                                ),
                                modifier = Modifier.testTag("exit_confirm_button")
                            ) {
                                Text("تأكيد الخروج", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { showExitConfirmDialog = false },
                                modifier = Modifier.testTag("exit_cancel_button")
                            ) {
                                Text("إلغاء", color = SoftGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }

                // Automatic Official App Update Dialog (never interrupts active playback)
                val availableUpdate = updateResult as? com.example.data.services.UpdateCheckResult.Available
                if (activePlayback == null && availableUpdate != null && !updateDialogDismissed && availableUpdate.info.versionCode != settings.deferredVersionCode) {
                    val info = availableUpdate.info
                    val updateBtnFocus = remember { FocusRequester() }
                    LaunchedEffect(info.versionCode) {
                        delay(100L)
                        runCatching { updateBtnFocus.requestFocus() }
                    }
                    val isAr = settings.language == com.example.i18n.AppLanguage.AR
                    val isEn = settings.language == com.example.i18n.AppLanguage.EN
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { if (!updateInstallState.isDownloading) viewModel.dismissUpdateDialog() },
                        containerColor = RoyalCanvas,
                        shape = RoundedCornerShape(24.dp),
                        title = {
                            Text(
                                text = when {
                                    isAr -> "يتوفر تحديث رسمي جديد (${info.versionName})"
                                    isEn -> "New official update available (${info.versionName})"
                                    else -> "Nouvelle mise à jour officielle (${info.versionName})"
                                },
                                color = SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = info.releaseNotes.ifBlank {
                                        when {
                                            isAr -> "تحسينات للأداء والاستقرار مع الحفاظ الكامل على بياناتك واشتراكاتك."
                                            isEn -> "Performance and stability improvements while preserving all your data and subscriptions."
                                            else -> "Améliorations de performance et de stabilité avec conservation complète de vos données et abonnements."
                                        }
                                    },
                                    color = SilverText
                                )
                                if (updateInstallState.isDownloading) {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { updateInstallState.progressPercent / 100f },
                                        color = SoftGold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = when {
                                            isAr -> "جاري التحميل والتحقق الأمني SHA-256... ${updateInstallState.progressPercent}%"
                                            isEn -> "Downloading & verifying SHA-256... ${updateInstallState.progressPercent}%"
                                            else -> "Téléchargement et vérification SHA-256... ${updateInstallState.progressPercent}%"
                                        },
                                        color = SkyBlueBright,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (updateInstallState.needsInstallPermission) {
                                    Text(
                                        text = when {
                                            isAr -> "يتطلب النظام السماح بتثبيت التحديث من هذا التطبيق. اضغط «فتح الإعدادات» ثم فعّل الخيار وعد لإكمال التثبيت."
                                            isEn -> "Android requires permission to install updates from this app. Open Settings, enable it, and return."
                                            else -> "Android requiert l'autorisation d'installer les mises à jour depuis cette application."
                                        },
                                        color = SoftGold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                updateInstallState.errorMessage?.let { err ->
                                    Text(err, color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        },
                        confirmButton = {
                            if (updateInstallState.needsInstallPermission) {
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.openUnknownSourcesSettings() },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                                    modifier = Modifier.focusRequester(updateBtnFocus)
                                ) {
                                    Text(if (isAr) "فتح الإعدادات" else if (isEn) "Open Settings" else "Ouvrir Paramètres")
                                }
                            } else if (updateInstallState.verifiedApk != null) {
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.retryLaunchVerifiedApk() },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                                    modifier = Modifier.focusRequester(updateBtnFocus)
                                ) {
                                    Text(if (isAr) "تثبيت الآن" else if (isEn) "Install now" else "Installer maintenant")
                                }
                            } else {
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.downloadAndInstallUpdate(info) },
                                    enabled = !updateInstallState.isDownloading,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                                    modifier = Modifier
                                        .focusRequester(updateBtnFocus)
                                        .testTag("update_now_button")
                                ) {
                                    Text(if (isAr) "تحديث الآن" else if (isEn) "Update now" else "Mettre à jour", fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.deferUpdate(info.versionCode) },
                                enabled = !updateInstallState.isDownloading,
                                modifier = Modifier.testTag("update_later_button")
                            ) {
                                Text(if (isAr) "لاحقاً" else if (isEn) "Later" else "Plus tard", color = SilverMuted)
                            }
                        }
                    )
                }

                // Quick Control Center (official Android settings shortcuts only)
                if (showControlCenterSheet) {
                    com.example.ui.components.QuickControlCenterSheet(
                        language = settings.language,
                        economyMode = settings.economyMode,
                        screensaverEnabled = settings.screensaverEnabled,
                        onToggleEconomyMode = viewModel::updateEconomyMode,
                        onToggleScreensaver = { viewModel.updateScreensaver(it, null) },
                        onLaunchScreensaverNow = { showScreensaver = true },
                        onOpenWallpapers = { showWallpaperSheet = true },
                        onOpenDeviceMonitor = { navigateTo(AppDestination.DIAGNOSTICS) },
                        onOpenSettings = { navigateTo(AppDestination.SETTINGS) },
                        onStatusMessage = viewModel::showBanner,
                        onDismiss = { showControlCenterSheet = false }
                    )
                }

                // Luxury Screensaver Overlay (dismiss immediately on any tap or key press)
                com.example.ui.components.LuxuryScreensaverOverlay(
                    visible = showScreensaver && activePlayback == null,
                    language = settings.language,
                    cityLabel = settings.weatherCity,
                    weatherSummary = weatherSummaryText,
                    reduceEffects = settings.reduceEffects || settings.economyMode,
                    onDismiss = {
                        showScreensaver = false
                        lastUserActivityMs = System.currentTimeMillis()
                    }
                )

                // Configurable 10-second 3D Cinematic Metallic Intro
                RoyalIntroOverlay(
                    visible = settings.introAnimationEnabled && !introDone,
                    durationSec = settings.introDurationSec,
                    reduceEffects = settings.reduceEffects || settings.economyMode,
                    onFinish = { introDone = true }
                )
            }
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
    val spectral = LocalSpectralPalette.current
    val sidebarShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    Surface(
        color = Color.Transparent,
        shape = sidebarShape,
        modifier = Modifier
            .fillMaxHeight()
            .width(if (expanded) 218.dp else 86.dp)
            .padding(vertical = 8.dp)
            .clip(sidebarShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        spectral.canvasTop.copy(alpha = 0.78f),
                        RoyalCanvas.copy(alpha = 0.72f),
                        spectral.canvasBottom.copy(alpha = 0.80f)
                    )
                )
            )
            .border(
                1.1.dp,
                Brush.verticalGradient(
                    listOf(
                        spectral.primaryGlow.copy(alpha = 0.58f),
                        SilverBorder.copy(alpha = 0.35f),
                        spectral.secondaryGlow.copy(alpha = 0.54f)
                    )
                ),
                sidebarShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusGroup()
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
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(SkyBlueGlow.copy(alpha = 0.42f), RoyalBlueMid, RoyalPurple)))
                            .border(
                                if (logoFocused) 2.dp else 1.5.dp,
                                if (logoFocused) SkyBlueGlow else SoftGold.copy(alpha = 0.90f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        RokhouSapphireCrest(size = 34.dp)
                    }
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
                            listOf(SkyBlueGlow.copy(alpha = 0.80f), SoftGold.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
            )

            var moreExpanded by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(current) {
                if (current in AppDestination.secondaryMenuRubrics) {
                    moreExpanded = true
                }
            }

            @Composable
            fun RailDestRow(dest: AppDestination) {
                val selected = current == dest
                var isFocused by remember { mutableStateOf(false) }
                val itemShape = RoundedCornerShape(14.dp)
                val iconTint = RokhouIconColors.tint(focused = isFocused, selected = selected)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(itemShape)
                        .background(
                            when {
                                isFocused -> RokhouIconColors.GoldCore.copy(alpha = 0.14f)
                                selected -> RokhouIconColors.SelectedDeep.copy(alpha = 0.18f)
                                else -> Color.Transparent
                            }
                        )
                        .orbitingGoldenFocusGlow(
                            focused = isFocused,
                            cornerRadius = 14.dp,
                            strokeWidth = 2.6.dp,
                            selected = selected
                        )
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable { onSelect(dest) }
                        .padding(horizontal = if (expanded) 12.dp else 6.dp, vertical = 8.dp)
                        .testTag(dest.testTag)
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label(strings),
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                    if (expanded) {
                        Text(
                            text = dest.label(strings),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isFocused -> RokhouIconColors.GoldBright
                                selected -> RokhouIconColors.Selected
                                else -> SilverText
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AppDestination.primaryMenuRubrics.forEach { dest ->
                RailDestRow(dest)
            }

            var toggleFocused by remember { mutableStateOf(false) }
            val toggleShape = RoundedCornerShape(14.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(toggleShape)
                    .background(
                        when {
                            toggleFocused -> RokhouIconColors.GoldCore.copy(alpha = 0.14f)
                            moreExpanded -> RokhouIconColors.SelectedDeep.copy(alpha = 0.18f)
                            else -> Color.Transparent
                        }
                    )
                    .orbitingGoldenFocusGlow(
                        focused = toggleFocused,
                        cornerRadius = 14.dp,
                        strokeWidth = 2.4.dp,
                        selected = moreExpanded
                    )
                    .onFocusChanged { toggleFocused = it.isFocused }
                    .clickable { moreExpanded = !moreExpanded }
                    .padding(horizontal = if (expanded) 12.dp else 6.dp, vertical = 8.dp)
                    .testTag("rail_toggle_more_rubrics")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = if (moreExpanded) "Masquer" else "Plus",
                    tint = RokhouIconColors.tint(focused = toggleFocused, selected = moreExpanded),
                    modifier = Modifier.size(22.dp)
                )
                if (expanded) {
                    Text(
                        text = if (moreExpanded) "Réduire (${AppDestination.secondaryMenuRubrics.size})" else "Plus (${AppDestination.secondaryMenuRubrics.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (toggleFocused) RokhouIconColors.GoldBright else if (moreExpanded) RokhouIconColors.Selected else SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (moreExpanded) {
                AppDestination.secondaryMenuRubrics.forEach { dest ->
                    RailDestRow(dest)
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

    val spectral = LocalSpectralPalette.current
    val dockShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Surface(
        color = Color.Transparent,
        shape = dockShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(dockShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        spectral.canvasTop.copy(alpha = 0.84f),
                        RoyalCanvas.copy(alpha = 0.82f),
                        spectral.canvasBottom.copy(alpha = 0.84f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        spectral.primaryGlow.copy(alpha = 0.78f),
                        spectral.prismAccent.copy(alpha = 0.55f),
                        spectral.secondaryGlow.copy(alpha = 0.72f),
                        Color.Transparent
                    )
                ),
                shape = dockShape
            )
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            contentColor = SilverCrisp
        ) {
            primaryTabs.forEach { dest ->
                val isSelected = current == dest
                var isFocused by remember { mutableStateOf(false) }
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelect(dest) },
                    icon = {
                        Icon(
                            dest.icon,
                            contentDescription = dest.label(strings),
                            tint = RokhouIconColors.tint(focused = isFocused, selected = isSelected)
                        )
                    },
                    label = {
                        Text(
                            text = dest.label(strings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = RokhouIconColors.Selected,
                        selectedTextColor = RokhouIconColors.Selected,
                        indicatorColor = RokhouIconColors.SelectedDeep.copy(alpha = 0.24f),
                        unselectedIconColor = RokhouIconColors.Normal,
                        unselectedTextColor = SilverMuted
                    ),
                    modifier = Modifier
                        .orbitingGoldenFocusGlow(focused = isFocused, cornerRadius = 14.dp, strokeWidth = 2.2.dp, selected = isSelected)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag(dest.testTag)
                )
            }
            var moreFocused by remember { mutableStateOf(false) }
            NavigationBarItem(
                selected = isMoreSelected,
                onClick = onOpenMoreMenu,
                icon = {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = "Menu",
                        tint = RokhouIconColors.tint(focused = moreFocused, selected = isMoreSelected)
                    )
                },
                label = { Text("Menu", maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = RokhouIconColors.Selected,
                    selectedTextColor = RokhouIconColors.Selected,
                    indicatorColor = RokhouIconColors.SelectedDeep.copy(alpha = 0.24f),
                    unselectedIconColor = RokhouIconColors.Normal,
                    unselectedTextColor = SilverMuted
                ),
                modifier = Modifier
                    .orbitingGoldenFocusGlow(focused = moreFocused, cornerRadius = 14.dp, strokeWidth = 2.2.dp, selected = isMoreSelected)
                    .onFocusChanged { moreFocused = it.isFocused }
                    .testTag("nav_more_menu")
            )
        }
    }
}
