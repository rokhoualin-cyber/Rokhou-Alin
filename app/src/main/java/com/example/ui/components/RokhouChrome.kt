package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.prefs.BackdropStyle
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRich
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.RoyalBlood
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBlueMid
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGradients
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay

fun resolveBackdropDrawable(style: BackdropStyle, activeRubricKey: String): Int? = when (style) {
    BackdropStyle.AUTO_BY_RUBRIC -> when (activeRubricKey) {
        "QURAN" -> R.drawable.royal_sacred_backdrop_1797346294602
        "RAMADAN" -> R.drawable.img_bg_ramadan_night_1797594975257
        "RADIO" -> R.drawable.img_bg_radio_studio_1797594975360
        "DOCUMENTARY" -> R.drawable.img_bg_documentary_1797594974313
        "DAILY_WORLD" -> R.drawable.img_bg_daily_world_1797594976004
        "WORLD", "COUNTRIES" -> R.drawable.royal_world_backdrop_1797346299264
        "GAMES" -> R.drawable.img_bg_games_arena_1797594973076
        "SPORT" -> R.drawable.img_sport_royal_1797342861535
        "KIDS" -> R.drawable.img_kids_royal_1797342862312
        "MOVIES", "SERIES", "REPLAY" -> R.drawable.img_cinema_royal_1797344424394
        "LIVE_TV", "STORE", "SETTINGS", "QR_TRANSFER", "FAVORITES", "SEARCH" -> R.drawable.img_lounge_royal_1797344426268
        else -> R.drawable.img_hero_royal_1797342859077
    }
    BackdropStyle.ROYAL_GLASS -> R.drawable.img_hero_royal_1797342859077
    BackdropStyle.ROYAL_CINEMA -> R.drawable.img_cinema_royal_1797344424394
    BackdropStyle.ROYAL_STADIUM -> R.drawable.img_sport_royal_1797342861535
    BackdropStyle.ROYAL_THEATER -> R.drawable.img_kids_royal_1797342862312
    BackdropStyle.ROYAL_LOUNGE -> R.drawable.img_lounge_royal_1797344426268
    BackdropStyle.ROYAL_MINIMAL -> null
}

@Composable
fun RoyalBackdropLayer(
    backdropStyle: BackdropStyle,
    activeRubricKey: String,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
    selectedWallpaperId: String = BackdropStyle.AUTO_BY_RUBRIC.name
) {
    val activeSpec = remember(backdropStyle, selectedWallpaperId, activeRubricKey) {
        WallpaperCatalog.resolveForRubric(backdropStyle, selectedWallpaperId, activeRubricKey)
    }

    if (isLightTheme) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFEAF3FF), Color(0xFFDCE8FF), Color(0xFFEAE3FF))
                    )
                )
        ) {
            Crossfade(targetState = activeSpec, animationSpec = tween(550), label = "backdrop_light_xfade") { spec ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (spec.drawableRes != null) {
                        SampledBackdropImage(
                            resId = spec.drawableRes,
                            contentDescription = null,
                            reqWidth = 960,
                            reqHeight = 540,
                            alpha = 0.14f,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    WallpaperPatternOverlay(
                        pattern = spec.pattern,
                        isLightTheme = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(RoyalBlueDeep, RoyalBlue, RoyalBlood)
                )
            )
    ) {
        Crossfade(targetState = activeSpec, animationSpec = tween(550), label = "backdrop_dark_xfade") { spec ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (spec.drawableRes != null) {
                    SampledBackdropImage(
                        resId = spec.drawableRes,
                        contentDescription = null,
                        reqWidth = 960,
                        reqHeight = 540,
                        alpha = (spec.imageAlpha * 0.92f).coerceAtLeast(0.22f),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                WallpaperPatternOverlay(
                    pattern = spec.pattern,
                    isLightTheme = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // Soft royal-blue and purple ambient veil
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            RoyalBlueDeep.copy(alpha = 0.26f),
                            RoyalBlueMid.copy(alpha = 0.34f),
                            RoyalBlood.copy(alpha = 0.40f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            RoyalBlueMid.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperLibrarySheet(
    currentStyle: BackdropStyle,
    currentWallpaperId: String = BackdropStyle.AUTO_BY_RUBRIC.name,
    autoRotateWallpaper: Boolean = false,
    activeRubricKey: String,
    language: AppLanguage,
    onPreviewChange: (BackdropStyle?, String?) -> Unit,
    onSelectBackdrop: (BackdropStyle, String) -> Unit,
    onToggleAutoRotate: (Boolean) -> Unit = {},
    onResetOriginal: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(WallpaperCategory.ALL) }
    var previewingId by remember(currentStyle, currentWallpaperId) {
        mutableStateOf(
            WallpaperCatalog.byId(currentWallpaperId)?.id ?: currentStyle.name
        )
    }
    val selectedSpec = remember(previewingId) {
        WallpaperCatalog.byId(previewingId) ?: WallpaperCatalog.wallpapers.first()
    }
    val displayedWallpapers = remember(selectedCategory) {
        if (selectedCategory == WallpaperCategory.ALL) {
            WallpaperCatalog.wallpapers
        } else {
            WallpaperCatalog.wallpapers.filter { it.category == selectedCategory }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onPreviewChange(null, null)
            onDismiss()
        },
        containerColor = CinemaObsidian,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, tint = SilverText)
                    Text(
                        text = "Fonds d'écran (${WallpaperCatalog.wallpapers.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = SilverCrisp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        previewingId = BackdropStyle.ORIGINAL_DEFAULT.name
                        onPreviewChange(null, null)
                        onResetOriginal()
                    },
                    modifier = Modifier.testTag("wallpaper_reset_default_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = SilverText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Origine", color = SilverText)
                }
            }

            Text(
                "Bibliothèque Royal Blood de ${WallpaperCatalog.wallpapers.size} fonds répartis par rubriques, avec décodage mémoire optimisé.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverMuted
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CinemaSurface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Changement automatique toutes les 60 s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverCrisp,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoRotateWallpaper,
                    onCheckedChange = onToggleAutoRotate,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SilverCrisp,
                        checkedTrackColor = CrimsonDeep,
                        uncheckedThumbColor = SilverMuted,
                        uncheckedTrackColor = CinemaSurfaceElevated
                    ),
                    modifier = Modifier.testTag("wallpaper_autorotate_switch")
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpaper_category_row")
            ) {
                items(WallpaperCategory.entries, key = { it.id }) { cat ->
                    val isSelected = selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(50),
                        label = { Text(cat.label(language), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp,
                            containerColor = CinemaSurface,
                            labelColor = SilverText
                        ),
                        modifier = Modifier.testTag("wallpaper_category_${cat.id}")
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(146.dp),
                modifier = Modifier
                    .height(310.dp)
                    .testTag("wallpaper_library_grid"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayedWallpapers, key = { it.id }) { spec ->
                    val isSelected = previewingId == spec.id
                    val thumbRes = if (spec.id == BackdropStyle.AUTO_BY_RUBRIC.name) {
                        resolveBackdropDrawable(BackdropStyle.AUTO_BY_RUBRIC, activeRubricKey)
                    } else {
                        spec.drawableRes
                    }
                    val itemTag = if (spec.isCorePreset) {
                        "wallpaper_item_${spec.legacyStyle.name}"
                    } else {
                        "wallpaper_item_${spec.id}"
                    }

                    Surface(
                        color = CinemaSurface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) CrimsonDeep else SilverBorder,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable {
                                previewingId = spec.id
                                onPreviewChange(spec.legacyStyle, spec.id)
                            }
                            .testTag(itemTag)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .background(Brush.verticalGradient(spec.gradientColors))
                            ) {
                                if (thumbRes != null) {
                                    SampledBackdropImage(
                                        resId = thumbRes,
                                        contentDescription = spec.title(language),
                                        reqWidth = 240,
                                        reqHeight = 140,
                                        alpha = 0.72f,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                WallpaperPatternOverlay(
                                    pattern = spec.pattern,
                                    isLightTheme = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = CinemaNoir.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = spec.rubricKeys.firstOrNull().orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverText,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Sélectionné",
                                        tint = SubtleGold,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = spec.title(language),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) SilverCrisp else SilverText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onPreviewChange(selectedSpec.legacyStyle, selectedSpec.id)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).testTag("wallpaper_preview_button")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = SilverText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Aperçu", color = SilverCrisp)
                }
                Button(
                    onClick = {
                        onPreviewChange(null, null)
                        onSelectBackdrop(selectedSpec.legacyStyle, selectedSpec.id)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                    modifier = Modifier.weight(1f).testTag("wallpaper_apply_button")
                ) {
                    Text("Appliquer", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun RokhouBrandHeader(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        color = CinemaSurface.copy(alpha = 0.84f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(
            width = 1.dp,
            brush = Brush.horizontalGradient(listOf(SubtleGold.copy(alpha = 0.45f), SilverBorder)),
            shape = RoundedCornerShape(50)
        )
    ) {
        RokhouRoyalLogo(
            compact = compact,
            showSubtitle = true,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun RoyalIntroOverlay(
    visible: Boolean,
    onFinish: () -> Unit
) {
    val scale = remember { Animatable(0.86f) }
    LaunchedEffect(visible) {
        if (visible) {
            scale.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
            delay(1100L)
            onFinish()
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(tween(400))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RoyalGradients.MainBackdrop)
                .clickable { onFinish() }
                .testTag("royal_intro_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(CrimsonRich.copy(alpha = 0.34f), Color.Transparent)
                        )
                    )
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.scale(scale.value)
            ) {
                RokhouGoldenCrownIcon(size = 42.dp)
                Image(
                    painter = painterResource(id = R.drawable.ic_rokhou_royal_1797342858333),
                    contentDescription = "ROKHOU DIGITAL PRO",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .border(2.dp, SubtleGold, CircleShape)
                )
                Text(
                    text = "ROKHOU DIGITAL PRO",
                    style = MaterialTheme.typography.displaySmall,
                    color = SubtleGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "ROYAL BLOOD • N°3",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverCrisp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RoyalGlassCard(
    modifier: Modifier = Modifier,
    highlightCrimson: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderBrush = when {
        isFocused -> Brush.linearGradient(listOf(SubtleGold, CrimsonGlow))
        highlightCrimson -> Brush.linearGradient(listOf(CrimsonGlow.copy(alpha = 0.85f), SubtleGold.copy(alpha = 0.35f)))
        else -> Brush.linearGradient(listOf(SilverBorder, Color.Transparent))
    }
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (highlightCrimson) RoyalGradients.BloodAccentCard else RoyalGradients.GlassCard)
            .border(if (isFocused) 1.6.dp else 1.dp, borderBrush, RoundedCornerShape(24.dp))
            .then(
                if (onClick != null) {
                    Modifier
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

private fun resolvePosterFallbackRes(seed: String): Int {
    val pool = listOf(
        R.drawable.img_cinema_royal_1797344424394,
        R.drawable.img_hero_royal_1797342859077,
        R.drawable.img_lounge_royal_1797344426268,
        R.drawable.img_sport_royal_1797342861535,
        R.drawable.img_kids_royal_1797342862312,
        R.drawable.img_bg_documentary_1797594974313
    )
    val idx = (seed.hashCode() and Int.MAX_VALUE) % pool.size
    return pool[idx]
}

@Composable
fun CinemaPosterCard(
    title: String,
    subtitle: String,
    posterUrl: String,
    isFavorite: Boolean,
    progressFraction: Float? = null,
    badgeText: String? = null,
    fallbackResId: Int? = null,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        color = CinemaObsidian,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .width(152.dp)
            .height(228.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (isFocused) 1.8.dp else 1.dp,
                brush = if (isFocused) {
                    Brush.verticalGradient(listOf(SubtleGold, CrimsonGlow))
                } else {
                    Brush.verticalGradient(listOf(SilverBorder, CrimsonDeep.copy(alpha = 0.45f)))
                },
                shape = RoundedCornerShape(22.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SampledBackdropImage(
                resId = fallbackResId ?: resolvePosterFallbackRes(title),
                contentDescription = title,
                reqWidth = 320,
                reqHeight = 460,
                alpha = if (posterUrl.isNotBlank()) 0.35f else 0.88f,
                modifier = Modifier.fillMaxSize()
            )
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CinemaNoir.copy(alpha = 0.25f),
                                CinemaNoir.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = CrimsonDeep.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (onToggleFavorite != null) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(CinemaNoir.copy(alpha = 0.68f))
                            .border(1.dp, SilverBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favori",
                            tint = if (isFavorite) SubtleGold else SilverText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverText.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(CrimsonDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SilverCrisp, modifier = Modifier.size(18.dp))
                    }
                }
                if (progressFraction != null && progressFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = CrimsonDeep,
                        trackColor = CinemaSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }
    }
}

@Composable
fun SportDirectArenaCard(
    title: String,
    subtitle: String,
    logoUrl: String,
    badgeLabel: String = "EN DIRECT",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        color = CinemaObsidian,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .width(248.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (isFocused) 1.8.dp else 1.2.dp,
                brush = if (isFocused) {
                    Brush.linearGradient(listOf(SubtleGold, CrimsonGlow))
                } else {
                    Brush.linearGradient(listOf(CrimsonDeep.copy(alpha = 0.9f), SilverBorder))
                },
                shape = RoundedCornerShape(22.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SampledBackdropImage(
                resId = R.drawable.img_sport_royal_1797342861535,
                contentDescription = title,
                reqWidth = 480,
                reqHeight = 270,
                alpha = 0.56f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                CinemaNoir.copy(alpha = 0.92f),
                                CrimsonRich.copy(alpha = 0.45f),
                                CinemaObsidian.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(13.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SubtleGold)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = logoUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CinemaNoir.copy(alpha = 0.6f))
                                .padding(3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(CrimsonDeep)
                            .border(1.dp, SubtleGold.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = SilverCrisp, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    title: String,
    subtitle: String,
    posterUrl: String,
    isFavorite: Boolean,
    progressFraction: Float? = null,
    badgeText: String? = null,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CinemaPosterCard(
        title = title,
        subtitle = subtitle,
        posterUrl = posterUrl,
        isFavorite = isFavorite,
        progressFraction = progressFraction,
        badgeText = badgeText,
        onClick = onClick,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier
    )
}

@Composable
fun ParentalPinDialog(
    title: String,
    isCreateMode: Boolean,
    errorMessage: String?,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaObsidian,
        titleContentColor = SilverCrisp,
        textContentColor = SilverText,
        shape = RoundedCornerShape(26.dp),
        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonDeep) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("Code PIN (4 à 6 chiffres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parental_pin_input")
                )
                if (isCreateMode) {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirmer le code PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parental_pin_confirm_input")
                    )
                }
                val err = localError ?: errorMessage
                if (!err.isNullOrBlank()) {
                    Text(err, color = RoyalBlood, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin.length < 4) {
                        localError = "Minimum 4 chiffres requis."
                    } else if (isCreateMode && pin != confirmPin) {
                        localError = "Les codes PIN ne correspondent pas."
                    } else {
                        localError = null
                        onConfirmPin(pin)
                    }
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                modifier = Modifier.testTag("parental_pin_submit")
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = SilverMuted)
            }
        }
    )
}
