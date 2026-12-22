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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.StremioAddonEntity
import com.example.data.services.OpenPublicPlaylistPreset
import com.example.data.services.OpenWorldStream
import com.example.data.services.StreamingPlatformEntry
import com.example.data.services.StremioCatalogRef
import com.example.data.services.StremioMetaItem
import com.example.data.services.StremioStreamOption
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldScreen(
    addons: List<StremioAddonEntity>,
    catalogItems: List<StremioMetaItem>,
    streams: List<StremioStreamOption>,
    isLoading: Boolean,
    errorMessage: String?,
    platforms: List<StreamingPlatformEntry>,
    onConnectAddon: (String) -> Unit,
    onDeleteAddon: (String) -> Unit,
    onBrowseCatalog: (baseUrl: String, type: String, catalogId: String) -> Unit,
    onLoadStreams: (baseUrl: String, type: String, itemId: String) -> Unit,
    onClearStreams: () -> Unit,
    onPlayStream: (title: String, subtitle: String, streamUrl: String, posterUrl: String) -> Unit,
    onLaunchPlatform: (StreamingPlatformEntry) -> Unit,
    openPlaylists: List<OpenPublicPlaylistPreset> = emptyList(),
    openStreams: List<OpenWorldStream> = emptyList(),
    openStreamsLoading: Boolean = false,
    openStreamsError: String? = null,
    onLoadOpenStreams: (String) -> Unit = {}
) {
    var manifestInput by remember { mutableStateOf("") }
    var selectedAddonBaseUrl by remember { mutableStateOf("") }
    var activeItemTitle by remember { mutableStateOf("") }
    var activeItemPoster by remember { mutableStateOf("") }
    var showStreamsSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("world_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.WORLD,
                title = "WORLD • Stremio & Plateformes",
                subtitle = "Extensions manifest.json et lanceur d'applications streaming compatibles"
            )
        }

        // Add Stremio Addon Card
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Extension, contentDescription = null, tint = SkyBlueGlow)
                        Text(
                            "Connecter un Addon Stremio",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp
                        )
                    }
                    Text(
                        "Saisissez l'URL complète d'un manifeste Stremio (ex: https://.../manifest.json ou stremio://...).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                    OutlinedTextField(
                        value = manifestInput,
                        onValueChange = { manifestInput = it },
                        label = { Text("URL du manifeste Stremio") },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("world_stremio_url_input")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onConnectAddon(manifestInput) },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalBluePrimary,
                                contentColor = SilverCrisp
                            ),
                            modifier = Modifier.testTag("world_connect_addon_button")
                        ) {
                            Icon(Icons.Default.AddLink, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Connecter l'extension", fontWeight = FontWeight.Bold)
                        }
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = SkyBlueGlow,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = RoyalBluePrimary.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StatusAlert, RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = errorMessage,
                                color = SilverCrisp,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Connected Stremio Addons
        item {
            Text(
                text = "Extensions Stremio configurées (${addons.size})",
                style = MaterialTheme.typography.titleLarge,
                color = SilverCrisp
            )
        }

        if (addons.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aucune extension Stremio enregistrée. Connectez un manifeste public ou personnel pour explorer ses catalogues et flux.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                }
            }
        } else {
            items(addons, key = { it.addonId }) { addon ->
                val catalogs = remember(addon.catalogsJson) { parseCatalogs(addon.catalogsJson) }
                RoyalGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stremio_addon_card_${addon.addonId}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${addon.name} (v${addon.version})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SilverCrisp
                                )
                                if (addon.description.isNotBlank()) {
                                    Text(
                                        text = addon.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteAddon(addon.addonId) },
                                modifier = Modifier.testTag("delete_addon_${addon.addonId}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = StatusAlert)
                            }
                        }

                        if (catalogs.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                catalogs.forEach { cat ->
                                    FilterChip(
                                        selected = selectedAddonBaseUrl == addon.baseUrl,
                                        onClick = {
                                            selectedAddonBaseUrl = addon.baseUrl
                                            onBrowseCatalog(addon.baseUrl, cat.type, cat.id)
                                        },
                                        label = { Text("${cat.name} (${cat.type})") },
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
                }
            }
        }

        // Browsed Stremio Catalog Items
        if (catalogItems.isNotEmpty()) {
            item {
                Text(
                    text = "Catalogue Stremio (${catalogItems.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = SilverCrisp
                )
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(catalogItems, key = { "${it.type}_${it.id}" }) { meta ->
                        MediaPosterCard(
                            title = meta.name,
                            subtitle = meta.releaseInfo.ifBlank { meta.type },
                            posterUrl = meta.posterUrl,
                            isFavorite = false,
                            badgeText = meta.type.uppercase(),
                            onClick = {
                                if (selectedAddonBaseUrl.isNotBlank()) {
                                    activeItemTitle = meta.name
                                    activeItemPoster = meta.posterUrl
                                    showStreamsSheet = true
                                    onLoadStreams(selectedAddonBaseUrl, meta.type, meta.id)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Open Free Public Streams (iptv-org)
        if (openPlaylists.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Chaînes Publiques & Ouvertes",
                            style = MaterialTheme.typography.titleLarge,
                            color = SilverCrisp
                        )
                        Surface(color = StatusEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                            Text(
                                text = "GRATUIT / OUVERT",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "Annuaires publics légaux (iptv-org). Les chaînes privées de votre offre restent dans vos Abonnements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(openPlaylists, key = { it.id }) { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { onLoadOpenStreams(preset.m3uUrl) },
                            label = { Text(preset.label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.85f),
                                labelColor = SilverCrisp
                            ),
                            modifier = Modifier.testTag("world_open_preset_${preset.id}")
                        )
                    }
                }
            }
            if (openStreamsLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = SkyBlueGlow, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Text("Chargement des flux publics ouverts...", color = SilverText)
                    }
                }
            } else if (!openStreamsError.isNullOrBlank()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(openStreamsError, color = StatusAlert, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (openStreams.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(openStreams.take(40), key = { it.id }) { st ->
                            MediaPosterCard(
                                title = st.title,
                                subtitle = st.group,
                                posterUrl = st.logoUrl,
                                isFavorite = false,
                                badgeText = "OUVERT",
                                onClick = {
                                    onPlayStream(st.title, "${st.group} • ${st.categoryLabel}", st.streamUrl, st.logoUrl)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Compatible Streaming Platforms Inspector
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Plateformes & lecteurs compatibles installés",
                style = MaterialTheme.typography.titleLarge,
                color = SilverCrisp
            )
        }

        items(platforms, key = { it.id }) { platform ->
            RoyalGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("world_platform_${platform.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(RoyalSurfaceElevated)
                            .border(1.dp, SilverBorder, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null, tint = SilverText)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(platform.name, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Surface(
                                color = if (platform.isInstalled) StatusEmerald else RoyalSurfaceElevated,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (platform.isInstalled) "Installée" else platform.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (platform.isInstalled) RoyalCanvas else SilverText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = platform.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                    }
                    Button(
                        onClick = { onLaunchPlatform(platform) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (platform.isInstalled) RoyalBluePrimary else RoyalSurfaceElevated,
                            contentColor = SilverCrisp
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (platform.isInstalled) "Ouvrir" else "Site")
                    }
                }
            }
        }
    }

    if (showStreamsSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showStreamsSheet = false
                onClearStreams()
            },
            containerColor = RoyalCanvas,
            contentColor = SilverCrisp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sources disponibles • $activeItemTitle",
                    style = MaterialTheme.typography.titleLarge,
                    color = SilverCrisp
                )
                if (isLoading) {
                    CircularProgressIndicator(color = SkyBlueGlow)
                } else if (streams.isEmpty()) {
                    Text(
                        text = errorMessage ?: "Aucun flux direct retourné par l'addon pour ce titre.",
                        color = SilverText
                    )
                } else {
                    streams.take(10).forEach { st ->
                        RoyalGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (st.url.startsWith("http", ignoreCase = true)) {
                                    showStreamsSheet = false
                                    onPlayStream(activeItemTitle, st.title, st.url, activeItemPoster)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.title, style = MaterialTheme.typography.titleSmall, color = SilverCrisp)
                                    Text(
                                        text = when {
                                            st.url.startsWith("http", ignoreCase = true) -> "Flux HTTP/HTTPS prêt pour Media3"
                                            st.infoHash.isNotBlank() -> "Flux P2P infoHash (${st.infoHash.take(10)}…) — ouvrez Stremio"
                                            else -> "URL non compatible"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText
                                    )
                                }
                                if (st.url.startsWith("http", ignoreCase = true)) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Lire", tint = SkyBlueGlow)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun parseCatalogs(catalogsJson: String): List<StremioCatalogRef> {
    return try {
        val arr = JSONArray(catalogsJson)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    StremioCatalogRef(
                        type = o.optString("type"),
                        id = o.optString("id"),
                        name = o.optString("name")
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
