package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.services.DailyWorldService
import com.example.data.services.WorldNewsItem
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.rokhouFocusFrame
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import kotlinx.coroutines.delay

@Composable
fun DailyWorldScreen(
    channels: List<ChannelEntity>,
    newsItems: List<WorldNewsItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadNewsFeed: (rssUrl: String, sourceLabel: String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedPreset by remember { mutableStateOf(DailyWorldService.newsPresets.first()) }
    var customRssUrl by remember { mutableStateOf(selectedPreset.rssUrl) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val internationalNewsChannels = remember(channels) {
        channels.filter {
            it.category.contains("info", true) ||
                it.category.contains("news", true) ||
                it.category.contains("world", true) ||
                it.country.isNotBlank()
        }.take(20)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("daily_world_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.DAILY_WORLD,
                title = "DAILY WORLD • Horloges & Infos",
                subtitle = "Fuseaux horaires mondiaux, flux d'actualités RSS réels et chaînes internationales"
            )
        }

        // World Clocks
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = SkyBlueGlow)
                        Text("Horloges mondiales en direct", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("daily_world_clocks_row")
                    ) {
                        items(DailyWorldService.worldClocks, key = { it.id }) { clock ->
                            val timeStr = DailyWorldService.formatClock(clock, nowMs)
                            RoyalGlassCard(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("world_clock_${clock.id}")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${clock.flag} ${clock.name}", style = MaterialTheme.typography.labelLarge, color = SilverText)
                                    Text(timeStr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SilverCrisp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real RSS World News Reader
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Newspaper, contentDescription = null, tint = SkyBlueGlow)
                        Text("Actualités internationales (Flux RSS réels)", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DailyWorldService.newsPresets.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset.id == preset.id,
                                onClick = {
                                    selectedPreset = preset
                                    customRssUrl = preset.rssUrl
                                    onLoadNewsFeed(preset.rssUrl, preset.label)
                                },
                                label = { Text(preset.label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = RoyalSurface.copy(alpha = 0.85f),
                                    labelColor = SilverText,
                                    selectedContainerColor = RoyalBluePrimary,
                                    selectedLabelColor = SilverCrisp
                                ),
                                modifier = Modifier
                                    .rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedPreset.id == preset.id)
                                    .testTag("daily_world_preset_${preset.id}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customRssUrl,
                        onValueChange = { customRssUrl = it },
                        label = { Text("URL flux RSS / Atom (HTTP/HTTPS)") },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_world_rss_input")
                    )
                    Button(
                        onClick = { onLoadNewsFeed(customRssUrl, selectedPreset.label) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier
                            .rokhouFocusFrame(cornerRadius = 24.dp)
                            .testTag("daily_world_load_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Charger les actualités", fontWeight = FontWeight.Bold)
                    }
                    if (isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = SkyBlueGlow, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Téléchargement du flux RSS...", color = SilverText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        Text(errorMessage, color = StatusAlert, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (newsItems.isEmpty() && !isLoading) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aucun article chargé. Sélectionnez une source d'actualité ci-dessus ou saisissez une URL RSS pour afficher les dépêches en direct (aucun article n'est simulé hors ligne).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                }
            }
        } else {
            items(newsItems, key = { it.id }) { item ->
                RoyalGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_world_news_${item.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.source, style = MaterialTheme.typography.labelSmall, color = SkyBlueGlow)
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                        if (item.summary.isNotBlank()) {
                            Text(
                                item.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.publishedAt, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            if (item.link.startsWith("http", ignoreCase = true)) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.link)))
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp)
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = SilverText, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lire", color = SilverCrisp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // International TV Channels from User's Subscription
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Public, contentDescription = null, tint = SkyBlueGlow)
                Text(
                    "Chaînes internationales de votre abonnement (${internationalNewsChannels.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SilverCrisp
                )
            }
        }

        if (internationalNewsChannels.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aucune chaîne internationale trouvée dans vos abonnements actifs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                }
            }
        } else {
            items(internationalNewsChannels, key = { it.id }) { ch ->
                RoyalGlassCard(
                    onClick = { onPlayChannel(ch) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = SkyBlueGlow)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${ch.country.ifBlank { "INT" }} • ${ch.category}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                        }
                    }
                }
            }
        }
    }
}
