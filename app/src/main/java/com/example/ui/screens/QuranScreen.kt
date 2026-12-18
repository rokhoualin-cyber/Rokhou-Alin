package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.services.QuranIndexCatalog
import com.example.data.services.QuranReciter
import com.example.data.services.QuranVerse
import com.example.data.services.SurahInfo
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
import com.example.ui.theme.SubtleGold

enum class QuranListFilter(val label: String) {
    ALL("114 Sourates"),
    BOOKMARKS("Favoris"),
    MAKKI("Mecque"),
    MADANI("Médine")
}

@Composable
fun QuranScreen(
    lastSurahNumber: Int,
    bookmarksCsv: String,
    verses: List<QuranVerse>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadSurah: (surahNumber: Int, reciter: QuranReciter) -> Unit,
    onToggleBookmark: (surahNumber: Int) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(QuranListFilter.ALL) }
    var selectedSurah by remember { mutableStateOf<SurahInfo?>(null) }
    var selectedReciter by remember { mutableStateOf(QuranReciter.ALAFASY) }
    var activeVerseIndex by remember { mutableIntStateOf(0) }
    var isAudioPlaying by remember { mutableStateOf(false) }

    val bookmarks = remember(bookmarksCsv) {
        bookmarksCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    val audioPlayer = remember(context) {
        runCatching { ExoPlayer.Builder(context).build() }.getOrNull()
    }

    fun playVerseAt(index: Int, list: List<QuranVerse>) {
        val target = list.getOrNull(index) ?: return
        if (target.audioUrl.isBlank()) return
        activeVerseIndex = index
        audioPlayer?.let { p ->
            p.setMediaItem(MediaItem.fromUri(target.audioUrl))
            p.prepare()
            p.play()
        }
    }

    DisposableEffect(audioPlayer, verses) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isAudioPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && activeVerseIndex + 1 < verses.size) {
                    playVerseAt(activeVerseIndex + 1, verses)
                }
            }
        }
        audioPlayer?.addListener(listener)
        onDispose {
            audioPlayer?.removeListener(listener)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioPlayer?.release()
        }
    }

    selectedSurah?.let { surah ->
        BackHandler {
            audioPlayer?.stop()
            selectedSurah = null
        }

        LaunchedEffect(surah.number, selectedReciter) {
            activeVerseIndex = 0
            onLoadSurah(surah.number, selectedReciter)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("quran_reader_view")
        ) {
            // Reader Header + Controls
            Surface(
                color = CinemaObsidian.copy(alpha = 0.94f),
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = {
                                    audioPlayer?.stop()
                                    selectedSurah = null
                                },
                                modifier = Modifier.testTag("quran_back_to_list")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = SilverCrisp)
                            }
                            Column {
                                Text(
                                    text = "${surah.number}. ${surah.frenchName}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SilverCrisp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${surah.arabicName} • ${surah.ayahCount} versets • ${surah.revelationPlace}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SubtleGold
                                )
                            }
                        }
                        IconButton(onClick = { onToggleBookmark(surah.number) }) {
                            Icon(
                                imageVector = if (bookmarks.contains(surah.number)) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Marque-page",
                                tint = SubtleGold
                            )
                        }
                    }

                    // Reciter Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuranReciter.entries.forEach { rec ->
                            FilterChip(
                                selected = selectedReciter == rec,
                                onClick = { selectedReciter = rec },
                                label = { Text(rec.displayName) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaSurfaceElevated,
                                    labelColor = SilverText,
                                    selectedContainerColor = CrimsonDeep,
                                    selectedLabelColor = SilverCrisp
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedReciter == rec,
                                    borderColor = SilverBorder,
                                    selectedBorderColor = CrimsonGlow
                                )
                            )
                        }
                    }

                    // Audio Recitation Bar
                    if (verses.isNotEmpty()) {
                        RoyalGlassCard(highlightCrimson = true, contentPadding = PaddingValues(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Récitation : Verset ${verses.getOrNull(activeVerseIndex)?.numberInSurah ?: 1}/${verses.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SilverCrisp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (activeVerseIndex > 0) playVerseAt(activeVerseIndex - 1, verses) },
                                        enabled = activeVerseIndex > 0
                                    ) {
                                        Icon(Icons.Default.SkipPrevious, contentDescription = "Précédent", tint = SilverText)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isAudioPlaying) {
                                                audioPlayer?.pause()
                                            } else {
                                                playVerseAt(activeVerseIndex, verses)
                                            }
                                        },
                                        modifier = Modifier.testTag("quran_play_pause_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isAudioPlaying) "Pause" else "Écouter",
                                            tint = SubtleGold
                                        )
                                    }
                                    IconButton(
                                        onClick = { if (activeVerseIndex + 1 < verses.size) playVerseAt(activeVerseIndex + 1, verses) },
                                        enabled = activeVerseIndex + 1 < verses.size
                                    ) {
                                        Icon(Icons.Default.SkipNext, contentDescription = "Suivant", tint = SilverText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = CrimsonGlow)
                        Text("Chargement des versets et de la récitation...", color = SilverText)
                    }
                }
            } else if (!errorMessage.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Connexion requise pour le texte & audio", style = MaterialTheme.typography.titleMedium, color = CrimsonGlow)
                            Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = SilverCrisp)
                            Button(
                                onClick = { onLoadSurah(surah.number, selectedReciter) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Réessayer", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(verses, key = { _, v -> v.numberInSurah }) { idx, verse ->
                        val isActiveVerse = idx == activeVerseIndex && isAudioPlaying
                        RoyalGlassCard(
                            highlightCrimson = isActiveVerse,
                            onClick = { playVerseAt(idx, verses) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = CrimsonDeep, shape = CircleShape) {
                                        Text(
                                            text = "${verse.numberInSurah}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SilverCrisp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (verse.audioUrl.isNotBlank()) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Écouter verset", tint = SubtleGold)
                                    }
                                }
                                Text(
                                    text = verse.arabicText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SilverCrisp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (verse.translationText.isNotBlank()) {
                                    Text(
                                        text = verse.translationText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // 114-Surah Catalog View
    val filteredSurahs = remember(searchQuery, filter, bookmarks) {
        QuranIndexCatalog.surahs.filter { s ->
            val matchesFilter = when (filter) {
                QuranListFilter.ALL -> true
                QuranListFilter.BOOKMARKS -> bookmarks.contains(s.number)
                QuranListFilter.MAKKI -> s.revelationPlace.equals("Mecque", ignoreCase = true)
                QuranListFilter.MADANI -> s.revelationPlace.equals("Médine", ignoreCase = true)
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                s.number.toString() == q ||
                s.frenchName.contains(q, ignoreCase = true) ||
                s.englishName.contains(q, ignoreCase = true) ||
                s.arabicName.contains(q)
            matchesFilter && matchesSearch
        }
    }

    val lastReadSurah = remember(lastSurahNumber) {
        QuranIndexCatalog.surahs.firstOrNull { it.number == lastSurahNumber } ?: QuranIndexCatalog.surahs.first()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("quran_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.QURAN,
                title = "Coran Numérique & Récitations",
                subtitle = "114 Sourates complètes • Texte arabe Uthmani, traduction et audio par récitateur"
            )
        }

        // Last read resume card
        item {
            RoyalGlassCard(
                highlightCrimson = true,
                onClick = { selectedSurah = lastReadSurah },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quran_resume_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DERNIÈRE LECTURE", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                        Text(
                            text = "${lastReadSurah.number}. ${lastReadSurah.frenchName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp
                        )
                        Text(
                            text = "${lastReadSurah.arabicName} • ${lastReadSurah.ayahCount} versets",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    OutlinedButton(
                        onClick = { selectedSurah = lastReadSurah },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, SilverBorder)
                    ) {
                        Text("Ouvrir", color = SilverCrisp)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Rechercher une sourate (nom, numéro, arabe)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quran_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuranListFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == f,
                            borderColor = SilverBorder,
                            selectedBorderColor = CrimsonGlow
                        ),
                        modifier = Modifier.testTag("quran_filter_${f.name}")
                    )
                }
            }
        }

        items(filteredSurahs, key = { it.number }) { surah ->
            val isBookmarked = bookmarks.contains(surah.number)
            RoyalGlassCard(
                onClick = { selectedSurah = surah },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quran_surah_${surah.number}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CinemaSurfaceElevated)
                            .border(1.dp, SilverBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${surah.number}",
                            style = MaterialTheme.typography.labelLarge,
                            color = SubtleGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(surah.frenchName, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                        Text(
                            text = "${surah.ayahCount} versets • ${surah.revelationPlace}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                    }
                    Text(
                        text = surah.arabicName,
                        style = MaterialTheme.typography.titleLarge,
                        color = SubtleGold
                    )
                    IconButton(
                        onClick = { onToggleBookmark(surah.number) },
                        modifier = Modifier.testTag("quran_bookmark_${surah.number}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Favori sourate",
                            tint = if (isBookmarked) SubtleGold else SilverMuted
                        )
                    }
                }
            }
        }
    }
}
