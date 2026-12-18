package com.example.ui.screens

import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.i18n.LocalStrings
import com.example.player.Media3Diagnostics
import com.example.player.PLAYER_FALLBACK_USER_AGENTS
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LiveQuickFilter(val label: String) {
    ALL("Toutes"),
    FAVORITES("Favoris"),
    RECENTS("Récemment regardées")
}

fun countryFlagAndLabel(rawCodeOrName: String): String {
    val clean = rawCodeOrName.trim().uppercase(Locale.ROOT)
    return when (clean) {
        "FR", "FRANCE" -> "\uD83C\uDDEB\uD83C\uDDF7 France"
        "MA", "MAROC", "MOROCCO" -> "\uD83C\uDDF2\uD83C\uDDE6 Maroc"
        "DZ", "ALGERIE", "ALGÉRIE", "ALGERIA" -> "\uD83C\uDDE9\uD83C\uDDFF Algérie"
        "TN", "TUNISIE", "TUNISIA" -> "\uD83C\uDDF9\uD83C\uDDF3 Tunisie"
        "AR", "ARAB", "SA", "KSA" -> "\uD83C\uDDF8\uD83C\uDDE6 Arabe"
        "EG", "EGYPT" -> "\uD83C\uDDEA\uD83C\uDDEC Égypte"
        "BE", "BELGIQUE", "BELGIUM" -> "\uD83C\uDDE7\uD83C\uDDEA Belgique"
        "CH", "SUISSE", "SWITZERLAND" -> "\uD83C\uDDE8\uD83C\uDDED Suisse"
        "CA", "CANADA" -> "\uD83C\uDDE8\uD83C\uDDE6 Canada"
        "UK", "GB", "ENGLAND" -> "\uD83C\uDDEC\uD83C\uDDE7 UK"
        "US", "USA" -> "\uD83C\uDDFA\uD83C\uDDF8 USA"
        "ES", "SPAIN", "ESPAGNE" -> "\uD83C\uDDEA\uD83C\uDDF8 Espagne"
        "IT", "ITALY", "ITALIE" -> "\uD83C\uDDEE\uD83C\uDDF9 Italie"
        "DE", "GERMANY", "ALLEMAGNE" -> "\uD83C\uDDE9\uD83C\uDDEA Allemagne"
        "PT", "PORTUGAL" -> "\uD83C\uDDF5\uD83C\uDDF9 Portugal"
        "TR", "TURKEY", "TURQUIE" -> "\uD83C\uDDF9\uD83C\uDDF7 Turquie"
        "NL", "NETHERLANDS" -> "\uD83C\uDDF3\uD83C\uDDF1 Pays-Bas"
        "AE", "UAE" -> "\uD83C\uDDE6\uD83C\uDDEA EAU"
        else -> "\uD83C\uDF0D ${rawCodeOrName.ifBlank { "International" }}"
    }
}

@Composable
fun LiveTvScreen(
    channels: List<ChannelEntity>,
    subscriptions: List<SubscriptionEntity>,
    favorites: List<FavoriteEntity>,
    history: List<HistoryEntity> = emptyList(),
    epgPrograms: List<EpgProgramEntity> = emptyList(),
    persistedCategories: List<CategoryEntity> = emptyList(),
    networkTimeoutSec: Int = 15,
    isFullscreenPlayerActive: Boolean = false,
    onResolvePreviewTarget: (suspend (ChannelEntity) -> Pair<String, Map<String, String>>)? = null,
    onPlayFullscreen: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onGoSubscriptions: () -> Unit
) {
    val strings = LocalStrings.current
    var search by remember { mutableStateOf("") }
    var quickFilter by remember { mutableStateOf(LiveQuickFilter.ALL) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedBouquet by remember { mutableStateOf<String?>(null) }
    var selectedSubId by remember { mutableStateOf<Long?>(null) }

    val favIds = remember(favorites) {
        favorites.filter { it.mediaType == "LIVE" }.map { it.itemId }.toSet()
    }
    val recentLiveIdsOrdered = remember(history) {
        history.filter { it.mediaType == "LIVE" }.map { it.itemId }
    }
    val recentIdSet = remember(recentLiveIdsOrdered) { recentLiveIdsOrdered.toSet() }
    val recentChannels = remember(channels, recentLiveIdsOrdered) {
        val map = channels.associateBy { it.id }
        recentLiveIdsOrdered.mapNotNull { map[it] }.take(10)
    }

    val countries = remember(channels) {
        channels.mapNotNull { it.country.takeIf(String::isNotBlank) }.distinct().sorted()
    }
    val categories = remember(channels, persistedCategories, selectedCountry, selectedSubId) {
        val itemCats = channels
            .filter {
                (selectedCountry == null || it.country == selectedCountry) &&
                    (selectedSubId == null || it.subscriptionId == selectedSubId)
            }
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
        val storedCats = persistedCategories
            .filter { selectedSubId == null || it.subscriptionId == selectedSubId }
            .sortedBy { it.sortOrder }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        if (storedCats.isNotEmpty() && selectedCountry == null) {
            (storedCats + itemCats).distinct()
        } else {
            itemCats.distinct().sorted()
        }
    }
    val bouquets = remember(channels, selectedCategory, selectedCountry) {
        channels
            .filter {
                (selectedCountry == null || it.country == selectedCountry) &&
                    (selectedCategory == null || it.category == selectedCategory)
            }
            .map { it.bouquet }
            .filter { it.isNotBlank() && it != selectedCategory }
            .distinct()
            .sorted()
    }

    val filtered = remember(
        channels, search, quickFilter, selectedCountry, selectedCategory,
        selectedBouquet, selectedSubId, favIds, recentIdSet, recentLiveIdsOrdered
    ) {
        val matched = channels.filter { ch ->
            (search.isBlank() ||
                ch.name.contains(search, true) ||
                ch.category.contains(search, true) ||
                ch.bouquet.contains(search, true) ||
                ch.currentProgram.contains(search, true)) &&
                (selectedCountry == null || ch.country == selectedCountry) &&
                (selectedCategory == null || ch.category == selectedCategory) &&
                (selectedBouquet == null || ch.bouquet == selectedBouquet) &&
                (selectedSubId == null || ch.subscriptionId == selectedSubId) &&
                when (quickFilter) {
                    LiveQuickFilter.ALL -> true
                    LiveQuickFilter.FAVORITES -> favIds.contains(ch.id)
                    LiveQuickFilter.RECENTS -> recentIdSet.contains(ch.id)
                }
        }
        if (quickFilter == LiveQuickFilter.RECENTS) {
            matched.sortedBy { recentLiveIdsOrdered.indexOf(it.id) }
        } else {
            matched
        }
    }

    var selectedChannel by remember { mutableStateOf<ChannelEntity?>(channels.firstOrNull()) }
    LaunchedEffect(filtered) {
        if (selectedChannel == null || filtered.none { it.id == selectedChannel?.id }) {
            selectedChannel = filtered.firstOrNull()
        }
    }

    val subNameById = remember(subscriptions) {
        subscriptions.associate { it.id to it.name }
    }
    val channelEpg = remember(epgPrograms, selectedChannel) {
        val ch = selectedChannel ?: return@remember emptyList()
        epgPrograms.filter {
            it.subscriptionId == ch.subscriptionId &&
                (it.channelStreamId == ch.streamId ||
                    (ch.epgChannelId.isNotBlank() && it.epgChannelId == ch.epgChannelId))
        }
    }

    if (channels.isEmpty() && persistedCategories.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RubricIdentityBanner(
                spec = RubricVisualSpec.LIVE_TV,
                title = strings.menuLiveTv,
                subtitle = strings.emptyHomeTitle
            )
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RoyalGlassCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = CrimsonGlow, modifier = Modifier.size(48.dp))
                        Text(strings.emptyHomeTitle, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Text(strings.emptyHomeSubtitle, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        Button(
                            onClick = onGoSubscriptions,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp)
                        ) {
                            Text(strings.addSubscription, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitLayout = maxWidth >= 640.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Royal Blood Rubric Banner
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                RubricIdentityBanner(
                    spec = RubricVisualSpec.LIVE_TV,
                    title = strings.menuLiveTv,
                    subtitle = "${channels.size} chaîne(s) • ${countries.size} pays • ${categories.size} catégorie(s)"
                )
            }

            if (isSplitLayout) {
                // PARTIE GAUCHE: Explorateur rapide (pays, catégories, bouquets, favoris, recherche, chaînes)
                // PARTIE DROITE: Moniteur Studio Royal Blood + contrôles + timeline EPG
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LiveLeftExplorerPane(
                        search = search,
                        onSearchChange = { search = it },
                        quickFilter = quickFilter,
                        onQuickFilterChange = { quickFilter = it },
                        recentChannels = recentChannels,
                        countries = countries,
                        selectedCountry = selectedCountry,
                        onCountrySelect = { selectedCountry = it },
                        categories = categories,
                        selectedCategory = selectedCategory,
                        onCategorySelect = { selectedCategory = it },
                        bouquets = bouquets,
                        selectedBouquet = selectedBouquet,
                        onBouquetSelect = { selectedBouquet = it },
                        subscriptions = subscriptions,
                        selectedSubId = selectedSubId,
                        onSubSelect = { selectedSubId = it },
                        channels = filtered,
                        selectedChannel = selectedChannel,
                        favIds = favIds,
                        epgPrograms = epgPrograms,
                        onResetFilters = {
                            search = ""
                            quickFilter = LiveQuickFilter.ALL
                            selectedCountry = null
                            selectedCategory = null
                            selectedBouquet = null
                            selectedSubId = null
                        },
                        onSelectChannel = { selectedChannel = it },
                        onToggleFavorite = onToggleFavorite,
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                    )

                    LiveTvIntegratedMonitorPane(
                        channel = selectedChannel,
                        subscriptionName = selectedChannel?.let { subNameById[it.subscriptionId] },
                        channelEpg = channelEpg,
                        isFavorite = selectedChannel?.let { favIds.contains(it.id) } == true,
                        networkTimeoutSec = networkTimeoutSec,
                        isFullscreenPlayerActive = isFullscreenPlayerActive,
                        onResolvePreviewTarget = onResolvePreviewTarget,
                        canPrev = filtered.indexOfFirst { it.id == selectedChannel?.id } > 0,
                        canNext = filtered.indexOfFirst { it.id == selectedChannel?.id } in 0 until filtered.lastIndex,
                        onPrev = {
                            val idx = filtered.indexOfFirst { it.id == selectedChannel?.id }
                            if (idx > 0) selectedChannel = filtered[idx - 1]
                        },
                        onNext = {
                            val idx = filtered.indexOfFirst { it.id == selectedChannel?.id }
                            if (idx >= 0 && idx + 1 < filtered.size) selectedChannel = filtered[idx + 1]
                        },
                        onToggleFavorite = { selectedChannel?.let(onToggleFavorite) },
                        onFullscreen = { selectedChannel?.let(onPlayFullscreen) },
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Compact portrait layout: Moniteur intégré + Explorateur complet dessous
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveTvIntegratedMonitorPane(
                        channel = selectedChannel,
                        subscriptionName = selectedChannel?.let { subNameById[it.subscriptionId] },
                        channelEpg = channelEpg,
                        isFavorite = selectedChannel?.let { favIds.contains(it.id) } == true,
                        networkTimeoutSec = networkTimeoutSec,
                        isFullscreenPlayerActive = isFullscreenPlayerActive,
                        onResolvePreviewTarget = onResolvePreviewTarget,
                        canPrev = filtered.indexOfFirst { it.id == selectedChannel?.id } > 0,
                        canNext = filtered.indexOfFirst { it.id == selectedChannel?.id } in 0 until filtered.lastIndex,
                        onPrev = {
                            val idx = filtered.indexOfFirst { it.id == selectedChannel?.id }
                            if (idx > 0) selectedChannel = filtered[idx - 1]
                        },
                        onNext = {
                            val idx = filtered.indexOfFirst { it.id == selectedChannel?.id }
                            if (idx >= 0 && idx + 1 < filtered.size) selectedChannel = filtered[idx + 1]
                        },
                        onToggleFavorite = { selectedChannel?.let(onToggleFavorite) },
                        onFullscreen = { selectedChannel?.let(onPlayFullscreen) },
                        compact = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LiveLeftExplorerPane(
                        search = search,
                        onSearchChange = { search = it },
                        quickFilter = quickFilter,
                        onQuickFilterChange = { quickFilter = it },
                        recentChannels = recentChannels,
                        countries = countries,
                        selectedCountry = selectedCountry,
                        onCountrySelect = { selectedCountry = it },
                        categories = categories,
                        selectedCategory = selectedCategory,
                        onCategorySelect = { selectedCategory = it },
                        bouquets = bouquets,
                        selectedBouquet = selectedBouquet,
                        onBouquetSelect = { selectedBouquet = it },
                        subscriptions = subscriptions,
                        selectedSubId = selectedSubId,
                        onSubSelect = { selectedSubId = it },
                        channels = filtered,
                        selectedChannel = selectedChannel,
                        favIds = favIds,
                        epgPrograms = epgPrograms,
                        onResetFilters = {
                            search = ""
                            quickFilter = LiveQuickFilter.ALL
                            selectedCountry = null
                            selectedCategory = null
                            selectedBouquet = null
                            selectedSubId = null
                        },
                        onSelectChannel = { selectedChannel = it },
                        onToggleFavorite = onToggleFavorite,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveLeftExplorerPane(
    search: String,
    onSearchChange: (String) -> Unit,
    quickFilter: LiveQuickFilter,
    onQuickFilterChange: (LiveQuickFilter) -> Unit,
    recentChannels: List<ChannelEntity>,
    countries: List<String>,
    selectedCountry: String?,
    onCountrySelect: (String?) -> Unit,
    categories: List<String>,
    selectedCategory: String?,
    onCategorySelect: (String?) -> Unit,
    bouquets: List<String>,
    selectedBouquet: String?,
    onBouquetSelect: (String?) -> Unit,
    subscriptions: List<SubscriptionEntity>,
    selectedSubId: Long?,
    onSubSelect: (Long?) -> Unit,
    channels: List<ChannelEntity>,
    selectedChannel: ChannelEntity?,
    favIds: Set<String>,
    epgPrograms: List<EpgProgramEntity>,
    onResetFilters: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val hasActiveFilter = search.isNotBlank() ||
        quickFilter != LiveQuickFilter.ALL ||
        selectedCountry != null ||
        selectedCategory != null ||
        selectedBouquet != null ||
        selectedSubId != null
    val nowEpochSec = remember(channels.size, epgPrograms.size) { System.currentTimeMillis() / 1000L }
    val activeEpgProgressByChannel = remember(epgPrograms, nowEpochSec) {
        val map = mutableMapOf<String, Float>()
        for (prog in epgPrograms) {
            if (prog.endEpochSeconds > prog.startEpochSeconds &&
                nowEpochSec in prog.startEpochSeconds..prog.endEpochSeconds
            ) {
                val frac = (nowEpochSec - prog.startEpochSeconds).toFloat() /
                    (prog.endEpochSeconds - prog.startEpochSeconds).toFloat()
                val key = "${prog.subscriptionId}_${prog.channelStreamId}"
                map[key] = frac.coerceIn(0.05f, 1f)
            }
        }
        map
    }

    Column(
        modifier = modifier.testTag("livetv_left_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Recherche rapide des chaînes
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = { Text("Recherche rapide des chaînes...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SubtleGold) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Effacer", tint = SilverText)
                    }
                }
            },
            shape = RoundedCornerShape(50),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("livetv_search_input")
        )

        // Barre de synthèse & réinitialisation rapide
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = CrimsonDeep.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CrimsonGlow.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${channels.size} chaîne(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverCrisp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (favIds.isNotEmpty()) {
                    Text(
                        text = "• ${favIds.size} favori(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleGold
                    )
                }
            }
            if (hasActiveFilter) {
                TextButton(
                    onClick = onResetFilters,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Réinitialiser", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                }
            }
        }

        // Favoris & Chaînes récemment regardées
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LiveQuickFilter.entries) { filter ->
                FilterChip(
                    selected = quickFilter == filter,
                    onClick = { onQuickFilterChange(filter) },
                    leadingIcon = when (filter) {
                        LiveQuickFilter.FAVORITES -> ({ Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) })
                        LiveQuickFilter.RECENTS -> ({ Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) })
                        else -> ({ Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(16.dp)) })
                    },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CinemaSurface.copy(alpha = 0.85f),
                        labelColor = SilverText,
                        selectedContainerColor = CrimsonDeep,
                        selectedLabelColor = SilverCrisp
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = quickFilter == filter,
                        borderColor = SilverBorder,
                        selectedBorderColor = SubtleGold.copy(alpha = 0.75f)
                    ),
                    modifier = Modifier.testTag("livetv_filter_${filter.name}")
                )
            }
        }

        // Quick recently watched channel strip
        if (recentChannels.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentChannels, key = { "recent_${it.id}" }) { rch ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedChannel?.id == rch.id
                    Surface(
                        color = if (isSelected) CrimsonDeep else CinemaSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                if (isFocused) 1.5.dp else 1.dp,
                                when {
                                    isFocused -> SubtleGold
                                    isSelected -> CrimsonGlow
                                    else -> SilverBorder
                                },
                                RoundedCornerShape(50)
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                            .clickable { onSelectChannel(rch) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(14.dp))
                            Text(rch.name, style = MaterialTheme.typography.labelSmall, color = SilverCrisp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Liste des pays avec leurs drapeaux
        if (countries.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCountry == null,
                        onClick = { onCountrySelect(null) },
                        label = { Text("\uD83C\uDF0D Tous les pays") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCountry == null,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        ),
                        modifier = Modifier.testTag("livetv_country_ALL")
                    )
                }
                items(countries) { code ->
                    FilterChip(
                        selected = selectedCountry == code,
                        onClick = { onCountrySelect(if (selectedCountry == code) null else code) },
                        label = { Text(countryFlagAndLabel(code)) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCountry == code,
                            borderColor = SilverBorder,
                            selectedBorderColor = SubtleGold.copy(alpha = 0.70f)
                        ),
                        modifier = Modifier.testTag("livetv_country_$code")
                    )
                }
            }
        }

        // Catégories & Bouquets & Abonnements
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedCategory == null && selectedBouquet == null,
                    onClick = {
                        onCategorySelect(null)
                        onBouquetSelect(null)
                    },
                    label = { Text(strings.allCategories) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CinemaSurface.copy(alpha = 0.85f),
                        labelColor = SilverText,
                        selectedContainerColor = CrimsonDeep,
                        selectedLabelColor = SilverCrisp
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedCategory == null && selectedBouquet == null,
                        borderColor = SilverBorder,
                        selectedBorderColor = CrimsonGlow.copy(alpha = 0.65f)
                    )
                )
            }
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategorySelect(if (selectedCategory == cat) null else cat) },
                    label = { Text(cat) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CinemaSurface.copy(alpha = 0.85f),
                        labelColor = SilverText,
                        selectedContainerColor = CrimsonDeep,
                        selectedLabelColor = SilverCrisp
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedCategory == cat,
                        borderColor = SilverBorder,
                        selectedBorderColor = CrimsonGlow.copy(alpha = 0.65f)
                    )
                )
            }
            items(bouquets) { bq ->
                FilterChip(
                    selected = selectedBouquet == bq,
                    onClick = { onBouquetSelect(if (selectedBouquet == bq) null else bq) },
                    label = { Text("Bouquet: $bq") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CinemaSurface.copy(alpha = 0.85f),
                        labelColor = SilverText,
                        selectedContainerColor = CrimsonDeep,
                        selectedLabelColor = SilverCrisp
                    )
                )
            }
            if (subscriptions.size > 1) {
                items(subscriptions) { sub ->
                    FilterChip(
                        selected = selectedSubId == sub.id,
                        onClick = { onSubSelect(if (selectedSubId == sub.id) null else sub.id) },
                        label = { Text(sub.name) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        )
                    )
                }
            }
        }

        // Liste des chaînes avec logos, numéros et barre EPG
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (channels.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Aucune chaîne ne correspond aux filtres sélectionnés.",
                                color = SilverText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (hasActiveFilter) {
                                OutlinedButton(
                                    onClick = onResetFilters,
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
            items(channels.size, key = { idx -> channels[idx].id }) { idx ->
                val ch = channels[idx]
                val isSelected = selectedChannel?.id == ch.id
                val epgFraction = activeEpgProgressByChannel["${ch.subscriptionId}_${ch.streamId}"]
                RoyalGlassCard(
                    highlightCrimson = isSelected,
                    onClick = { onSelectChannel(ch) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("livetv_channel_${ch.streamId}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Channel number badge
                            Box(
                                modifier = Modifier
                                    .width(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) CrimsonDeep else CinemaObsidian)
                                    .border(
                                        1.dp,
                                        if (isSelected) SubtleGold.copy(alpha = 0.65f) else SilverBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) SubtleGold else SilverMuted,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CinemaObsidian)
                                    .border(
                                        1.2.dp,
                                        if (isSelected) CrimsonGlow else SilverBorder,
                                        RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (ch.logoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ch.logoUrl,
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(4.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = SilverText)
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SilverCrisp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isSelected) {
                                        Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
                                            Text(
                                                "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SubtleGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (ch.isAvailableVerified == true) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Vérifiée",
                                            tint = StatusEmerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        if (ch.country.isNotBlank()) {
                                            append(countryFlagAndLabel(ch.country))
                                            append(" • ")
                                        }
                                        append(ch.currentProgram.ifBlank { ch.category.ifBlank { "Direct" } })
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(onClick = { onToggleFavorite(ch) }) {
                                Icon(
                                    if (favIds.contains(ch.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favori",
                                    tint = if (favIds.contains(ch.id)) SubtleGold else SilverMuted
                                )
                            }
                        }

                        if (epgFraction != null) {
                            LinearProgressIndicator(
                                progress = { epgFraction },
                                color = if (isSelected) SubtleGold else CrimsonGlow,
                                trackColor = CinemaSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun LiveTvIntegratedMonitorPane(
    channel: ChannelEntity?,
    subscriptionName: String? = null,
    channelEpg: List<EpgProgramEntity>,
    isFavorite: Boolean,
    networkTimeoutSec: Int,
    isFullscreenPlayerActive: Boolean,
    onResolvePreviewTarget: (suspend (ChannelEntity) -> Pair<String, Map<String, String>>)?,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFullscreen: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var isMonitorFocused by remember { mutableStateOf(false) }
    var uaIndex by remember(channel?.id, channel?.streamUrl) { mutableStateOf(0) }
    var candidateIndex by remember(channel?.id, channel?.streamUrl) { mutableStateOf(0) }
    var reconnectNonce by remember(channel?.id, channel?.streamUrl) { mutableStateOf(0) }
    var resolvedCandidates by remember(channel?.id, channel?.streamUrl) { mutableStateOf<List<String>>(emptyList()) }
    var resolvedHeaders by remember(channel?.id, channel?.streamUrl) { mutableStateOf<Map<String, String>>(emptyMap()) }

    val httpDataSourceFactory = remember(networkTimeoutSec) {
        Media3Diagnostics.createHttpDataSourceFactory(
            userAgent = PLAYER_FALLBACK_USER_AGENTS.first(),
            networkTimeoutSec = networkTimeoutSec
        )
    }

    val previewPlayer = remember(context, httpDataSourceFactory) {
        val extractorsFactory = Media3Diagnostics.createExtractorsFactory()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory, extractorsFactory))
            .setLoadControl(Media3Diagnostics.createLoadControl())
            .build()
    }

    LaunchedEffect(channel?.id, channel?.streamUrl, isFullscreenPlayerActive, reconnectNonce) {
        previewError = null
        val ch = channel
        if (isFullscreenPlayerActive || ch == null || ch.streamUrl.isBlank()) {
            previewPlayer.playWhenReady = false
            previewPlayer.stop()
            previewPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        val (targetUrl, headers) = if (onResolvePreviewTarget != null) {
            onResolvePreviewTarget(ch)
        } else {
            ch.streamUrl to emptyMap()
        }
        if (targetUrl.isBlank()) {
            previewPlayer.stop()
            previewError = "Lien de diffusion introuvable."
            return@LaunchedEffect
        }
        val candidates = Media3Diagnostics.buildStreamCandidates(targetUrl).ifEmpty { listOf(targetUrl) }
        resolvedCandidates = candidates
        resolvedHeaders = headers
        val activeUrl = candidates.getOrElse(candidateIndex) { candidates.first() }
        val customUa = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val ua = if (uaIndex == 0 && !customUa.isNullOrBlank()) {
            customUa
        } else {
            PLAYER_FALLBACK_USER_AGENTS.getOrElse(uaIndex) { PLAYER_FALLBACK_USER_AGENTS.first() }
        }
        httpDataSourceFactory.setUserAgent(ua)
        httpDataSourceFactory.setDefaultRequestProperties(headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) })
        previewPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
        previewPlayer.prepare()
        previewPlayer.playWhenReady = true
    }

    LaunchedEffect(uaIndex, candidateIndex) {
        if (uaIndex == 0 && candidateIndex == 0) return@LaunchedEffect
        val candidates = resolvedCandidates
        if (candidates.isEmpty() || isFullscreenPlayerActive) return@LaunchedEffect
        previewError = null
        val activeUrl = candidates.getOrElse(candidateIndex) { candidates.first() }
        val ua = PLAYER_FALLBACK_USER_AGENTS.getOrElse(uaIndex) { PLAYER_FALLBACK_USER_AGENTS.first() }
        httpDataSourceFactory.setUserAgent(ua)
        previewPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
        previewPlayer.prepare()
        previewPlayer.playWhenReady = true
    }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (Media3Diagnostics.shouldRetryWithFallbackUserAgent(error) &&
                    uaIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex
                ) {
                    uaIndex++
                    return
                }
                if (Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(error)) {
                    if (candidateIndex < resolvedCandidates.lastIndex) {
                        candidateIndex++
                        uaIndex = 0
                        return
                    }
                    if (uaIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex) {
                        uaIndex++
                        return
                    }
                }
                previewError = Media3Diagnostics.formatPlayerErrorDiagnostic(error)
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            previewPlayer.stop()
            previewPlayer.release()
        }
    }

    val nowEpochSec = remember(channel?.id, channelEpg) { System.currentTimeMillis() / 1000L }
    val activeEpgProgram = remember(channelEpg, nowEpochSec) {
        channelEpg.firstOrNull {
            it.endEpochSeconds > it.startEpochSeconds &&
                nowEpochSec in it.startEpochSeconds..it.endEpochSeconds
        }
    }
    val activeEpgProgress = remember(activeEpgProgram, nowEpochSec) {
        val prog = activeEpgProgram ?: return@remember null
        val span = (prog.endEpochSeconds - prog.startEpochSeconds).coerceAtLeast(1L)
        ((nowEpochSec - prog.startEpochSeconds).toFloat() / span.toFloat()).coerceIn(0.02f, 1f)
    }

    RoyalGlassCard(
        modifier = modifier.testTag("livetv_right_tv_pane"),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Royal Cinema Studio Bezel around the 16:9 Television Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CinemaNoir)
                    .border(
                        width = if (isMonitorFocused) 2.2.dp else 1.5.dp,
                        brush = if (isMonitorFocused) {
                            Brush.linearGradient(listOf(SubtleGold, CrimsonGlow, SubtleGold))
                        } else {
                            Brush.linearGradient(listOf(CrimsonGlow.copy(alpha = 0.78f), SilverBorder, SubtleGold.copy(alpha = 0.50f)))
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                    .onFocusChanged { isMonitorFocused = it.isFocused }
                    .clickable(enabled = channel != null, onClick = onFullscreen)
            ) {
                if (channel != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = previewPlayer
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { it.player = previewPlayer },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle top & bottom gradient scrims for studio legibility
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(CinemaNoir.copy(alpha = 0.72f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, CinemaNoir.copy(alpha = 0.78f))
                                )
                            )
                    )

                    if (previewError != null) {
                        Surface(
                            color = CinemaObsidian.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, CrimsonGlow.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = previewError.orEmpty(),
                                    color = SilverCrisp,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = {
                                        previewError = null
                                        candidateIndex = 0
                                        uaIndex = 0
                                        reconnectNonce++
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, CrimsonGlow)
                                ) {
                                    Text("Reconnecter", color = SilverCrisp)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(SubtleGold)
                                )
                                Text(
                                    "TV EN DIRECT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverCrisp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (channel.country.isNotBlank()) {
                            Surface(color = CinemaObsidian.copy(alpha = 0.85f), shape = RoundedCornerShape(50)) {
                                Text(
                                    countryFlagAndLabel(channel.country),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!subscriptionName.isNullOrBlank()) {
                            Surface(
                                color = CinemaObsidian.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, SubtleGold.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    subscriptionName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubtleGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                previewError = null
                                candidateIndex = 0
                                uaIndex = 0
                                reconnectNonce++
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CinemaObsidian.copy(alpha = 0.85f))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reconnecter", tint = SubtleGold)
                        }
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                previewPlayer.volume = if (isMuted) 0f else 1f
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CinemaObsidian.copy(alpha = 0.85f))
                        ) {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Son aperçu",
                                tint = SilverCrisp
                            )
                        }
                        IconButton(
                            onClick = onFullscreen,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CrimsonDeep.copy(alpha = 0.92f))
                                .testTag("livetv_fullscreen_icon")
                        ) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Plein écran", tint = SilverCrisp)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = SilverText, modifier = Modifier.size(44.dp))
                        Text("Sélectionnez une chaîne à gauche", color = SilverText)
                    }
                }
            }

            if (channel != null) {
                // Channel Header with Logo + Prev / Next / Favorite / Fullscreen Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (channel.logoUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CinemaObsidian)
                                    .border(1.dp, SubtleGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = channel.logoUrl,
                                    contentDescription = channel.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(channel.name, style = MaterialTheme.typography.titleLarge, color = SilverCrisp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = listOfNotNull(
                                    channel.category.takeIf { it.isNotBlank() },
                                    channel.bouquet.takeIf { it.isNotBlank() && it != channel.category }
                                ).joinToString(" • ").ifBlank { "Chaîne en direct" },
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverText
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (isFavorite) SubtleGold else SilverMuted
                            )
                        }
                        IconButton(
                            onClick = onPrev,
                            enabled = canPrev,
                            modifier = Modifier.testTag("livetv_prev_channel")
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Chaîne précédente", tint = SilverCrisp)
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = canNext,
                            modifier = Modifier.testTag("livetv_next_channel")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Chaîne suivante", tint = SilverCrisp)
                        }
                        Button(
                            onClick = onFullscreen,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("livetv_fullscreen_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Plein écran")
                        }
                    }
                }

                // Guide des programmes EPG enrichi
                if (!compact) {
                    HorizontalDivider(color = SilverBorder)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(16.dp))
                        Text("Guide des programmes (EPG)", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                    }

                    val nowTitle = activeEpgProgram?.title ?: channel.currentProgram
                    if (nowTitle.isNotBlank() || channel.nextProgram.isNotBlank()) {
                        Surface(
                            color = CinemaSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, CrimsonGlow.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (nowTitle.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
                                            Text(
                                                "EN COURS",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SubtleGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            "${strings.nowPlaying} : $nowTitle",
                                            color = SilverCrisp,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (activeEpgProgress != null) {
                                        LinearProgressIndicator(
                                            progress = { activeEpgProgress },
                                            color = SubtleGold,
                                            trackColor = CinemaSurfaceElevated,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(50))
                                        )
                                    }
                                }
                                if (channel.nextProgram.isNotBlank()) {
                                    Text(
                                        "${strings.nextProgram} : ${channel.nextProgram}",
                                        color = SilverText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (channelEpg.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .height(132.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(channelEpg.take(12), key = { it.id }) { prog ->
                                val isCurrent = activeEpgProgram?.id == prog.id
                                val slot = "${timeFmt.format(Date(prog.startEpochSeconds * 1000L))} - ${timeFmt.format(Date(prog.endEpochSeconds * 1000L))}"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isCurrent) CrimsonDeep.copy(alpha = 0.30f) else CinemaSurfaceElevated.copy(alpha = 0.72f))
                                        .border(
                                            1.dp,
                                            if (isCurrent) SubtleGold.copy(alpha = 0.55f) else SilverBorder.copy(alpha = 0.45f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        slot,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCurrent) SubtleGold else SilverText,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        prog.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverCrisp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else if (channel.currentProgram.isBlank() && channel.nextProgram.isBlank()) {
                        Text(
                            "Guide EPG non fourni par l'abonnement pour cette chaîne.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                    }
                }
            }
        }
    }
}
