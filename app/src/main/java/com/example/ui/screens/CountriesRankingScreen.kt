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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.sp
import com.example.data.local.ChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SubtleGold
import java.util.Locale

enum class CountryFilterScope(val label: String) {
    ALL("Tous"),
    LIVE("Chaînes Live"),
    MOVIES("Films VOD"),
    SERIES("Séries")
}

data class CountryInfo(
    val code: String,
    val name: String,
    val flag: String
)

data class CountryRankingEntry(
    val info: CountryInfo,
    val channels: List<ChannelEntity>,
    val movies: List<VodEntity>,
    val series: List<SeriesEntity>
) {
    val totalCount: Int get() = channels.size + movies.size + series.size
    fun countFor(scope: CountryFilterScope): Int = when (scope) {
        CountryFilterScope.ALL -> totalCount
        CountryFilterScope.LIVE -> channels.size
        CountryFilterScope.MOVIES -> movies.size
        CountryFilterScope.SERIES -> series.size
    }
}

object CountryRankingHelper {
    private val knownCountries = listOf(
        CountryInfo("FR", "France", "\uD83C\uDDEB\uD83C\uDDF7") to listOf("FR", "FRANCE", "FRENCH", "FRANÇAIS"),
        CountryInfo("MA", "Maroc", "\uD83C\uDDF2\uD83C\uDDE6") to listOf("MA", "MAROC", "MOROCCO"),
        CountryInfo("DZ", "Algérie", "\uD83C\uDDE9\uD83C\uDDFF") to listOf("DZ", "ALGERIE", "ALGÉRIE", "ALGERIA"),
        CountryInfo("TN", "Tunisie", "\uD83C\uDDF9\uD83C\uDDF3") to listOf("TN", "TUNISIE", "TUNISIA"),
        CountryInfo("BE", "Belgique", "\uD83C\uDDE7\uD83C\uDDEA") to listOf("BE", "BELGIQUE", "BELGIUM"),
        CountryInfo("CH", "Suisse", "\uD83C\uDDE8\uD83C\uDDED") to listOf("CH", "SUISSE", "SWITZERLAND"),
        CountryInfo("CA", "Canada", "\uD83C\uDDE8\uD83C\uDDE6") to listOf("CA", "CANADA", "QUEBEC", "QUÉBEC"),
        CountryInfo("ES", "Espagne", "\uD83C\uDDEA\uD83C\uDDF8") to listOf("ES", "ESPAGNE", "SPAIN", "SPANISH"),
        CountryInfo("IT", "Italie", "\uD83C\uDDEE\uD83C\uDDF9") to listOf("IT", "ITALIE", "ITALY", "ITALIAN"),
        CountryInfo("DE", "Allemagne", "\uD83C\uDDE9\uD83C\uDDEA") to listOf("DE", "ALLEMAGNE", "GERMANY", "GERMAN"),
        CountryInfo("GB", "Royaume-Uni", "\uD83C\uDDEC\uD83C\uDDE7") to listOf("UK", "GB", "ENGLAND", "BRITISH", "ROYAUME"),
        CountryInfo("US", "États-Unis", "\uD83C\uDDFA\uD83C\uDDF8") to listOf("US", "USA", "UNITED STATES", "AMERICA"),
        CountryInfo("SA", "Arabie Saoudite", "\uD83C\uDDF8\uD83C\uDDE6") to listOf("SA", "KSA", "SAUDI", "ARABIE"),
        CountryInfo("AE", "Émirats Arabes Unis", "\uD83C\uDDE6\uD83C\uDDEA") to listOf("AE", "UAE", "DUBAI", "EMIRATES"),
        CountryInfo("EG", "Égypte", "\uD83C\uDDEA\uD83C\uDDEC") to listOf("EG", "EGYPTE", "ÉGYPTE", "EGYPT"),
        CountryInfo("TR", "Turquie", "\uD83C\uDDF9\uD83C\uDDF7") to listOf("TR", "TURQUIE", "TURKEY", "TURKISH"),
        CountryInfo("PT", "Portugal", "\uD83C\uDDF5\uD83C\uDDF9") to listOf("PT", "PORTUGAL", "PORTUGUESE"),
        CountryInfo("NL", "Pays-Bas", "\uD83C\uDDF3\uD83C\uDDF1") to listOf("NL", "NETHERLANDS", "HOLLAND"),
        CountryInfo("BR", "Brésil", "\uD83C\uDDE7\uD83C\uDDF7") to listOf("BR", "BRESIL", "BRAZIL"),
        CountryInfo("AR", "Monde Arabe", "\uD83C\uDDF6\uD83C\uDDE6") to listOf("AR", "ARAB", "ARABE", "MBC", "BEIN", "OSN")
    )

    private val fallbackIntl = CountryInfo("INTL", "International", "\uD83C\uDF0D")

    fun detectCountry(vararg hints: String): CountryInfo {
        val combined = hints.filter { it.isNotBlank() }.joinToString(" ").uppercase(Locale.ROOT)
        if (combined.isBlank()) return fallbackIntl

        // Tokenize prefixes like "FR | TF1", "[MA]", "(ES)", "BE:"
        val tokens = combined.split('|', ':', '/', '-', '[', ']', '(', ')', ',', ' ')
            .map { it.trim() }
            .filter { it.isNotBlank() }

        for ((info, keywords) in knownCountries) {
            if (tokens.any { tok -> keywords.contains(tok) }) {
                return info
            }
        }
        for ((info, keywords) in knownCountries) {
            if (keywords.any { kw -> kw.length > 2 && combined.contains(kw) }) {
                return info
            }
        }
        return fallbackIntl
    }

    fun buildRanking(
        channels: List<ChannelEntity>,
        movies: List<VodEntity>,
        series: List<SeriesEntity>
    ): List<CountryRankingEntry> {
        val groupedChannels = channels.groupBy { detectCountry(it.country, it.category, it.bouquet, it.name) }
        val groupedMovies = movies.groupBy { detectCountry(it.title, it.genre) }
        val groupedSeries = series.groupBy { detectCountry(it.title, it.genre) }

        val allKeys = (groupedChannels.keys + groupedMovies.keys + groupedSeries.keys).distinctBy { it.code }
        return allKeys.map { info ->
            CountryRankingEntry(
                info = info,
                channels = groupedChannels[info].orEmpty(),
                movies = groupedMovies[info].orEmpty(),
                series = groupedSeries[info].orEmpty()
            )
        }.sortedWith(compareByDescending<CountryRankingEntry> { it.totalCount }.thenBy { it.info.name })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountriesRankingScreen(
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit
) {
    var scopeFilter by remember { mutableStateOf(CountryFilterScope.ALL) }
    var selectedCountry by remember { mutableStateOf<CountryRankingEntry?>(null) }

    val rankedCountries = remember(channels, movies, series, scopeFilter) {
        CountryRankingHelper.buildRanking(channels, movies, series)
            .filter { it.countFor(scopeFilter) > 0 }
            .sortedByDescending { it.countFor(scopeFilter) }
    }
    val maxCount = remember(rankedCountries, scopeFilter) {
        (rankedCountries.firstOrNull()?.countFor(scopeFilter) ?: 1).coerceAtLeast(1)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("countries_ranking_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.COUNTRIES,
                title = "Drapeaux & Classement par Pays",
                subtitle = "Chaînes Live, Films et Séries classés automatiquement par pays"
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CountryFilterScope.entries.forEach { scope ->
                    FilterChip(
                        selected = scopeFilter == scope,
                        onClick = { scopeFilter = scope },
                        label = { Text(scope.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = scopeFilter == scope,
                            borderColor = SilverBorder,
                            selectedBorderColor = SkyBlueGlow
                        ),
                        modifier = Modifier
                            .rokhouFocusFrame(cornerRadius = 24.dp, selected = scopeFilter == scope)
                            .testTag("country_filter_${scope.name}")
                    )
                }
            }
        }

        if (rankedCountries.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aucun média actif à classer par pays. Synchronisez un abonnement Xtream, M3U ou Stalker pour afficher le classement mondial.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                }
            }
        } else {
            itemsIndexed(rankedCountries, key = { _, e -> e.info.code }) { idx, entry ->
                val activeCount = entry.countFor(scopeFilter)
                val ratio = activeCount.toFloat() / maxCount.toFloat()
                RoyalGlassCard(
                    highlightAccent = idx < 3,
                    onClick = { selectedCountry = entry },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_rank_card_${entry.info.code}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) SubtleGold else RoyalSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (idx == 0) RoyalBlueDeep else SilverCrisp
                                )
                            }
                            Text(
                                text = entry.info.flag,
                                fontSize = 26.sp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.info.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SilverCrisp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.channels.size} chaînes • ${entry.movies.size} films • ${entry.series.size} séries",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverMuted
                                )
                            }
                            Surface(
                                color = RoyalSurfaceElevated,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.border(1.dp, SilverBorder, RoundedCornerShape(50))
                            ) {
                                Text(
                                    text = "$activeCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (idx < 3) SubtleGold else SilverCrisp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0.05f, 1f) },
                            color = if (idx < 3) SkyBlueGlow else SilverText,
                            trackColor = RoyalCanvas,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }
    }

    selectedCountry?.let { country ->
        ModalBottomSheet(
            onDismissRequest = { selectedCountry = null },
            containerColor = RoyalCanvas,
            contentColor = SilverCrisp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Text(
                        text = "${country.info.flag} ${country.info.name} — Contenus",
                        style = MaterialTheme.typography.titleLarge,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (country.channels.isNotEmpty() && (scopeFilter == CountryFilterScope.ALL || scopeFilter == CountryFilterScope.LIVE)) {
                    item {
                        Text("Chaînes Live (${country.channels.size})", style = MaterialTheme.typography.labelLarge, color = SilverText)
                    }
                    items(country.channels.take(30), key = { "c_${it.id}" }) { ch ->
                        CountryMediaRow(
                            icon = Icons.Default.LiveTv,
                            title = ch.name,
                            subtitle = ch.category,
                            onClick = {
                                selectedCountry = null
                                onPlayChannel(ch)
                            }
                        )
                    }
                }

                if (country.movies.isNotEmpty() && (scopeFilter == CountryFilterScope.ALL || scopeFilter == CountryFilterScope.MOVIES)) {
                    item {
                        Text("Films VOD (${country.movies.size})", style = MaterialTheme.typography.labelLarge, color = SilverText)
                    }
                    items(country.movies.take(30), key = { "m_${it.id}" }) { m ->
                        CountryMediaRow(
                            icon = Icons.Default.Movie,
                            title = m.title,
                            subtitle = m.genre,
                            onClick = {
                                selectedCountry = null
                                onPlayMovie(m)
                            }
                        )
                    }
                }

                if (country.series.isNotEmpty() && (scopeFilter == CountryFilterScope.ALL || scopeFilter == CountryFilterScope.SERIES)) {
                    item {
                        Text("Séries (${country.series.size})", style = MaterialTheme.typography.labelLarge, color = SilverText)
                    }
                    items(country.series.take(30), key = { "s_${it.id}" }) { s ->
                        CountryMediaRow(
                            icon = Icons.Default.Tv,
                            title = s.title,
                            subtitle = s.genre,
                            onClick = {
                                selectedCountry = null
                                onOpenSeries(s)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryMediaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        color = if (isFocused) RoyalSurfaceElevated else RoyalSurfaceElevated.copy(alpha = 0.86f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .border(
                if (isFocused) 1.5.dp else 1.dp,
                if (isFocused) SubtleGold else SilverBorder,
                RoundedCornerShape(18.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = SkyBlueGlow)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = SilverCrisp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SilverMuted, maxLines = 1)
                }
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "Lire", tint = SubtleGold)
        }
    }
}
