package com.example.ui.screens

import android.view.ViewGroup
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.ai.AiLoadState
import com.example.ai.AiMediaTranslation
import com.example.ai.SmartPreferenceEngine
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.i18n.LocalStrings
import com.example.player.Media3Diagnostics
import com.example.player.PLAYER_FALLBACK_USER_AGENTS
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.SpectralLivePulseDot
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold
import com.example.ui.theme.SubtleGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val BOUQUET_ALL_KEY = "ALL"

fun countryFlagAndLabel(rawCodeOrName: String): String {
    val clean = rawCodeOrName.trim().uppercase(Locale.ROOT)
    return when (clean) {
        "FR", "FRANCE" -> "\uD83C\uDDEB\uD83C\uDDF7 France"
        "MA", "MAROC", "MOROCCO" -> "\uD83C\uDDF2\uD83C\uDDE6 Maroc"
        "DZ", "ALGERIE", "ALGÉRIE", "ALGERIA" -> "\uD83C\uDDE9\uD83C\uDDFF Algérie"
        "TN", "TUNISIE", "TUNISIA" -> "\uD83C\uDDF9\uD83C\uDDF3 Tunisie"
        "AR", "ARAB", "SA", "KSA" -> "\uD83C\uDDF8\uD83C\uDDE6 Arabe"
        "EG", "EGYPT" -> "\uD83C\uDDEA\uD83C\uDDEC Égypte"
        "BE", "BELGIQUE", "BELGIUM" -> "\uD83C\uDDE7\uD83C\uDDEA Belgique"
        "CH", "SUISSE", "SWITZERLAND" -> "\uD83C\uDDE8\uD83C\uDDED Suisse"
        "CA", "CANADA" -> "\uD83C\uDDE8\uD83C\uDDE6 Canada"
        "UK", "GB", "ENGLAND" -> "\uD83C\uDDEC\uD83C\uDDE7 UK"
        "US", "USA" -> "\uD83C\uDDFA\uD83C\uDDF8 USA"
        "ES", "SPAIN", "ESPAGNE" -> "\uD83C\uDDEA\uD83C\uDDF8 Espagne"
        "IT", "ITALY", "ITALIE" -> "\uD83C\uDDEE\uD83C\uDDF9 Italie"
        "DE", "GERMANY", "ALLEMAGNE" -> "\uD83C\uDDE9\uD83C\uDDEA Allemagne"
        "PT", "PORTUGAL" -> "\uD83C\uDDF5\uD83C\uDDF9 Portugal"
        "TR", "TURKEY", "TURQUIE" -> "\uD83C\uDDF9\uD83C\uDDF7 Turquie"
        "NL", "NETHERLANDS" -> "\uD83C\uDDF3\uD83C\uDDF1 Pays-Bas"
        "AE", "UAE" -> "\uD83C\uDDE6\uD83C\uDDEA EAU"
        else -> "\uD83C\uDF0D ${rawCodeOrName.ifBlank { "International" }}"
    }
}

/**
 * ROKHOU SMART DIGITAL — Vertical-Channel Cinematic LIVE TV Screen.
 *
 * - VERTICAL scrollable channel list on BOTH Wide/TV AND Phone for effortless Up/Down zapping.
 * - Orbiting glowing golden focus ring (`orbitingGoldenFocusGlow`) follows the focused item ONLY.
 * - Currently playing/previewing channel is ALWAYS highlighted in light sky blue (`SkyBlueBright`).
 * - Proactive Smart Auto-Pick ("اختر لي") & one-tap AI EPG Translation (AR/FR/EN).
 * - Reduced borders everywhere for an open, fluid cinematic glass experience.
 */
@Composable
fun LiveTvScreen(
    channels: List<ChannelEntity>,
    subscriptions: List<SubscriptionEntity>,
    favorites: List<FavoriteEntity>,
    history: List<HistoryEntity> = emptyList(),
    epgPrograms: List<EpgProgramEntity> = emptyList(),
    persistedCategories: List<CategoryEntity> = emptyList(),
    networkTimeoutSec: Int = 15,
    isFullscreenPlayerActive: Boolean = false,
    preferredLangCode: String = "ar",
    epgTranslationState: AiLoadState<AiMediaTranslation> = AiLoadState.Idle,
    onTranslateEpg: ((channelName: String, programTitle: String, nextProgram: String, category: String, targetLang: String) -> Unit)? = null,
    onClearEpgTranslation: (() -> Unit)? = null,
    onResolvePreviewTarget: (suspend (ChannelEntity) -> Pair<String, Map<String, String>>)? = null,
    onPlayFullscreen: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onGoSubscriptions: () -> Unit
) {
    val strings = LocalStrings.current

    val bouquets = remember(channels, persistedCategories) {
        val stored = persistedCategories
            .sortedBy { it.sortOrder }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        val fromChannels = channels
            .flatMap { listOf(it.category.trim(), it.bouquet.trim()) }
            .filter { it.isNotBlank() }
        val realOnes = (stored + fromChannels).distinct()
        listOf(BOUQUET_ALL_KEY) + realOnes
    }

    var selectedBouquet by remember { mutableStateOf(BOUQUET_ALL_KEY) }
    val initialPreviewChannel = remember(channels, history) {
        val lastLiveId = history.firstOrNull { it.mediaType == "LIVE" }?.itemId
        channels.firstOrNull { it.id == lastLiveId } ?: channels.firstOrNull()
    }
    var previewChannel by remember { mutableStateOf<ChannelEntity?>(initialPreviewChannel) }
    var infoChannel by remember { mutableStateOf<ChannelEntity?>(initialPreviewChannel) }

    LaunchedEffect(channels) {
        if (previewChannel == null && channels.isNotEmpty()) {
            previewChannel = initialPreviewChannel
        }
        if (infoChannel == null && channels.isNotEmpty()) {
            infoChannel = initialPreviewChannel
        }
    }

    val bouquetChannels = remember(channels, selectedBouquet) {
        if (selectedBouquet == BOUQUET_ALL_KEY) {
            channels
        } else {
            channels.filter {
                it.category.equals(selectedBouquet, ignoreCase = true) ||
                    it.bouquet.equals(selectedBouquet, ignoreCase = true)
            }
        }
    }

    val favIds = remember(favorites) {
        favorites.filter { it.mediaType == "LIVE" }.map { it.itemId }.toSet()
    }
    val subNameById = remember(subscriptions) {
        subscriptions.associate { it.id to it.name }
    }
    val activeInfoEpg = remember(epgPrograms, infoChannel) {
        val ch = infoChannel ?: return@remember emptyList()
        epgPrograms.filter {
            it.subscriptionId == ch.subscriptionId &&
                (it.channelStreamId == ch.streamId ||
                    (ch.epgChannelId.isNotBlank() && it.epgChannelId == ch.epgChannelId))
        }
    }

    val bouquetListState = rememberLazyListState()
    val verticalChannelListState = rememberLazyListState()
    val firstChannelFocus = remember { FocusRequester() }
    var pendingFocusedChannel by remember { mutableStateOf<ChannelEntity?>(null) }

    val infoChannelIndex = remember(bouquetChannels, infoChannel?.id) {
        val id = infoChannel?.id ?: return@remember -1
        bouquetChannels.indexOfFirst { it.id == id }
    }

    // Short 45ms coalesce on rapid/held D-pad focus changes so EPG stays snappy without mid-scroll scans
    LaunchedEffect(pendingFocusedChannel?.id) {
        val target = pendingFocusedChannel ?: return@LaunchedEffect
        kotlinx.coroutines.delay(45L)
        if (infoChannel?.id != target.id) {
            infoChannel = target
        }
    }

    val triggerSmartPick = {
        val pick = SmartPreferenceEngine.pickBestNowChannel(
            channels = bouquetChannels.ifEmpty { channels },
            history = history,
            favIds = favIds
        )
        if (pick != null) {
            if (epgTranslationState !is AiLoadState.Idle) onClearEpgTranslation?.invoke()
            pendingFocusedChannel = pick
            infoChannel = pick
            previewChannel = pick
        }
    }

    // Only clear stale EPG translation when one actually exists (avoids wasted root ViewModel recompositions)
    LaunchedEffect(infoChannel?.id) {
        if (epgTranslationState !is AiLoadState.Idle) {
            onClearEpgTranslation?.invoke()
        }
    }

    // Empty library state
    if (channels.isEmpty() && persistedCategories.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            com.example.ui.components.RubricIdentityBanner(
                spec = com.example.ui.components.RubricVisualSpec.LIVE_TV,
                title = strings.menuLiveTv,
                subtitle = strings.emptyHomeTitle
            )
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                RoyalGlassCard(highlightAccent = false) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = SoftGold, modifier = Modifier.size(48.dp))
                        Text(strings.emptyHomeTitle, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Text(strings.emptyHomeSubtitle, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        Button(
                            onClick = onGoSubscriptions,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                        ) {
                            Text(strings.addSubscription, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTv = maxWidth >= 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWideTv) 20.dp else 12.dp, vertical = if (isWideTv) 10.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isWideTv) 10.dp else 8.dp)
        ) {
            // Minimal sleek LIVE TV top bar (extra end space so the top-end Smart AI pill never overlaps)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (isWideTv) 132.dp else 112.dp)
                    .heightIn(min = 38.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpectralLivePulseDot(size = 8.dp, color = SkyBlueBright)
                    Text(
                        text = "LIVE TV",
                        style = if (isWideTv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        color = SilverCrisp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "• ${channels.size} • ${(bouquets.size - 1).coerceAtLeast(0)} باقة",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueGlow,
                        maxLines = 1
                    )
                }
                if (isWideTv) {
                    var pickFocused by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = triggerSmartPick,
                        modifier = Modifier
                            .orbitingGoldenFocusGlow(focused = pickFocused, cornerRadius = 20.dp, strokeWidth = 2.2.dp)
                            .onFocusChanged { pickFocused = it.isFocused }
                            .testTag("livetv_smart_pick_btn")
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = RokhouIconColors.tint(focused = pickFocused, selected = false),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "اختر لي قناة الآن",
                            color = if (pickFocused) RokhouIconColors.GoldBright else SoftGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isWideTv) {
                // ====================== TV / WIDE LAYOUT (VERTICAL CHANNELS!) ======================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left Stage: Compact Preview + Independent Channel Info & AI EPG Translator
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiveMiniPreviewScreen(
                            channel = previewChannel,
                            subscriptionName = previewChannel?.let { subNameById[it.subscriptionId] },
                            networkTimeoutSec = networkTimeoutSec,
                            isFullscreenPlayerActive = isFullscreenPlayerActive,
                            onResolvePreviewTarget = onResolvePreviewTarget,
                            onExpandFullscreen = { previewChannel?.let(onPlayFullscreen) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .testTag("livetv_preview_screen")
                        )

                        LiveIndependentChannelInfoPanel(
                            channel = infoChannel ?: previewChannel,
                            isPreviewing = (infoChannel?.id == previewChannel?.id) && previewChannel != null,
                            channelEpg = activeInfoEpg,
                            isFavorite = (infoChannel ?: previewChannel)?.let { favIds.contains(it.id) } == true,
                            preferredLangCode = preferredLangCode,
                            epgTranslationState = epgTranslationState,
                            onTranslateEpg = onTranslateEpg,
                            onClearEpgTranslation = onClearEpgTranslation,
                            onToggleFavorite = { (infoChannel ?: previewChannel)?.let(onToggleFavorite) },
                            onPlayChannel = {
                                val ch = infoChannel ?: previewChannel ?: return@LiveIndependentChannelInfoPanel
                                previewChannel = ch
                                onPlayFullscreen(ch)
                            },
                            onPreviewChannel = {
                                val ch = infoChannel ?: return@LiveIndependentChannelInfoPanel
                                previewChannel = ch
                            },
                            canPrev = infoChannelIndex > 0,
                            canNext = infoChannelIndex in 0 until bouquetChannels.lastIndex,
                            onPrev = {
                                if (infoChannelIndex > 0) {
                                    val prev = bouquetChannels[infoChannelIndex - 1]
                                    pendingFocusedChannel = prev
                                    infoChannel = prev
                                }
                            },
                            onNext = {
                                if (infoChannelIndex in 0 until bouquetChannels.lastIndex) {
                                    val next = bouquetChannels[infoChannelIndex + 1]
                                    pendingFocusedChannel = next
                                    infoChannel = next
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("livetv_info_panel")
                        )
                    }

                    // Right Stage: VERTICAL scrollable Channels list (effortless Up/Down remote zapping!)
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF0A0F1F).copy(alpha = 0.52f))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedBouquet == BOUQUET_ALL_KEY) "جميع القنوات" else selectedBouquet,
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${bouquetChannels.size} قناة",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkyBlueGlow
                            )
                        }

                        if (bouquetChannels.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "لا توجد قنوات في باقة «$selectedBouquet»",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverText
                                )
                            }
                        } else {
                            LazyColumn(
                                state = verticalChannelListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("livetv_channels_column"),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                itemsIndexed(bouquetChannels, key = { _, ch -> "tvch_${ch.id}" }) { idx, ch ->
                                    VerticalChannelRow(
                                        channel = ch,
                                        isPlaying = previewChannel?.id == ch.id,
                                        isFavorite = favIds.contains(ch.id),
                                        onFocus = { pendingFocusedChannel = ch },
                                        onClick = {
                                            pendingFocusedChannel = ch
                                            infoChannel = ch
                                            previewChannel = ch
                                        },
                                        onPlayFullscreen = {
                                            pendingFocusedChannel = ch
                                            infoChannel = ch
                                            previewChannel = ch
                                            onPlayFullscreen(ch)
                                        },
                                        onToggleFavorite = { onToggleFavorite(ch) },
                                        showDivider = idx < bouquetChannels.lastIndex,
                                        modifier = Modifier
                                            .then(if (idx == 0) Modifier.focusRequester(firstChannelFocus) else Modifier)
                                            .testTag("livetv_channel_${ch.streamId}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Borderless floating horizontal Bouquets strip (NO static outer gold frame!)
                BouquetsHorizontalStrip(
                    bouquets = bouquets,
                    selectedBouquet = selectedBouquet,
                    listState = bouquetListState,
                    onSelectBouquet = { bq ->
                        selectedBouquet = bq
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("livetv_golden_ribbon")
                )
            } else {
                // ====================== PHONE / COMPACT LAYOUT (VERTICAL CHANNELS!) ======================
                LiveMiniPreviewScreen(
                    channel = previewChannel,
                    subscriptionName = previewChannel?.let { subNameById[it.subscriptionId] },
                    networkTimeoutSec = networkTimeoutSec,
                    isFullscreenPlayerActive = isFullscreenPlayerActive,
                    onResolvePreviewTarget = onResolvePreviewTarget,
                    onExpandFullscreen = { previewChannel?.let(onPlayFullscreen) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 186.dp)
                        .testTag("livetv_preview_screen")
                )

                LivePhoneCompactInfoBar(
                    channel = previewChannel ?: infoChannel,
                    channelEpg = activeInfoEpg,
                    isFavorite = (previewChannel ?: infoChannel)?.let { favIds.contains(it.id) } == true,
                    preferredLangCode = preferredLangCode,
                    epgTranslationState = epgTranslationState,
                    onTranslateEpg = onTranslateEpg,
                    onClearEpgTranslation = onClearEpgTranslation,
                    onToggleFavorite = { (previewChannel ?: infoChannel)?.let(onToggleFavorite) },
                    onPlayFullscreen = { (previewChannel ?: infoChannel)?.let(onPlayFullscreen) },
                    canPrev = bouquetChannels.indexOfFirst { it.id == (previewChannel ?: infoChannel)?.id } > 0,
                    canNext = bouquetChannels.indexOfFirst { it.id == (previewChannel ?: infoChannel)?.id } in 0 until bouquetChannels.lastIndex,
                    onPrev = {
                        val activeId = (previewChannel ?: infoChannel)?.id
                        val idx = bouquetChannels.indexOfFirst { it.id == activeId }
                        if (idx > 0) {
                            val ch = bouquetChannels[idx - 1]
                            infoChannel = ch
                            previewChannel = ch
                        }
                    },
                    onNext = {
                        val activeId = (previewChannel ?: infoChannel)?.id
                        val idx = bouquetChannels.indexOfFirst { it.id == activeId }
                        if (idx >= 0 && idx + 1 < bouquetChannels.size) {
                            val ch = bouquetChannels[idx + 1]
                            infoChannel = ch
                            previewChannel = ch
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("livetv_info_panel")
                )

                BouquetsHorizontalStrip(
                    bouquets = bouquets,
                    selectedBouquet = selectedBouquet,
                    listState = bouquetListState,
                    compact = true,
                    onSelectBouquet = { bq -> selectedBouquet = bq },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("livetv_golden_ribbon")
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedBouquet == BOUQUET_ALL_KEY) "جميع القنوات (${bouquetChannels.size})" else "$selectedBouquet (${bouquetChannels.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = triggerSmartPick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("livetv_smart_pick_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SoftGold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اختر لي", style = MaterialTheme.typography.labelMedium, color = SoftGold, fontWeight = FontWeight.Bold)
                    }
                }

                if (bouquetChannels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا توجد قنوات متاحة في باقة «$selectedBouquet»",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )
                    }
                } else {
                    LazyColumn(
                        state = verticalChannelListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("livetv_phone_channels_list"),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(bouquetChannels, key = { _, ch -> "pch_${ch.id}" }) { idx, ch ->
                            VerticalChannelRow(
                                channel = ch,
                                isPlaying = previewChannel?.id == ch.id,
                                isFavorite = favIds.contains(ch.id),
                                onFocus = { pendingFocusedChannel = ch },
                                onClick = {
                                    pendingFocusedChannel = ch
                                    infoChannel = ch
                                    previewChannel = ch
                                },
                                onPlayFullscreen = {
                                    pendingFocusedChannel = ch
                                    infoChannel = ch
                                    previewChannel = ch
                                    onPlayFullscreen(ch)
                                },
                                onToggleFavorite = { onToggleFavorite(ch) },
                                showDivider = idx < bouquetChannels.lastIndex,
                                modifier = Modifier.testTag("livetv_channel_${ch.streamId}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BouquetsHorizontalStrip(
    bouquets: List<String>,
    selectedBouquet: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    compact: Boolean = false,
    onSelectBouquet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A0F1F).copy(alpha = 0.68f))
            .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp)
    ) {
        LazyRow(
            state = listState,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("livetv_bouquets_row")
        ) {
            itemsIndexed(bouquets, key = { _, b -> "bq_$b" }) { _, bouquetName ->
                var isFocused by remember { mutableStateOf(false) }
                val isSelected = bouquetName == selectedBouquet
                val textColor = when {
                    isFocused -> RokhouIconColors.GoldBright
                    isSelected -> RokhouIconColors.Selected
                    else -> RokhouIconColors.NormalSoft
                }
                val shape = RoundedCornerShape(12.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(shape)
                        .background(
                            when {
                                isFocused -> RokhouIconColors.GoldCore.copy(alpha = 0.16f)
                                isSelected -> RokhouIconColors.SelectedDeep.copy(alpha = 0.22f)
                                else -> Color.Transparent
                            }
                        )
                        .orbitingGoldenFocusGlow(
                            focused = isFocused,
                            cornerRadius = 12.dp,
                            strokeWidth = 2.5.dp,
                            selected = isSelected
                        )
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable { onSelectBouquet(bouquetName) }
                        .padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 8.dp else 10.dp)
                        .testTag("livetv_bouquet_${bouquetName}")
                ) {
                    Text(
                        text = bouquetName,
                        style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected || isFocused) FontWeight.ExtraBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalChannelRow(
    channel: ChannelEntity,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onPlayFullscreen: () -> Unit,
    onToggleFavorite: () -> Unit,
    showDivider: Boolean,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val qualityBadge = remember(channel.name) { SmartPreferenceEngine.detectQualityBadge(channel.name) }
    val rowShape = RoundedCornerShape(14.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(rowShape)
                .background(
                    when {
                        isFocused -> RokhouIconColors.GoldCore.copy(alpha = 0.14f)
                        isPlaying -> RokhouIconColors.SelectedDeep.copy(alpha = 0.20f)
                        else -> Color(0xFF0A1020).copy(alpha = 0.22f)
                    }
                )
                .orbitingGoldenFocusGlow(
                    focused = isFocused,
                    cornerRadius = 14.dp,
                    strokeWidth = 2.5.dp,
                    selected = isPlaying
                )
                .onFocusChanged { fs ->
                    isFocused = fs.isFocused
                    if (fs.isFocused) onFocus()
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoyalCanvas.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(3.dp)
                    )
                } else {
                    Icon(
                        Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = RokhouIconColors.tint(focused = isFocused, selected = isPlaying),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isPlaying) {
                        SpectralLivePulseDot(size = 7.dp, color = RokhouIconColors.Selected)
                    }
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isPlaying || isFocused) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = when {
                            isFocused -> RokhouIconColors.GoldBright
                            isPlaying -> RokhouIconColors.Selected
                            else -> SilverCrisp
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (qualityBadge != null) {
                        Text(
                            text = qualityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) RokhouIconColors.Selected else SoftGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = channel.currentProgram.ifBlank { channel.category.ifBlank { channel.bouquet.ifBlank { "بث مباشر" } } },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPlaying) RokhouIconColors.Selected.copy(alpha = 0.85f) else SilverText.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            var favFocused by remember { mutableStateOf(false) }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .orbitingGoldenFocusGlow(focused = favFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                    .onFocusChanged { favFocused = it.isFocused }
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favori",
                    tint = RokhouIconColors.tint(focused = favFocused, selected = isFavorite),
                    modifier = Modifier.size(20.dp)
                )
            }
            var playFocused by remember { mutableStateOf(false) }
            IconButton(
                onClick = onPlayFullscreen,
                modifier = Modifier
                    .orbitingGoldenFocusGlow(focused = playFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                    .onFocusChanged { playFocused = it.isFocused }
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "تشغيل ملء الشاشة",
                    tint = RokhouIconColors.tint(focused = playFocused || isFocused, selected = isPlaying)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.06f),
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
private fun LivePhoneCompactInfoBar(
    channel: ChannelEntity?,
    channelEpg: List<EpgProgramEntity>,
    isFavorite: Boolean,
    preferredLangCode: String = "ar",
    epgTranslationState: AiLoadState<AiMediaTranslation>,
    onTranslateEpg: ((String, String, String, String, String) -> Unit)?,
    onClearEpgTranslation: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onPlayFullscreen: () -> Unit,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val nowEpochSec = remember(channel?.id, channelEpg) { System.currentTimeMillis() / 1000L }
    val activeEpgTitle = remember(channelEpg, nowEpochSec, channel?.currentProgram) {
        channelEpg.firstOrNull {
            it.endEpochSeconds > it.startEpochSeconds &&
                nowEpochSec in it.startEpochSeconds..it.endEpochSeconds
        }?.title ?: channel?.currentProgram.orEmpty()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A1020).copy(alpha = 0.56f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpectralLivePulseDot(size = 7.dp, color = SkyBlueBright)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel?.name ?: "اختر قناة",
                    style = MaterialTheme.typography.titleSmall,
                    color = SkyBlueBright,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (activeEpgTitle.isNotBlank()) {
                    Text(
                        text = activeEpgTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onTranslateEpg != null && channel != null) {
                IconButton(
                    onClick = {
                        onTranslateEpg(
                            channel.name,
                            activeEpgTitle.ifBlank { channel.name },
                            channel.nextProgram,
                            channel.category,
                            preferredLangCode
                        )
                    },
                    modifier = Modifier.testTag("livetv_translate_epg_btn")
                ) {
                    Icon(Icons.Default.Translate, contentDescription = "ترجمة البرنامج بالذكاء", tint = SkyBlueGlow, modifier = Modifier.size(19.dp))
                }
            }
            IconButton(onClick = onPrev, enabled = canPrev, modifier = Modifier.testTag("livetv_prev_channel")) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "القناة السابقة", tint = SilverCrisp, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onNext, enabled = canNext, modifier = Modifier.testTag("livetv_next_channel")) {
                Icon(Icons.Default.SkipNext, contentDescription = "القناة التالية", tint = SilverCrisp, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favori",
                    tint = if (isFavorite) SubtleGold else SilverMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onPlayFullscreen,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalBluePrimary.copy(alpha = 0.9f))
                    .testTag("livetv_fullscreen_button")
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = "تشغيل ملء الشاشة", tint = SoftGold, modifier = Modifier.size(20.dp))
            }
        }
        AiEpgTranslationBanner(
            state = epgTranslationState,
            onDismiss = { onClearEpgTranslation?.invoke() }
        )
    }
}

@Composable
private fun AiEpgTranslationBanner(
    state: AiLoadState<AiMediaTranslation>,
    onDismiss: () -> Unit
) {
    when (state) {
        is AiLoadState.Idle -> Unit
        is AiLoadState.Loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SkyBlueBright)
                Text("جارٍ الترجمة الذكية...", style = MaterialTheme.typography.labelSmall, color = SkyBlueGlow)
            }
        }
        is AiLoadState.Error -> {
            Text(state.message, style = MaterialTheme.typography.labelSmall, color = SoftGold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
        is AiLoadState.Success -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SkyBlueBright.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Translate, contentDescription = null, tint = SkyBlueBright, modifier = Modifier.size(15.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = state.data.translatedTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueBright,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.data.translatedText.isNotBlank()) {
                        Text(
                            text = state.data.translatedText,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverCrisp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = SilverMuted, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun LiveMiniPreviewScreen(
    channel: ChannelEntity?,
    subscriptionName: String?,
    networkTimeoutSec: Int,
    isFullscreenPlayerActive: Boolean,
    onResolvePreviewTarget: (suspend (ChannelEntity) -> Pair<String, Map<String, String>>)?,
    onExpandFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewError by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var isMonitorFocused by remember { mutableStateOf(false) }
    var uaIndex by remember(channel?.id, channel?.streamUrl) { mutableIntStateOf(0) }
    var candidateIndex by remember(channel?.id, channel?.streamUrl) { mutableIntStateOf(0) }
    var reconnectNonce by remember(channel?.id, channel?.streamUrl) { mutableIntStateOf(0) }
    var resolvedCandidates by remember(channel?.id, channel?.streamUrl) { mutableStateOf<List<String>>(emptyList()) }

    val httpDataSourceFactory = remember(networkTimeoutSec) {
        Media3Diagnostics.createHttpDataSourceFactory(
            userAgent = PLAYER_FALLBACK_USER_AGENTS.first(),
            networkTimeoutSec = networkTimeoutSec
        )
    }

    val previewPlayer = remember(context, httpDataSourceFactory) {
        val extractorsFactory = Media3Diagnostics.createExtractorsFactory()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory, extractorsFactory))
            .setLoadControl(Media3Diagnostics.createLoadControl())
            .build()
    }

    LaunchedEffect(channel?.id, channel?.streamUrl, isFullscreenPlayerActive, reconnectNonce) {
        previewError = null
        previewPlayer.playWhenReady = false
        previewPlayer.stop()
        previewPlayer.clearMediaItems()
        val ch = channel
        if (isFullscreenPlayerActive || ch == null || ch.streamUrl.isBlank()) {
            return@LaunchedEffect
        }
        val (targetUrl, headers) = if (onResolvePreviewTarget != null) {
            onResolvePreviewTarget(ch)
        } else {
            ch.streamUrl to emptyMap()
        }
        if (targetUrl.isBlank()) {
            previewPlayer.stop()
            previewError = "Lien de diffusion introuvable."
            return@LaunchedEffect
        }
        val candidates = Media3Diagnostics.buildStreamCandidates(targetUrl).ifEmpty { listOf(targetUrl) }
        resolvedCandidates = candidates
        val activeUrl = candidates.getOrElse(candidateIndex) { candidates.first() }
        val customUa = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val ua = if (uaIndex == 0 && !customUa.isNullOrBlank()) customUa
        else PLAYER_FALLBACK_USER_AGENTS.getOrElse(uaIndex) { PLAYER_FALLBACK_USER_AGENTS.first() }
        httpDataSourceFactory.setUserAgent(ua)
        httpDataSourceFactory.setDefaultRequestProperties(headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) })
        previewPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
        previewPlayer.prepare()
        previewPlayer.playWhenReady = true
    }

    LaunchedEffect(uaIndex, candidateIndex) {
        if (uaIndex == 0 && candidateIndex == 0) return@LaunchedEffect
        val candidates = resolvedCandidates
        if (candidates.isEmpty() || isFullscreenPlayerActive) return@LaunchedEffect
        previewError = null
        val activeUrl = candidates.getOrElse(candidateIndex) { candidates.first() }
        val ua = PLAYER_FALLBACK_USER_AGENTS.getOrElse(uaIndex) { PLAYER_FALLBACK_USER_AGENTS.first() }
        httpDataSourceFactory.setUserAgent(ua)
        previewPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
        previewPlayer.prepare()
        previewPlayer.playWhenReady = true
    }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (Media3Diagnostics.shouldRetryWithFallbackUserAgent(error) &&
                    uaIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex
                ) {
                    uaIndex++
                    return
                }
                if (Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(error)) {
                    if (candidateIndex < resolvedCandidates.lastIndex) {
                        candidateIndex++
                        uaIndex = 0
                        return
                    }
                    if (uaIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex) {
                        uaIndex++
                        return
                    }
                }
                previewError = Media3Diagnostics.formatPlayerErrorDiagnostic(error)
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            previewPlayer.stop()
            previewPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .background(RoyalBlueDeep)
            .orbitingGoldenFocusGlow(focused = isMonitorFocused, cornerRadius = 20.dp, strokeWidth = 2.6.dp)
            .onFocusChanged { isMonitorFocused = it.isFocused }
            .clickable(enabled = channel != null, onClick = onExpandFullscreen)
    ) {
        if (channel != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = previewPlayer
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { it.player = previewPlayer },
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, RoyalBlueDeep.copy(alpha = 0.78f))))
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = SkyBlueBright.copy(alpha = 0.28f), shape = RoundedCornerShape(50)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpectralLivePulseDot(size = 7.dp, color = SkyBlueBright)
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (!subscriptionName.isNullOrBlank()) {
                    Surface(
                        color = RoyalCanvas.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            subscriptionName,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (previewError != null) {
                Surface(
                    color = RoyalCanvas.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(previewError.orEmpty(), color = SilverCrisp, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        OutlinedButton(
                            onClick = {
                                previewError = null
                                candidateIndex = 0
                                uaIndex = 0
                                reconnectNonce++
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("إعادة الاتصال", color = SilverCrisp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        previewError = null
                        candidateIndex = 0
                        uaIndex = 0
                        reconnectNonce++
                    },
                    modifier = Modifier.clip(CircleShape).background(RoyalCanvas.copy(alpha = 0.78f))
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reconnecter", tint = SoftGold)
                }
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        previewPlayer.volume = if (isMuted) 0f else 1f
                    },
                    modifier = Modifier.clip(CircleShape).background(RoyalCanvas.copy(alpha = 0.78f))
                ) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Son aperçu",
                        tint = SilverCrisp
                    )
                }
                IconButton(
                    onClick = onExpandFullscreen,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(RoyalBluePrimary.copy(alpha = 0.92f))
                        .testTag("livetv_fullscreen_icon")
                ) {
                    Icon(Icons.Default.Fullscreen, contentDescription = "توسيع الشاشة", tint = SoftGold)
                }
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Tv, contentDescription = null, tint = SilverText, modifier = Modifier.size(44.dp))
                Text("اختر قناة من القائمة", color = SilverText)
            }
        }
    }
}

@Composable
private fun LiveIndependentChannelInfoPanel(
    channel: ChannelEntity?,
    isPreviewing: Boolean,
    channelEpg: List<EpgProgramEntity>,
    isFavorite: Boolean,
    preferredLangCode: String = "ar",
    epgTranslationState: AiLoadState<AiMediaTranslation>,
    onTranslateEpg: ((String, String, String, String, String) -> Unit)?,
    onClearEpgTranslation: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onPlayChannel: () -> Unit,
    onPreviewChannel: () -> Unit,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val nowEpochSec = remember(channel?.id, channelEpg) { System.currentTimeMillis() / 1000L }
    val activeEpgProgram = remember(channelEpg, nowEpochSec) {
        channelEpg.firstOrNull {
            it.endEpochSeconds > it.startEpochSeconds &&
                nowEpochSec in it.startEpochSeconds..it.endEpochSeconds
        }
    }
    val activeEpgProgress = remember(activeEpgProgram, nowEpochSec) {
        val prog = activeEpgProgram ?: return@remember null
        val span = (prog.endEpochSeconds - prog.startEpochSeconds).coerceAtLeast(1L)
        ((nowEpochSec - prog.startEpochSeconds).toFloat() / span.toFloat()).coerceIn(0.02f, 1f)
    }

    RoyalGlassCard(
        highlightAccent = false,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        if (channel == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("معلومات القناة ستظهر هنا عند التنقل", color = SilverMuted)
            }
            return@RoyalGlassCard
        }

        val qualityBadge = remember(channel.name) { SmartPreferenceEngine.detectQualityBadge(channel.name) }
        val nowTitle = activeEpgProgram?.title ?: channel.currentProgram

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoyalCanvas.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    } else {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = if (isPreviewing) SkyBlueBright else SoftGold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isPreviewing) SkyBlueBright else SilverCrisp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (qualityBadge != null) {
                            Text(
                                text = qualityBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = listOfNotNull(
                            channel.category.takeIf { it.isNotBlank() },
                            channel.bouquet.takeIf { it.isNotBlank() && it != channel.category },
                            channel.country.takeIf { it.isNotBlank() }?.let(::countryFlagAndLabel)
                        ).joinToString(" • ").ifBlank { "بث مباشر" },
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlueGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = if (isFavorite) SubtleGold else SilverMuted
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayChannel,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                    modifier = Modifier.testTag("livetv_fullscreen_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تشغيل")
                }
                if (!isPreviewing) {
                    OutlinedButton(
                        onClick = onPreviewChannel,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("livetv_preview_btn")
                    ) {
                        Text("معاينة", color = SilverCrisp)
                    }
                }
                if (onTranslateEpg != null) {
                    OutlinedButton(
                        onClick = {
                            onTranslateEpg(
                                channel.name,
                                nowTitle.ifBlank { channel.name },
                                channel.nextProgram,
                                channel.category,
                                preferredLangCode
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("livetv_translate_epg_btn")
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ترجمة", color = SilverCrisp)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onPrev, enabled = canPrev, modifier = Modifier.testTag("livetv_prev_channel")) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "القناة السابقة", tint = SilverCrisp)
                }
                IconButton(onClick = onNext, enabled = canNext, modifier = Modifier.testTag("livetv_next_channel")) {
                    Icon(Icons.Default.SkipNext, contentDescription = "القناة التالية", tint = SilverCrisp)
                }
            }

            AiEpgTranslationBanner(
                state = epgTranslationState,
                onDismiss = { onClearEpgTranslation?.invoke() }
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = SoftGold, modifier = Modifier.size(15.dp))
                Text("دليل البرامج (EPG)", style = MaterialTheme.typography.labelLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
            }

            if (nowTitle.isNotBlank() || channel.nextProgram.isNotBlank()) {
                Surface(
                    color = RoyalSurface.copy(alpha = 0.48f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (nowTitle.isNotBlank()) {
                            Text(
                                "${strings.nowPlaying}: $nowTitle",
                                color = SilverCrisp,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeEpgProgress != null) {
                                LinearProgressIndicator(
                                    progress = { activeEpgProgress },
                                    color = SkyBlueBright,
                                    trackColor = RoyalSurfaceElevated,
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                        if (channel.nextProgram.isNotBlank()) {
                            Text(
                                "${strings.nextProgram}: ${channel.nextProgram}",
                                color = SilverText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (channelEpg.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(channelEpg.take(6), key = { it.id }) { prog ->
                        val isCurrent = activeEpgProgram?.id == prog.id
                        val slot = "${timeFmt.format(Date(prog.startEpochSeconds * 1000L))} - ${timeFmt.format(Date(prog.endEpochSeconds * 1000L))}"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                slot,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) SkyBlueBright else SilverMuted,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                prog.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) SilverCrisp else SilverText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else if (nowTitle.isBlank() && channel.nextProgram.isBlank()) {
                Text(
                    "لا تتوفر بيانات EPG لهذه القناة من المصدر الحالي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
            }
        }
    }
}
