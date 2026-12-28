package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SubscriptionType
import com.example.data.services.StreamingPlatformEntry
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRich
import com.example.ui.theme.RoyalBlood
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDeep
import com.example.ui.theme.RoyalGradients
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleGold

@Composable
fun RokhouGoldenCrownIcon(size: Dp = 24.dp, modifier: Modifier = Modifier) {
    // Saffron Sky emblem: astrolabe ring + 8-point star cradling the R monogram with a play prism.
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        val r = w * 0.46f
        val gold = Brush.linearGradient(
            colors = listOf(Color(0xFFFAE1B8), RoyalGold, Color(0xFFF3B059)),
            start = Offset(0f, 0f), end = Offset(w, h)
        )
        val ring = Brush.linearGradient(
            colors = listOf(Color(0xFF82C7B7), Color(0xFFECF0F5), RoyalGold),
            start = Offset(0f, 0f), end = Offset(w, h)
        )
        // astrolabe outer ring
        drawCircle(brush = ring, radius = r, center = c, style = Stroke(width = w * 0.07f))
        // 8-point saffron star
        val star = Path().apply {
            for (i in 0 until 16) {
                val angle = Math.PI * i / 8.0 - Math.PI / 2.0
                val rad = if (i % 2 == 0) r * 0.92f else r * 0.40f
                val x = c.x + (Math.cos(angle) * rad).toFloat()
                val y = c.y + (Math.sin(angle) * rad).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, brush = gold, alpha = 0.92f)
        // night medallion
        drawCircle(color = Color(0xFF0D162F), radius = r * 0.56f, center = c)
        drawCircle(brush = ring, radius = r * 0.56f, center = c, style = Stroke(width = w * 0.045f))
        // R monogram
        val m = r * 0.82f
        val monogram = Path().apply {
            moveTo(c.x - m * 0.34f, c.y + m * 0.42f)
            lineTo(c.x - m * 0.34f, c.y - m * 0.42f)
            lineTo(c.x + m * 0.06f, c.y - m * 0.42f)
            quadraticTo(c.x + m * 0.40f, c.y - m * 0.42f, c.x + m * 0.40f, c.y - m * 0.13f)
            quadraticTo(c.x + m * 0.40f, c.y + m * 0.10f, c.x + m * 0.10f, c.y + m * 0.13f)
            lineTo(c.x - m * 0.08f, c.y + m * 0.13f)
            lineTo(c.x + m * 0.42f, c.y + m * 0.42f)
            lineTo(c.x + m * 0.14f, c.y + m * 0.42f)
            lineTo(c.x - m * 0.20f, c.y + m * 0.10f)
            lineTo(c.x - m * 0.34f, c.y + m * 0.02f)
            close()
        }
        drawPath(monogram, brush = gold)
        // play prism inside the bowl
        drawPath(Path().apply {
            moveTo(c.x - m * 0.14f, c.y - m * 0.30f)
            lineTo(c.x + m * 0.12f, c.y - m * 0.16f)
            lineTo(c.x - m * 0.14f, c.y - m * 0.02f)
            close()
        }, color = Color(0xFF82C7B7))
    }
}

@Composable
fun RokhouSapphireCrest(size: Dp = 34.dp, modifier: Modifier = Modifier) {
    RokhouGoldenCrownIcon(size = size, modifier = modifier)
}

@Composable
fun RokhouRoyalLogo(
    compact: Boolean = false,
    showSubtitle: Boolean = true,
    onClick: (() -> Unit)? = null,
    onOpenAi: (() -> Unit)? = null,
    hasAiAlert: Boolean = false,
    modifier: Modifier = Modifier
) {
    val emblemSize = if (compact) 38.dp else 46.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_rokhou_3d_r_mark),
                contentDescription = "ROKHOU Saffron Sky Emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(emblemSize)
            )
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = "ROKHOU",
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.6.sp,
                    color = SubtleGold,
                    maxLines = 1
                )
                if (showSubtitle) {
                    Text(
                        text = "SAFFRON SKY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        color = Color(0xFFFAE1B8).copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (onOpenAi != null) {
            var aiFocused by remember { mutableStateOf(false) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .onFocusChanged { aiFocused = it.isFocused }
                    .clickable(onClick = onOpenAi)
                    .testTag("header_ai_icon_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF132043),
                                    if (aiFocused) RoyalGold.copy(alpha = 0.45f) else Color(0xFF0E1832)
                                )
                            )
                        )
                        .border(
                            width = if (aiFocused) 1.5.dp else 1.dp,
                            color = if (hasAiAlert) Color(0xFFF4BD68) else RoyalGold.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp)
                        )
                ) {
                    Text(
                        text = "AI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = if (aiFocused) Color(0xFFFBE8C6) else SubtleGold
                    )
                }
            }
        }
    }
}

enum class CompatiblePlatform(
    val title: String,
    val subtitle: String,
    val primaryColor: Color,
    val secondaryColor: Color
) {
    XTREAM("Xtream Codes", "API Live / VOD / EPG", SilverCrisp, CrimsonDeep),
    M3U("M3U / M3U8", "HLS & Playlists locales", SilverText, CrimsonDeep),
    STALKER("Stalker / MAG", "Portail MAC & STB", CrimsonDeep, SilverText),
    MEDIA3("Media3 ExoPlayer", "H.264 / HEVC / DASH", SilverCrisp, CrimsonDeep),
    ANDROID_TV("Android TV", "Télécommande D-Pad", SilverText, CrimsonDeep),
    QR_TRANSFER("QR Transfert", "Téléphone → TV LAN", SilverCrisp, CrimsonDeep);

    companion object {
        fun fromSubscriptionType(type: String): CompatiblePlatform = when (type) {
            SubscriptionType.XTREAM.name -> XTREAM
            SubscriptionType.STALKER.name -> STALKER
            else -> M3U
        }
    }
}

@Composable
fun PlatformVectorEmblem(
    platform: CompatiblePlatform,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(CinemaObsidian, CinemaSurfaceElevated))
            )
            .border(1.dp, SilverBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = this.size.width
            val h = this.size.height
            when (platform) {
                CompatiblePlatform.XTREAM -> {
                    drawLine(platform.primaryColor, Offset(0f, 0f), Offset(w, h), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                    drawLine(platform.secondaryColor, Offset(w, 0f), Offset(0f, h), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                    drawCircle(SubtleGold, radius = w * 0.12f, center = Offset(w / 2f, h / 2f))
                }
                CompatiblePlatform.M3U -> {
                    drawLine(SilverCrisp, Offset(0f, h * 0.2f), Offset(w * 0.55f, h * 0.2f), strokeWidth = h * 0.14f, cap = StrokeCap.Round)
                    drawLine(SilverText, Offset(0f, h * 0.5f), Offset(w * 0.45f, h * 0.5f), strokeWidth = h * 0.14f, cap = StrokeCap.Round)
                    drawLine(CrimsonDeep, Offset(0f, h * 0.8f), Offset(w * 0.55f, h * 0.8f), strokeWidth = h * 0.14f, cap = StrokeCap.Round)
                    val p = Path().apply {
                        moveTo(w * 0.62f, h * 0.25f)
                        lineTo(w, h * 0.5f)
                        lineTo(w * 0.62f, h * 0.75f)
                        close()
                    }
                    drawPath(p, color = SilverCrisp)
                }
                CompatiblePlatform.STALKER -> {
                    drawCircle(platform.primaryColor, radius = w * 0.38f, style = Stroke(width = w * 0.14f))
                    drawCircle(SilverCrisp, radius = w * 0.15f)
                }
                CompatiblePlatform.MEDIA3 -> {
                    val p = Path().apply {
                        moveTo(w * 0.2f, h * 0.12f)
                        lineTo(w * 0.88f, h * 0.5f)
                        lineTo(w * 0.2f, h * 0.88f)
                        close()
                    }
                    drawPath(p, color = SilverCrisp)
                    drawRect(CrimsonDeep, topLeft = Offset(w * 0.1f, h * 0.12f), size = Size(w * 0.08f, h * 0.76f))
                }
                CompatiblePlatform.ANDROID_TV -> {
                    drawRoundRect(
                        color = SilverCrisp,
                        topLeft = Offset(w * 0.06f, h * 0.22f),
                        size = Size(w * 0.88f, h * 0.58f),
                        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                        style = Stroke(width = w * 0.11f)
                    )
                    drawLine(CrimsonDeep, Offset(w * 0.3f, h * 0.9f), Offset(w * 0.7f, h * 0.9f), strokeWidth = h * 0.11f, cap = StrokeCap.Round)
                }
                CompatiblePlatform.QR_TRANSFER -> {
                    val sq = w * 0.34f
                    drawRect(SilverCrisp, topLeft = Offset(0f, 0f), size = Size(sq, sq), style = Stroke(w * 0.1f))
                    drawRect(SilverCrisp, topLeft = Offset(w - sq, 0f), size = Size(sq, sq), style = Stroke(w * 0.1f))
                    drawRect(SilverCrisp, topLeft = Offset(0f, h - sq), size = Size(sq, sq), style = Stroke(w * 0.1f))
                    drawRect(CrimsonDeep, topLeft = Offset(w * 0.56f, h * 0.56f), size = Size(sq, sq))
                }
            }
        }
    }
}

@Composable
fun PlatformLogoChip(
    platform: CompatiblePlatform,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CinemaSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(1.dp, SilverBorder, RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            PlatformVectorEmblem(platform = platform, size = 30.dp)
            Column(modifier = Modifier.padding(end = 4.dp)) {
                Text(
                    text = platform.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverCrisp,
                    maxLines = 1
                )
                Text(
                    text = platform.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CompatiblePlatformsStrip(modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(CompatiblePlatform.entries) { platform ->
            PlatformLogoChip(platform = platform)
        }
    }
}

enum class RubricVisualSpec(
    val key: String,
    val icon: ImageVector,
    val bannerDrawableRes: Int,
    val badgeTag: String
) {
    HOME("HOME", Icons.Default.Home, R.drawable.img_hero_royal_1797342859077, "PORTAIL ROYAL"),
    LIVE_TV("LIVE_TV", Icons.Default.LiveTv, R.drawable.img_lounge_royal_1797344426268, "DIRECT HD"),
    MOVIES("MOVIES", Icons.Default.Movie, R.drawable.img_cinema_royal_1797344424394, "CINÉMA VOD"),
    SERIES("SERIES", Icons.Default.Tv, R.drawable.img_cinema_royal_1797344424394, "SÉRIES & SAISONS"),
    SPORT("SPORT", Icons.Default.SportsSoccer, R.drawable.img_sport_royal_1797342861535, "ARÈNE SPORT"),
    KIDS("KIDS", Icons.Default.ChildCare, R.drawable.img_kids_royal_1797342862312, "UNIVERS KIDS"),
    REPLAY("REPLAY", Icons.Default.Replay, R.drawable.img_cinema_royal_1797344424394, "CATCH-UP TV"),
    FAVORITES("FAVORITES", Icons.Default.Favorite, R.drawable.img_lounge_royal_1797344426268, "COLLECTION"),
    HISTORY("HISTORY", Icons.Default.History, R.drawable.img_hero_royal_1797342859077, "REPRISE"),
    SEARCH("SEARCH", Icons.Default.Search, R.drawable.img_lounge_royal_1797344426268, "INDEX GLOBAL"),
    SUBSCRIPTIONS("SUBSCRIPTIONS", Icons.Default.Subscriptions, R.drawable.img_hero_royal_1797342859077, "MULTI-SOURCES"),
    STORE("STORE", Icons.Default.ShoppingBag, R.drawable.img_lounge_royal_1797344426268, "LICENCES PRO"),
    SETTINGS("SETTINGS", Icons.Default.Settings, R.drawable.img_lounge_royal_1797344426268, "SYSTÈME"),
    SUPPORT("SUPPORT", Icons.Default.SupportAgent, R.drawable.img_hero_royal_1797342859077, "DIAGNOSTIC"),
    QR_TRANSFER("QR_TRANSFER", Icons.Default.QrCode2, R.drawable.img_lounge_royal_1797344426268, "PONT LAN QR"),
    ADMIN("ADMIN", Icons.Default.AdminPanelSettings, R.drawable.img_hero_royal_1797342859077, "CONSOLE SÉCURISÉE"),
    WORLD("WORLD", Icons.Default.Public, R.drawable.royal_world_backdrop_1797346299264, "STREMIO & WORLD"),
    DAILY_WORLD("DAILY_WORLD", Icons.Default.Public, R.drawable.img_bg_daily_world_1797594976004, "DAILY WORLD • INFOS"),
    COUNTRIES("COUNTRIES", Icons.Default.Flag, R.drawable.royal_world_backdrop_1797346299264, "CLASSEMENT PAYS"),
    RADIO("RADIO", Icons.Default.Radio, R.drawable.img_bg_radio_studio_1797594975360, "RADIOS & CORAN FM"),
    QURAN("QURAN", Icons.Default.AutoStories, R.drawable.royal_sacred_backdrop_1797346294602, "CORAN NUMÉRIQUE"),
    RAMADAN("RAMADAN", Icons.Default.NightsStay, R.drawable.img_bg_ramadan_night_1797594975257, "CALENDRIER RAMADAN"),
    GAMES("GAMES", Icons.Default.SportsEsports, R.drawable.img_bg_games_arena_1797594973076, "DIVERTISSEMENTS"),
    DOCUMENTARY("DOCUMENTARY", Icons.Default.Explore, R.drawable.img_bg_documentary_1797594974313, "DOCUMENTAIRES & SAVOIR")
}

@Composable
fun StreamingPlatformShortcutsRow(
    platforms: List<StreamingPlatformEntry>,
    onSelectPlatform: (StreamingPlatformEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    StreamingPlatformLogosRow(
        platforms = platforms,
        onSelectPlatform = onSelectPlatform,
        modifier = modifier
    )
}

@Composable
fun StreamingPlatformBadgeIcon(
    platformId: String,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val (bgColor, accentColor, monogram) = when (platformId) {
        "netflix" -> Triple(Color(0xFF0E1321), Color(0xFFE66418), "N")
        "prime_video" -> Triple(Color(0xFF0F1524), Color(0xFF184BC1), "PV")
        "disney_plus" -> Triple(Color(0xFF0D162F), Color(0xFFA5C7E9), "D+")
        "shahid" -> Triple(Color(0xFF0F1524), Color(0xFF26A285), "SH")
        "starzplay" -> Triple(Color(0xFF3B2709), Color(0xFFEBA83E), "SP")
        "osn_plus" -> Triple(Color(0xFF131A35), Color(0xFF6480DD), "O+")
        "tod" -> Triple(Color(0xFF0F1934), Color(0xFF4FE2D4), "TOD")
        "max" -> Triple(Color(0xFF0F1524), Color(0xFFA5C7E9), "MAX")
        "apple_tv" -> Triple(Color(0xFF4F6687), SilverCrisp, "TV+")
        "paramount_plus" -> Triple(Color(0xFF0E1832), SilverText, "P+")
        "hulu" -> Triple(Color(0xFF0F1524), Color(0xFF35C9A6), "h")
        "peacock" -> Triple(Color(0xFF4F6687), SubtleGold, "PK")
        "crunchyroll" -> Triple(Color(0xFF0F1524), Color(0xFFEA9E3C), "CR")
        "youtube" -> Triple(Color(0xFF0F1524), Color(0xFFEC671A), "YT")
        else -> Triple(CinemaSurfaceElevated, SilverCrisp, "TV")
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.2.dp, accentColor.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = monogram,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accentColor
        )
    }
}

@Composable
fun StreamingPlatformShortcutChip(
    platform: StreamingPlatformEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        color = if (isFocused) CrimsonDeep.copy(alpha = 0.92f) else CinemaSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(50),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) SilverCrisp else SilverBorder,
                shape = RoundedCornerShape(50)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .testTag("platform_shortcut_${platform.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            StreamingPlatformBadgeIcon(platformId = platform.id, size = 30.dp)
            Column(modifier = Modifier.padding(end = 4.dp)) {
                Text(
                    text = platform.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverCrisp,
                    maxLines = 1
                )
                Text(
                    text = if (platform.isInstalled) "Installée" else platform.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (platform.isInstalled) SubtleGold else SilverMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun RubricEmblemIcon(
    spec: RubricVisualSpec,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(listOf(CrimsonDeep, CinemaNoir))
            )
            .border(1.dp, SilverBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = spec.badgeTag,
            tint = SilverCrisp,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun RubricIdentityBanner(
    spec: RubricVisualSpec,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(CrimsonGlow.copy(alpha = 0.55f), SilverBorder, SubtleGold.copy(alpha = 0.45f))
                ),
                shape = RoundedCornerShape(26.dp)
            )
    ) {
        SampledBackdropImage(
            resId = spec.bannerDrawableRes,
            contentDescription = title,
            reqWidth = 640,
            reqHeight = 200,
            alpha = 0.42f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(RoyalGradients.HeroOverlay)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RubricEmblemIcon(spec = spec, size = 46.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    color = CrimsonDeep,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(0.8.dp, SubtleGold.copy(alpha = 0.4f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = spec.badgeTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = SilverCrisp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingAction != null) {
                Spacer(Modifier.width(4.dp))
                trailingAction()
            }
        }
    }
}
