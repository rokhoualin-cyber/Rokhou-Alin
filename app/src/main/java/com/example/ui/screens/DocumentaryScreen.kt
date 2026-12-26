package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.i18n.LocalStrings
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SubtleGold

enum class DocumentaryCategory(val label: String, val keywords: List<String>) {
    ALL("Tout", emptyList()),
    NATURE("Nature & Animaux", listOf("nature", "animal", "wild", "ushuaia", "planete", "planète", "nat geo", "national geographic")),
    HISTORY("Histoire & Civilisations", listOf("histoire", "history", "civilisation", "guerre", "war", "patrimoine", "archive")),
    SCIENCE("Sciences & Tech", listOf("science", "tech", "discovery", "decouverte", "découverte", "savoir", "arte")),
    SPACE("Espace & Univers", listOf("espace", "space", "cosmos", "nasa", "univers", "astronomie")),
    CULTURE("Géographie & Cultures", listOf("voyage", "monde", "world", "culture", "geograph", "géo", "societe", "société")),
    SPORT_DOC("Sport Docs", listOf("sport", "football", "foot", "boxe", "formule", "f1", "olymp"))
}

private val GENERAL_DOC_KEYWORDS = listOf(
    "docu", "documentaire", "documentary", "nat geo", "national geographic", "discovery",
    "planete", "planète", "histoire", "history", "science", "arte", "ushuaia",
    "rmc decouverte", "rmc découverte", "voyage", "animal", "wild", "cosmos",
    "investigation", "enquete", "enquête", "reportage", "bio", "biography", "الوثائقية", "وثائقي"
)

private sealed interface DocumentaryInspectTarget {
    data class ChannelTarget(val ch: ChannelEntity) : DocumentaryInspectTarget
    data class MovieTarget(val movie: VodEntity) : DocumentaryInspectTarget
    data class SeriesTarget(val series: SeriesEntity) : DocumentaryInspectTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentaryScreen(
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    favorites: List<FavoriteEntity> = emptyList(),
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onToggleFavorite: (type: String, id: String, subId: Long, title: String, sub: String, poster: String, url: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onOpenSubscriptions: () -> Unit = {},
    onOpenWorldDocs: () -> Unit = {}
) {
    val strings = LocalStrings.current
    var search by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf(DocumentaryCategory.ALL) }
    var inspectTarget by remember { mutableStateOf<DocumentaryInspectTarget?>(null) }

    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }

    val docChannels = remember(channels, activeCategory, search) {
        channels.filter { ch ->
            val blob = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
            val matchesDoc = GENERAL_DOC_KEYWORDS.any { blob.contains(it) }
            val matchesSubCat = activeCategory == DocumentaryCategory.ALL ||
                activeCategory.keywords.any { blob.contains(it) }
            val matchesQuery = search.isBlank() || blob.contains(search.trim().lowercase())
            matchesDoc && matchesSubCat && matchesQuery
        }
    }

    val docMovies = remember(movies, activeCategory, search) {
        movies.filter { m ->
            val blob = "${m.title} ${m.genre} ${m.description}".lowercase()
            val matchesDoc = GENERAL_DOC_KEYWORDS.any { blob.contains(it) }
            val matchesSubCat = activeCategory == DocumentaryCategory.ALL ||
                activeCategory.keywords.any { blob.contains(it) }
            val matchesQuery = search.isBlank() || blob.contains(search.trim().lowercase())
            matchesDoc && matchesSubCat && matchesQuery
        }
    }

    val docSeries = remember(series, activeCategory, search) {
        series.filter { s ->
            val blob = "${s.title} ${s.genre} ${s.summary}".lowercase()
            val matchesDoc = GENERAL_DOC_KEYWORDS.any { blob.contains(it) }
            val matchesSubCat = activeCategory == DocumentaryCategory.ALL ||
                activeCategory.keywords.any { blob.contains(it) }
            val matchesQuery = search.isBlank() || blob.contains(search.trim().lowercase())
            matchesDoc && matchesSubCat && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("documentary_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.DOCUMENTARY,
                title = strings.menuDocumentary,
                subtitle = "${docChannels.size} TV • ${docMovies.size} films • ${docSeries.size} séries documentaires"
            )
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Rechercher un documentaire, nature, histoire, espace...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                shape = RoundedCornerShape(50),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("documentary_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DocumentaryCategory.entries) { cat ->
                    var isFocused by remember { mutableStateOf(false) }
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(cat.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurface.copy(alpha = 0.85f),
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeCategory == cat,
                            borderColor = if (isFocused) SubtleGold else SilverBorder,
                            selectedBorderColor = SubtleGold
                        ),
                        modifier = Modifier
                            .onFocusChanged { isFocused = it.isFocused }
                            .orbitingGoldenFocusGlow(focused = isFocused, selected = activeCategory == cat, cornerRadius = 24.dp, strokeWidth = 2.dp)
                            .testTag("doc_cat_${cat.name}")
                    )
                }
            }
        }

        if (docChannels.isEmpty() && docMovies.isEmpty() && docSeries.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Aucun documentaire détecté dans vos abonnements actifs",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Dès que vos sources Xtream, M3U/M3U8 ou Stalker contiennent des chaînes (Nat Geo, Discovery, Arte, Planète, Histoire…) ou films/séries documentaires, ils apparaissent automatiquement ici.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenWorldDocs,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp)
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chaînes ouvertes (World)")
                            }
                            OutlinedButton(
                                onClick = onOpenSubscriptions,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, SilverBorder),
                                modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp)
                            ) {
                                Text("Abonnements", color = SilverCrisp)
                            }
                        }
                    }
                }
            }
        }

        if (docChannels.isNotEmpty()) {
            item {
                SectionHeader("Chaînes Documentaires (${docChannels.size})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(docChannels, key = { it.id }) { ch ->
                        MediaPosterCard(
                            title = ch.name,
                            subtitle = ch.currentProgram.ifBlank { ch.category },
                            posterUrl = ch.logoUrl,
                            isFavorite = favKeys.contains("LIVE:${ch.id}"),
                            badgeText = "DOC TV",
                            onClick = { inspectTarget = DocumentaryInspectTarget.ChannelTarget(ch) },
                            onToggleFavorite = {
                                onToggleFavorite("LIVE", ch.id, ch.subscriptionId, ch.name, ch.category, ch.logoUrl, ch.streamUrl)
                            }
                        )
                    }
                }
            }
        }

        if (docMovies.isNotEmpty()) {
            item {
                SectionHeader("Films & Grands Reportages (${docMovies.size})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(docMovies, key = { it.id }) { m ->
                        MediaPosterCard(
                            title = m.title,
                            subtitle = m.genre.ifBlank { m.year },
                            posterUrl = m.posterUrl,
                            isFavorite = favKeys.contains("VOD:${m.id}"),
                            badgeText = "FILM DOC",
                            onClick = { inspectTarget = DocumentaryInspectTarget.MovieTarget(m) },
                            onToggleFavorite = {
                                onToggleFavorite("VOD", m.id, m.subscriptionId, m.title, m.genre, m.posterUrl, m.streamUrl)
                            }
                        )
                    }
                }
            }
        }

        if (docSeries.isNotEmpty()) {
            item {
                SectionHeader("Séries Documentaires (${docSeries.size})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(docSeries, key = { it.id }) { s ->
                        MediaPosterCard(
                            title = s.title,
                            subtitle = s.genre.ifBlank { s.year },
                            posterUrl = s.posterUrl,
                            isFavorite = favKeys.contains("SERIES:${s.id}"),
                            badgeText = "SÉRIE DOC",
                            onClick = { inspectTarget = DocumentaryInspectTarget.SeriesTarget(s) },
                            onToggleFavorite = {
                                onToggleFavorite("SERIES", s.id, s.subscriptionId, s.title, s.genre, s.posterUrl, "")
                            }
                        )
                    }
                }
            }
        }
    }

    inspectTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { inspectTarget = null },
            containerColor = RoyalCanvas,
            contentColor = SilverCrisp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (target) {
                    is DocumentaryInspectTarget.ChannelTarget -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = SkyBlueGlow)
                            Text(target.ch.name, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        }
                        Text(target.ch.category, style = MaterialTheme.typography.bodyMedium, color = SubtleGold)
                        if (target.ch.currentProgram.isNotBlank()) {
                            Text("En cours : ${target.ch.currentProgram}", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Button(
                            onClick = {
                                inspectTarget = null
                                onPlayChannel(target.ch)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.playNow, fontWeight = FontWeight.Bold)
                        }
                    }

                    is DocumentaryInspectTarget.MovieTarget -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = SkyBlueGlow)
                            Text(target.movie.title, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        }
                        Text("${target.movie.genre} ${target.movie.year}".trim(), style = MaterialTheme.typography.bodyMedium, color = SubtleGold)
                        if (target.movie.description.isNotBlank()) {
                            Text(target.movie.description, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Button(
                            onClick = {
                                inspectTarget = null
                                onPlayMovie(target.movie)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.playNow, fontWeight = FontWeight.Bold)
                        }
                    }

                    is DocumentaryInspectTarget.SeriesTarget -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Tv, contentDescription = null, tint = SkyBlueGlow)
                            Text(target.series.title, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        }
                        Text("${target.series.genre} ${target.series.year}".trim(), style = MaterialTheme.typography.bodyMedium, color = SubtleGold)
                        if (target.series.summary.isNotBlank()) {
                            Text(target.series.summary, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }
                        Button(
                            onClick = {
                                inspectTarget = null
                                onOpenSeries(target.series)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Voir saisons & épisodes", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
