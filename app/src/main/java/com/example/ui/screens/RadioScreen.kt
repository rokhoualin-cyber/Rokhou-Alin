package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.RadioStationEntity
import com.example.data.services.PodcastEpisode
import com.example.player.RadioPlaybackController
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold

enum class RadioCategoryTab(val label: String) {
    ALL("الكل"),
    QURAN("إذاعات القرآن"),
    WORLD("إذاعات العالم"),
    PODCASTS("بودكاست"),
    FAVORITES("المفضلة"),
    HISTORY("السجل")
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
    val playbackState by RadioPlaybackController.state.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(RadioCategoryTab.ALL) }
    var searchWorldQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("الكل") }
    var podcastRssInput by remember { mutableStateOf("https://radiofrance-podcast.net/podcast09/rss_14312.xml") }
    var showAddDialog by remember { mutableStateOf(false) }

    val listeningHistory = remember { mutableStateListOf<RadioStationEntity>() }

    fun recordAndPlay(station: RadioStationEntity, queue: List<RadioStationEntity>) {
        listeningHistory.removeAll { it.id == station.id }
        listeningHistory.add(0, station)
        if (listeningHistory.size > 30) listeningHistory.removeAt(listeningHistory.lastIndex)
        RadioPlaybackController.playStation(context, station, queue)
    }

    fun playPodcastEpisode(episode: PodcastEpisode) {
        val pseudo = RadioStationEntity(
            id = episode.id,
            name = episode.title,
            streamUrl = episode.audioUrl,
            country = "PODCAST",
            category = episode.podcastName,
            isQuranRadio = false
        )
        recordAndPlay(pseudo, listOf(pseudo))
    }

    val genreOptions = remember { listOf("الكل", "موسيقى", "أخبار", "رياضة", "ثقافة", "دين", "ترفيه") }
    val countryPresets = remember {
        listOf(
            "DZ" to "الجزائر",
            "MA" to "المغرب",
            "TN" to "تونس",
            "EG" to "مصر",
            "SA" to "السعودية",
            "FR" to "فرنسا"
        )
    }

    val filteredStations = remember(stations, activeTab, selectedGenre, listeningHistory.size) {
        val base = when (activeTab) {
            RadioCategoryTab.ALL -> stations
            RadioCategoryTab.QURAN -> stations.filter { it.isQuranRadio }
            RadioCategoryTab.WORLD -> stations.filter { !it.isQuranRadio }
            RadioCategoryTab.PODCASTS -> emptyList()
            RadioCategoryTab.FAVORITES -> stations.filter { it.isFavorite }
            RadioCategoryTab.HISTORY -> listeningHistory.toList()
        }
        if (selectedGenre == "الكل" || activeTab == RadioCategoryTab.PODCASTS) base
        else base.filter { st ->
            val cat = "${st.category} ${st.name}".lowercase()
            when (selectedGenre) {
                "موسيقى" -> cat.contains("music") || cat.contains("pop") || cat.contains("jazz") || cat.contains("موسيق")
                "أخبار" -> cat.contains("news") || cat.contains("info") || cat.contains("أخبار")
                "رياضة" -> cat.contains("sport") || cat.contains("رياض")
                "ثقافة" -> cat.contains("cultur") || cat.contains("talk") || cat.contains("ثقاف")
                "دين" -> st.isQuranRadio || cat.contains("quran") || cat.contains("coran") || cat.contains("islam") || cat.contains("دين")
                "ترفيه" -> cat.contains("entertain") || cat.contains("hits") || cat.contains("ترفيه")
                else -> true
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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
                    title = "الراديو المباشر والبودكاست",
                    subtitle = "تشغيل حقيقي في الخلفية عبر خدمة Media3 مع تحكم بالإشعارات وشاشة القفل"
                )
            }

            // Now Playing Background Service Bar
            playbackState.activeStation?.let { current ->
                item {
                    RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(RoyalBluePrimary)
                                        .border(1.dp, SubtleGold.copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SubtleGold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = current.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val statusText = when {
                                        !playbackState.errorMessage.isNullOrBlank() -> playbackState.errorMessage!!
                                        playbackState.nowPlayingTitle.isNotBlank() -> playbackState.nowPlayingTitle
                                        playbackState.isBuffering -> "جاري الاتصال بالبث..."
                                        playbackState.isPlaying -> "يعمل الآن في الخلفية"
                                        else -> "متوقف مؤقتاً"
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (playbackState.errorMessage != null) StatusAlert else StatusEmerald,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { RadioPlaybackController.previousStation(context) },
                                    modifier = Modifier.testTag("radio_prev_button")
                                ) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "السابق", tint = SilverCrisp)
                                }
                                IconButton(
                                    onClick = { RadioPlaybackController.togglePlayPause(context) },
                                    modifier = Modifier.testTag("radio_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                        tint = SubtleGold,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { RadioPlaybackController.nextStation(context) },
                                    modifier = Modifier.testTag("radio_next_button")
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "التالي", tint = SilverCrisp)
                                }
                                IconButton(
                                    onClick = { RadioPlaybackController.stop(context) },
                                    modifier = Modifier.testTag("radio_stop_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "إيقاف", tint = StatusAlert)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "مستوى الصوت", tint = SilverMuted, modifier = Modifier.size(18.dp))
                                Slider(
                                    value = playbackState.volume,
                                    onValueChange = { RadioPlaybackController.setVolume(it) },
                                    colors = SliderDefaults.colors(
                                        thumbColor = SubtleGold,
                                        activeTrackColor = SkyBlueGlow,
                                        inactiveTrackColor = RoyalSurfaceElevated
                                    ),
                                    modifier = Modifier.weight(1f).testTag("radio_volume_slider")
                                )
                            }
                        }
                    }
                }
            }

            // Directory Actions & Search
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onLoadQuranRadios,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.weight(1f).testTag("radio_load_quran_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تحديث إذاعات القرآن", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showAddDialog = true },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, SilverBorder),
                                modifier = Modifier.testTag("radio_add_custom_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = SubtleGold)
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة", color = SilverCrisp)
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
                                label = { Text("ابحث عن إذاعة عالمية (مثل: Medi1، BBC، Quran)") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.weight(1f).testTag("radio_search_input")
                            )
                            Button(
                                onClick = { onSearchWorldRadios(searchWorldQuery, null) },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("radio_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "بحث")
                            }
                        }

                        // Quick country fetch chips
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            countryPresets.forEach { (cc, label) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSearchWorldRadios("", cc) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp)
                                )
                            }
                        }

                        if (isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = SkyBlueGlow, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("جاري تحديث دليل الإذاعات...", color = SilverText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (!errorMessage.isNullOrBlank()) {
                            Text(errorMessage, color = StatusAlert, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Main Tabs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioCategoryTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label) },
                            leadingIcon = if (tab == RadioCategoryTab.HISTORY) {
                                { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            } else null,
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurfaceElevated,
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeTab == tab,
                                borderColor = SilverBorder,
                                selectedBorderColor = SkyBlueGlow
                            ),
                            modifier = Modifier
                                .rokhouFocusFrame(cornerRadius = 24.dp, selected = activeTab == tab)
                                .testTag("radio_tab_${tab.name}")
                        )
                    }
                }
            }

            // Genre filter chips
            if (activeTab != RadioCategoryTab.PODCASTS) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        genreOptions.forEach { g ->
                            FilterChip(
                                selected = selectedGenre == g,
                                onClick = { selectedGenre = g },
                                label = { Text(g, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedGenre == g)
                            )
                        }
                    }
                }
            }

            if (activeTab == RadioCategoryTab.PODCASTS) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("مشغل البودكاست عبر RSS", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            OutlinedTextField(
                                value = podcastRssInput,
                                onValueChange = { podcastRssInput = it },
                                label = { Text("رابط خلاصة RSS (HTTPS)") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().testTag("podcast_rss_input")
                            )
                            Button(
                                onClick = { onLoadPodcastFeed(podcastRssInput) },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("podcast_load_button")
                            ) {
                                Text("تحميل حلقات البودكاست", fontWeight = FontWeight.Bold)
                            }
                            if (!podcastError.isNullOrBlank()) {
                                Text(podcastError, color = StatusAlert, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (podcastEpisodes.isEmpty()) {
                    item {
                        RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "لا توجد حلقات محملة حالياً. أدخل رابط RSS واضغط «تحميل حلقات البودكاست».",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                        }
                    }
                } else {
                    items(podcastEpisodes, key = { it.id }) { ep ->
                        val isCurrent = playbackState.activeStation?.id == ep.id
                        RoyalGlassCard(
                            highlightAccent = isCurrent,
                            onClick = { playPodcastEpisode(ep) },
                            modifier = Modifier.fillMaxWidth().testTag("podcast_episode_${ep.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل الحلقة", tint = SubtleGold)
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
                            text = if (activeTab == RadioCategoryTab.HISTORY) {
                                "سجل الاستماع فارغ حالياً."
                            } else {
                                "لا توجد محطات في هذا القسم. اضغط «تحديث إذاعات القرآن» أو اختر دولة من الأعلى."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                    }
                }
            } else {
                items(filteredStations, key = { "${activeTab.name}_${it.id}" }) { st ->
                    val isCurrent = playbackState.activeStation?.id == st.id
                    RoyalGlassCard(
                        highlightAccent = isCurrent,
                        onClick = { recordAndPlay(st, filteredStations) },
                        modifier = Modifier.fillMaxWidth().testTag("radio_station_${st.id}")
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
                                    contentDescription = "مفضلة",
                                    tint = if (st.isFavorite) SubtleGold else SilverMuted
                                )
                            }
                            IconButton(onClick = { onDeleteStation(st.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StatusAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var streamUrl by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("DZ") }
        var category by remember { mutableStateOf("إذاعة") }
        var isQuran by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = RoyalCanvas,
            shape = RoundedCornerShape(26.dp),
            titleContentColor = SilverCrisp,
            textContentColor = SilverText,
            title = { Text("إضافة محطة راديو جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المحطة") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_radio_name_input")
                    )
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        label = { Text("رابط البث الصوتي (HTTP/HTTPS)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_radio_url_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it },
                            label = { Text("الدولة") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("التصنيف") },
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
                        Text("تصنيف ضمن إذاعات القرآن", color = SilverText)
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
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                    modifier = Modifier.testTag("custom_radio_save_button")
                ) {
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("إلغاء", color = SilverMuted)
                }
            }
        )
    }
}
