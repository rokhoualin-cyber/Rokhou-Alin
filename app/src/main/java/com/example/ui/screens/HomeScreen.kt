package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.prefs.InterfaceMode
import com.example.data.prefs.UserSettings
import com.example.data.services.StreamingPlatformEntry
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.LocalSpectralPalette
import com.example.ui.components.RokhouBrandHeader
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.SportDirectArenaCard
import com.example.ui.components.StreamingPlatformShortcutsRow
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold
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

private data class CoreHubTile(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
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
    weatherSummary: String? = null,
    precomputedSmartProfile: com.example.ai.SmartUserProfile? = null,
    onOpenAllMenu: () -> Unit = {}
) {
    val strings = LocalStrings.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf<StreamingPlatformEntry?>(null) }
    val firstCoreTileFocus = remember { FocusRequester() }

    val context = androidx.compose.ui.platform.LocalContext.current
    val isTvDevice = remember(context) {
        runCatching {
            val um = context.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager
            um?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        }.getOrDefault(false)
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    LaunchedEffect(settings.interfaceMode, isTvDevice) {
        if (isTvDevice || settings.interfaceMode == InterfaceMode.TV_DPAD) {
            // One-shot initial focus on the primary Live TV hub tile so TV remote always starts visibly focused
            delay(60L)
            runCatching { firstCoreTileFocus.requestFocus() }
        }
    }

    val timeStr = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateStr = remember(nowMillis, settings.language) {
        SimpleDateFormat("EEE d MMM", Locale(settings.language.code)).format(Date(nowMillis))
    }

    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    val activeSubCount = remember(subscriptions) { subscriptions.count { it.isActive } }
    val sportChannels = remember(channels) { channels.filter { it.isSport }.take(10) }

    val discoveryMovies = remember(movies) {
        (movies.filter { it.isRecent } + movies).distinctBy { it.id }.take(10)
    }
    val discoverySeries = remember(series) {
        (series.filter { it.isRecent } + series).distinctBy { it.id }.take(6)
    }

    val smartProfile = remember(precomputedSmartProfile, subscriptions, channels, movies, series, favorites, history) {
        precomputedSmartProfile ?: com.example.ai.SmartPreferenceEngine.buildProfile(
            subscriptions = subscriptions,
            channels = channels,
            movies = movies,
            series = series,
            favorites = favorites,
            history = history
        )
    }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val pinnedInstalled = remember(settings.pinnedAppPackages, installedApps, settings.hiddenAppPackages) {
        if (settings.pinnedAppPackages.isEmpty()) emptyList()
        else {
            val map = installedApps.associateBy { it.packageName }
            settings.pinnedAppPackages
                .filter { it !in settings.hiddenAppPackages }
                .mapNotNull { map[it] }
                .take(8)
        }
    }

    val showcasePosters = remember {
        listOf(
            CinemaShowcasePoster("Cinéma Ultra 4K", "Films & Blockbusters", "FILMS", R.drawable.img_spectral_prism_cinema_1797682194091, "MOVIES"),
            CinemaShowcasePoster("Séries Exclusives", "Saisons complètes", "SÉRIES", R.drawable.img_spectral_series_silk_1797682226354, "SERIES"),
            CinemaShowcasePoster("Direct TV HD", "Chaînes en direct", "DIRECT", R.drawable.img_spectral_live_broadcast_1797682192793, "LIVE_TV"),
            CinemaShowcasePoster("Arène Sport", "Direct & Matchs", "SPORT", R.drawable.img_spectral_sport_pulse_1797682192429, "SPORT")
        )
    }

    val coreTiles = remember(strings, channels.size, movies.size, series.size, activeSubCount, settings.language) {
        val liveSub = if (channels.isNotEmpty()) "${channels.size} • Direct" else when (settings.language) {
            AppLanguage.AR -> "البث المباشر"
            AppLanguage.EN -> "Live Channels"
            AppLanguage.FR -> "Chaînes en direct"
        }
        val moviesSub = if (movies.isNotEmpty()) "${movies.size} • VOD" else when (settings.language) {
            AppLanguage.AR -> "أفلام وسينما"
            AppLanguage.EN -> "Cinema & VOD"
            AppLanguage.FR -> "Films & Cinéma"
        }
        val seriesSub = if (series.isNotEmpty()) "${series.size} • HD" else when (settings.language) {
            AppLanguage.AR -> "حلقات ومواسم"
            AppLanguage.EN -> "Seasons & Episodes"
            AppLanguage.FR -> "Saisons & Épisodes"
        }
        val settingsSub = if (activeSubCount > 0) "$activeSubCount abo(s)" else when (settings.language) {
            AppLanguage.AR -> "الإعدادات والاشتراكات"
            AppLanguage.EN -> "Prefs & Sources"
            AppLanguage.FR -> "Réglages & IPTV"
        }
        listOf(
            CoreHubTile("LIVE_TV", strings.menuLiveTv, liveSub, Icons.Default.LiveTv, SkyBlueGlow) {
                onNavigateRubricKey("LIVE_TV")
            },
            CoreHubTile("MOVIES", strings.menuMovies, moviesSub, Icons.Default.Movie, SoftGold) {
                onNavigateRubricKey("MOVIES")
            },
            CoreHubTile("SERIES", strings.menuSeries, seriesSub, Icons.Default.Tv, Color(0xFFA78BFA)) {
                onNavigateRubricKey("SERIES")
            },
            CoreHubTile("SETTINGS", strings.menuSettings, settingsSub, Icons.Default.Settings, Color(0xFF5EEAD4)) {
                onNavigateSettings()
            }
        )
    }

    val quickRubrics = remember(strings) {
        listOf(
            Triple("LIVE_TV", strings.menuLiveTv, Icons.Default.LiveTv),
            Triple("MOVIES", strings.menuMovies, Icons.Default.Movie),
            Triple("SERIES", strings.menuSeries, Icons.Default.Tv),
            Triple("SPORT", strings.menuSport, Icons.Default.SportsSoccer),
            Triple("KIDS", strings.menuKids, Icons.Default.ChildCare),
            Triple("REPLAY", strings.menuReplay, Icons.Default.Replay),
            Triple("FAVORITES", strings.menuFavorites, Icons.Default.Favorite),
            Triple("SUBSCRIPTIONS", strings.menuSubscriptions, Icons.Default.Subscriptions),
            Triple("QR_TRANSFER", "QR TV", Icons.Default.QrCode2),
            Triple("SETTINGS", strings.menuSettings, Icons.Default.Settings)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTv = maxWidth >= 720.dp
        val sectionGap = if (isWideTv) 18.dp else 16.dp
        val sidePad = if (isWideTv) 24.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            // 1. Minimalist Top Bar: Brand + ONLY 3 crisp primary icons (Notifications only shown when unread)
            item(key = "home_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad, vertical = 4.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (unreadCount > 0) {
                            var notifFocused by remember { mutableStateOf(false) }
                            IconButton(
                                onClick = {
                                    showNotificationsSheet = true
                                    onMarkNotificationsRead()
                                },
                                modifier = Modifier
                                    .orbitingGoldenFocusGlow(focused = notifFocused, cornerRadius = 24.dp, strokeWidth = 2.2.dp)
                                    .onFocusChanged { notifFocused = it.isFocused }
                            ) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = SubtleGold, contentColor = Color(0xFF0A0D14)) {
                                            Text(unreadCount.toString())
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        contentDescription = strings.notificationsTitle,
                                        tint = RokhouIconColors.tint(focused = notifFocused, selected = false)
                                    )
                                }
                            }
                        }

                        var searchFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = onNavigateSearch,
                            modifier = Modifier
                                .orbitingGoldenFocusGlow(focused = searchFocused, cornerRadius = 24.dp, strokeWidth = 2.2.dp)
                                .onFocusChanged { searchFocused = it.isFocused }
                                .testTag("home_search_button")
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = strings.menuSearch,
                                tint = RokhouIconColors.tint(focused = searchFocused, selected = false)
                            )
                        }

                        var wallFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = onOpenWallpapers,
                            modifier = Modifier
                                .orbitingGoldenFocusGlow(focused = wallFocused, cornerRadius = 24.dp, strokeWidth = 2.2.dp)
                                .onFocusChanged { wallFocused = it.isFocused }
                                .testTag("home_wallpaper_button")
                        ) {
                            Icon(
                                Icons.Default.Wallpaper,
                                contentDescription = "Wallpapers",
                                tint = RokhouIconColors.tint(focused = wallFocused, selected = false)
                            )
                        }

                        var settingsFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = onNavigateSettings,
                            modifier = Modifier
                                .orbitingGoldenFocusGlow(focused = settingsFocused, cornerRadius = 24.dp, strokeWidth = 2.2.dp)
                                .onFocusChanged { settingsFocused = it.isFocused }
                                .testTag("home_settings_button")
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = strings.menuSettings,
                                tint = RokhouIconColors.tint(focused = settingsFocused, selected = false)
                            )
                        }
                    }
                }
            }

            // 2. Single Calm Status Line: Clock • Date • Weather | Network & Subscriptions
            item(key = "home_status_line") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = timeStr,
                            style = if (isWideTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Light,
                            color = SilverCrisp
                        )
                        Text(
                            text = buildString {
                                append(dateStr)
                                if (!weatherSummary.isNullOrBlank()) {
                                    append(" • ")
                                    append(weatherSummary)
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = SubtleGold.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x330F213B))
                            .border(0.8.dp, if (isOnline) StatusEmerald.copy(alpha = 0.45f) else StatusAlert.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .clickable(onClick = onNavigateSubscriptions)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("home_light_iptv_status")
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = if (isOnline) StatusEmerald else StatusAlert,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (activeSubCount > 0) "$activeSubCount abo" else "IPTV",
                            style = MaterialTheme.typography.labelMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. PROMINENT 4-TILE CORE LAUNCHER HUB (1 press/tap to Live TV, Movies, Series, Settings!)
            item(key = "home_core_hub") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad)
                        .testTag("home_core_launcher_hub"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isWideTv) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            coreTiles.forEachIndexed { idx, tile ->
                                HomeCoreHubCard(
                                    tile = tile,
                                    compact = false,
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (idx == 0) Modifier.focusRequester(firstCoreTileFocus) else Modifier)
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HomeCoreHubCard(tile = coreTiles[0], compact = true, modifier = Modifier.weight(1f))
                                HomeCoreHubCard(tile = coreTiles[1], compact = true, modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HomeCoreHubCard(tile = coreTiles[2], compact = true, modifier = Modifier.weight(1f))
                                HomeCoreHubCard(tile = coreTiles[3], compact = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Compact Spotlight Hero Banner (single clear CTA, proportional height)
            item(key = "home_hero") {
                val featuredMovie = movies.firstOrNull()
                val featuredChannel = channels.firstOrNull()
                val heroBgUrl = featuredMovie?.backdropUrl?.ifBlank { featuredMovie.posterUrl }
                    ?: featuredChannel?.logoUrl.orEmpty()
                val spectral = LocalSpectralPalette.current

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad)
                        .height(if (isWideTv) 176.dp else 156.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.9.dp, spectral.primaryGlow.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        RoyalBlueDeep.copy(alpha = 0.90f),
                                        RoyalCanvas.copy(alpha = 0.58f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isWideTv) 22.dp else 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    featuredMovie != null -> "À LA UNE • ${featuredMovie.genre.ifBlank { "CINÉMA" }}"
                                    featuredChannel != null -> "EN DIRECT • ${featuredChannel.category}"
                                    else -> "ROKHOU WORLD LAUNCHER"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = featuredMovie?.title ?: featuredChannel?.name ?: strings.emptyHomeTitle,
                                style = if (isWideTv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    featuredMovie != null -> "${channels.size} chaînes • ${movies.size} films • ${series.size} séries"
                                    featuredChannel != null -> featuredChannel.currentProgram.ifBlank { "${channels.size} chaînes prêtes" }
                                    else -> strings.emptyHomeSubtitle
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        when {
                            featuredMovie != null -> Button(
                                onClick = { onPlayMovie(featuredMovie) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("hero_play_movie")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.playNow, fontWeight = FontWeight.Bold)
                            }
                            featuredChannel != null -> Button(
                                onClick = { onPlayChannel(featuredChannel) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("hero_play_live")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.playNow, fontWeight = FontWeight.Bold)
                            }
                            else -> Button(
                                onClick = onNavigateSubscriptions,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("hero_add_subscription")
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.addSubscription, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 5. Continue Watching (only when user actually has history)
            if (history.isNotEmpty()) {
                item(key = "home_continue") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = strings.continueWatching)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = sidePad),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(history.take(12), key = { "hist_${it.key}" }) { item ->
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
            }

            // 6. Streaming Platform Shortcuts (single clean floating logo row)
            if (streamingPlatforms.isNotEmpty()) {
                item(key = "home_platforms") {
                    StreamingPlatformShortcutsRow(
                        platforms = streamingPlatforms,
                        onSelectPlatform = { selectedPlatform = it }
                    )
                }
            }

            // 7. Single Unified Discovery Row (no more 6 overlapping duplicated carousels!)
            item(key = "home_nouveautes") {
                Column(
                    modifier = Modifier.testTag("home_nouveautes_posters_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(
                        title = "Nouveautés & À découvrir",
                        actionLabel = strings.menuMovies,
                        onActionClick = { onNavigateRubricKey("MOVIES") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = sidePad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (discoveryMovies.isNotEmpty() || discoverySeries.isNotEmpty()) {
                            items(discoveryMovies, key = { "disc_m_${it.id}" }) { m ->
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
                            items(discoverySeries, key = { "disc_s_${it.id}" }) { s ->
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
                            items(showcasePosters, key = { "sc_${it.rubricKey}" }) { showcase ->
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

            // 8. Compact Direct Sport Strip
            item(key = "home_direct_sport") {
                Column(
                    modifier = Modifier.testTag("home_direct_sport_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(
                        title = "Direct Sport",
                        badgeLabel = "LIVE",
                        actionLabel = "Ouvrir",
                        onActionClick = { onNavigateRubricKey("SPORT") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = sidePad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (sportChannels.isNotEmpty()) {
                            items(sportChannels, key = { "sport_${it.id}" }) { ch ->
                                SportDirectArenaCard(
                                    title = ch.name,
                                    subtitle = ch.currentProgram.ifBlank { ch.category },
                                    logoUrl = ch.logoUrl,
                                    badgeLabel = "SPORT",
                                    onClick = { onPlayChannel(ch) }
                                )
                            }
                        } else {
                            item(key = "sport_empty_arena") {
                                SportDirectArenaCard(
                                    title = "Arène Direct Sport",
                                    subtitle = "Accès rapide aux chaînes sportives",
                                    logoUrl = "",
                                    badgeLabel = "SPORT",
                                    onClick = { onNavigateRubricKey("SPORT") }
                                )
                            }
                            item(key = "sport_empty_live") {
                                SportDirectArenaCard(
                                    title = "TV en Direct HD",
                                    subtitle = "Toutes vos chaînes en direct",
                                    logoUrl = "",
                                    badgeLabel = "LIVE",
                                    onClick = { onNavigateRubricKey("LIVE_TV") }
                                )
                            }
                        }
                    }
                }
            }

            // 9. Pinned Favorite Apps (only if user pinned any)
            if (pinnedInstalled.isNotEmpty()) {
                item(key = "home_pinned_apps") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = strings.menuApps,
                            actionLabel = "Tout",
                            onActionClick = { onNavigateRubricKey("APPS") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = sidePad),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(pinnedInstalled, key = { "fav_app_${it.packageName}" }) { app ->
                                HomeFloatingAppShortcut(app = app, onClick = { onLaunchInstalledApp(app) })
                            }
                        }
                    }
                }
            }

            // 10. Clean Non-Repetitive Quick Access Strip + Full Menu Trigger
            item(key = "home_quick_access") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Accès rapide",
                        actionLabel = "Toutes les sections",
                        onActionClick = onOpenAllMenu
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = sidePad),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(quickRubrics, key = { it.first }) { (key, label, icon) ->
                            var isFocused by remember { mutableStateOf(false) }
                            Surface(
                                color = if (isFocused) RokhouIconColors.GoldCore.copy(alpha = 0.16f) else RoyalSurface.copy(alpha = 0.62f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .orbitingGoldenFocusGlow(
                                        focused = isFocused,
                                        cornerRadius = 26.dp,
                                        strokeWidth = 2.4.dp
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .clickable { onNavigateRubricKey(key) }
                                    .testTag("home_quick_$key")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = RokhouIconColors.tint(focused = isFocused, selected = false),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isFocused) RokhouIconColors.GoldBright else SilverText,
                                        maxLines = 1
                                    )
                                }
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
private fun HomeCoreHubCard(
    tile: CoreHubTile,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    Box(
        modifier = modifier
            .heightIn(min = if (compact) 84.dp else 102.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    if (isFocused) {
                        listOf(RoyalSurfaceElevated.copy(alpha = 0.94f), RokhouIconColors.GoldCore.copy(alpha = 0.16f))
                    } else {
                        listOf(Color(0x9912233E), Color(0x660D182C))
                    }
                )
            )
            .orbitingGoldenFocusGlow(
                focused = isFocused,
                cornerRadius = if (compact) 18.dp else 22.dp,
                strokeWidth = 2.6.dp
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = tile.onClick)
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 12.dp else 16.dp)
            .testTag("home_tile_${tile.key}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 42.dp else 50.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFocused) RokhouIconColors.Focused.copy(alpha = 0.18f)
                        else RokhouIconColors.Normal.copy(alpha = 0.16f)
                    )
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.title,
                    tint = RokhouIconColors.tint(focused = isFocused, selected = false),
                    modifier = Modifier.size(if (compact) 23.dp else 27.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tile.title,
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isFocused) RokhouIconColors.GoldBright else SilverCrisp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFocused) RokhouIconColors.Selected else SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
            .clickable(onClick = onClick)
            .testTag("home_app_shortcut_${app.packageName}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .orbitingGoldenFocusGlow(
                    focused = focused,
                    cornerRadius = 16.dp,
                    strokeWidth = 2.4.dp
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
                Icon(
                    Icons.Default.Apps,
                    contentDescription = app.label,
                    tint = RokhouIconColors.tint(focused = focused, selected = false),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (focused) RokhouIconColors.GoldBright else SilverText,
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
            .padding(horizontal = 20.dp, vertical = 2.dp),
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
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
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
