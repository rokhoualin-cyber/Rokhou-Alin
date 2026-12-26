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
import androidx.compose.ui.focus.onFocusChanged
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
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.orbitingGoldenFocusGlow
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
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("world_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.WORLD,
                title = "WORLD • CHAÎNES OUVERTES",
                subtitle = "Chaînes TV publiques et gratuites du monde entier"
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("القنوات العالمية المفتوحة", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Surface(color = StatusEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                        Text(
                            "GRATUIT / OUVERT",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    "اختر المنطقة أو نوع القنوات لتحميل القائمة المطلوبة فقط. القنوات الخاصة تبقى في قسم الاشتراكات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }
        if (openPlaylists.isNotEmpty()) {
            item {
                var selectedPresetId by remember { mutableStateOf<String?>(null) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(openPlaylists, key = { it.id }) { preset ->
                        var chipFocused by remember { mutableStateOf(false) }
                        val isSelected = selectedPresetId == preset.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedPresetId = preset.id
                                onLoadOpenStreams(preset.m3uUrl)
                            },
                            label = { Text(preset.label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurface.copy(alpha = 0.78f),
                                labelColor = RokhouIconColors.NormalSoft,
                                selectedContainerColor = RokhouIconColors.SelectedDeep.copy(alpha = 0.28f),
                                selectedLabelColor = RokhouIconColors.Selected
                            ),
                            modifier = Modifier
                                .orbitingGoldenFocusGlow(
                                    focused = chipFocused,
                                    cornerRadius = 24.dp,
                                    strokeWidth = 2.3.dp,
                                    selected = isSelected
                                )
                                .onFocusChanged { chipFocused = it.isFocused }
                                .testTag("world_open_preset_${preset.id}")
                        )
                    }
                }
            }
        }
        if (openStreamsLoading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = SkyBlueGlow, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Text("جاري تحميل القنوات المفتوحة...", color = SilverText)
                }
            }
        } else if (!openStreamsError.isNullOrBlank()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(openStreamsError, color = StatusAlert, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (openStreams.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("اختر قائمة من الأعلى لعرض القنوات المفتوحة وتشغيلها.", color = SilverText)
                }
            }
        } else {
            item {
                Text(
                    text = "القنوات المتاحة (${openStreams.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SilverCrisp
                )
            }
            items(openStreams.take(150), key = { it.id }) { channel ->
                MediaPosterCard(
                    title = channel.title,
                    subtitle = channel.group.ifBlank { channel.categoryLabel },
                    posterUrl = channel.logoUrl,
                    isFavorite = false,
                    badgeText = "OPEN",
                    onClick = {
                        onPlayStream(
                            channel.title,
                            "${channel.group} • ${channel.categoryLabel}",
                            channel.streamUrl,
                            channel.logoUrl
                        )
                    }
                )
            }
        }
    }
}
