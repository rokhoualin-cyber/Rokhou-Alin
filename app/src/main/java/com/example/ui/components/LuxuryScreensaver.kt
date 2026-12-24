package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.RokhouApplication
import com.example.i18n.AppLanguage
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScreensaverScene(
    val id: String,
    @DrawableRes val drawableRes: Int,
    val titleFr: String,
    val titleEn: String,
    val titleAr: String
) {
    fun title(language: AppLanguage): String = when (language) {
        AppLanguage.FR -> titleFr
        AppLanguage.EN -> titleEn
        AppLanguage.AR -> titleAr
    }
}

/**
 * Curated offline-ready gallery of 16:9 cinematic landscapes, luxury architecture,
 * and refined atmospheric art dedicated to the Screen Saver.
 */
object ScreensaverCatalog {
    const val ROTATION_INTERVAL_MS = 60_000L
    const val PREFS_NAME = "rokhou_screensaver_prefs"
    const val KEY_LAST_SCENE_ID = "last_scene_id"

    val scenes: List<ScreensaverScene> = listOf(
        ScreensaverScene(
            id = "alpine_sunset",
            drawableRes = R.drawable.ss_alpine_sunset_1798044268356,
            titleFr = "Alpes au Crépuscule",
            titleEn = "Alpine Golden Hour",
            titleAr = "جبال الألب عند الغروب"
        ),
        ScreensaverScene(
            id = "modern_villa",
            drawableRes = R.drawable.ss_modern_villa_1798044268682,
            titleFr = "Architecture Méditerranéenne",
            titleEn = "Coastal Glass Villa",
            titleAr = "فيلا ساحلية عصرية"
        ),
        ScreensaverScene(
            id = "aurora_fjord",
            drawableRes = R.drawable.ss_aurora_fjord_1798044270704,
            titleFr = "Aurore sur le Fjord",
            titleEn = "Aurora Over the Fjord",
            titleAr = "الشفق القطبي فوق المضيق"
        ),
        ScreensaverScene(
            id = "desert_dunes",
            drawableRes = R.drawable.ss_desert_dunes_1798044269365,
            titleFr = "Dunes Dorées du Sahara",
            titleEn = "Golden Sahara Dunes",
            titleAr = "كثبان الصحراء الذهبية"
        ),
        ScreensaverScene(
            id = "coastal_cliffs",
            drawableRes = R.drawable.ss_coastal_cliffs_1798044283341,
            titleFr = "Falaises & Crique Turquoise",
            titleEn = "Turquoise Sea Cliffs",
            titleAr = "منحدرات وبحر فيروزي"
        ),
        ScreensaverScene(
            id = "skyline_twilight",
            drawableRes = R.drawable.ss_skyline_twilight_1798044285449,
            titleFr = "Skyline à l'Heure Bleue",
            titleEn = "Twilight Skyline",
            titleAr = "أفق المدينة ليلاً"
        ),
        ScreensaverScene(
            id = "misty_lake",
            drawableRes = R.drawable.ss_misty_lake_1798044284972,
            titleFr = "Lac Brumeux à l'Aube",
            titleEn = "Misty Dawn Lake",
            titleAr = "بحيرة ضبابية عند الفجر"
        ),
        ScreensaverScene(
            id = "sapphire_gold_silk",
            drawableRes = R.drawable.ss_sapphire_gold_silk_1798044297521,
            titleFr = "Soie Saphir & Or",
            titleEn = "Sapphire & Gold Silk",
            titleAr = "حرير الياقوت والذهب"
        )
    )

    fun readLastSceneId(context: Context): String? = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SCENE_ID, null)
    }.getOrNull()

    fun saveLastSceneId(context: Context, sceneId: String) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_SCENE_ID, sceneId)
                .apply()
        }
    }

    /**
     * Picks the starting scene index after the previously displayed wallpaper
     * so users never repeat the same opening scene across sessions.
     */
    fun nextStartIndex(lastSceneId: String?): Int {
        if (scenes.isEmpty()) return 0
        if (lastSceneId.isNullOrBlank()) return 0
        val idx = scenes.indexOfFirst { it.id == lastSceneId }
        return if (idx < 0) 0 else (idx + 1) % scenes.size
    }

    /**
     * Advances circularly without returning the current index when multiple scenes exist.
     */
    fun advanceIndex(currentIndex: Int): Int {
        if (scenes.size <= 1) return 0
        return (currentIndex + 1) % scenes.size
    }

    /**
     * Decodes a single wallpaper at TV/screen-adaptive RGB_565 resolution (zero ARGB bloat).
     */
    fun decodeSceneBitmap(
        context: Context,
        @DrawableRes resId: Int,
        targetWidthPx: Int,
        targetHeightPx: Int,
        isLowRam: Boolean
    ): ImageBitmap? {
        val maxW = if (isLowRam) 960 else 1280
        val maxH = if (isLowRam) 540 else 720
        val reqW = targetWidthPx.coerceIn(320, maxW)
        val reqH = targetHeightPx.coerceIn(180, maxH)
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            if (bounds.outHeight > reqH || bounds.outWidth > reqW) {
                val halfH = bounds.outHeight / 2
                val halfW = bounds.outWidth / 2
                while ((halfH / sampleSize) >= reqH && (halfW / sampleSize) >= reqW) {
                    sampleSize *= 2
                }
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
        } catch (_: OutOfMemoryError) {
            SampledBackdropCache.clear()
            null
        } catch (_: Exception) {
            null
        }
    }
}

private data class RenderedScreensaverFrame(
    val scene: ScreensaverScene,
    val bitmap: ImageBitmap?
)

/**
 * Cinematic, memory-conscious luxury Screen Saver.
 * - Full-bleed high-quality 16:9 gallery (no black screen, works 100% offline).
 * - Automatically rotates every 60 seconds with a graceful crossfade transition.
 * - Persists last displayed scene to avoid repeating the same wallpaper on restart.
 * - Holds at most current + preloaded next RGB_565 bitmap and frees all bitmaps when dismissed.
 * - Dismisses immediately on any remote key press or touch while preserving navigation state.
 */
@Composable
fun CinematicScreensaverOverlay(
    visible: Boolean,
    language: AppLanguage,
    cityLabel: String,
    weatherSummary: String?,
    reduceEffects: Boolean,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val isLowRam = remember(context) {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }
    val scenes = ScreensaverCatalog.scenes
    val focusRequester = remember { FocusRequester() }

    var currentIndex by remember {
        mutableIntStateOf(ScreensaverCatalog.nextStartIndex(ScreensaverCatalog.readLastSceneId(context)))
    }
    var currentFrame by remember { mutableStateOf<RenderedScreensaverFrame?>(null) }
    var preloadedNext by remember { mutableStateOf<Pair<Int, ImageBitmap?>?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Clear all decoded bitmaps immediately when leaving the Screen Saver.
    DisposableEffect(Unit) {
        onDispose {
            currentFrame = null
            preloadedNext = null
        }
    }

    // Grab TV D-pad focus immediately so any key press exits cleanly back to the prior screen.
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Lightweight clock tick (aligned once per 15s, zero busy loop).
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    // Subtle OLED pixel-shift offset updated once per minute (zero continuous infinite animation!).
    val shiftX = remember(currentIndex, reduceEffects, isLowRam) {
        if (reduceEffects || isLowRam) 0f else ((currentIndex % 3) - 1) * 10f
    }
    val shiftY = remember(currentIndex, reduceEffects, isLowRam) {
        if (reduceEffects || isLowRam) 0f else (((currentIndex / 2) % 3) - 1) * 6f
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    onDismiss()
                    true
                } else {
                    true
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
            .testTag("luxury_screensaver_overlay")
    ) {
        val targetW = with(density) { maxWidth.roundToPx() }
        val targetH = with(density) { maxHeight.roundToPx() }
        val isCompactWidth = maxWidth < 600.dp

        // Progressive loader: loads only the current scene + preloads ONLY the next scene shortly before rotation.
        LaunchedEffect(currentIndex, targetW, targetH) {
            val activeScene = scenes[currentIndex]
            val existingPreload = preloadedNext
            val activeBitmap = if (existingPreload != null && existingPreload.first == currentIndex && existingPreload.second != null) {
                existingPreload.second
            } else {
                withContext(Dispatchers.IO) {
                    ScreensaverCatalog.decodeSceneBitmap(context, activeScene.drawableRes, targetW, targetH, isLowRam)
                }
            }
            currentFrame = RenderedScreensaverFrame(activeScene, activeBitmap)
            preloadedNext = null
            ScreensaverCatalog.saveLastSceneId(context, activeScene.id)

            // Wait 52s before preloading ONLY the upcoming frame (keeps RAM minimal during idle viewing).
            val preloadLeadMs = if (isLowRam) 5_000L else 8_000L
            delay((ScreensaverCatalog.ROTATION_INTERVAL_MS - preloadLeadMs).coerceAtLeast(10_000L))
            val upcomingIdx = ScreensaverCatalog.advanceIndex(currentIndex)
            val upcomingScene = scenes[upcomingIdx]
            val upcomingBmp = withContext(Dispatchers.IO) {
                ScreensaverCatalog.decodeSceneBitmap(context, upcomingScene.drawableRes, targetW, targetH, isLowRam)
            }
            preloadedNext = upcomingIdx to upcomingBmp
            delay(preloadLeadMs)
            currentIndex = upcomingIdx
        }

        val timeText = remember(nowMillis) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
        }
        val dateText = remember(nowMillis, language) {
            val raw = SimpleDateFormat("EEEE, d MMMM yyyy", Locale(language.code)).format(Date(nowMillis))
            raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale(language.code)) else it.toString() }
        }
        val clockSize = if (isCompactWidth) 68.sp else 104.sp
        val textShadow = Shadow(color = Color(0xCC040914), offset = Offset(0f, 4f), blurRadius = 18f)

        // Vibrant deep-sapphire fallback gradient only while the very first JPEG decodes (<100ms).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0B1F4A), Color(0xFF132D63), Color(0xFF1C2754))
                    )
                )
        ) {
            val fadeDuration = if (reduceEffects || isLowRam) 350 else 1_400
            Crossfade(
                targetState = currentFrame,
                animationSpec = tween(durationMillis = fadeDuration, easing = FastOutSlowInEasing),
                label = "screensaver_wallpaper_crossfade"
            ) { frame ->
                if (frame?.bitmap != null) {
                    Image(
                        bitmap = frame.bitmap,
                        contentDescription = frame.scene.title(language),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }

            // Delicate cinematic vignette gradient: preserves full landscape brilliance while ensuring crisp clock legibility.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x45050B18),
                                0.38f to Color(0x18050B18),
                                0.68f to Color(0x48050B18),
                                1.0f to Color(0xA8040812)
                            )
                        )
                    )
            )

            // Top discreet brand watermark + optional weather/city pill.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.alpha(0.86f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_rokhou_3d_r_mark),
                        contentDescription = "ROKHOU",
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "ROKHOU",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SilverCrisp.copy(alpha = 0.9f)
                    )
                }

                val metaText = listOfNotNull(
                    cityLabel.takeIf { it.isNotBlank() },
                    weatherSummary?.takeIf { it.isNotBlank() }
                ).joinToString("  •  ")
                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverCrisp.copy(alpha = 0.92f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x55081124))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Center / lower-third cinematic clock & discreet date layout.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        translationX = shiftX
                        translationY = shiftY
                    }
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = clockSize,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = 6.sp,
                        shadow = textShadow
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("screensaver_clock_text")
                )
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, SubtleGold.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Normal,
                        shadow = textShadow
                    ),
                    color = Color(0xFFF6E7B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("screensaver_date_text")
                )
            }

            // Bottom subtle scene label, gallery dots, and gentle dismiss hint.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = currentFrame != null,
                    enter = fadeIn(tween(500)),
                    exit = fadeOut(tween(300))
                ) {
                    Text(
                        text = currentFrame?.scene?.title(language).orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            letterSpacing = 1.2.sp,
                            shadow = textShadow
                        ),
                        color = SilverCrisp.copy(alpha = 0.88f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    scenes.forEachIndexed { idx, _ ->
                        val active = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(if (active) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) SubtleGold.copy(alpha = 0.92f)
                                    else Color.White.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
                Text(
                    text = when (language) {
                        AppLanguage.AR -> "اضغط أي زر أو المس الشاشة للمتابعة"
                        AppLanguage.EN -> "Press any key or touch to resume"
                        AppLanguage.FR -> "Appuyez sur une touche ou touchez l'écran pour reprendre"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
