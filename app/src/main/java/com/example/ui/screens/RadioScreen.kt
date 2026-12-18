package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.RadioStationEntity
import com.example.data.services.PodcastEpisode
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import androidx.compose.foundation.BorderStroke
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold

enum class RadioCategoryTab(val label: String) {
    ALL("Toutes"),
    QURAN("Radios Coran"),
    WORLD("Radios Mondiales"),
    PODCASTS("Podcasts"),
    FAVORITES("Favoris")
}

@Composable
fun RadioScreen(
    stations: List<RadioStationEntity>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadQuranRadios: () -> Unit,
    onSearchWorldRadios: (query: String, countryCode: String?) -> Unit,
    onAddCustomStation: (name: String, url: String, country: String, category: String, isQuran: Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteStation: (String) -> Unit,
    podcastEpisodes: List<PodcastEpisode> = emptyList(),
    podcastError: String? = null,
    onLoadPodcastFeed: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(RadioCategoryTab.ALL) }
    var searchWorldQuery by remember { mutableStateOf("") }
    var podcastRssInput by remember { mutableStateOf("https://radiofrance-podcast.net/podcast09/rss_14312.xml") }
    var showAddDialog by remember { mutableStateOf(false) }

    var activeStation by remember { mutableStateOf<RadioStationEntity?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val audioPlayer = remember(context) {
        runCatching { ExoPlayer.Builder(context).build() }.getOrNull()
    }

    DisposableEffect(audioPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = "Flux radio inaccessible (${error.errorCodeName})"
                isPlaying = false
            }
        }
        audioPlayer?.addListener(listener)
        onDispose {
            audioPlayer?.removeListener(listener)
            audioPlayer?.release()
        }
    }

    fun playStation(station: RadioStationEntity) {
        playerError = null
        activeStation = station
        audioPlayer?.let { player ->
            player.setMediaItem(MediaItem.fromUri(station.streamUrl))
            player.prepare()
            player.play()
        }
    }

    fun stopAudio() {
        audioPlayer?.stop()
        activeStation = null
        isPlaying = false
    }

    fun playPodcastEpisode(episode: PodcastEpisode) {
        playStation(
            RadioStationEntity(
                id = episode.id,
                name = episode.title,
                streamUrl = episode.audioUrl,
                country = "PODCAST",
                category = episode.podcastName,
                isQuranRadio = false
            )
        )
    }

    val filteredStations = remember(stations, activeTab) {
        when (activeTab) {
            RadioCategoryTab.ALL -> stations
            RadioCategoryTab.QURAN -> stations.filter { it.isQuranRadio }
            RadioCategoryTab.WORLD -> stations.filter { !it.isQuranRadio }
            RadioCategoryTab.PODCASTS -> emptyList()
            RadioCategoryTab.FAVORITES -> stations.filter { it.isFavorite }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("radio_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.RADIO,
                title = "Radio, Coran & Podcasts",
                subtitle = "Streaming audio Media3 • Radios FM, Coran & Flux RSS Podcasts"
            )
        }

        // Now Playing Audio Bar
        activeStation?.let { current ->
            item {
                RoyalGlassCard(highlightCrimson = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(CrimsonDeep)
                                .border(1.dp, SubtleGold.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SubtleGold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = playerError ?: if (isPlaying) "Lecture audio en direct" else "En pause / chargement...",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playerError != null) CrimsonGlow else StatusEmerald
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isPlaying) audioPlayer?.pause() else audioPlayer?.play()
                            }
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Lire",
                                tint = SilverCrisp
                            )
                        }
                        IconButton(onClick = { stopAudio() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Arrêter", tint = SilverText)
                        }
                    }
                }
            }
        }

        // Directory Actions
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onLoadQuranRadios,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("radio_load_quran_button")
                        ) {
                            Text("Charger Radios Coran", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, SilverBorder),
                            modifier = Modifier.testTag("radio_add_custom_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = SubtleGold)
                            Spacer(Modifier.width(4.dp))
                            Text("Ajouter", color = SilverCrisp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchWorldQuery,
                            onValueChange = { searchWorldQuery = it },
                            label = { Text("Rechercher une radio FM (ex: Skyrock, Medi1, Quran)") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("radio_search_input")
                        )
                        Button(
                            onClick = { onSearchWorldRadios(searchWorldQuery, null) },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("radio_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Rechercher")
                        }
                    }

                    if (isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = CrimsonGlow, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Synchronisation de l'annuaire radio...", color = SilverText, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(errorMessage, color = CrimsonGlow, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Category Filters
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RadioCategoryTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeTab == tab,
                            borderColor = SilverBorder,
                            selectedBorderColor = CrimsonGlow
                        ),
                        modifier = Modifier.testTag("radio_tab_${tab.name}")
                    )
                }
            }
        }

        if (activeTab == RadioCategoryTab.PODCASTS) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Lecteur de Podcasts RSS Audio",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp
                        )
                        OutlinedTextField(
                            value = podcastRssInput,
                            onValueChange = { podcastRssInput = it },
                            label = { Text("URL du flux RSS Podcast (HTTPS)") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("podcast_rss_input")
                        )
                        Button(
                            onClick = { onLoadPodcastFeed(podcastRssInput) },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("podcast_load_button")
                        ) {
                            Text("Charger le flux Podcast RSS", fontWeight = FontWeight.Bold)
                        }
                        if (!podcastError.isNullOrBlank()) {
                            Text(podcastError, color = CrimsonGlow, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (podcastEpisodes.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Aucun épisode de podcast chargé. Saisissez une URL RSS Podcast réelle et cliquez sur « Charger le flux Podcast RSS ».",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                    }
                }
            } else {
                items(podcastEpisodes, key = { it.id }) { ep ->
                    val isCurrent = activeStation?.id == ep.id
                    RoyalGlassCard(
                        highlightCrimson = isCurrent,
                        onClick = { playPodcastEpisode(ep) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("podcast_episode_${ep.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Lire épisode", tint = SubtleGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ep.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) SubtleGold else SilverCrisp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(ep.podcastName, ep.durationLabel, ep.pubDate).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        } else if (filteredStations.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aucune station enregistrée dans cet onglet. Cliquez sur « Charger Radios Coran », recherchez une radio mondiale ou ajoutez un flux HTTP/HTTPS personnalisé.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                }
            }
        } else {
            items(filteredStations, key = { it.id }) { st ->
                val isCurrent = activeStation?.id == st.id
                RoyalGlassCard(
                    highlightCrimson = isCurrent,
                    onClick = { playStation(st) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radio_station_${st.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = null,
                            tint = if (st.isQuranRadio) SubtleGold else SilverText,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = st.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) SubtleGold else SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(st.category, st.country).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverMuted,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(st.id) }) {
                            Icon(
                                imageVector = if (st.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favori",
                                tint = if (st.isFavorite) SubtleGold else SilverMuted
                            )
                        }
                        IconButton(onClick = { onDeleteStation(st.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = CrimsonGlow)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var streamUrl by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("FR") }
        var category by remember { mutableStateOf("Radio FM") }
        var isQuran by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CinemaObsidian,
            shape = RoundedCornerShape(26.dp),
            titleContentColor = SilverCrisp,
            textContentColor = SilverText,
            title = { Text("Ajouter une station radio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nom de la station") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_radio_name_input")
                    )
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        label = { Text("URL flux audio (HTTP/HTTPS)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_radio_url_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it },
                            label = { Text("Pays") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Catégorie") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { isQuran = !isQuran }
                    ) {
                        Checkbox(checked = isQuran, onCheckedChange = { isQuran = it })
                        Text("Classer dans Radios du Coran", color = SilverText)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomStation(name, streamUrl, country, category, isQuran)
                        showAddDialog = false
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                    modifier = Modifier.testTag("custom_radio_save_button")
                ) {
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Annuler", color = SilverMuted)
                }
            }
        )
    }
}
