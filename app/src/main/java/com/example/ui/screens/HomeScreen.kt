package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import com.example.data.prefs.UserSettings
import com.example.data.services.StreamingPlatformEntry
import com.example.i18n.LocalStrings
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.CompatiblePlatformsStrip
import com.example.ui.components.LocalSpectralPalette
import com.example.ui.components.PlatformHeroLogoBanner
import com.example.ui.components.PlatformSubscriptionMatcher
import com.example.ui.components.RokhouBrandHeader
import com.example.ui.components.RokhouGoldenCrownIcon
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.SpectralLivePulseDot
import com.example.ui.components.SportDirectArenaCard
import com.example.ui.components.StreamingPlatformShortcutsRow
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalGradients
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CinemaShowcasePoster(
    val title: String,
    val subtitle: String,
    val badge: String,
    val drawableRes: Int,
    val rubricKey: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: UserSettings,
    isOnline: Boolean,
    subscriptions: List<SubscriptionEntity>,
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    favorites: List<FavoriteEntity>,
    history: List<HistoryEntity>,
    notifications: List<AppNotificationEntity>,
    onNavigateSearch: () -> Unit,
    onNavigateSubscriptions: () -> Unit,
    onNavigateQrTransfer: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onNavigateRubricKey: (String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onResumeHistory: (HistoryEntity) -> Unit,
    onToggleFavorite: (type: String, id: String, subId: Long, title: String, sub: String, poster: String, url: String) -> Unit,
    onMarkNotificationsRead: () -> Unit,
    streamingPlatforms: List<StreamingPlatformEntry> = emptyList(),
    onLaunchStreamingPlatform: (StreamingPlatformEntry) -> Unit = {},
    onOpenGlobalAi: () -> Unit = {},
    installedApps: List<com.example.data.launcher.InstalledAppInfo> = emptyList(),
    onLaunchInstalledApp: (com.example.data.launcher.InstalledAppInfo) -> Unit = {},
    onOpenControlCenter: () -> Unit = {},
    onVoiceSearchResult: (String) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    weatherSummary: String? = null
) {
    val strings = LocalStrings.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf<StreamingPlatformEntry?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val timeStr = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateStr = remember(nowMillis, settings.language) {
        SimpleDateFormat("EEE d MMM", Locale(settings.language.code)).format(Date(nowMillis))
    }

    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    val newMovies = remember(movies) { movies.filter { it.isRecent }.ifEmpty { movies.take(15) } }
    val popularMovies = remember(movies) { movies.filter { it.isPopular } }
    val recentSeries = remember(series) { series.filter { it.isRecent }.ifEmpty { series.take(15) } }
    val popularSeries = remember(series) { series.filter { it.isPopular } }
    val sportChannels = remember(channels) { channels.filter { it.isSport } }
    val kidsItems = remember(channels, movies, series) {
        Triple(
            channels.filter { it.isKids },
            movies.filter { it.isKids },
            series.filter { it.isKids }
        )
    }
    val latestMoviesAndSeries = remember(movies, series) {
        movies.sortedByDescending { it.addedTimestamp }.take(8) to series.sortedByDescending { it.lastModified }.take(8)
    }

    val recommendedMovies = remember(movies, favorites, history) {
        if (movies.isEmpty()) emptyList()
        else {
            val preferredGenres = (favorites.map { it.subtitle } + history.map { it.subtitle })
                .filter { it.isNotBlank() }
                .toSet()
            val matched = if (preferredGenres.isNotEmpty()) {
                movies.filter { m -> preferredGenres.any { g -> m.genre.contains(g, true) } }
            } else emptyList()
            (matched + movies).distinctBy { it.id }.take(12)
        }
    }

    val smartProfile = remember(subscriptions, channels, movies, series, favorites, history) {
        com.example.ai.SmartPreferenceEngine.buildProfile(
            subscriptions = subscriptions,
            channels = channels,
            movies = movies,
            series = series,
            favorites = favorites,
            history = history
        )
    }

    val smartPicks = remember(smartProfile, channels, movies, series, favorites, settings.smartSuggestionsEnabled) {
        if (!settings.smartSuggestionsEnabled) emptyList()
        else com.example.ai.SmartPreferenceEngine.buildSmartPicks(
            profile = smartProfile,
            channels = channels,
            movies = movies,
            series = series,
            favorites = favorites,
            limit = 10
        )
    }

    val watchLaterMovies = remember(movies, settings.watchLaterKeys) {
        if (settings.watchLaterKeys.isEmpty()) emptyList()
        else movies.filter { settings.watchLaterKeys.contains("VOD:${it.id}") }.take(12)
    }
    val watchLaterSeries = remember(series, settings.watchLaterKeys) {
        if (settings.watchLaterKeys.isEmpty()) emptyList()
        else series.filter { settings.watchLaterKeys.contains("SERIES:${it.id}") }.take(12)
    }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val appByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val pinnedInstalled = remember(settings.pinnedAppPackages, appByPkg, settings.hiddenAppPackages) {
        settings.pinnedAppPackages
            .filter { it !in settings.hiddenAppPackages }
            .mapNotNull { appByPkg[it] }
    }
    val recentInstalled = remember(settings.recentAppPackages, appByPkg, settings.hiddenAppPackages, settings.pinnedAppPackages) {
        settings.recentAppPackages
            .filter { it !in settings.hiddenAppPackages && it !in settings.pinnedAppPackages }
            .mapNotNull { appByPkg[it] }
            .take(8)
    }

    val showcaseCollectionPosters = remember(strings) {
        listOf(
            CinemaShowcasePoster("الذكاء الطيفي • AI", "مساعد ذكي • ترشيحات • طبيب الاشتراكات", "جديد AI", R.drawable.img_spectral_ai_nexus_1797684320073, "AI_HUB"),
            CinemaShowcasePoster("Cinéma Ultra 4K", "Affiches & Blockbusters VOD", "NOUVEAUTÉ", R.drawable.img_spectral_prism_cinema_1797682194091, "MOVIES"),
            CinemaShowcasePoster("Séries Exclusives", "Saisons complètes & Épisodes", "SÉRIES", R.drawable.img_spectral_series_silk_1797682226354, "SERIES"),
            CinemaShowcasePoster("Direct TV & Replay", "Chaînes HD & EPG Temps Réel", "DIRECT", R.drawable.img_spectral_live_broadcast_1797682192793, "LIVE_TV"),
            CinemaShowcasePoster("Stade Royal Sport", "Compétitions & Chaînes Sport", "SPORT", R.drawable.img_spectral_sport_pulse_1797682192429, "SPORT")
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTv = maxWidth >= 720.dp
        val isUltraCompactViewport = maxHeight < 600.dp
        val heroHeight = when {
            isWideTv -> 312.dp
            isUltraCompactViewport -> 182.dp
            else -> 252.dp
        }
        val sectionGap = if (isUltraCompactViewport) 12.dp else 20.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            // 1. Minimalist Luxury Header Bar (3D R + ROKHOU GOLDEN EDITION + integrated AI icon)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 20.dp,
                            vertical = if (isUltraCompactViewport) 6.dp else 12.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RokhouBrandHeader(
                        compact = true,
                        onOpenAi = onOpenGlobalAi,
                        hasAiAlert = smartProfile.issueSubsCount > 0
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        com.example.ui.components.VoiceSearchIconButton(
                            language = settings.language,
                            onResultText = onVoiceSearchResult,
                            onStatusMessage = onStatusMessage
                        )

                        IconButton(
                            onClick = onNavigateSearch,
                            modifier = Modifier.testTag("home_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = strings.menuSearch, tint = SilverCrisp)
                        }

                        IconButton(
                            onClick = onOpenControlCenter,
                            modifier = Modifier.testTag("home_control_center_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Control Center", tint = SubtleGold.copy(alpha = 0.90f))
                        }

                        IconButton(
                            onClick = onOpenWallpapers,
                            modifier = Modifier.testTag("home_wallpaper_button")
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = "Wallpapers", tint = SilverText)
                        }

                        IconButton(
                            onClick = {
                                showNotificationsSheet = true
                                onMarkNotificationsRead()
                            }
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge(containerColor = SubtleGold, contentColor = Color(0xFF0A0D14)) {
                                            Text(unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = strings.notificationsTitle, tint = SilverText)
                            }
                        }
                    }
                }
            }

            // 1b. Light, Borderless Clock / Date / Weather & IPTV PRO Status Strip (no heavy boxes!)
            item {
                val activeSubCount = subscriptions.count { it.isActive }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = timeStr,
                            style = if (isWideTv) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraLight,
                            color = SilverCrisp
                        )
                        Text(
                            text = buildString {
                                append(dateStr)
                                if (settings.weatherCity.isNotBlank()) {
                                    append("  •  ")
                                    append(settings.weatherCity)
                                }
                                if (!weatherSummary.isNullOrBlank()) {
                                    append("  ")
                                    append(weatherSummary)
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = SubtleGold.copy(alpha = 0.88f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onNavigateSubscriptions)
                            .testTag("home_light_iptv_status")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = if (isOnline) StatusEmerald else StatusAlert,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (activeSubCount > 0) "IPTV PRO • $activeSubCount" else "IPTV PRO",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeSubCount > 0) Color(0xFFDDC89A) else SilverMuted,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (isWideTv) {
                            Text(
                                text = "•  ${settings.profileName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverText.copy(alpha = 0.82f),
                                modifier = Modifier.clickable(onClick = onNavigateSettings)
                            )
                        }
                    }
                }
            }

            // 2. Grand Espace Hero Cinématique Asymmetric Showcase
            item {
                val featuredMovie = movies.firstOrNull()
                val featuredSeries = series.firstOrNull()
                val featuredChannel = channels.firstOrNull()
                val heroBgUrl = featuredMovie?.backdropUrl?.ifBlank { featuredMovie.posterUrl }
                    ?: featuredSeries?.posterUrl?.takeIf { it.isNotBlank() }
                    ?: featuredChannel?.logoUrl.orEmpty()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(heroHeight)
                        .clip(RoundedCornerShape(24.dp))
                        .testTag("home_hero_showcase")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_spectral_aurora_home_1797682191775),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (heroBgUrl.isNotBlank()) {
                        AsyncImage(
                            model = heroBgUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    val heroSpectral = LocalSpectralPalette.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        heroSpectral.canvasTop.copy(alpha = 0.84f),
                                        RoyalCanvas.copy(alpha = 0.44f),
                                        heroSpectral.secondaryGlow.copy(alpha = 0.28f)
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        heroSpectral.canvasTop.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isUltraCompactViewport) 16.dp else 24.dp, vertical = if (isUltraCompactViewport) 14.dp else 22.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = if (isWideTv) 20.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isUltraCompactViewport) 6.dp else 10.dp)
                        ) {
                            Surface(
                                color = heroSpectral.canvasTop.copy(alpha = 0.76f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.border(1.dp, heroSpectral.rimBrush(0.95f), RoundedCornerShape(50))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SpectralLivePulseDot(size = 7.dp, color = heroSpectral.primaryGlow)
                                    RokhouGoldenCrownIcon(size = 13.dp)
                                    Text(
                                        text = when {
                                            featuredMovie != null -> "À L'AFFICHE • ${featuredMovie.genre}"
                                            featuredChannel != null -> "DIRECT HD • ${featuredChannel.category}"
                                            else -> "ROKHOU • LIVE SPECTRAL PRO"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Text(
                                text = featuredMovie?.title ?: featuredChannel?.name ?: strings.emptyHomeTitle,
                                style = if (isUltraCompactViewport) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SilverCrisp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!isUltraCompactViewport || isWideTv) {
                                Text(
                                    text = featuredMovie?.description?.ifBlank {
                                        "${subscriptions.count { it.isActive }} abonnement(s) • ${channels.size} chaînes • ${movies.size} films"
                                    } ?: featuredChannel?.currentProgram?.ifBlank {
                                        "${channels.size} chaînes disponibles en direct"
                                    } ?: strings.emptyHomeSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (featuredMovie != null) {
                                    Button(
                                        onClick = { onPlayMovie(featuredMovie) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                        modifier = Modifier.testTag("hero_play_movie")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.playNow, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onNavigateRubricKey("SPORT") },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SilverCrisp)
                                    ) {
                                        Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = SubtleGold)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Direct Sport")
                                    }
                                } else if (featuredChannel != null) {
                                    Button(
                                        onClick = { onPlayChannel(featuredChannel) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                        modifier = Modifier.testTag("hero_play_live")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.playNow, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = onNavigateSubscriptions,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                        modifier = Modifier.testTag("hero_add_subscription")
                                    ) {
                                        Icon(Icons.Default.AddCircle, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.addSubscription, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onNavigateQrTransfer,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SilverCrisp)
                                    ) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = SubtleGold)
                                        Spacer(Modifier.width(6.dp))
                                        Text("QR TV")
                                    }
                                }
                            }
                        }

                        // Desktop/TV Spotlight Cinema Poster Frame on Right Side of Hero
                        if (isWideTv) {
                            var isHeroPosterFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .width(164.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(
                                        width = if (isHeroPosterFocused) 2.2.dp else 1.5.dp,
                                        color = if (isHeroPosterFocused) SubtleGold else SubtleGold.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .onFocusChanged { isHeroPosterFocused = it.isFocused }
                                    .clickable {
                                        when {
                                            featuredMovie != null -> onPlayMovie(featuredMovie)
                                            featuredChannel != null -> onPlayChannel(featuredChannel)
                                            else -> onNavigateRubricKey("MOVIES")
                                        }
                                    }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_cinema_royal_1797344424394),
                                    contentDescription = "Affiche Royale",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                val spotlightPoster = featuredMovie?.posterUrl ?: featuredSeries?.posterUrl.orEmpty()
                                if (spotlightPoster.isNotBlank()) {
                                    AsyncImage(
                                        model = spotlightPoster,
                                        contentDescription = featuredMovie?.title ?: featuredSeries?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, RoyalBlueDeep.copy(alpha = 0.78f))
                                            )
                                        )
                                )
                                Surface(
                                    color = RoyalBluePrimary,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (featuredMovie != null) "4K CINÉMA" else "SÉLECTION ROYAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Pure Floating Streaming Platform Logos (NO boxes, NO text labels underneath)
            if (streamingPlatforms.isNotEmpty()) {
                item {
                    StreamingPlatformShortcutsRow(
                        platforms = streamingPlatforms,
                        onSelectPlatform = { selectedPlatform = it }
                    )
                }
            }

            // 3b. Pinned Favorite Apps & Recent Installed Apps (filtered to installed only)
            if (pinnedInstalled.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = when (settings.language) {
                            com.example.i18n.AppLanguage.AR -> "تطبيقاتك المفضلة"
                            com.example.i18n.AppLanguage.EN -> "Favorite Apps"
                            com.example.i18n.AppLanguage.FR -> "Applications favorites"
                        },
                        actionLabel = strings.menuApps,
                        onActionClick = { onNavigateRubricKey("APPS") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(pinnedInstalled, key = { "fav_app_${it.packageName}" }) { app ->
                            HomeFloatingAppShortcut(app = app, onClick = { onLaunchInstalledApp(app) })
                        }
                    }
                }
            }
            if (recentInstalled.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = when (settings.language) {
                            com.example.i18n.AppLanguage.AR -> "الأخيرة"
                            com.example.i18n.AppLanguage.EN -> "Recent Apps"
                            com.example.i18n.AppLanguage.FR -> "Récemment ouvertes"
                        }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(recentInstalled, key = { "rec_app_${it.packageName}" }) { app ->
                            HomeFloatingAppShortcut(app = app, onClick = { onLaunchInstalledApp(app) })
                        }
                    }
                }
            }

            // 4. Section Direct Sport (Always visible on Home, rich arena showcase)
            item {
                Column(modifier = Modifier.testTag("home_direct_sport_section")) {
                    SectionHeader(
                        title = "Direct Sport",
                        badgeLabel = "EN DIRECT",
                        actionLabel = "Arène Sport",
                        onActionClick = { onNavigateRubricKey("SPORT") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (sportChannels.isNotEmpty()) {
                            items(sportChannels.take(15), key = { "sport_${it.id}" }) { ch ->
                                SportDirectArenaCard(
                                    title = ch.name,
                                    subtitle = ch.currentProgram.ifBlank { ch.category },
                                    logoUrl = ch.logoUrl,
                                    badgeLabel = "DIRECT SPORT",
                                    onClick = { onPlayChannel(ch) }
                                )
                            }
                        } else {
                            item {
                                SportDirectArenaCard(
                                    title = "Arène Direct Sport",
                                    subtitle = if (channels.isNotEmpty()) "Filtrer vos chaînes sportives" else "Connectez votre flux IPTV pour le direct",
                                    logoUrl = "",
                                    badgeLabel = "DIRECT SPORT",
                                    onClick = { onNavigateRubricKey("SPORT") }
                                )
                            }
                            item {
                                SportDirectArenaCard(
                                    title = "TV en Direct Multi-Pays",
                                    subtitle = "Accès rapide à toutes les chaînes HD",
                                    logoUrl = "",
                                    badgeLabel = "LIVE HD",
                                    onClick = { onNavigateRubricKey("LIVE_TV") }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Section Nouveautés avec Affiches (2:3 Cinema Posters)
            item {
                val combinedNouveautesCount = newMovies.size + recentSeries.size
                Column(modifier = Modifier.testTag("home_nouveautes_posters_section")) {
                    SectionHeader(
                        title = "Nouveautés & Affiches",
                        badgeLabel = if (combinedNouveautesCount > 0) "$combinedNouveautesCount" else "CINÉMA",
                        actionLabel = "Tout voir",
                        onActionClick = { onNavigateRubricKey("MOVIES") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (newMovies.isNotEmpty() || recentSeries.isNotEmpty()) {
                            items(newMovies.take(10), key = { "nouv_m_${it.id}" }) { m ->
                                CinemaPosterCard(
                                    title = m.title,
                                    subtitle = listOf(m.genre, m.year).filter { it.isNotBlank() }.joinToString(" • "),
                                    posterUrl = m.posterUrl,
                                    isFavorite = favKeys.contains("VOD:${m.id}"),
                                    badgeText = m.year.ifBlank { "FILM" },
                                    onClick = { onPlayMovie(m) },
                                    onToggleFavorite = {
                                        onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                    }
                                )
                            }
                            items(recentSeries.take(8), key = { "nouv_s_${it.id}" }) { s ->
                                CinemaPosterCard(
                                    title = s.title,
                                    subtitle = s.genre,
                                    posterUrl = s.posterUrl,
                                    isFavorite = favKeys.contains("SERIES:${s.id}"),
                                    badgeText = "SÉRIE",
                                    onClick = { onOpenSeries(s) },
                                    onToggleFavorite = {
                                        onToggleFavorite("SERIES", s.id, s.subscriptionId, s.title, s.genre, s.posterUrl, "")
                                    }
                                )
                            }
                        } else {
                            items(showcaseCollectionPosters, key = { it.title }) { showcase ->
                                CinemaPosterCard(
                                    title = showcase.title,
                                    subtitle = showcase.subtitle,
                                    posterUrl = "",
                                    isFavorite = false,
                                    badgeText = showcase.badge,
                                    fallbackResId = showcase.drawableRes,
                                    onClick = { onNavigateRubricKey(showcase.rubricKey) }
                                )
                            }
                        }
                    }
                }
            }

            // 5b. Smart Intelligence Insight Banner & Personalized Picks
            item {
                RoyalGlassCard(
                    highlightAccent = true,
                    onClick = { onNavigateRubricKey("AI_HUB") },
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("home_smart_insight_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(RoyalBluePrimary, SkyBlueGlow, RoyalPurple)))
                                .border(1.dp, SubtleGold.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = smartProfile.smartHeadline,
                                style = MaterialTheme.typography.titleSmall,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = smartProfile.smartDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onOpenGlobalAi) {
                            Text("اسأل AI", color = SubtleGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (smartPicks.isNotEmpty()) {
                item {
                    SectionHeader("مختارات ذكية لك • AI")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(smartPicks, key = { it.id }) { pick ->
                            CinemaPosterCard(
                                title = pick.title,
                                subtitle = pick.reason,
                                posterUrl = pick.imageUrl,
                                isFavorite = false,
                                badgeText = "${pick.score}% • ${pick.badge}",
                                onClick = {
                                    when (val t = pick.target) {
                                        is com.example.ai.SmartPickTarget.Live -> onPlayChannel(t.channel)
                                        is com.example.ai.SmartPickTarget.Movie -> onPlayMovie(t.movie)
                                        is com.example.ai.SmartPickTarget.Series -> onOpenSeries(t.series)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 6. Continue Watching
            if (history.isNotEmpty()) {
                item {
                    SectionHeader(strings.continueWatching)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(history.take(15), key = { it.key }) { item ->
                            val frac = if (item.durationMs > 0L) item.positionMs.toFloat() / item.durationMs.toFloat() else null
                            CinemaPosterCard(
                                title = item.title,
                                subtitle = item.subtitle,
                                posterUrl = item.posterUrl,
                                isFavorite = favKeys.contains(item.key),
                                progressFraction = frac,
                                badgeText = item.mediaType,
                                onClick = { onResumeHistory(item) }
                            )
                        }
                    }
                }
            }

            // 6b. Watch Later (Movies & Series)
            if (watchLaterMovies.isNotEmpty() || watchLaterSeries.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = when (settings.language) {
                            com.example.i18n.AppLanguage.AR -> "للمشاهدة لاحقاً"
                            com.example.i18n.AppLanguage.EN -> "Watch Later"
                            com.example.i18n.AppLanguage.FR -> "À voir plus tard"
                        },
                        badgeLabel = "${watchLaterMovies.size + watchLaterSeries.size}"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(watchLaterMovies, key = { "wl_vod_${it.id}" }) { m ->
                            CinemaPosterCard(
                                title = m.title,
                                subtitle = m.genre,
                                posterUrl = m.posterUrl,
                                isFavorite = favKeys.contains("VOD:${m.id}"),
                                badgeText = "FILM",
                                onClick = { onPlayMovie(m) },
                                onToggleFavorite = {
                                    onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                }
                            )
                        }
                        items(watchLaterSeries, key = { "wl_ser_${it.id}" }) { s ->
                            CinemaPosterCard(
                                title = s.title,
                                subtitle = s.genre,
                                posterUrl = s.posterUrl,
                                isFavorite = favKeys.contains("SERIES:${s.id}"),
                                badgeText = "SÉRIE",
                                onClick = { onOpenSeries(s) },
                                onToggleFavorite = {
                                    onToggleFavorite("SERIES", s.id, s.subscriptionId, s.title, s.genre, s.posterUrl, "")
                                }
                            )
                        }
                    }
                }
            }

            // 7. Live TV Channels
            if (channels.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = strings.liveTvSection,
                        badgeLabel = "${channels.size}",
                        actionLabel = "Guide TV",
                        onActionClick = { onNavigateRubricKey("LIVE_TV") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(channels.take(20), key = { it.id }) { ch ->
                            CinemaPosterCard(
                                title = ch.name,
                                subtitle = ch.currentProgram.ifBlank { ch.category },
                                posterUrl = ch.logoUrl,
                                isFavorite = favKeys.contains("LIVE:${ch.id}"),
                                badgeText = "LIVE",
                                onClick = { onPlayChannel(ch) },
                                onToggleFavorite = {
                                    onToggleFavorite("LIVE", ch.id, ch.subscriptionId, ch.name, ch.category, ch.logoUrl, ch.streamUrl)
                                }
                            )
                        }
                    }
                }
            }

            // 8. Popular Movies & Series
            if (popularMovies.isNotEmpty()) {
                item {
                    SectionHeader(strings.popularMovies)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(popularMovies.take(15), key = { it.id }) { m ->
                            CinemaPosterCard(
                                title = m.title,
                                subtitle = m.genre,
                                posterUrl = m.posterUrl,
                                isFavorite = favKeys.contains("VOD:${m.id}"),
                                badgeText = if (m.rating.isNotBlank()) "★ ${m.rating}" else null,
                                onClick = { onPlayMovie(m) },
                                onToggleFavorite = {
                                    onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                }
                            )
                        }
                    }
                }
            }

            if (popularSeries.isNotEmpty()) {
                item {
                    SectionHeader(strings.popularSeries)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(popularSeries.take(15), key = { it.id }) { s ->
                            CinemaPosterCard(
                                title = s.title,
                                subtitle = s.genre,
                                posterUrl = s.posterUrl,
                                isFavorite = favKeys.contains("SERIES:${s.id}"),
                                badgeText = if (s.rating.isNotBlank()) "★ ${s.rating}" else null,
                                onClick = { onOpenSeries(s) },
                                onToggleFavorite = {
                                    onToggleFavorite("SERIES", s.id, s.subscriptionId, s.title, s.genre, s.posterUrl, "")
                                }
                            )
                        }
                    }
                }
            }

            // 9. Kids
            val hasKids = kidsItems.first.isNotEmpty() || kidsItems.second.isNotEmpty() || kidsItems.third.isNotEmpty()
            if (hasKids) {
                item {
                    SectionHeader(strings.kidsSection)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(kidsItems.first.take(10), key = { it.id }) { ch ->
                            CinemaPosterCard(
                                title = ch.name,
                                subtitle = ch.category,
                                posterUrl = ch.logoUrl,
                                isFavorite = favKeys.contains("LIVE:${ch.id}"),
                                badgeText = "KIDS",
                                onClick = { onPlayChannel(ch) },
                                onToggleFavorite = {
                                    onToggleFavorite("LIVE", ch.id, ch.subscriptionId, ch.name, ch.category, ch.logoUrl, ch.streamUrl)
                                }
                            )
                        }
                        items(kidsItems.second.take(10), key = { it.id }) { m ->
                            CinemaPosterCard(
                                title = m.title,
                                subtitle = m.genre,
                                posterUrl = m.posterUrl,
                                isFavorite = favKeys.contains("VOD:${m.id}"),
                                badgeText = "KIDS",
                                onClick = { onPlayMovie(m) },
                                onToggleFavorite = {
                                    onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                }
                            )
                        }
                    }
                }
            }

            // 10. Favorites & Recently Added & Recommendations
            if (favorites.isNotEmpty()) {
                item {
                    SectionHeader(strings.favoritesSection)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favorites.take(15), key = { it.key }) { fav ->
                            CinemaPosterCard(
                                title = fav.title,
                                subtitle = fav.subtitle,
                                posterUrl = fav.posterUrl,
                                isFavorite = true,
                                badgeText = fav.mediaType,
                                onClick = {
                                    when (fav.mediaType) {
                                        "LIVE" -> channels.firstOrNull { it.id == fav.itemId }?.let(onPlayChannel)
                                        "VOD" -> movies.firstOrNull { it.id == fav.itemId }?.let(onPlayMovie)
                                        "SERIES" -> series.firstOrNull { it.id == fav.itemId }?.let(onOpenSeries)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (latestMoviesAndSeries.first.isNotEmpty() || latestMoviesAndSeries.second.isNotEmpty()) {
                item {
                    SectionHeader(strings.recentlyAdded)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(latestMoviesAndSeries.first, key = { "add_m_${it.id}" }) { m ->
                            CinemaPosterCard(
                                title = m.title,
                                subtitle = m.genre,
                                posterUrl = m.posterUrl,
                                isFavorite = favKeys.contains("VOD:${m.id}"),
                                badgeText = "NOUVEAU",
                                onClick = { onPlayMovie(m) },
                                onToggleFavorite = {
                                    onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                }
                            )
                        }
                        items(latestMoviesAndSeries.second, key = { "add_s_${it.id}" }) { s ->
                            CinemaPosterCard(
                                title = s.title,
                                subtitle = s.genre,
                                posterUrl = s.posterUrl,
                                isFavorite = favKeys.contains("SERIES:${s.id}"),
                                badgeText = "SÉRIE",
                                onClick = { onOpenSeries(s) },
                                onToggleFavorite = {
                                    onToggleFavorite("SERIES", s.id, s.subscriptionId, s.title, s.genre, s.posterUrl, "")
                                }
                            )
                        }
                    }
                }
            }

            if (recommendedMovies.isNotEmpty()) {
                item {
                    SectionHeader(strings.recommendations)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recommendedMovies, key = { it.id }) { m ->
                            CinemaPosterCard(
                                title = m.title,
                                subtitle = m.genre,
                                posterUrl = m.posterUrl,
                                isFavorite = favKeys.contains("VOD:${m.id}"),
                                onClick = { onPlayMovie(m) },
                                onToggleFavorite = {
                                    onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                                }
                            )
                        }
                    }
                }
            }

            // 11. Univers & Rubriques Rapides + Protocoles Compatibles
            item {
                val quickRubrics = listOf(
                    Triple("LIVE_TV", strings.menuLiveTv, Icons.Default.LiveTv),
                    Triple("DIRECT", "DIRECT", Icons.Default.LiveTv),
                    Triple("MOVIES", strings.menuMovies, Icons.Default.Movie),
                    Triple("SERIES", strings.menuSeries, Icons.Default.Tv),
                    Triple("SPORT", strings.menuSport, Icons.Default.SportsSoccer),
                    Triple("KIDS", strings.menuKids, Icons.Default.ChildCare),
                    Triple("DOCUMENTARY", strings.menuDocumentary, Icons.Default.Explore),
                    Triple("REPLAY", strings.menuReplay, Icons.Default.Replay),
                    Triple("DAILY_WORLD", strings.menuDailyWorld, Icons.Default.Newspaper),
                    Triple("WORLD", strings.menuWorld, Icons.Default.Public),
                    Triple("COUNTRIES", strings.menuCountries, Icons.Default.Flag),
                    Triple("RADIO", strings.menuRadio, Icons.Default.Radio),
                    Triple("QURAN", strings.menuQuran, Icons.Default.AutoStories),
                    Triple("RAMADAN", strings.menuRamadan, Icons.Default.NightsStay),
                    Triple("GAMES", strings.menuGames, Icons.Default.SportsEsports),
                    Triple("FAVORITES", strings.menuFavorites, Icons.Default.Favorite),
                    Triple("HISTORY", strings.menuHistory, Icons.Default.History),
                    Triple("SEARCH", strings.menuSearch, Icons.Default.Search),
                    Triple("APPS", strings.menuApps, Icons.Default.Apps),
                    Triple("SUBSCRIPTIONS", strings.menuSubscriptions, Icons.Default.Subscriptions),
                    Triple("QR_TRANSFER", "QR TV", Icons.Default.QrCode2),
                    Triple("DIAGNOSTICS", strings.menuDiagnostics, Icons.Default.Speed),
                    Triple("SETTINGS", strings.menuSettings, Icons.Default.Settings)
                )
                SectionHeader("Univers ROKHOU WORLD LAUNCHER")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(quickRubrics) { (key, label, icon) ->
                        var isFocused by remember { mutableStateOf(false) }
                        Surface(
                            color = if (isFocused) RoyalBluePrimary.copy(alpha = 0.92f) else RoyalSurface.copy(alpha = 0.76f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    width = if (isFocused) 1.6.dp else 1.dp,
                                    color = if (isFocused) SubtleGold else SilverBorder,
                                    shape = RoundedCornerShape(50)
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .focusable()
                                .clickable { onNavigateRubricKey(key) }
                                .testTag("home_quick_$key")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(icon, contentDescription = label, tint = if (isFocused) SubtleGold else SilverText, modifier = Modifier.size(18.dp))
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isFocused) SilverCrisp else SilverText
                                )
                            }
                        }
                    }
                }
            }

        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = RoyalCanvas,
            contentColor = SilverCrisp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.notificationsTitle, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                if (notifications.isEmpty()) {
                    Text(strings.noNotifications, color = SilverMuted)
                } else {
                    notifications.take(12).forEach { n ->
                        RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(n.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                                Text(n.body, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    selectedPlatform?.let { platform ->
        com.example.ui.components.StreamingPlatformInAppOverlay(
            platform = platform,
            language = settings.language,
            channels = channels,
            movies = movies,
            series = series,
            hasActiveSubscription = subscriptions.any { it.isActive },
            onPlayChannel = onPlayChannel,
            onPlayMovie = onPlayMovie,
            onOpenSeries = onOpenSeries,
            onNavigateSubscriptions = onNavigateSubscriptions,
            onDismiss = { selectedPlatform = null }
        )
    }
}

@Composable
private fun HomeFloatingAppShortcut(
    app: com.example.data.launcher.InstalledAppInfo,
    onClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var iconBmp by remember(app.packageName) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(app.packageName) {
        iconBmp = com.example.data.launcher.InstalledAppsRepository.getAppIcon(context, app.packageName)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(74.dp)
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag("home_app_shortcut_${app.packageName}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) SubtleGold else Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            val bmp = iconBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = app.label,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Icon(Icons.Default.Apps, contentDescription = app.label, tint = SubtleGold, modifier = Modifier.size(30.dp))
            }
        }
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (focused) SubtleGold else SilverText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .background(
                        Brush.verticalGradient(listOf(SkyBlueGlow, SubtleGold)),
                        RoundedCornerShape(50)
                    )
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badgeLabel.isNullOrBlank()) {
                Surface(
                    color = RoyalPurple.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel, color = SubtleGold, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(3.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(16.dp))
            }
        }
    }
}
