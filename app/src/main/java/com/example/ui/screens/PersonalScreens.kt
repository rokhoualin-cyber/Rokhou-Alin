package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import com.example.i18n.LocalStrings
import com.example.player.formatDurationMs
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.rokhouFocusFrame
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.SubtleGold

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteEntity>,
    onOpenFavorite: (FavoriteEntity) -> Unit,
    onRemoveFavorite: (FavoriteEntity) -> Unit
) {
    val strings = LocalStrings.current
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tout", "TV", "Films", "Séries")
    val filtered = remember(favorites, tabIndex) {
        when (tabIndex) {
            1 -> favorites.filter { it.mediaType == "LIVE" }
            2 -> favorites.filter { it.mediaType == "VOD" }
            3 -> favorites.filter { it.mediaType == "SERIES" }
            else -> favorites
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            RubricIdentityBanner(
                spec = RubricVisualSpec.FAVORITES,
                title = strings.menuFavorites,
                subtitle = "${favorites.size} élément(s) enregistré(s)"
            )
        }
        TabRow(selectedTabIndex = tabIndex, containerColor = RoyalCanvas, contentColor = SkyBlueGlow) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = tabIndex == idx,
                    onClick = { tabIndex = idx },
                    text = { Text(label, color = if (tabIndex == idx) SubtleGold else SilverMuted) },
                    modifier = Modifier.rokhouFocusFrame(cornerRadius = 12.dp, selected = tabIndex == idx)
                )
            }
        }
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RoyalGlassCard {
                    Text("Aucun favori dans cette catégorie.", color = SilverText)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.key }) { fav ->
                    RoyalGlassCard(onClick = { onOpenFavorite(fav) }, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = SubtleGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fav.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                                Text("${fav.mediaType} • ${fav.subtitle}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                            }
                            IconButton(onClick = { onRemoveFavorite(fav) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Retirer", tint = StatusAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntity>,
    onResume: (HistoryEntity) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val strings = LocalStrings.current
    var confirmClear by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RubricIdentityBanner(
            spec = RubricVisualSpec.HISTORY,
            title = strings.menuHistory,
            subtitle = "${history.size} lecture(s) récente(s)",
            trailingAction = if (history.isNotEmpty()) {
                {
                    Button(
                        onClick = { confirmClear = true },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.clearHistory)
                    }
                }
            } else null
        )

        if (history.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RoyalGlassCard {
                    Text(strings.noHistory, color = SilverText)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history, key = { it.key }) { item ->
                    RoyalGlassCard(onClick = { onResume(item) }, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SkyBlueGlow)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                                    val timeInfo = if (item.positionMs > 0L && item.mediaType != "LIVE") {
                                        "${item.mediaType} • Reprise à ${formatDurationMs(item.positionMs)}"
                                    } else {
                                        item.mediaType
                                    }
                                    Text(timeInfo, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                                }
                                IconButton(onClick = { onDeleteItem(item.key) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = StatusAlert)
                                }
                            }
                            if (item.durationMs > 0L && item.positionMs > 0L) {
                                LinearProgressIndicator(
                                    progress = { (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f) },
                                    color = SkyBlueGlow,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = RoyalCanvas,
            shape = RoundedCornerShape(26.dp),
            title = { Text(strings.confirmDeleteTitle, color = SilverCrisp) },
            text = { Text("Effacer tout l'historique de lecture ?", color = SilverText) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple, contentColor = SilverCrisp)
                ) { Text(strings.confirmAction) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(strings.cancel, color = SilverMuted) }
            }
        )
    }
}

@Composable
fun SearchScreen(
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    subscriptions: List<SubscriptionEntity>,
    installedApps: List<com.example.data.launcher.InstalledAppInfo> = emptyList(),
    appFolders: List<com.example.data.launcher.AppFolder> = emptyList(),
    onLaunchApp: (com.example.data.launcher.InstalledAppInfo) -> Unit = {},
    smartIntentState: com.example.ai.AiLoadState<com.example.ai.SmartSearchIntent> = com.example.ai.AiLoadState.Idle,
    onAnalyzeSmartSearch: (String) -> Unit = {},
    onClearSmartSearchIntent: () -> Unit = {},
    onSearchEpg: suspend (String) -> List<EpgProgramEntity> = { emptyList() },
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onPlayReplay: (EpgProgramEntity) -> Unit = {}
) {
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var subFilter by remember { mutableStateOf<Long?>(null) }
    var matchedEpg by remember { mutableStateOf<List<EpgProgramEntity>>(emptyList()) }

    val activeIntent = (smartIntentState as? com.example.ai.AiLoadState.Success)?.data
    val searchTerms = remember(query, activeIntent) {
        buildList {
            if (query.isNotBlank()) add(query.trim())
            activeIntent?.keywords?.forEach { if (it.isNotBlank()) add(it.trim()) }
        }.distinct()
    }

    LaunchedEffect(query, typeFilter, subFilter) {
        if (query.isBlank() || (typeFilter != "ALL" && typeFilter != "EPG")) {
            matchedEpg = emptyList()
        } else {
            val raw = onSearchEpg(query)
            matchedEpg = if (subFilter == null) raw else raw.filter { it.subscriptionId == subFilter }
        }
    }

    val matchedChannels = remember(channels, searchTerms, typeFilter, subFilter) {
        if (searchTerms.isEmpty() || (typeFilter != "ALL" && typeFilter != "LIVE")) emptyList()
        else channels.filter { ch ->
            (subFilter == null || ch.subscriptionId == subFilter) &&
                searchTerms.any { kw ->
                    ch.name.contains(kw, true) || ch.category.contains(kw, true) || ch.currentProgram.contains(kw, true)
                }
        }.take(40)
    }
    val matchedMovies = remember(movies, searchTerms, typeFilter, subFilter) {
        if (searchTerms.isEmpty() || (typeFilter != "ALL" && typeFilter != "VOD")) emptyList()
        else movies.filter { m ->
            (subFilter == null || m.subscriptionId == subFilter) &&
                searchTerms.any { kw -> m.title.contains(kw, true) || m.genre.contains(kw, true) }
        }.take(40)
    }
    val matchedSeries = remember(series, searchTerms, typeFilter, subFilter) {
        if (searchTerms.isEmpty() || (typeFilter != "ALL" && typeFilter != "SERIES")) emptyList()
        else series.filter { s ->
            (subFilter == null || s.subscriptionId == subFilter) &&
                searchTerms.any { kw -> s.title.contains(kw, true) || s.genre.contains(kw, true) }
        }.take(40)
    }
    val matchedApps = remember(installedApps, searchTerms, typeFilter) {
        if (searchTerms.isEmpty() || (typeFilter != "ALL" && typeFilter != "APPS")) emptyList()
        else installedApps.filter { app ->
            searchTerms.any { kw -> app.label.contains(kw, true) || app.packageName.contains(kw, true) }
        }.take(24)
    }
    val matchedFolders = remember(appFolders, searchTerms, typeFilter) {
        if (searchTerms.isEmpty() || (typeFilter != "ALL" && typeFilter != "APPS")) emptyList()
        else appFolders.filter { folder ->
            searchTerms.any { kw -> folder.name.contains(kw, true) }
        }.take(12)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RubricIdentityBanner(
            spec = RubricVisualSpec.SEARCH,
            title = strings.menuSearch,
            subtitle = "بحث موحّد: التطبيقات، المجلدات، القنوات، الأفلام، المسلسلات وEPG"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (activeIntent != null) onClearSmartSearchIntent()
                },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                shape = RoundedCornerShape(50),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("universal_search_input")
            )
            androidx.compose.material3.Button(
                enabled = query.trim().length >= 2 && smartIntentState !is com.example.ai.AiLoadState.Loading,
                onClick = { onAnalyzeSmartSearch(query) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("smart_search_ai_btn")
            ) {
                if (smartIntentState is com.example.ai.AiLoadState.Loading) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = com.example.ui.theme.SoftGold
                    )
                } else {
                    Text("ذكي AI", maxLines = 1)
                }
            }
        }
        if (activeIntent != null) {
            RoyalGlassCard(
                highlightAccent = true,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "فهم ذكي: ${activeIntent.summary} • (${activeIntent.keywords.joinToString("، ")})",
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.SoftGold
                )
            }
        } else if (smartIntentState is com.example.ai.AiLoadState.Error) {
            Text(
                text = smartIntentState.message,
                style = MaterialTheme.typography.bodySmall,
                color = com.example.ui.theme.SoftGold
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "Tout", "APPS" to "Apps", "LIVE" to "TV", "VOD" to "Films", "SERIES" to "Séries", "EPG" to "EPG").forEach { (k, label) ->
                item {
                    FilterChip(
                        selected = typeFilter == k,
                        onClick = { typeFilter = k },
                        label = { Text(label) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp, selected = typeFilter == k)
                    )
                }
            }
            if (subscriptions.size > 1) {
                items(subscriptions) { s ->
                    FilterChip(
                        selected = subFilter == s.id,
                        onClick = { subFilter = if (subFilter == s.id) null else s.id },
                        label = { Text(s.name) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (query.isBlank()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("ابحث في التطبيقات أو المجلدات أو القنوات أو الأفلام أو المسلسلات أو EPG.", color = SilverText)
                    }
                }
            } else if (matchedApps.isEmpty() && matchedFolders.isEmpty() && matchedChannels.isEmpty() && matchedMovies.isEmpty() && matchedSeries.isEmpty() && matchedEpg.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Aucun résultat trouvé pour « $query ».", color = SilverText)
                    }
                }
            }
            items(matchedApps, key = { "app_${it.packageName}" }) { app ->
                RoyalGlassCard(onClick = { onLaunchApp(app) }, modifier = Modifier.fillMaxWidth().testTag("search_app_${app.packageName}")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("APP • ${app.packageName}", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.SoftGold)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = com.example.ui.theme.SoftGold)
                    }
                }
            }
            items(matchedFolders, key = { "folder_${it.id}" }) { folder ->
                RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("search_folder_${folder.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(folder.name, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("مجلد • ${folder.packages.size} تطبيق", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.SoftGold)
                        }
                    }
                }
            }
            items(matchedChannels, key = { it.id }) { ch ->
                RoyalGlassCard(onClick = { onPlayChannel(ch) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("LIVE • ${ch.category}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SkyBlueGlow)
                    }
                }
            }
            items(matchedMovies, key = { it.id }) { m ->
                RoyalGlassCard(onClick = { onPlayMovie(m) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("FILM • ${m.genre}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SkyBlueGlow)
                    }
                }
            }
            items(matchedSeries, key = { it.id }) { s ->
                RoyalGlassCard(onClick = { onOpenSeries(s) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("SÉRIE • ${s.genre}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SkyBlueGlow)
                    }
                }
            }
            items(matchedEpg, key = { "epg_${it.id}" }) { prog ->
                RoyalGlassCard(
                    onClick = {
                        if (prog.archiveUrl.isNotBlank()) onPlayReplay(prog)
                        else channels.firstOrNull { it.streamId == prog.channelStreamId }?.let(onPlayChannel)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prog.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("EPG • ${prog.channelName}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SkyBlueGlow)
                    }
                }
            }
        }
    }
}
