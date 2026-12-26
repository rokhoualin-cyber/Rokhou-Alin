package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import coil.compose.AsyncImage
import com.example.data.services.FreeChannelCategory
import com.example.data.services.FreeChannelContinent
import com.example.data.services.FreeTvSourcePreset
import com.example.data.services.FreeWorldChannel
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold

@Composable
fun FreeChannelsScreen(
    presets: List<FreeTvSourcePreset>,
    channels: List<FreeWorldChannel>,
    favoriteIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadPreset: (FreeTvSourcePreset) -> Unit,
    onToggleFavorite: (FreeWorldChannel) -> Unit,
    onPlayChannel: (FreeWorldChannel, List<FreeWorldChannel>) -> Unit
) {
    var selectedPreset by remember(presets) { mutableStateOf(presets.firstOrNull()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FreeChannelCategory.ALL) }
    var selectedContinent by remember { mutableStateOf(FreeChannelContinent.ALL) }
    var showFavoritesOnly by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (channels.isEmpty()) {
            presets.firstOrNull()?.let(onLoadPreset)
        }
    }

    val filtered = remember(channels, searchQuery, selectedCategory, selectedContinent, showFavoritesOnly, favoriteIds) {
        val q = searchQuery.trim()
        channels.filter { ch ->
            val matchFav = !showFavoritesOnly || favoriteIds.contains(ch.id)
            val matchCat = selectedCategory == FreeChannelCategory.ALL || ch.category == selectedCategory
            val matchCont = selectedContinent == FreeChannelContinent.ALL || ch.continent == selectedContinent
            val matchQuery = q.isBlank() ||
                ch.name.contains(q, ignoreCase = true) ||
                ch.country.contains(q, ignoreCase = true) ||
                ch.language.contains(q, ignoreCase = true) ||
                ch.rawGroup.contains(q, ignoreCase = true)
            matchFav && matchCat && matchCont && matchQuery
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("free_channels_screen"),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(color = StatusEmerald.copy(alpha = 0.22f), shape = CircleShape) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = StatusEmerald,
                                    modifier = Modifier.padding(10.dp).size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "القنوات العالمية المجانية",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SilverCrisp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "قنوات بث مفتوح وقانوني مصنفة حسب الدولة والقارة واللغة والتصنيف",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        }
                    }
                }
            }

            // Source Preset Selector + Refresh
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("مصادر البث المفتوح", style = MaterialTheme.typography.labelLarge, color = SubtleGold)
                        Button(
                            onClick = { selectedPreset?.let(onLoadPreset) },
                            enabled = !isLoading && selectedPreset != null,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("free_channels_refresh_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "تحديث", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحديث", fontWeight = FontWeight.Bold)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets, key = { it.id }) { preset ->
                            val isSelected = selectedPreset?.id == preset.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedPreset = preset
                                    selectedContinent = FreeChannelContinent.ALL
                                    selectedCategory = FreeChannelCategory.ALL
                                    onLoadPreset(preset)
                                },
                                label = { Text(preset.labelAr) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = RoyalSurfaceElevated,
                                    labelColor = SilverText,
                                    selectedContainerColor = RoyalBluePrimary,
                                    selectedLabelColor = SilverCrisp
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = SilverBorder,
                                    selectedBorderColor = SkyBlueGlow
                                ),
                                modifier = Modifier
                                    .rokhouFocusFrame(cornerRadius = 24.dp, selected = isSelected)
                                    .testTag("free_preset_${preset.id}")
                            )
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ابحث باسم القناة أو الدولة أو اللغة...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("free_channels_search_input")
                )
            }

            // Category + Favorites filters
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showFavoritesOnly,
                        onClick = { showFavoritesOnly = !showFavoritesOnly },
                        leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("المفضلة") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = SubtleGold.copy(alpha = 0.25f),
                            selectedLabelColor = SubtleGold
                        ),
                        modifier = Modifier
                            .rokhouFocusFrame(cornerRadius = 24.dp, selected = showFavoritesOnly)
                            .testTag("free_filter_favorites")
                    )
                    FreeChannelCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelAr) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurfaceElevated,
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            ),
                            modifier = Modifier
                                .rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedCategory == cat)
                                .testTag("free_cat_${cat.name}")
                        )
                    }
                }
            }

            // Continent filters
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FreeChannelContinent.entries.forEach { cont ->
                        FilterChip(
                            selected = selectedContinent == cont,
                            onClick = { selectedContinent = cont },
                            label = { Text(cont.labelAr, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(50),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedContinent == cont,
                                borderColor = SilverBorder,
                                selectedBorderColor = SubtleGold
                            ),
                            modifier = Modifier
                                .rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedContinent == cont)
                                .testTag("free_cont_${cont.name}")
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = SkyBlueGlow)
                            Text("جاري تحميل قائمة القنوات المفتوحة...", color = SilverText)
                        }
                    }
                }
            } else if (!errorMessage.isNullOrBlank()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("تعذر جلب المصدر حالياً", color = StatusAlert, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(errorMessage, color = SilverText, style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = { selectedPreset?.let(onLoadPreset) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                            ) {
                                Text("إعادة المحاولة")
                            }
                        }
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "لا توجد قنوات مطابقة للفلتر الحالي. جرّب اختيار تصنيف أو مصدر آخر.",
                            color = SilverText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "${filtered.size} قناة مجانية متاحة",
                        color = SilverMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                items(filtered, key = { it.id }) { ch ->
                    val isFav = favoriteIds.contains(ch.id)
                    var isFocused by remember { mutableStateOf(false) }
                    RoyalGlassCard(
                        highlightAccent = isFocused,
                        onClick = { onPlayChannel(ch, filtered) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("free_channel_${ch.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RoyalSurfaceElevated)
                                    .border(1.dp, SilverBorder, RoundedCornerShape(12.dp)),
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
                                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = SkyBlueGlow)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ch.name,
                                    color = SilverCrisp,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(ch.category.labelAr, ch.country, ch.language, ch.continent.labelAr)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    color = SilverMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ch.currentProgram.isNotBlank()) {
                                    Text(
                                        text = "الآن: ${ch.currentProgram}",
                                        color = SubtleGold,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleFavorite(ch) },
                                modifier = Modifier.testTag("free_fav_${ch.id}")
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "مفضلة",
                                    tint = if (isFav) SubtleGold else SilverMuted
                                )
                            }
                            Surface(color = StatusEmerald.copy(alpha = 0.2f), shape = CircleShape) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "تشغيل",
                                    tint = StatusEmerald,
                                    modifier = Modifier.padding(8.dp).size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
