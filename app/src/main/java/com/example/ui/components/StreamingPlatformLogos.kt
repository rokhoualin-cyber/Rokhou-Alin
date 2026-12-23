package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.data.services.StreamingPlatformEntry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class PlatformBrandTheme(
    val bgTop: Color,
    val bgBottom: Color,
    val glow: Color,
    val accent: Color
)

data class PlatformSubscriptionMatch(
    val channels: List<ChannelEntity>,
    val movies: List<VodEntity>,
    val series: List<SeriesEntity>
) {
    val totalCount: Int get() = channels.size + movies.size + series.size
    val isEmpty: Boolean get() = totalCount == 0
}

object PlatformSubscriptionMatcher {

    fun brandTheme(platformId: String): PlatformBrandTheme = when (platformId) {
        "netflix" -> PlatformBrandTheme(
            bgTop = Color(0xFF1D0608),
            bgBottom = Color(0xFF0A0406),
            glow = Color(0xFFE50914),
            accent = Color(0xFFFF3B45)
        )
        "prime_video" -> PlatformBrandTheme(
            bgTop = Color(0xFF061B29),
            bgBottom = Color(0xFF050B14),
            glow = Color(0xFF00A8E1),
            accent = Color(0xFF3ECBFF)
        )
        "disney_plus" -> PlatformBrandTheme(
            bgTop = Color(0xFF0A1B4D),
            bgBottom = Color(0xFF04091E),
            glow = Color(0xFF1A6BFF),
            accent = Color(0xFF63D2FF)
        )
        "shahid" -> PlatformBrandTheme(
            bgTop = Color(0xFF042B24),
            bgBottom = Color(0xFF030D0D),
            glow = Color(0xFF00C896),
            accent = Color(0xFF45EBB8)
        )
        "starzplay" -> PlatformBrandTheme(
            bgTop = Color(0xFF281904),
            bgBottom = Color(0xFF0B0702),
            glow = Color(0xFFF5A623),
            accent = Color(0xFFFFCF6E)
        )
        "osn_plus" -> PlatformBrandTheme(
            bgTop = Color(0xFF1C0C3A),
            bgBottom = Color(0xFF080414),
            glow = Color(0xFF8B5CF6),
            accent = Color(0xFFC4B5FD)
        )
        "tod" -> PlatformBrandTheme(
            bgTop = Color(0xFF160B36),
            bgBottom = Color(0xFF070412),
            glow = Color(0xFF00D1B2),
            accent = Color(0xFF66FFE8)
        )
        "max" -> PlatformBrandTheme(
            bgTop = Color(0xFF12104F),
            bgBottom = Color(0xFF05061B),
            glow = Color(0xFF4A5BFF),
            accent = Color(0xFF9EA8FF)
        )
        "apple_tv" -> PlatformBrandTheme(
            bgTop = Color(0xFF1A1D24),
            bgBottom = Color(0xFF080A0E),
            glow = Color(0xFFD8DEE9),
            accent = Color(0xFFFFFFFF)
        )
        "paramount_plus" -> PlatformBrandTheme(
            bgTop = Color(0xFF062052),
            bgBottom = Color(0xFF040B21),
            glow = Color(0xFF0064FF),
            accent = Color(0xFF6FB0FF)
        )
        "hulu" -> PlatformBrandTheme(
            bgTop = Color(0xFF052417),
            bgBottom = Color(0xFF040D09),
            glow = Color(0xFF1CE783),
            accent = Color(0xFF49FFAA)
        )
        "peacock" -> PlatformBrandTheme(
            bgTop = Color(0xFF141724),
            bgBottom = Color(0xFF06070D),
            glow = Color(0xFF64B5F6),
            accent = Color(0xFFFFD54F)
        )
        "crunchyroll" -> PlatformBrandTheme(
            bgTop = Color(0xFF281205),
            bgBottom = Color(0xFF0D0604),
            glow = Color(0xFFF47521),
            accent = Color(0xFFFF9B54)
        )
        "youtube" -> PlatformBrandTheme(
            bgTop = Color(0xFF260608),
            bgBottom = Color(0xFF0D0304),
            glow = Color(0xFFFF0000),
            accent = Color(0xFFFF5252)
        )
        else -> PlatformBrandTheme(
            bgTop = Color(0xFF101936),
            bgBottom = Color(0xFF060916),
            glow = Color(0xFF4FC3F7),
            accent = Color(0xFF81D4FA)
        )
    }

    private fun keywordsFor(platformId: String): Pair<List<String>, List<String>> {
        // Pair(primaryKeywords, shortWordBoundaryTokens)
        return when (platformId) {
            "netflix" -> listOf("netflix", "net flix") to listOf("nfx", "nf")
            "prime_video" -> listOf("prime video", "primevideo", "amazon prime", "amazon", "prime") to listOf("amzn")
            "disney_plus" -> listOf("disney", "disney+", "pixar", "marvel", "star wars", "national geographic", "nat geo", "natgeo") to emptyList()
            "shahid" -> listOf("shahid", "mbc", "شاهد") to emptyList()
            "starzplay" -> listOf("starzplay", "starz play", "starz") to emptyList()
            "osn_plus" -> listOf("osn+", "osn plus", "osn") to emptyList()
            "tod" -> listOf("tod tv", "bein", "beIN") to listOf("tod")
            "max" -> listOf("hbo max", "hbomax", "hbo", "warner", "warner bros") to listOf("max", "dc")
            "apple_tv" -> listOf("apple tv", "appletv", "apple original", "apple") to listOf("atv", "atv+")
            "paramount_plus" -> listOf("paramount", "paramount+", "showtime", "cbs") to emptyList()
            "hulu" -> listOf("hulu") to listOf("fx", "abc")
            "peacock" -> listOf("peacock", "nbcuniversal", "nbc", "universal") to emptyList()
            "crunchyroll" -> listOf("crunchyroll", "anime", "animé", "manga", "japanim") to emptyList()
            "youtube" -> listOf("youtube", "you tube") to listOf("yt", "ytb")
            else -> listOf(platformId.replace("_", " ")) to emptyList()
        }
    }

    private val wordBoundaryCache = mutableMapOf<String, Regex>()

    private fun matchesText(raw: String, primary: List<String>, shortTokens: List<String>): Boolean {
        if (raw.isBlank()) return false
        val lower = raw.lowercase()
        if (primary.any { lower.contains(it) }) return true
        return shortTokens.any { token ->
            val regex = wordBoundaryCache.getOrPut(token) {
                Regex("(^|[^a-z0-9])${Regex.escape(token)}([^a-z0-9]|$)")
            }
            regex.containsMatchIn(lower)
        }
    }

    fun matchSubscriptionContent(
        platformId: String,
        channels: List<ChannelEntity>,
        movies: List<VodEntity>,
        series: List<SeriesEntity>,
        limitPerType: Int = 24
    ): PlatformSubscriptionMatch {
        val (primary, shortTokens) = keywordsFor(platformId)
        val matchedChannels = channels.filter { ch ->
            matchesText(ch.name, primary, shortTokens) ||
                matchesText(ch.category, primary, shortTokens) ||
                matchesText(ch.bouquet, primary, shortTokens)
        }.take(limitPerType)

        val matchedMovies = movies.filter { m ->
            matchesText(m.title, primary, shortTokens) ||
                matchesText(m.genre, primary, shortTokens)
        }.take(limitPerType)

        val matchedSeries = series.filter { s ->
            matchesText(s.title, primary, shortTokens) ||
                matchesText(s.genre, primary, shortTokens)
        }.take(limitPerType)

        return PlatformSubscriptionMatch(
            channels = matchedChannels,
            movies = matchedMovies,
            series = matchedSeries
        )
    }
}

/**
 * Pure, authentic logo-only shortcut strip for the Home Screen.
 * Zero subtitles or status clutter inside tiles; focused tile gets the
 * signature orbiting golden glow ring.
 */
@Composable
fun StreamingPlatformLogosRow(
    platforms: List<StreamingPlatformEntry>,
    onSelectPlatform: (StreamingPlatformEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.focusGroup().testTag("streaming_platforms_strip"),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(platforms, key = { it.id }) { platform ->
            StreamingPlatformLogoTile(
                platform = platform,
                onClick = { onSelectPlatform(platform) }
            )
        }
    }
}

@Composable
fun StreamingPlatformLogoTile(
    platform: StreamingPlatformEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = remember(platform.id) { PlatformSubscriptionMatcher.brandTheme(platform.id) }
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.12f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "platform_logo_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .width(108.dp)
            .height(54.dp)
            .then(
                if (isFocused) {
                    Modifier.orbitingGoldenFocusGlow(
                        focused = true,
                        cornerRadius = 14.dp,
                        strokeWidth = 2.dp
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .semantics { contentDescription = platform.name }
            .testTag("platform_shortcut_${platform.id}")
    ) {
        if (isFocused) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            brand.glow.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.width * 0.55f
                    ),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.5f, size.height * 0.5f)
                )
            }
        }
        StreamingPlatformLogoMark(
            platformId = platform.id,
            compact = true
        )
    }
}

/**
 * Dramatic animated logo reveal card shown when the user taps any platform shortcut
 * to enter their linked subscription content.
 */
@Composable
fun PlatformHeroLogoBanner(
    platform: StreamingPlatformEntry,
    activeSubscriptionName: String?,
    totalMatches: Int,
    modifier: Modifier = Modifier
) {
    val brand = remember(platform.id) { PlatformSubscriptionMatcher.brandTheme(platform.id) }
    val entranceScale = remember(platform.id) { Animatable(0.76f) }
    LaunchedEffect(platform.id) {
        entranceScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "platform_hero_pulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.26f,
        targetValue = 0.46f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "platform_glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(brand.bgTop, brand.bgBottom, brand.bgTop.copy(alpha = 0.88f))
                )
            )
            .testTag("platform_logo_reveal_banner"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(brand.glow.copy(alpha = glowPulse), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.46f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.5f, size.height * 0.46f)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(modifier = Modifier.scale(entranceScale.value)) {
                StreamingPlatformLogoMark(
                    platformId = platform.id,
                    compact = false
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                color = Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (activeSubscriptionName != null) Color(0xFF4ADE80) else Color(0xFFFBBF24))
                    )
                    Icon(
                        imageVector = Icons.Rounded.Subscriptions,
                        contentDescription = null,
                        tint = brand.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (activeSubscriptionName != null) {
                            if (totalMatches > 0) {
                                "$activeSubscriptionName • $totalMatches éléments"
                            } else {
                                "مرتبط باشتراك: $activeSubscriptionName"
                            }
                        } else {
                            "ربط باشتراك IPTV"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Custom vector + typographic brand logos for all 10 streaming platforms.
 * Crisp at both compact tile size (Home screen) and large hero size (Sheet reveal).
 */
@Composable
fun StreamingPlatformLogoMark(
    platformId: String,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val scale = if (compact) 1f else 1.48f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.scale(scale)
    ) {
        when (platformId) {
            "netflix" -> NetflixLogoMark()
            "prime_video" -> PrimeVideoLogoMark()
            "disney_plus" -> DisneyPlusLogoMark()
            "shahid" -> ShahidLogoMark()
            "starzplay" -> StarzplayLogoMark()
            "osn_plus" -> OsnPlusLogoMark()
            "tod" -> TodLogoMark()
            "max" -> MaxLogoMark()
            "apple_tv" -> AppleTvLogoMark()
            "paramount_plus" -> ParamountPlusLogoMark()
            "hulu" -> HuluLogoMark()
            "peacock" -> PeacockLogoMark()
            "crunchyroll" -> CrunchyrollLogoMark()
            "youtube" -> YouTubeLogoMark()
            else -> Text(
                text = platformId.uppercase(),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun ShahidLogoMark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.size(16.dp)) {
            drawCircle(
                brush = Brush.linearGradient(listOf(Color(0xFF00D2A0), Color(0xFF0088FF)))
            )
            val tri = Path().apply {
                moveTo(size.width * 0.36f, size.height * 0.28f)
                lineTo(size.width * 0.72f, size.height * 0.5f)
                lineTo(size.width * 0.36f, size.height * 0.72f)
                close()
            }
            drawPath(tri, Color.White)
        }
        Text(
            text = "SHAHID",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun StarzplayLogoMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "STARZ",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp
        )
        Text(
            text = "PLAY",
            color = Color(0xFFF5A623),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun OsnPlusLogoMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "OSN",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp
        )
        Text(
            text = "+",
            color = Color(0xFFA78BFA),
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun TodLogoMark() {
    Text(
        text = "TOD",
        color = Color(0xFF34F5D5),
        fontSize = 22.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 2.5.sp
    )
}

@Composable
private fun NetflixLogoMark() {
    Canvas(modifier = Modifier.size(width = 30.dp, height = 38.dp)) {
        val w = size.width
        val h = size.height
        val bar = w * 0.27f

        // Left vertical ribbon (darker crimson)
        drawRect(
            color = Color(0xFFB1060F),
            topLeft = Offset(0f, 0f),
            size = Size(bar, h)
        )
        // Right vertical ribbon (darker crimson)
        drawRect(
            color = Color(0xFFB1060F),
            topLeft = Offset(w - bar, 0f),
            size = Size(bar, h)
        )
        // Fold shadow behind diagonal ribbon
        val shadowPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(bar, 0f)
            lineTo(w, h)
            lineTo(w - bar, h)
            close()
        }
        drawPath(path = shadowPath, color = Color(0x66000000))
        // Bright front diagonal ribbon
        val diagPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(bar, 0f)
            lineTo(w, h)
            lineTo(w - bar, h)
            close()
        }
        drawPath(
            path = diagPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFF1A24), Color(0xFFE50914)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
    }
}

@Composable
private fun PrimeVideoLogoMark() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "prime",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp,
            lineHeight = 18.sp
        )
        Canvas(modifier = Modifier.size(width = 58.dp, height = 13.dp)) {
            val w = size.width
            val h = size.height
            val smile = Path().apply {
                moveTo(w * 0.08f, h * 0.22f)
                quadraticTo(w * 0.50f, h * 1.15f, w * 0.88f, h * 0.30f)
            }
            drawPath(
                path = smile,
                color = Color(0xFF00A8E1),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            // Arrow tip
            val tip = Path().apply {
                moveTo(w * 0.80f, h * 0.14f)
                lineTo(w * 0.92f, h * 0.25f)
                lineTo(w * 0.84f, h * 0.62f)
            }
            drawPath(
                path = tip,
                color = Color(0xFF00A8E1),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun DisneyPlusLogoMark() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = 96.dp, height = 42.dp)
    ) {
        // Sweeping luminous arc above Disney+
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val arc = Path().apply {
                moveTo(w * 0.08f, h * 0.56f)
                quadraticTo(w * 0.52f, -h * 0.08f, w * 0.87f, h * 0.44f)
            }
            drawPath(
                path = arc,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0x0063D2FF), Color(0xFF7BE0FF), Color(0xFFFFFFFF))
                ),
                style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
            )
            // Sparkle at end of arc
            drawCircle(
                color = Color(0xFF8BE4FF),
                radius = 2.5.dp.toPx(),
                center = Offset(w * 0.87f, h * 0.44f)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Text(
                text = "Disney",
                color = Color.White,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = 0.2.sp
            )
            Text(
                text = "+",
                color = Color(0xFF63D2FF),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                modifier = Modifier.padding(start = 1.dp)
            )
        }
    }
}

@Composable
private fun MaxLogoMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "m",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp
        )
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "a",
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )
            // Signature Max subtle center pupil dot inside 'a'
            Canvas(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(5.dp)
            ) {
                drawCircle(color = Color(0xFF7B88FF))
            }
        }
        Text(
            text = "x",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp
        )
    }
}

@Composable
private fun AppleTvLogoMark() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 18.dp, height = 22.dp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            val w = size.width
            val h = size.height
            // Leaf
            val leaf = Path().apply {
                moveTo(w * 0.50f, h * 0.22f)
                quadraticTo(w * 0.54f, h * 0.04f, w * 0.72f, h * 0.02f)
                quadraticTo(w * 0.68f, h * 0.20f, w * 0.50f, h * 0.22f)
                close()
            }
            drawPath(leaf, color = Color.White)
            // Rounded apple silhouette
            val body = Path().apply {
                moveTo(w * 0.50f, h * 0.28f)
                cubicTo(w * 0.22f, h * 0.16f, 0f, h * 0.42f, w * 0.12f, h * 0.74f)
                cubicTo(w * 0.20f, h * 0.96f, w * 0.36f, h * 1.00f, w * 0.50f, h * 0.92f)
                cubicTo(w * 0.64f, h * 1.00f, w * 0.80f, h * 0.96f, w * 0.88f, h * 0.74f)
                cubicTo(w * 0.98f, h * 0.48f, w * 0.80f, h * 0.18f, w * 0.50f, h * 0.28f)
                close()
            }
            drawPath(body, color = Color.White)
            // True transparent bite cutout
            drawCircle(
                color = Color.Transparent,
                radius = w * 0.19f,
                center = Offset(w * 0.92f, h * 0.50f),
                blendMode = BlendMode.Clear
            )
        }
        Text(
            text = "tv+",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
    }
}

@Composable
private fun ParamountPlusLogoMark() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(modifier = Modifier.size(width = 34.dp, height = 30.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val cy = h * 0.56f
            val ringR = w * 0.42f

            // Ring of stars around the peak
            for (i in 0 until 11) {
                val angle = (-195 + i * 21) * PI / 180.0
                val sx = cx + (cos(angle) * ringR).toFloat()
                val sy = cy + (sin(angle) * ringR * 0.92f).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = 1.4.dp.toPx(),
                    center = Offset(sx, sy)
                )
            }
            // Mountain peak
            val mountain = Path().apply {
                moveTo(w * 0.16f, h * 0.90f)
                lineTo(w * 0.46f, h * 0.28f)
                lineTo(w * 0.58f, h * 0.56f)
                lineTo(w * 0.66f, h * 0.44f)
                lineTo(w * 0.86f, h * 0.90f)
                close()
            }
            drawPath(
                path = mountain,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFF8CC2FF))
                )
            )
        }
        Text(
            text = "+",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun HuluLogoMark() {
    Text(
        text = "hulu",
        color = Color(0xFF1CE783),
        fontSize = 24.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.8).sp
    )
}

@Composable
private fun PeacockLogoMark() {
    val dotColors = listOf(
        Color(0xFFFFD54F), Color(0xFF4CAF50),
        Color(0xFFFF9800), Color(0xFF2196F3),
        Color(0xFFE53935), Color(0xFF8E24AA)
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "peacock",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp
        )
        Canvas(modifier = Modifier.size(width = 12.dp, height = 22.dp)) {
            val colGap = size.width * 0.56f
            val rowGap = size.height * 0.34f
            val r = 2.6.dp.toPx()
            dotColors.forEachIndexed { idx, col ->
                val c = idx % 2
                val row = idx / 2
                drawCircle(
                    color = col,
                    radius = r,
                    center = Offset(r + c * colGap, r + row * rowGap)
                )
            }
        }
    }
}

@Composable
private fun CrunchyrollLogoMark() {
    Canvas(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.46f
        // Signature orange ring
        drawCircle(
            color = Color(0xFFF47521),
            radius = outerR,
            center = Offset(cx, cy)
        )
        // True transparent offset cutout creating the crescent eye
        drawCircle(
            color = Color.Transparent,
            radius = outerR * 0.72f,
            center = Offset(cx + outerR * 0.14f, cy + outerR * 0.08f),
            blendMode = BlendMode.Clear
        )
        // Crisp orange pupil
        drawCircle(
            color = Color(0xFFF47521),
            radius = outerR * 0.40f,
            center = Offset(cx + outerR * 0.05f, cy + outerR * 0.04f)
        )
        // True transparent gleam cutout
        drawCircle(
            color = Color.Transparent,
            radius = outerR * 0.14f,
            center = Offset(cx + outerR * 0.18f, cy - outerR * 0.08f),
            blendMode = BlendMode.Clear
        )
    }
}

@Composable
private fun YouTubeLogoMark() {
    Canvas(modifier = Modifier.size(width = 46.dp, height = 32.dp)) {
        drawRoundRect(
            color = Color(0xFFFF0000),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
        )
        val cx = size.width / 2f
        val cy = size.height / 2f
        val tri = Path().apply {
            moveTo(cx - 5.dp.toPx(), cy - 6.5.dp.toPx())
            lineTo(cx + 8.dp.toPx(), cy)
            lineTo(cx - 5.dp.toPx(), cy + 6.5.dp.toPx())
            close()
        }
        drawPath(path = tri, color = Color.White)
    }
}
