package com.example.ui.screens

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.dpadKeyboardOnOk
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import com.example.data.services.SportLeagueSpec
import com.example.data.services.SportMatchEvent
import com.example.i18n.LocalStrings
import com.example.player.formatDurationMs
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.SportDirectArenaCard
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalGradients
import com.example.ui.theme.SoftGold
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.SubtleGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CatalogSort(val label: String) { RECENT("Récents"), POPULAR("Populaires"), ALPHA("A - Z") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoviesScreen(
    movies: List<VodEntity>,
    subscriptions: List<SubscriptionEntity> = emptyList(),
    persistedCategories: List<CategoryEntity> = emptyList(),
    favorites: List<FavoriteEntity>,
    history: List<HistoryEntity>,
    watchLaterKeys: Set<String> = emptySet(),
    syncProgress: com.example.data.iptv.SyncProgress? = null,
    mediaTranslationState: com.example.ai.AiLoadState<com.example.ai.AiMediaTranslation> = com.example.ai.AiLoadState.Idle,
    onTranslateMedia: ((title: String, originalText: String, mediaType: String, category: String, targetLang: String) -> Unit)? = null,
    onClearMediaTranslation: (() -> Unit)? = null,
    onPlayMovie: (VodEntity, Long?) -> Unit,
    onToggleFavorite: (VodEntity) -> Unit,
    onToggleWatchLater: (VodEntity) -> Unit = {},
    onRetryVodSeries: (() -> Unit)? = null
) {
    val strings = LocalStrings.current
    var search by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var selectedSubId by remember { mutableStateOf<Long?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var watchLaterOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(CatalogSort.RECENT) }
    var selectedMovie by remember { mutableStateOf<VodEntity?>(null) }
    var showFilters by remember { mutableStateOf(false) }

    val genres = remember(movies, persistedCategories, selectedSubId) {
        val itemGenres = movies
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .map { it.genre.trim() }
            .filter { it.isNotBlank() }
        val storedCats = persistedCategories
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .sortedBy { it.sortOrder }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        if (storedCats.isNotEmpty()) (storedCats + itemGenres).distinct() else itemGenres.distinct().sorted()
    }
    val years = remember(movies, selectedSubId) {
        movies
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .map { it.year.trim() }
            .filter { it.length == 4 && it.all { ch -> ch.isDigit() } }
            .distinct()
            .sortedDescending()
            .take(15)
    }
    val favIds = remember(favorites) { favorites.filter { it.mediaType == "VOD" }.map { it.itemId }.toSet() }
    val historyMap = remember(history) { history.filter { it.mediaType == "VOD" }.associateBy { it.itemId } }

    val filtered = remember(movies, search, selectedGenre, selectedYear, selectedSubId, favoritesOnly, watchLaterOnly, watchLaterKeys, favIds, sort) {
        val base = movies.filter { m ->
            (search.isBlank() || m.title.contains(search, true) || m.genre.contains(search, true)) &&
                (selectedGenre == null || m.genre == selectedGenre) &&
                (selectedYear == null || m.year == selectedYear) &&
                (selectedSubId == null || m.subscriptionId == selectedSubId) &&
                (!favoritesOnly || favIds.contains(m.id)) &&
                (!watchLaterOnly || watchLaterKeys.contains("VOD:${m.id}"))
        }
        when (sort) {
            CatalogSort.RECENT -> base.sortedByDescending { it.addedTimestamp }
            CatalogSort.POPULAR -> base.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            CatalogSort.ALPHA -> base.sortedBy { it.title }
        }
    }

    val hasActiveFilter = search.isNotBlank() || selectedGenre != null || selectedYear != null || selectedSubId != null || favoritesOnly || watchLaterOnly
    val spotlightMovie = remember(filtered, hasActiveFilter) {
        if (!hasActiveFilter && filtered.size > 1) filtered.firstOrNull() else null
    }
    val gridMovies = remember(filtered, spotlightMovie) {
        if (spotlightMovie != null) filtered.drop(1) else filtered
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(152.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            RubricIdentityBanner(
                spec = RubricVisualSpec.MOVIES,
                title = strings.menuMovies,
                subtitle = "${movies.size} film(s) • ${genres.size} genre(s)"
            )
        }

        if (syncProgress != null && syncProgress.vodError.isNotBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth().testTag("movies_error_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("خطأ في تحميل الأفلام (القنوات المباشرة لم تتأثر)", style = MaterialTheme.typography.titleSmall, color = SubtleGold)
                            Text(syncProgress.vodError, style = MaterialTheme.typography.bodySmall, color = SilverText)
                        }
                        if (onRetryVodSeries != null) {
                            TextButton(onClick = onRetryVodSeries, modifier = Modifier.testTag("movies_retry_vod_btn")) {
                                Text("إعادة", color = SubtleGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (movies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SmartProactiveStrip(
                    message = com.example.ai.SmartPreferenceEngine.proactiveSectionHint("MOVIES", movies.size),
                    buttonLabel = "اختر لي فيلم",
                    onPick = {
                        val pick = com.example.ai.SmartPreferenceEngine.pickBestNowMovie(movies, history, favIds)
                        if (pick != null) {
                            onClearMediaTranslation?.invoke()
                            selectedMovie = pick
                        }
                    },
                    modifier = Modifier.testTag("movies_smart_pick_btn")
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            val activeFilterCount = listOfNotNull(selectedGenre, selectedYear, selectedSubId).size +
                (if (favoritesOnly) 1 else 0) + (if (watchLaterOnly) 1 else 0) + (if (sort != CatalogSort.RECENT) 1 else 0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SubtleGold) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", tint = SilverText)
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    modifier = Modifier.dpadKeyboardOnOk()
                        .weight(1f)
                        .testTag("movies_search_input")
                )
                FilterChip(
                    selected = showFilters || activeFilterCount > 0,
                    onClick = { showFilters = !showFilters },
                    label = {
                        Text(if (activeFilterCount > 0) "Filtres ($activeFilterCount)" else "Filtres")
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RoyalSurface.copy(alpha = 0.85f),
                        labelColor = SilverCrisp,
                        selectedContainerColor = RoyalBluePrimary,
                        selectedLabelColor = SoftGold
                    ),
                    modifier = Modifier.testTag("movies_toggle_filters_chip")
                )
            }
        }

        // Keep provider bouquets/categories directly reachable; advanced filters remain optional.
        if (genres.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    modifier = Modifier.focusGroup().testTag("movies_category_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(genres) { genre ->
                        FilterChip(
                            selected = selectedGenre == genre,
                            onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
                            label = { Text(genre) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedGenre == genre,
                                borderColor = SilverBorder,
                                selectedBorderColor = SkyBlueGlow.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }
        }

        if (showFilters) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Favoris") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = favoritesOnly,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = watchLaterOnly,
                        onClick = { watchLaterOnly = !watchLaterOnly },
                        label = { Text("لاحقاً") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        modifier = Modifier.testTag("movies_watch_later_chip")
                    )
                }
                items(CatalogSort.entries) { s ->
                    FilterChip(
                        selected = sort == s,
                        onClick = { sort = s },
                        label = { Text(s.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = sort == s,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        )
                    )
                }
                if (subscriptions.size > 1) {
                    items(subscriptions) { sub ->
                        FilterChip(
                            selected = selectedSubId == sub.id,
                            onClick = { selectedSubId = if (selectedSubId == sub.id) null else sub.id },
                            label = { Text(sub.name) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                }
                items(years) { yr ->
                    FilterChip(
                        selected = selectedYear == yr,
                        onClick = { selectedYear = if (selectedYear == yr) null else yr },
                        label = { Text(yr) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        )
                    )
                }
            }
        }
        }

        if (spotlightMovie != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val spotHist = historyMap[spotlightMovie.id]
                var isSpotFocused by remember { mutableStateOf(false) }
                Surface(
                    color = RoyalCanvas,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(214.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            width = if (isSpotFocused) 2.dp else 1.2.dp,
                            brush = if (isSpotFocused) {
                                Brush.linearGradient(listOf(SubtleGold, SkyBlueGlow))
                            } else {
                                Brush.linearGradient(listOf(SkyBlueGlow.copy(alpha = 0.72f), SubtleGold.copy(alpha = 0.42f)))
                            },
                            shape = RoundedCornerShape(26.dp)
                        )
                        .onFocusChanged { isSpotFocused = it.isFocused }
                        .clickable { selectedMovie = spotlightMovie }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_cinema_royal_1797344424394),
                            contentDescription = spotlightMovie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (spotlightMovie.posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = spotlightMovie.posterUrl,
                                contentDescription = spotlightMovie.title,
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
                                            RoyalBlueDeep.copy(alpha = 0.94f),
                                            RoyalCanvas.copy(alpha = 0.80f),
                                            RoyalBlueDeep.copy(alpha = 0.40f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = RoyalBluePrimary, shape = RoundedCornerShape(50)) {
                                        Text(
                                            "À L'AFFICHE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SubtleGold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (spotlightMovie.rating.isNotBlank()) {
                                        Surface(
                                            color = RoyalSurface.copy(alpha = 0.9f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                "★ ${spotlightMovie.rating}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SubtleGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = spotlightMovie.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SilverCrisp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = listOfNotNull(
                                    spotlightMovie.genre.takeIf { it.isNotBlank() },
                                    spotlightMovie.year.takeIf { it.isNotBlank() },
                                    spotlightMovie.durationMinutes.takeIf { it > 0 }?.let { "$it min" }
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = SilverText)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onPlayMovie(spotlightMovie, spotHist?.positionMs ?: 0L) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (spotHist != null && spotHist.positionMs > 5000L) strings.resumeAt else strings.playNow,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { selectedMovie = spotlightMovie },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.65f))
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Détails", color = SilverCrisp)
                                    }
                                }
                            }
                            if (spotlightMovie.posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = spotlightMovie.posterUrl,
                                    contentDescription = spotlightMovie.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(108.dp)
                                        .height(166.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(1.dp, SubtleGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filtered.size} film(s) • ${sort.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverText
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = {
                                search = ""
                                selectedGenre = null
                                selectedSubId = null
                                favoritesOnly = false
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Réinitialiser les filtres", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RoyalGlassCard {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(44.dp))
                            Text(
                                text = if (selectedGenre != null) "Aucun film dans « $selectedGenre »" else "Aucun film disponible",
                                color = SilverCrisp,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (hasActiveFilter) {
                                OutlinedButton(
                                    onClick = {
                                        search = ""
                                        selectedGenre = null
                                        selectedSubId = null
                                        favoritesOnly = false
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.6f))
                                ) {
                                    Text("Réinitialiser les filtres", color = SilverCrisp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(gridMovies, key = { it.id }) { m ->
                val hist = historyMap[m.id]
                val frac = if (hist != null && hist.durationMs > 0L) hist.positionMs.toFloat() / hist.durationMs.toFloat() else null
                MediaPosterCard(
                    title = m.title,
                    subtitle = listOf(m.genre, m.year).filter { it.isNotBlank() }.joinToString(" • "),
                    posterUrl = m.posterUrl,
                    isFavorite = favIds.contains(m.id),
                    progressFraction = frac,
                    badgeText = if (m.rating.isNotBlank()) "★ ${m.rating}" else null,
                    onClick = { selectedMovie = m },
                    onToggleFavorite = { onToggleFavorite(m) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    selectedMovie?.let { movie ->
        val hist = historyMap[movie.id]
        val moviePlayFocusRequester = remember(movie.id) { FocusRequester() }
        LaunchedEffect(movie.id) {
            // Wait until the dialog content and its focus target are attached before requesting focus.
            withFrameNanos { }
            runCatching { moviePlayFocusRequester.requestFocus() }
        }
        Dialog(
            onDismissRequest = { selectedMovie = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f),
                shape = RoundedCornerShape(24.dp),
                color = RoyalCanvas,
                contentColor = SilverCrisp
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Cinema Backdrop Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_cinema_royal_1797344424394),
                        contentDescription = movie.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (movie.posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = movie.posterUrl,
                            contentDescription = movie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(RoyalBlueDeep.copy(alpha = 0.30f), RoyalCanvas.copy(alpha = 0.96f))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (movie.posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = movie.posterUrl,
                                contentDescription = movie.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(128.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.2.dp, SubtleGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(movie.title, style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (movie.rating.isNotBlank()) {
                                    Surface(color = RoyalBluePrimary, shape = RoundedCornerShape(50)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(12.dp))
                                            Text(movie.rating, style = MaterialTheme.typography.labelSmall, color = SilverCrisp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (movie.year.isNotBlank()) {
                                    Surface(color = RoyalSurface, shape = RoundedCornerShape(50)) {
                                        Text(movie.year, style = MaterialTheme.typography.labelSmall, color = SilverText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                if (movie.durationMinutes > 0) {
                                    Surface(color = RoyalSurface, shape = RoundedCornerShape(50)) {
                                        Text("${movie.durationMinutes} min", style = MaterialTheme.typography.labelSmall, color = SilverText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (movie.genre.isNotBlank()) {
                        Text(movie.genre, style = MaterialTheme.typography.labelLarge, color = SubtleGold, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        movie.description.ifBlank { "Film fourni par votre abonnement IPTV." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (onTranslateMedia != null) {
                        AiMediaTranslationSection(
                            state = mediaTranslationState,
                            onTranslate = { lang ->
                                onTranslateMedia(
                                    movie.title,
                                    movie.description,
                                    "MOVIE",
                                    movie.genre,
                                    lang
                                )
                            },
                            onClear = { onClearMediaTranslation?.invoke() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                selectedMovie = null
                                onPlayMovie(movie, hist?.positionMs ?: 0L)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.weight(1f).focusRequester(moviePlayFocusRequester)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (hist != null && hist.positionMs > 5000L)
                                    "${strings.resumeAt} (${formatDurationMs(hist.positionMs)})"
                                else strings.playNow,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(movie) }) {
                            Icon(
                                if (favIds.contains(movie.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (favIds.contains(movie.id)) SubtleGold else SilverText
                            )
                        }
                        val isSavedLater = watchLaterKeys.contains("VOD:${movie.id}")
                        TextButton(
                            onClick = { onToggleWatchLater(movie) },
                            modifier = Modifier.testTag("movie_detail_watch_later_btn")
                        ) {
                            Text(
                                if (isSavedLater) "✓ لاحقاً" else "+ لاحقاً",
                                color = if (isSavedLater) SubtleGold else SilverText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesScreen(
    series: List<SeriesEntity>,
    subscriptions: List<SubscriptionEntity> = emptyList(),
    persistedCategories: List<CategoryEntity> = emptyList(),
    selectedSeries: SeriesEntity?,
    episodes: List<EpisodeEntity>,
    favorites: List<FavoriteEntity>,
    history: List<HistoryEntity>,
    watchLaterKeys: Set<String> = emptySet(),
    syncProgress: com.example.data.iptv.SyncProgress? = null,
    mediaTranslationState: com.example.ai.AiLoadState<com.example.ai.AiMediaTranslation> = com.example.ai.AiLoadState.Idle,
    onTranslateMedia: ((title: String, originalText: String, mediaType: String, category: String, targetLang: String) -> Unit)? = null,
    onClearMediaTranslation: (() -> Unit)? = null,
    onOpenSeries: (SeriesEntity) -> Unit,
    onCloseSeries: () -> Unit,
    onPlayEpisode: (SeriesEntity, EpisodeEntity) -> Unit,
    onToggleFavorite: (SeriesEntity) -> Unit,
    onToggleWatchLater: (SeriesEntity) -> Unit = {},
    onRetryVodSeries: (() -> Unit)? = null
) {
    val strings = LocalStrings.current
    var search by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var selectedSubId by remember { mutableStateOf<Long?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var watchLaterOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(CatalogSort.RECENT) }
    var showFilters by remember { mutableStateOf(false) }

    val genres = remember(series, persistedCategories, selectedSubId) {
        val itemGenres = series
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .map { it.genre.trim() }
            .filter { it.isNotBlank() }
        val storedCats = persistedCategories
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .sortedBy { it.sortOrder }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        if (storedCats.isNotEmpty()) (storedCats + itemGenres).distinct() else itemGenres.distinct().sorted()
    }
    val years = remember(series, selectedSubId) {
        series
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .map { it.year.trim() }
            .filter { it.length == 4 && it.all { ch -> ch.isDigit() } }
            .distinct()
            .sortedDescending()
            .take(15)
    }
    val favIds = remember(favorites) { favorites.filter { it.mediaType == "SERIES" }.map { it.itemId }.toSet() }
    val filtered = remember(series, search, selectedGenre, selectedYear, selectedSubId, favoritesOnly, watchLaterOnly, watchLaterKeys, favIds, sort) {
        val base = series.filter { s ->
            (search.isBlank() || s.title.contains(search, true) || s.genre.contains(search, true)) &&
                (selectedGenre == null || s.genre == selectedGenre) &&
                (selectedYear == null || s.year == selectedYear) &&
                (selectedSubId == null || s.subscriptionId == selectedSubId) &&
                (!favoritesOnly || favIds.contains(s.id)) &&
                (!watchLaterOnly || watchLaterKeys.contains("SERIES:${s.id}"))
        }
        when (sort) {
            CatalogSort.RECENT -> base.sortedByDescending { it.lastModified }
            CatalogSort.POPULAR -> base.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            CatalogSort.ALPHA -> base.sortedBy { it.title }
        }
    }

    val hasActiveFilter = search.isNotBlank() || selectedGenre != null || selectedYear != null || selectedSubId != null || favoritesOnly || watchLaterOnly
    val spotlightSeries = remember(filtered, hasActiveFilter) {
        if (!hasActiveFilter && filtered.size > 1) filtered.firstOrNull() else null
    }
    val gridSeries = remember(filtered, spotlightSeries) {
        if (spotlightSeries != null) filtered.drop(1) else filtered
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(152.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            RubricIdentityBanner(
                spec = RubricVisualSpec.SERIES,
                title = strings.menuSeries,
                subtitle = "${series.size} série(s) • ${genres.size} genre(s)"
            )
        }

        if (syncProgress != null && syncProgress.seriesError.isNotBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth().testTag("series_error_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("خطأ في تحميل المسلسلات (القنوات المباشرة لم تتأثر)", style = MaterialTheme.typography.titleSmall, color = SubtleGold)
                            Text(syncProgress.seriesError, style = MaterialTheme.typography.bodySmall, color = SilverText)
                        }
                        if (onRetryVodSeries != null) {
                            TextButton(onClick = onRetryVodSeries, modifier = Modifier.testTag("series_retry_vod_btn")) {
                                Text("إعادة", color = SubtleGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (series.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SmartProactiveStrip(
                    message = com.example.ai.SmartPreferenceEngine.proactiveSectionHint("SERIES", series.size),
                    buttonLabel = "اختر لي مسلسل",
                    onPick = {
                        val pick = com.example.ai.SmartPreferenceEngine.pickBestNowSeries(series, history, favIds)
                        if (pick != null) {
                            onClearMediaTranslation?.invoke()
                            onOpenSeries(pick)
                        }
                    },
                    modifier = Modifier.testTag("series_smart_pick_btn")
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            val activeFilterCount = listOfNotNull(selectedGenre, selectedYear, selectedSubId).size +
                (if (favoritesOnly) 1 else 0) + (if (watchLaterOnly) 1 else 0) + (if (sort != CatalogSort.RECENT) 1 else 0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SubtleGold) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", tint = SilverText)
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    modifier = Modifier.dpadKeyboardOnOk()
                        .weight(1f)
                        .testTag("series_search_input")
                )
                FilterChip(
                    selected = showFilters || activeFilterCount > 0,
                    onClick = { showFilters = !showFilters },
                    label = {
                        Text(if (activeFilterCount > 0) "Filtres ($activeFilterCount)" else "Filtres")
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RoyalSurface.copy(alpha = 0.85f),
                        labelColor = SilverCrisp,
                        selectedContainerColor = RoyalBluePrimary,
                        selectedLabelColor = SoftGold
                    ),
                    modifier = Modifier.testTag("series_toggle_filters_chip")
                )
            }
        }

        if (showFilters) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Favoris") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = favoritesOnly,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = watchLaterOnly,
                        onClick = { watchLaterOnly = !watchLaterOnly },
                        label = { Text("لاحقاً") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        modifier = Modifier.testTag("series_watch_later_chip")
                    )
                }
                items(CatalogSort.entries) { s ->
                    FilterChip(
                        selected = sort == s,
                        onClick = { sort = s },
                        label = { Text(s.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = sort == s,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        )
                    )
                }
                if (subscriptions.size > 1) {
                    items(subscriptions) { sub ->
                        FilterChip(
                            selected = selectedSubId == sub.id,
                            onClick = { selectedSubId = if (selectedSubId == sub.id) null else sub.id },
                            label = { Text(sub.name) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                }
                items(genres) { g ->
                    FilterChip(
                        selected = selectedGenre == g,
                        onClick = { selectedGenre = if (selectedGenre == g) null else g },
                        label = { Text(g) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedGenre == g,
                            borderColor = SilverBorder,
                            selectedBorderColor = SkyBlueGlow.copy(alpha = 0.65f)
                        )
                    )
                }
                items(years) { yr ->
                    FilterChip(
                        selected = selectedYear == yr,
                        onClick = { selectedYear = if (selectedYear == yr) null else yr },
                        label = { Text(yr) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        )
                    )
                }
            }
        }
        }

        if (spotlightSeries != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                var isSpotFocused by remember { mutableStateOf(false) }
                Surface(
                    color = RoyalCanvas,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            width = if (isSpotFocused) 2.dp else 1.2.dp,
                            brush = if (isSpotFocused) {
                                Brush.linearGradient(listOf(SubtleGold, SkyBlueGlow))
                            } else {
                                Brush.linearGradient(listOf(SkyBlueGlow.copy(alpha = 0.72f), SubtleGold.copy(alpha = 0.42f)))
                            },
                            shape = RoundedCornerShape(26.dp)
                        )
                        .onFocusChanged { isSpotFocused = it.isFocused }
                        .clickable { onOpenSeries(spotlightSeries) }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_cinema_royal_1797344424394),
                            contentDescription = spotlightSeries.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (spotlightSeries.posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = spotlightSeries.posterUrl,
                                contentDescription = spotlightSeries.title,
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
                                            RoyalBlueDeep.copy(alpha = 0.94f),
                                            RoyalCanvas.copy(alpha = 0.78f),
                                            RoyalBlueDeep.copy(alpha = 0.42f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = RoyalBluePrimary, shape = RoundedCornerShape(50)) {
                                    Text(
                                        "SÉRIE À LA UNE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = spotlightSeries.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SilverCrisp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        spotlightSeries.genre.takeIf { it.isNotBlank() },
                                        spotlightSeries.year.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "Série complète" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                                Button(
                                    onClick = { onOpenSeries(spotlightSeries) },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Voir les épisodes", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (spotlightSeries.posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = spotlightSeries.posterUrl,
                                    contentDescription = spotlightSeries.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(98.dp)
                                        .height(148.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, SubtleGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RoyalGlassCard {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (selectedGenre != null) "Aucune série dans « $selectedGenre »" else "Aucune série disponible",
                                color = SilverCrisp,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (hasActiveFilter) {
                                OutlinedButton(
                                    onClick = {
                                        search = ""
                                        selectedGenre = null
                                        selectedSubId = null
                                        favoritesOnly = false
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.6f))
                                ) {
                                    Text("Réinitialiser les filtres", color = SilverCrisp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(gridSeries, key = { it.id }) { s ->
                MediaPosterCard(
                    title = s.title,
                    subtitle = s.genre,
                    posterUrl = s.posterUrl,
                    isFavorite = favIds.contains(s.id),
                    badgeText = s.year.ifBlank { "SÉRIE" },
                    onClick = { onOpenSeries(s) },
                    onToggleFavorite = { onToggleFavorite(s) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    selectedSeries?.let { s ->
        val firstEpisodeFocusRequester = remember(s.id) { FocusRequester() }
        val seasons = remember(episodes) { episodes.map { it.seasonNumber }.distinct().sorted() }
        var activeSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
        val seasonEpisodes = remember(episodes, activeSeason) { episodes.filter { it.seasonNumber == activeSeason } }
        val historyByEpisode = remember(history) { history.filter { it.mediaType == "EPISODE" }.associateBy { it.itemId } }
        LaunchedEffect(s.id, seasonEpisodes.firstOrNull()?.id) {
            if (seasonEpisodes.isNotEmpty()) {
                // LazyColumn items attach after the dialog frame; requesting focus earlier throws.
                withFrameNanos { }
                runCatching { firstEpisodeFocusRequester.requestFocus() }
            }
        }

        Dialog(
            onDismissRequest = onCloseSeries,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f),
                shape = RoundedCornerShape(24.dp),
                color = RoyalCanvas,
                contentColor = SilverCrisp
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (s.posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = s.posterUrl,
                            contentDescription = s.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(64.dp)
                                .height(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, SubtleGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.title, style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
                        val meta = listOfNotNull(
                            s.genre.takeIf { it.isNotBlank() },
                            s.year.takeIf { it.isNotBlank() },
                            "${seasons.size} saison(s)".takeIf { seasons.isNotEmpty() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = SubtleGold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { onToggleFavorite(s) }) {
                            Icon(
                                if (favIds.contains(s.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (favIds.contains(s.id)) SubtleGold else SilverText
                            )
                        }
                        val isSavedLater = watchLaterKeys.contains("SERIES:${s.id}")
                        TextButton(
                            onClick = { onToggleWatchLater(s) },
                            modifier = Modifier.testTag("series_detail_watch_later_btn")
                        ) {
                            Text(
                                if (isSavedLater) "✓ لاحقاً" else "+ لاحقاً",
                                color = if (isSavedLater) SubtleGold else SilverText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                if (s.summary.isNotBlank()) {
                    Text(s.summary, style = MaterialTheme.typography.bodyMedium, color = SilverText, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (onTranslateMedia != null) {
                    AiMediaTranslationSection(
                        state = mediaTranslationState,
                        onTranslate = { lang ->
                            onTranslateMedia(
                                s.title,
                                s.summary,
                                "SERIES",
                                s.genre,
                                lang
                            )
                        },
                        onClear = { onClearMediaTranslation?.invoke() }
                    )
                }
                if (seasons.isNotEmpty()) {
                    val selectedIndex = seasons.indexOf(activeSeason).coerceAtLeast(0)
                    if (seasons.size <= 3) {
                        TabRow(
                            selectedTabIndex = selectedIndex,
                            containerColor = RoyalCanvas,
                            contentColor = SkyBlueGlow
                        ) {
                            seasons.forEach { seasonNum ->
                                Tab(
                                    selected = activeSeason == seasonNum,
                                    onClick = { activeSeason = seasonNum },
                                    text = { Text("Saison $seasonNum", color = if (activeSeason == seasonNum) SilverCrisp else SilverMuted) }
                                )
                            }
                        }
                    } else {
                        ScrollableTabRow(
                            selectedTabIndex = selectedIndex,
                            containerColor = RoyalCanvas,
                            contentColor = SkyBlueGlow,
                            edgePadding = 0.dp
                        ) {
                            seasons.forEach { seasonNum ->
                                Tab(
                                    selected = activeSeason == seasonNum,
                                    onClick = { activeSeason = seasonNum },
                                    text = { Text("Saison $seasonNum", color = if (activeSeason == seasonNum) SilverCrisp else SilverMuted) }
                                )
                            }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (seasonEpisodes.isEmpty()) {
                        item { Text("Chargement des épisodes ou aucun épisode exposé par le fournisseur.", color = SilverText) }
                    }
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val hist = historyByEpisode[ep.id]
                        RoyalGlassCard(
                            onClick = { onPlayEpisode(s, ep) },
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(color = RoyalBluePrimary, shape = RoundedCornerShape(50)) {
                                    Text("E${ep.episodeNumber}", color = SubtleGold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ep.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val subText = buildString {
                                        if (ep.durationMinutes > 0) append("${ep.durationMinutes} min")
                                        if (hist != null && hist.positionMs > 0) {
                                            if (isNotEmpty()) append(" • ")
                                            append("Reprise ${formatDurationMs(hist.positionMs)}")
                                        }
                                    }
                                    if (subText.isNotBlank()) Text(subText, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                                }
                                Button(
                                    onClick = { onPlayEpisode(s, ep) },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RoyalBluePrimary,
                                        contentColor = SilverCrisp
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .then(if (ep.id == seasonEpisodes.firstOrNull()?.id) Modifier.focusRequester(firstEpisodeFocusRequester) else Modifier)
                                        .testTag("episode_play_button_${ep.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lire", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            }
        }
    }
}

@Composable
private fun SmartProactiveStrip(
    message: String,
    buttonLabel: String,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        RoyalBluePrimary.copy(alpha = 0.28f),
                        RoyalPurple.copy(alpha = 0.22f)
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(18.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = SilverCrisp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onPick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AiMediaTranslationSection(
    state: com.example.ai.AiLoadState<com.example.ai.AiMediaTranslation>,
    onTranslate: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Translate, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(16.dp))
            Text("ترجمة وملخص ذكي:", style = MaterialTheme.typography.labelMedium, color = SkyBlueGlow, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            listOf("ar" to "AR", "fr" to "FR", "en" to "EN").forEach { (code, label) ->
                TextButton(
                    onClick = { onTranslate(code) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("ai_translate_lang_$code")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                }
            }
        }
        when (state) {
            is com.example.ai.AiLoadState.Idle -> Unit
            is com.example.ai.AiLoadState.Loading -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SkyBlueGlow)
                    Text("جارٍ قراءة وترجمة المحتوى بالذكاء...", style = MaterialTheme.typography.labelSmall, color = SkyBlueGlow)
                }
            }
            is com.example.ai.AiLoadState.Error -> {
                Text(state.message, style = MaterialTheme.typography.labelSmall, color = SubtleGold)
            }
            is com.example.ai.AiLoadState.Success -> {
                Surface(
                    color = SkyBlueGlow.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                state.data.translatedTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = SkyBlueGlow,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.data.moodTag.isNotBlank()) {
                                Text(state.data.moodTag, style = MaterialTheme.typography.labelSmall, color = SubtleGold, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onClear, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "إخفاء", tint = SilverMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                        if (state.data.translatedText.isNotBlank()) {
                            Text(state.data.translatedText, style = MaterialTheme.typography.bodySmall, color = SilverCrisp)
                        }
                        if (state.data.whyWatch.isNotBlank()) {
                            Text("✨ ${state.data.whyWatch}", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SportScreen(
    channels: List<ChannelEntity>,
    favorites: List<FavoriteEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    sportLeagues: List<SportLeagueSpec> = emptyList(),
    sportMatches: List<SportMatchEvent> = emptyList(),
    matchesLoading: Boolean = false,
    matchesError: String? = null,
    onLoadMatches: (String) -> Unit = {}
) {
    val strings = LocalStrings.current
    val sportChannels = remember(channels) { channels.filter { it.isSport } }
    val favIds = remember(favorites) { favorites.filter { it.mediaType == "LIVE" }.map { it.itemId }.toSet() }
    val categories = remember(sportChannels) { sportChannels.map { it.category }.distinct().sorted() }
    var activeCat by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var selectedLeagueKey by remember(sportLeagues) {
        mutableStateOf(sportLeagues.firstOrNull()?.key ?: "ucl")
    }
    var selectedMatch by remember { mutableStateOf<SportMatchEvent?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sport_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.SPORT,
                title = strings.menuSport,
                subtitle = "${sportChannels.size} chaîne(s) sportive(s) en direct"
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sport_royal_1797342861535),
                    contentDescription = "Sport",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(modifier = Modifier.fillMaxSize().background(RoyalGradients.HeroOverlay))
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                    Text("SPORT EN DIRECT", style = MaterialTheme.typography.headlineMedium, color = SilverCrisp)
                    Text("${sportChannels.size} chaîne(s) sportive(s) réelle(s)", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filtrer chaînes sport...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                shape = RoundedCornerShape(50),
                singleLine = true,
                modifier = Modifier.dpadKeyboardOnOk().fillMaxWidth()
            )
        }

        if (categories.isNotEmpty()) {
            item {
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = activeCat == null,
                            onClick = { activeCat = null },
                            label = { Text("Tout") },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = activeCat == cat,
                            onClick = { activeCat = cat },
                            label = { Text(cat) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                }
            }
        }

        if (sportChannels.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(36.dp))
                        Text("Aucune chaîne sportive détectée dans vos abonnements actifs.", color = SilverCrisp)
                    }
                }
            }
        } else {
            val displayed = sportChannels.filter {
                (activeCat == null || it.category == activeCat) &&
                    (search.isBlank() || it.name.contains(search, true) || it.currentProgram.contains(search, true))
            }
            if (displayed.isNotEmpty()) {
                item {
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(displayed.take(6), key = { "arena_${it.id}" }) { ch ->
                            SportDirectArenaCard(
                                title = ch.name,
                                subtitle = ch.currentProgram.ifBlank { ch.category },
                                logoUrl = ch.logoUrl,
                                badgeLabel = "DIRECT SPORT",
                                onClick = { onPlayChannel(ch) }
                            )
                        }
                    }
                }
            }
            items(displayed, key = { it.id }) { ch ->
                RoyalGlassCard(onClick = { onPlayChannel(ch) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = SkyBlueGlow)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text(ch.currentProgram.ifBlank { ch.category }, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        IconButton(onClick = { onToggleFavorite(ch) }) {
                            Icon(
                                if (favIds.contains(ch.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (favIds.contains(ch.id)) SubtleGold else SilverMuted
                            )
                        }
                    }
                }
            }
        }

        // Programme & Scores Sport (données publiques ESPN temps réel, zéro faux match)
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Programme & Scores Sport",
                        style = MaterialTheme.typography.titleLarge,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Calendrier officiel public en ligne (ESPN Scoreboard)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                }
                OutlinedButton(
                    enabled = !matchesLoading,
                    onClick = { onLoadMatches(selectedLeagueKey) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SilverBorder),
                    modifier = Modifier.testTag("sport_refresh_matches_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = SubtleGold)
                    Spacer(Modifier.width(4.dp))
                    Text("Actualiser", color = SilverCrisp)
                }
            }
        }

        if (sportLeagues.isNotEmpty()) {
            item {
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sportLeagues, key = { it.key }) { league ->
                        FilterChip(
                            selected = selectedLeagueKey == league.key,
                            onClick = {
                                selectedLeagueKey = league.key
                                onLoadMatches(league.key)
                            },
                            label = { Text(league.label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            ),
                            modifier = Modifier.testTag("sport_league_${league.key}")
                        )
                    }
                }
            }
        }

        if (matchesLoading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = SkyBlueGlow, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Chargement des rencontres en cours...", color = SilverText)
                }
            }
        } else if (!matchesError.isNullOrBlank()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(matchesError, color = SkyBlueGlow, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (sportMatches.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Appuyez sur une compétition ou sur « Actualiser » pour charger les rencontres officielles en cours ou à venir.",
                        color = SilverText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(sportMatches, key = { "match_${it.id}" }) { match ->
                RoyalGlassCard(
                    onClick = { selectedMatch = match },
                    highlightAccent = match.isLive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sport_match_${match.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                match.leagueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SubtleGold,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = if (match.isLive) RoyalBluePrimary else RoyalSurfaceElevated,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (match.isLive) "EN DIRECT • ${match.statusText}" else match.statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverCrisp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                match.homeTeam,
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${match.homeScore}  -  ${match.awayScore}",
                                style = MaterialTheme.typography.titleLarge,
                                color = SubtleGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                match.awayTeam,
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            )
                        }
                        if (match.venue.isNotBlank() || match.broadcastHint.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    match.venue.takeIf { it.isNotBlank() },
                                    match.broadcastHint.takeIf { it.isNotBlank() }?.let { "TV: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverMuted
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMatch?.let { match ->
        ModalBottomSheet(
            onDismissRequest = { selectedMatch = null },
            containerColor = RoyalCanvas,
            contentColor = SilverCrisp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val matchingChannels = remember(match, sportChannels) {
                val hintTokens = match.broadcastHint.lowercase().split(",", "/", " ").filter { it.length >= 3 }
                val matched = sportChannels.filter { ch ->
                    val name = ch.name.lowercase()
                    hintTokens.any { name.contains(it) } ||
                        name.contains("bein") || name.contains("canal") || name.contains("rmc") || name.contains("dazn") || name.contains("eurosport")
                }
                if (matched.isNotEmpty()) matched.take(4) else sportChannels.take(4)
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${match.homeTeam} vs ${match.awayTeam}", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                Text("${match.leagueLabel} • ${match.statusText}", style = MaterialTheme.typography.bodyMedium, color = SubtleGold)
                if (match.venue.isNotBlank()) {
                    Text("Stade : ${match.venue}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                }
                if (matchingChannels.isNotEmpty()) {
                    Text("Chaînes Sport de vos abonnements :", style = MaterialTheme.typography.titleSmall, color = SilverCrisp)
                    matchingChannels.forEach { ch ->
                        Button(
                            onClick = {
                                selectedMatch = null
                                onPlayChannel(ch)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Regarder sur ${ch.name}")
                        }
                    }
                } else {
                    Text(
                        "Ajoutez un abonnement IPTV contenant des chaînes sportives pour regarder le direct dans le lecteur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
fun KidsScreen(
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    favorites: List<FavoriteEntity> = emptyList(),
    parentalLocked: Boolean,
    onUnlockParental: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onToggleFavorite: (type: String, id: String, subId: Long, title: String, sub: String, poster: String, url: String) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    val strings = LocalStrings.current
    val kidsChannels = remember(channels) { channels.filter { it.isKids } }
    val kidsMovies = remember(movies) { movies.filter { it.isKids } }
    val kidsSeries = remember(series) { series.filter { it.isKids } }
    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    var subTab by remember { mutableIntStateOf(0) } // 0=All, 1=TV, 2=Films, 3=Series

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.KIDS,
                title = strings.menuKids,
                subtitle = "${kidsChannels.size} TV • ${kidsMovies.size} films • ${kidsSeries.size} séries"
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_kids_royal_1797342862312),
                    contentDescription = "Kids",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(modifier = Modifier.fillMaxSize().background(RoyalGradients.HeroOverlay))
                Row(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ESPACE JEUNESSE & KIDS", style = MaterialTheme.typography.headlineMedium, color = SilverCrisp)
                        Text("Contenus adaptés • Contrôle parental actif", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    }
                    if (parentalLocked) {
                        Surface(
                            color = RoyalBluePrimary,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onUnlockParental)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = SilverCrisp, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PIN", color = SilverCrisp, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tout", "Chaînes TV", "Films & Animés", "Séries Kids").forEachIndexed { idx, label ->
                    item {
                        FilterChip(
                            selected = subTab == idx,
                            onClick = { subTab = idx },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                }
            }
        }

        if ((subTab == 0 || subTab == 1) && kidsChannels.isNotEmpty()) {
            item {
                SectionHeader("Chaînes Jeunesse")
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(kidsChannels, key = { it.id }) { ch ->
                        MediaPosterCard(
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
                }
            }
        }

        if ((subTab == 0 || subTab == 2) && kidsMovies.isNotEmpty()) {
            item {
                SectionHeader("Dessins animés & Films Kids")
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(kidsMovies, key = { it.id }) { m ->
                        MediaPosterCard(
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
                }
            }
        }

        if ((subTab == 0 || subTab == 3) && kidsSeries.isNotEmpty()) {
            item {
                SectionHeader("Séries Jeunesse")
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(kidsSeries, key = { it.id }) { s ->
                        MediaPosterCard(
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

        if (kidsChannels.isEmpty() && kidsMovies.isEmpty() && kidsSeries.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.ChildCare, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(36.dp))
                        Text("Aucun programme Jeunesse trouvé dans vos abonnements actifs.", color = SilverCrisp)
                    }
                }
            }
        }
    }
}

@Composable
fun ReplayScreen(
    replayPrograms: List<EpgProgramEntity>,
    onPlayReplay: (EpgProgramEntity) -> Unit
) {
    val strings = LocalStrings.current
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var search by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf<String?>(null) }
    val channelNames = remember(replayPrograms) { replayPrograms.map { it.channelName }.distinct().sorted() }
    val filtered = remember(replayPrograms, search, selectedChannel) {
        replayPrograms.filter { p ->
            (selectedChannel == null || p.channelName == selectedChannel) &&
                (search.isBlank() || p.title.contains(search, true) || p.channelName.contains(search, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.REPLAY,
                title = strings.menuReplay,
                subtitle = "${replayPrograms.size} programme(s) en rattrapage"
            )
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Rechercher un replay ou une chaîne...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                shape = RoundedCornerShape(50),
                singleLine = true,
                modifier = Modifier.dpadKeyboardOnOk().fillMaxWidth()
            )
        }
        if (channelNames.isNotEmpty()) {
            item {
                LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedChannel == null,
                            onClick = { selectedChannel = null },
                            label = { Text("Toutes chaînes") },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                    items(channelNames) { chName ->
                        FilterChip(
                            selected = selectedChannel == chName,
                            onClick = { selectedChannel = if (selectedChannel == chName) null else chName },
                            label = { Text(chName) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            )
                        )
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(34.dp))
                        Text(strings.noCatchupProvider, color = SilverCrisp)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { prog ->
                RoyalGlassCard(onClick = { onPlayReplay(prog) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(prog.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            val window = "${fmt.format(Date(prog.startEpochSeconds * 1000L))} - ${fmt.format(Date(prog.endEpochSeconds * 1000L))}"
                            Text("${prog.channelName} • $window", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                            if (prog.description.isNotBlank()) {
                                Text(prog.description, style = MaterialTheme.typography.bodyMedium, color = SilverMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = "Lire Replay", tint = SkyBlueGlow)
                    }
                }
            }
        }
    }
}
