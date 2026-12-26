package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.theme.RoyalPurpleGlow
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Curated per-screen chromatic spectral aura palette (zero black, zero crimson).
 * Every destination smoothly morphs the entire app's ambient aurora, glass rims,
 * active navigation glow, and banner highlights into its own signature mood.
 */
@Immutable
data class SpectralPalette(
    val id: String,
    val canvasTop: Color,
    val canvasBottom: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val prismAccent: Color,
    val ribbonAlpha: Float = 0.24f
) {
    fun rimBrush(alphaScale: Float = 1f): Brush = Brush.linearGradient(
        colors = listOf(
            primaryGlow.copy(alpha = (0.78f * alphaScale).coerceIn(0f, 1f)),
            prismAccent.copy(alpha = (0.48f * alphaScale).coerceIn(0f, 1f)),
            secondaryGlow.copy(alpha = (0.68f * alphaScale).coerceIn(0f, 1f))
        )
    )

    fun glassCardBrush(highlight: Boolean = false): Brush = if (highlight) {
        Brush.linearGradient(
            colors = listOf(
                primaryGlow.copy(alpha = 0.34f),
                RoyalCanvas.copy(alpha = 0.72f),
                secondaryGlow.copy(alpha = 0.36f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                canvasTop.copy(alpha = 0.56f),
                RoyalCanvas.copy(alpha = 0.66f),
                canvasBottom.copy(alpha = 0.62f)
            )
        )
    }
}

val LocalSpectralPalette = compositionLocalOf {
    SpectralThemeRegistry.paletteFor("HOME")
}

object SpectralThemeRegistry {
    private val homePalette = SpectralPalette(
        id = "HOME",
        canvasTop = RoyalBlueDeep,
        canvasBottom = Color(0xFF281D6B),
        primaryGlow = SkyBlueGlow,
        secondaryGlow = Color(0xFFA78BFA),
        prismAccent = SoftGold,
        ribbonAlpha = 0.28f
    )
    private val livePalette = SpectralPalette(
        id = "LIVE_TV",
        canvasTop = Color(0xFF0C2E7A),
        canvasBottom = Color(0xFF173D9E),
        primaryGlow = Color(0xFF22D3EE),
        secondaryGlow = Color(0xFF60A5FA),
        prismAccent = Color(0xFFE0F2FE),
        ribbonAlpha = 0.27f
    )
    private val moviesPalette = SpectralPalette(
        id = "MOVIES",
        canvasTop = Color(0xFF1B237A),
        canvasBottom = Color(0xFF3E1C7A),
        primaryGlow = Color(0xFFC084FC),
        secondaryGlow = Color(0xFF38BDF8),
        prismAccent = SoftGold,
        ribbonAlpha = 0.29f
    )
    private val seriesPalette = SpectralPalette(
        id = "SERIES",
        canvasTop = Color(0xFF1E2278),
        canvasBottom = Color(0xFF43217E),
        primaryGlow = Color(0xFFA855F7),
        secondaryGlow = Color(0xFF67E8F9),
        prismAccent = Color(0xFFF3E8FF),
        ribbonAlpha = 0.28f
    )
    private val sportPalette = SpectralPalette(
        id = "SPORT",
        canvasTop = Color(0xFF0B326E),
        canvasBottom = Color(0xFF144B7D),
        primaryGlow = Color(0xFF2DD4BF),
        secondaryGlow = Color(0xFF38BDF8),
        prismAccent = Color(0xFF818CF8),
        ribbonAlpha = 0.30f
    )
    private val kidsPalette = SpectralPalette(
        id = "KIDS",
        canvasTop = Color(0xFF1B358D),
        canvasBottom = Color(0xFF462A8F),
        primaryGlow = Color(0xFF67E8F9),
        secondaryGlow = Color(0xFFD8B4FE),
        prismAccent = Color(0xFFFDE68A),
        ribbonAlpha = 0.30f
    )
    private val docPalette = SpectralPalette(
        id = "DOCUMENTARY",
        canvasTop = Color(0xFF0E3473),
        canvasBottom = Color(0xFF1B3E78),
        primaryGlow = Color(0xFF5EEAD4),
        secondaryGlow = Color(0xFF7DD3FC),
        prismAccent = SoftGold,
        ribbonAlpha = 0.26f
    )
    private val replayPalette = SpectralPalette(
        id = "REPLAY",
        canvasTop = Color(0xFF172C7E),
        canvasBottom = Color(0xFF332075),
        primaryGlow = Color(0xFF818CF8),
        secondaryGlow = Color(0xFF38BDF8),
        prismAccent = Color(0xFFC4B5FD),
        ribbonAlpha = 0.26f
    )
    private val worldPalette = SpectralPalette(
        id = "WORLD",
        canvasTop = Color(0xFF0D2D75),
        canvasBottom = Color(0xFF20388F),
        primaryGlow = Color(0xFF38BDF8),
        secondaryGlow = Color(0xFF2DD4BF),
        prismAccent = Color(0xFFE0E7FF),
        ribbonAlpha = 0.27f
    )
    private val dailyWorldPalette = SpectralPalette(
        id = "DAILY_WORLD",
        canvasTop = Color(0xFF102E78),
        canvasBottom = Color(0xFF22337A),
        primaryGlow = Color(0xFF7DD3FC),
        secondaryGlow = Color(0xFF818CF8),
        prismAccent = SoftGold,
        ribbonAlpha = 0.25f
    )
    private val countriesPalette = SpectralPalette(
        id = "COUNTRIES",
        canvasTop = Color(0xFF112C76),
        canvasBottom = Color(0xFF2B2475),
        primaryGlow = Color(0xFF60A5FA),
        secondaryGlow = Color(0xFFA78BFA),
        prismAccent = Color(0xFFFDE68A),
        ribbonAlpha = 0.25f
    )
    private val radioPalette = SpectralPalette(
        id = "RADIO",
        canvasTop = Color(0xFF172676),
        canvasBottom = Color(0xFF391F78),
        primaryGlow = Color(0xFF67E8F9),
        secondaryGlow = Color(0xFFC084FC),
        prismAccent = Color(0xFFE2E8F0),
        ribbonAlpha = 0.28f
    )
    private val quranPalette = SpectralPalette(
        id = "QURAN",
        canvasTop = Color(0xFF0C2E6E),
        canvasBottom = Color(0xFF1B356E),
        primaryGlow = Color(0xFF5EEAD4),
        secondaryGlow = SoftGold,
        prismAccent = Color(0xFFBAE6FD),
        ribbonAlpha = 0.25f
    )
    private val ramadanPalette = SpectralPalette(
        id = "RAMADAN",
        canvasTop = Color(0xFF14246E),
        canvasBottom = Color(0xFF2D1E6E),
        primaryGlow = SoftGold,
        secondaryGlow = Color(0xFF818CF8),
        prismAccent = Color(0xFF7DD3FC),
        ribbonAlpha = 0.28f
    )
    private val gamesPalette = SpectralPalette(
        id = "GAMES",
        canvasTop = Color(0xFF182680),
        canvasBottom = Color(0xFF471F85),
        primaryGlow = Color(0xFF22D3EE),
        secondaryGlow = Color(0xFFD946EF).copy(alpha = 0.85f),
        prismAccent = Color(0xFFA78BFA),
        ribbonAlpha = 0.30f
    )
    private val subscriptionsPalette = SpectralPalette(
        id = "SUBSCRIPTIONS",
        canvasTop = Color(0xFF0F2E7D),
        canvasBottom = Color(0xFF242478),
        primaryGlow = Color(0xFF38BDF8),
        secondaryGlow = Color(0xFF8B5CF6),
        prismAccent = SoftGold,
        ribbonAlpha = 0.26f
    )
    private val favoritesPalette = SpectralPalette(
        id = "FAVORITES",
        canvasTop = Color(0xFF19297B),
        canvasBottom = Color(0xFF3A1E7A),
        primaryGlow = Color(0xFFC084FC),
        secondaryGlow = SoftGold,
        prismAccent = Color(0xFF7DD3FC),
        ribbonAlpha = 0.27f
    )
    private val historyPalette = SpectralPalette(
        id = "HISTORY",
        canvasTop = Color(0xFF122C74),
        canvasBottom = Color(0xFF2A2675),
        primaryGlow = Color(0xFF7DD3FC),
        secondaryGlow = Color(0xFF818CF8),
        prismAccent = Color(0xFFE2E8F0),
        ribbonAlpha = 0.24f
    )
    private val searchPalette = SpectralPalette(
        id = "SEARCH",
        canvasTop = Color(0xFF0F317B),
        canvasBottom = Color(0xFF24287F),
        primaryGlow = Color(0xFF22D3EE),
        secondaryGlow = Color(0xFFA78BFA),
        prismAccent = Color(0xFFE0F2FE),
        ribbonAlpha = 0.26f
    )
    private val storePalette = SpectralPalette(
        id = "STORE",
        canvasTop = Color(0xFF142B78),
        canvasBottom = Color(0xFF341F78),
        primaryGlow = SoftGold,
        secondaryGlow = Color(0xFF38BDF8),
        prismAccent = Color(0xFFC084FC),
        ribbonAlpha = 0.28f
    )
    private val settingsPalette = SpectralPalette(
        id = "SETTINGS",
        canvasTop = Color(0xFF102B74),
        canvasBottom = Color(0xFF222A72),
        primaryGlow = Color(0xFF60A5FA),
        secondaryGlow = Color(0xFF93C5FD),
        prismAccent = Color(0xFFC4B5FD),
        ribbonAlpha = 0.24f
    )
    private val supportPalette = SpectralPalette(
        id = "SUPPORT",
        canvasTop = Color(0xFF0D3072),
        canvasBottom = Color(0xFF1E377A),
        primaryGlow = Color(0xFF38BDF8),
        secondaryGlow = Color(0xFF5EEAD4),
        prismAccent = Color(0xFFE2E8F0),
        ribbonAlpha = 0.24f
    )
    private val qrPalette = SpectralPalette(
        id = "QR_TRANSFER",
        canvasTop = Color(0xFF0E2C7B),
        canvasBottom = Color(0xFF2A217B),
        primaryGlow = Color(0xFF22D3EE),
        secondaryGlow = Color(0xFF8B5CF6),
        prismAccent = SoftGold,
        ribbonAlpha = 0.28f
    )
    private val adminPalette = SpectralPalette(
        id = "ADMIN",
        canvasTop = Color(0xFF12266E),
        canvasBottom = Color(0xFF2E1E6B),
        primaryGlow = Color(0xFF818CF8),
        secondaryGlow = Color(0xFF38BDF8),
        prismAccent = SoftGold,
        ribbonAlpha = 0.25f
    )
    private val aiHubPalette = SpectralPalette(
        id = "AI_HUB",
        canvasTop = Color(0xFF12277A),
        canvasBottom = Color(0xFF3B1E8A),
        primaryGlow = Color(0xFF22D3EE),
        secondaryGlow = Color(0xFFC084FC),
        prismAccent = SoftGold,
        ribbonAlpha = 0.34f
    )

    fun paletteFor(rubricKey: String): SpectralPalette = when (rubricKey) {
        "HOME" -> homePalette
        "AI_HUB" -> aiHubPalette
        "LIVE_TV" -> livePalette
        "MOVIES" -> moviesPalette
        "SERIES" -> seriesPalette
        "SPORT" -> sportPalette
        "KIDS" -> kidsPalette
        "DOCUMENTARY" -> docPalette
        "REPLAY" -> replayPalette
        "WORLD" -> worldPalette
        "DAILY_WORLD" -> dailyWorldPalette
        "COUNTRIES" -> countriesPalette
        "RADIO" -> radioPalette
        "QURAN" -> quranPalette
        "RAMADAN" -> ramadanPalette
        "GAMES" -> gamesPalette
        "SUBSCRIPTIONS" -> subscriptionsPalette
        "FAVORITES" -> favoritesPalette
        "HISTORY" -> historyPalette
        "SEARCH" -> searchPalette
        "STORE" -> storePalette
        "SETTINGS" -> settingsPalette
        "SUPPORT" -> supportPalette
        "QR_TRANSFER" -> qrPalette
        "ADMIN" -> adminPalette
        else -> homePalette
    }
}

/**
 * Smoothly interpolates every token of [SpectralPalette] whenever the user switches screens.
 */
@Composable
fun ProvideAnimatedSpectralPalette(
    activeRubricKey: String,
    content: @Composable () -> Unit
) {
    val palette = remember(activeRubricKey) { SpectralThemeRegistry.paletteFor(activeRubricKey) }
    CompositionLocalProvider(LocalSpectralPalette provides palette, content = content)
}

/**
 * Live Spectral Cinematic Backdrop Layer: lifecycle-aware, GPU-friendly animated
 * backgrounds where EVERY section renders its own distinct continuous motion choreography
 * (broadcast arcs for LIVE TV, spotlights & bokeh for Films, equalizer waves for Radio,
 * stadium sweeps for Sport, rising lantern motes for Ramadan, sacred geometry for Quran,
 * cyber grid for Games, neural nodes for AI Hub, etc.). Automatically pauses when the app
 * leaves STARTED state to preserve battery and memory.
 */
@Composable
fun SpectralLiveAuroraLayer(
    palette: SpectralPalette,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val isLifecycleActiveState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            isLifecycleActiveState.value = event.targetState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val isLifecycleActive = isLifecycleActiveState.value

    val phase: Float
    val shimmer: Float
    val lowRamStatic = com.example.data.iptv.IptvNetworkPool.isLowRamMode()
    if (isLifecycleActive && !lowRamStatic) {
        val transition = rememberInfiniteTransition(label = "spectral_live_aurora")
        phase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        ).value
        shimmer = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8_500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aurora_shimmer"
        ).value
    } else {
        phase = 0.6f
        shimmer = 0.5f
    }

    val intensity = if (isLightTheme) 0.14f else palette.ribbonAlpha

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseR = min(w, h)

        // Base ambient glow orbs (subtle depth across every screen)
        val orb1Center = Offset(
            x = w * (0.20f + 0.13f * cos(phase)),
            y = h * (0.20f + 0.08f * sin(phase * 1.15f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.primaryGlow.copy(alpha = intensity * (0.85f + 0.2f * shimmer)),
                    palette.primaryGlow.copy(alpha = intensity * 0.18f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = baseR * 0.72f
            ),
            radius = baseR * 0.72f,
            center = orb1Center
        )

        val orb2Center = Offset(
            x = w * (0.82f + 0.10f * sin(phase)),
            y = h * (0.78f + 0.09f * cos(phase * 0.9f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.secondaryGlow.copy(alpha = intensity * (0.82f + 0.22f * (1f - shimmer))),
                    palette.secondaryGlow.copy(alpha = intensity * 0.16f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = baseR * 0.76f
            ),
            radius = baseR * 0.76f,
            center = orb2Center
        )

        // Distinct per-section continuous motion choreography
        when (palette.id) {
            "LIVE_TV" -> {
                // Broadcast signal arcs radiating from bottom-right + serene horizon scan beam
                val origin = Offset(w * 0.88f, h * 0.24f)
                for (i in 0..3) {
                    val t = ((phase / (2.0 * PI).toFloat()) + i * 0.25f) % 1f
                    val r = baseR * (0.14f + t * 0.85f)
                    drawCircle(
                        color = palette.primaryGlow.copy(alpha = intensity * (1f - t) * 0.75f),
                        radius = r,
                        center = origin,
                        style = Stroke(width = 2.2f)
                    )
                }
                val scanY = h * ((phase / (2.0 * PI).toFloat()) % 1f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, palette.prismAccent.copy(alpha = intensity * 0.65f), palette.primaryGlow.copy(alpha = intensity * 0.45f), Color.Transparent)
                    ),
                    start = Offset(0f, scanY),
                    end = Offset(w, scanY),
                    strokeWidth = 3f
                )
            }

            "MOVIES" -> {
                // Dual cinema projector spotlight beams + floating warm bokeh motes
                val beamLeft = Path().apply {
                    moveTo(w * 0.08f, -20f)
                    lineTo(w * (0.38f + 0.14f * sin(phase)), h * 1.05f)
                    lineTo(w * (0.16f + 0.12f * sin(phase)), h * 1.05f)
                    close()
                }
                drawPath(
                    path = beamLeft,
                    brush = Brush.verticalGradient(
                        listOf(palette.prismAccent.copy(alpha = intensity * 0.48f), Color.Transparent)
                    )
                )
                val beamRight = Path().apply {
                    moveTo(w * 0.92f, -20f)
                    lineTo(w * (0.72f + 0.12f * cos(phase)), h * 1.05f)
                    lineTo(w * (0.50f + 0.12f * cos(phase)), h * 1.05f)
                    close()
                }
                drawPath(
                    path = beamRight,
                    brush = Brush.verticalGradient(
                        listOf(palette.primaryGlow.copy(alpha = intensity * 0.40f), Color.Transparent)
                    )
                )
                for (i in 0..8) {
                    val bx = w * ((i * 0.13f + 0.08f * sin(phase + i * 1.4f)) % 1f)
                    val by = h * (((i * 0.19f) - (phase / (2.0 * PI).toFloat()) * 0.35f + 2f) % 1f)
                    drawCircle(
                        color = palette.prismAccent.copy(alpha = intensity * (0.32f + 0.25f * shimmer)),
                        radius = (baseR * (0.012f + (i % 3) * 0.008f)),
                        center = Offset(bx, by)
                    )
                }
            }

            "SERIES" -> {
                // Layered silky cinema light curtains drifting horizontally
                for (i in 0..3) {
                    val yBase = h * (0.22f + i * 0.20f)
                    val silk = Path().apply {
                        moveTo(0f, yBase + h * 0.05f * sin(phase + i))
                        cubicTo(
                            w * 0.32f, yBase - h * 0.12f * cos(phase + i * 0.9f),
                            w * 0.66f, yBase + h * 0.12f * sin(phase + i * 1.3f),
                            w, yBase - h * 0.04f * cos(phase + i)
                        )
                    }
                    drawPath(
                        path = silk,
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, palette.primaryGlow.copy(alpha = intensity * 0.58f), palette.secondaryGlow.copy(alpha = intensity * 0.50f), Color.Transparent)
                        ),
                        style = Stroke(width = (baseR * (0.014f - i * 0.002f)).coerceAtLeast(2f))
                    )
                }
            }

            "SPORT" -> {
                // Dynamic diagonal stadium energy streaks + sweeping floodlights
                for (i in 0..5) {
                    val progress = ((phase / (2.0 * PI).toFloat()) * 1.4f + i * 0.18f) % 1f
                    val startX = w * (progress * 1.5f - 0.35f)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, palette.primaryGlow.copy(alpha = intensity * 0.65f), palette.prismAccent.copy(alpha = intensity * 0.45f), Color.Transparent),
                            start = Offset(startX, h),
                            end = Offset(startX + w * 0.28f, 0f)
                        ),
                        start = Offset(startX, h),
                        end = Offset(startX + w * 0.28f, 0f),
                        strokeWidth = if (i % 2 == 0) 4f else 2f
                    )
                }
            }

            "KIDS" -> {
                // Buoyant floating luminous bubbles & playful star sparkles
                for (i in 0..10) {
                    val x = w * (((i * 0.11f) + 0.05f * sin(phase * 1.2f + i)) % 1f)
                    val y = h * ((1f - ((phase / (2.0 * PI).toFloat()) * 0.5f + i * 0.11f) % 1f))
                    val c = if (i % 3 == 0) palette.primaryGlow else if (i % 3 == 1) palette.secondaryGlow else palette.prismAccent
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.copy(alpha = intensity * 0.62f), Color.Transparent),
                            center = Offset(x, y),
                            radius = baseR * (0.035f + (i % 3) * 0.02f)
                        ),
                        radius = baseR * (0.035f + (i % 3) * 0.02f),
                        center = Offset(x, y)
                    )
                }
            }

            "RADIO" -> {
                // Multi-harmonic animated sound equalizer waves across screen
                for (band in 0..2) {
                    val path = Path()
                    val yCenter = h * (0.42f + band * 0.12f)
                    val amp = h * (0.06f + band * 0.02f) * (0.65f + 0.35f * shimmer)
                    path.moveTo(0f, yCenter)
                    var x = 0f
                    while (x <= w) {
                        val norm = x / w.coerceAtLeast(1f)
                        val y = yCenter + amp * sin(norm * 10f + phase * (1.8f + band * 0.4f)) * cos(norm * 3f + band)
                        path.lineTo(x, y)
                        x += 28f
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, palette.primaryGlow.copy(alpha = intensity * 0.72f), palette.prismAccent.copy(alpha = intensity * 0.50f), palette.secondaryGlow.copy(alpha = intensity * 0.66f), Color.Transparent)
                        ),
                        style = Stroke(width = 3.5f - band * 0.6f)
                    )
                }
            }

            "QURAN", "RAMADAN" -> {
                // Serene geometric mandala halo + ascending warm golden lantern motes
                val center = Offset(w * 0.5f, h * 0.36f)
                for (ring in 0..2) {
                    val radius = baseR * (0.20f + ring * 0.12f + 0.025f * sin(phase + ring))
                    drawCircle(
                        color = palette.prismAccent.copy(alpha = intensity * (0.45f - ring * 0.10f)),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.6f)
                    )
                }
                for (i in 0..9) {
                    val lx = w * ((i * 0.115f + 0.04f * cos(phase + i)) % 1f)
                    val ly = h * (1f - (((phase / (2.0 * PI).toFloat()) * 0.25f + i * 0.13f) % 1f))
                    drawCircle(
                        color = palette.prismAccent.copy(alpha = intensity * (0.50f + 0.35f * sin(phase * 2f + i))),
                        radius = 3.5f + (i % 3) * 1.8f,
                        center = Offset(lx, ly)
                    )
                }
            }

            "WORLD", "DAILY_WORLD", "COUNTRIES" -> {
                // Orbital globe meridian rings + moving beacon dots
                val globeCenter = Offset(w * 0.55f, h * 0.44f)
                for (k in 0..3) {
                    val r = baseR * (0.18f + k * 0.13f)
                    drawCircle(
                        color = palette.primaryGlow.copy(alpha = intensity * 0.38f),
                        radius = r,
                        center = globeCenter,
                        style = Stroke(width = 1.5f)
                    )
                    val ang = phase * (if (k % 2 == 0) 1f else -0.8f) + k * 1.1f
                    drawCircle(
                        color = palette.prismAccent.copy(alpha = intensity * 0.85f),
                        radius = 5f,
                        center = Offset(globeCenter.x + r * cos(ang), globeCenter.y + r * sin(ang))
                    )
                }
            }

            "GAMES" -> {
                // Dynamic subtle cyber perspective grid + pulsing horizon glow
                val horizonY = h * 0.58f
                for (row in 0..5) {
                    val t = ((phase / (2.0 * PI).toFloat()) + row / 6f) % 1f
                    val y = horizonY + (h - horizonY) * (t * t)
                    drawLine(
                        color = palette.primaryGlow.copy(alpha = intensity * t * 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                }
                for (col in -3..3) {
                    val topX = w * 0.5f + col * (w * 0.04f)
                    val botX = w * 0.5f + col * (w * 0.24f)
                    drawLine(
                        color = palette.secondaryGlow.copy(alpha = intensity * 0.34f),
                        start = Offset(topX, horizonY),
                        end = Offset(botX, h),
                        strokeWidth = 1.4f
                    )
                }
            }

            "AI_HUB" -> {
                // Neural prism constellation nodes linked by luminous pulsing edges
                val nodes = (0..6).map { i ->
                    Offset(
                        x = w * (0.14f + (i * 0.125f) + 0.04f * sin(phase + i * 1.3f)),
                        y = h * (0.24f + ((i % 3) * 0.22f) + 0.07f * cos(phase * 1.1f + i))
                    )
                }
                for (i in 0 until nodes.size - 1) {
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(palette.primaryGlow.copy(alpha = intensity * 0.58f), palette.secondaryGlow.copy(alpha = intensity * 0.42f))
                        ),
                        start = nodes[i],
                        end = nodes[i + 1],
                        strokeWidth = 2f
                    )
                }
                nodes.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = if (idx % 2 == 0) palette.prismAccent.copy(alpha = intensity * 0.85f) else palette.primaryGlow.copy(alpha = intensity * 0.78f),
                        radius = 5.5f + 2f * shimmer,
                        center = pt
                    )
                }
            }

            "REPLAY" -> {
                // Concentric time-rewind rings pulsing inward/outward smoothly
                val origin = Offset(w * 0.5f, h * 0.42f)
                for (i in 0..4) {
                    val t = (1f - (((phase / (2.0 * PI).toFloat()) + i * 0.2f) % 1f))
                    drawCircle(
                        color = palette.secondaryGlow.copy(alpha = intensity * t * 0.62f),
                        radius = baseR * (0.12f + t * 0.68f),
                        center = origin,
                        style = Stroke(width = 2.2f)
                    )
                }
            }

            "SETTINGS", "SUPPORT", "ADMIN", "SUBSCRIPTIONS", "QR_TRANSFER", "STORE" -> {
                // Precision rotating tech rings & subtle horizontal data sweep
                val center = Offset(w * 0.80f, h * 0.30f)
                for (i in 0..2) {
                    val r = baseR * (0.16f + i * 0.14f)
                    drawCircle(
                        color = palette.primaryGlow.copy(alpha = intensity * (0.45f - i * 0.08f)),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.6f)
                    )
                }
                val sweepY = h * ((0.5f + 0.45f * sin(phase)).coerceIn(0.05f, 0.95f))
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, palette.primaryGlow.copy(alpha = intensity * 0.50f), Color.Transparent)
                    ),
                    start = Offset(0f, sweepY),
                    end = Offset(w, sweepY),
                    strokeWidth = 2f
                )
            }

            else -> {
                // HOME, DOCUMENTARY, FAVORITES, HISTORY, SEARCH — grand sweeping spectral ribbons
                val ribbon1 = Path().apply {
                    val yBase = h * 0.36f
                    moveTo(0f, yBase + h * 0.06f * sin(phase))
                    cubicTo(
                        w * 0.28f, yBase - h * 0.16f * cos(phase + 0.6f),
                        w * 0.68f, yBase + h * 0.18f * sin(phase + 1.2f),
                        w, yBase - h * 0.05f * cos(phase)
                    )
                }
                drawPath(
                    path = ribbon1,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.primaryGlow.copy(alpha = intensity * 0.68f),
                            palette.prismAccent.copy(alpha = intensity * 0.45f),
                            palette.secondaryGlow.copy(alpha = intensity * 0.60f),
                            Color.Transparent
                        )
                    ),
                    style = Stroke(width = (baseR * 0.012f).coerceIn(2f, 8f))
                )
                val ribbon2 = Path().apply {
                    val yBase = h * 0.66f
                    moveTo(0f, yBase - h * 0.05f * cos(phase + 0.9f))
                    cubicTo(
                        w * 0.34f, yBase + h * 0.14f * sin(phase + 0.3f),
                        w * 0.66f, yBase - h * 0.15f * cos(phase + 1.8f),
                        w, yBase + h * 0.06f * sin(phase + 0.4f)
                    )
                }
                drawPath(
                    path = ribbon2,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.secondaryGlow.copy(alpha = intensity * 0.52f),
                            palette.primaryGlow.copy(alpha = intensity * 0.62f),
                            Color.Transparent
                        )
                    ),
                    style = Stroke(width = (baseR * 0.008f).coerceIn(1.5f, 5f))
                )
            }
        }
    }
}

/**
 * Smooth breathing live indicator dot tinted with the current spectral glow.
 */
@Composable
fun SpectralLivePulseDot(
    size: Dp = 8.dp,
    color: Color = LocalSpectralPalette.current.primaryGlow,
    modifier: Modifier = Modifier
) {
    val lowRamStatic = com.example.data.iptv.IptvNetworkPool.isLowRamMode()
    val pulseAlpha = if (!lowRamStatic) {
        val transition = rememberInfiniteTransition(label = "spectral_pulse_dot")
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        ).value
    } else {
        0.92f
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = pulseAlpha))
    )
}

/**
 * Global icon & selection color specification across ROKHOU WORLD LAUNCHER:
 * - Normal (unfocused, unselected): crisp luminous Blue
 * - Focused (D-pad hover): vivid Red paired with the animated golden focus frame
 * - Selected / active (after OK press): rich Yellow-Gold / golden-brown accent
 */
object RokhouIconColors {
    val Normal: Color = Color(0xFF42A5F5)
    val NormalSoft: Color = Color(0xFF64B5F6)
    val Focused: Color = Color(0xFFFF3B3B)
    val Selected: Color = Color(0xFFFFD54F)
    val SelectedDeep: Color = Color(0xFFC8961E)
    val GoldBright: Color = Color(0xFFFFF4B8)
    val GoldCore: Color = Color(0xFFE6BE53)
    val GoldDeep: Color = Color(0xFF9E700B)

    fun tint(focused: Boolean, selected: Boolean): Color = when {
        focused -> Focused
        selected -> Selected
        else -> Normal
    }
}

/**
 * Animated luminous square/rectangular golden focus frame for TV remote & D-pad navigation.
 * Only spawns an InfiniteTransition on the single currently focused composable, so unfocused
 * items incur zero animation overhead and rapid D-pad navigation stays silky-smooth.
 * Automatically falls back to a crisp static golden border on low-RAM Android TV boxes.
 */
fun Modifier.orbitingGoldenFocusGlow(
    focused: Boolean,
    cornerRadius: Dp = 14.dp,
    strokeWidth: Dp = 2.6.dp,
    selected: Boolean = false
): Modifier = if (!focused && !selected) {
    this
} else if (!focused && selected) {
    this.drawWithContent {
        drawContent()
        val radiusPx = cornerRadius.toPx()
        val strokePx = (strokeWidth * 0.78f).toPx()
        val corner = CornerRadius(radiusPx, radiusPx)
        drawRoundRect(
            color = RokhouIconColors.SelectedDeep.copy(alpha = 0.20f),
            cornerRadius = corner,
            style = Stroke(width = strokePx + 2.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    RokhouIconColors.Selected,
                    RokhouIconColors.SelectedDeep,
                    RokhouIconColors.Selected
                )
            ),
            cornerRadius = corner,
            style = Stroke(width = strokePx)
        )
    }
} else {
    composed {
        val lowRamStatic = com.example.data.iptv.IptvNetworkPool.isLowRamMode()
        val angle = if (!lowRamStatic) {
            val transition = rememberInfiniteTransition(label = "rokhou_gold_focus_orbit")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "orbit_angle"
            ).value
        } else {
            45f
        }
        val pulseAlpha = if (!lowRamStatic) {
            val transition = rememberInfiniteTransition(label = "rokhou_gold_focus_pulse")
            transition.animateFloat(
                initialValue = 0.26f,
                targetValue = 0.50f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "halo_alpha"
            ).value
        } else {
            0.34f
        }
        this.drawWithContent {
            drawContent()
            val radiusPx = cornerRadius.toPx()
            val strokePx = strokeWidth.toPx()
            val corner = CornerRadius(radiusPx, radiusPx)
            val center = Offset(size.width / 2f, size.height / 2f)

            val orbitingBrush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0.00f to RokhouIconColors.GoldDeep,
                    0.18f to RokhouIconColors.GoldCore,
                    0.26f to RokhouIconColors.GoldBright,
                    0.34f to Color.White,
                    0.42f to RokhouIconColors.GoldBright,
                    0.56f to RokhouIconColors.GoldCore,
                    0.78f to RokhouIconColors.GoldDeep,
                    0.92f to RokhouIconColors.Selected,
                    1.00f to RokhouIconColors.GoldDeep
                ),
                center = center
            )

            // Outer glowing champagne halo
            drawRoundRect(
                color = SoftGold.copy(alpha = pulseAlpha),
                cornerRadius = corner,
                style = Stroke(width = strokePx + 4.dp.toPx())
            )
            // Orbiting luminous golden perimeter
            withTransform({
                rotate(degrees = angle, pivot = center)
            }) {
                drawRoundRect(
                    brush = orbitingBrush,
                    cornerRadius = corner,
                    style = Stroke(width = strokePx)
                )
            }
        }
    }
}

/**
 * Self-contained focus tracker + animated golden focus frame for buttons, chips, and tabs.
 * Unfocused and unselected items draw zero borders and incur zero animation overhead.
 */
fun Modifier.rokhouFocusFrame(
    cornerRadius: Dp = 24.dp,
    strokeWidth: Dp = 2.dp,
    selected: Boolean = false
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .orbitingGoldenFocusGlow(
            focused = focused,
            cornerRadius = cornerRadius,
            strokeWidth = strokeWidth,
            selected = selected
        )
}


