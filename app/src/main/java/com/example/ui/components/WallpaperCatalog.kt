package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.data.prefs.BackdropStyle
import com.example.i18n.AppLanguage
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRich
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class WallpaperCategory(
    val id: String,
    val labelFr: String,
    val labelEn: String,
    val labelAr: String
) {
    ALL("ALL", "Tous (64)", "All (64)", "الكل (64)"),
    HOME_LOUNGE("HOME_LOUNGE", "Accueil & Salon", "Home & Lounge", "الرئيسية والصالة"),
    LIVE_TV("LIVE_TV", "Live TV", "Live TV", "البث المباشر"),
    CINEMA_SERIES("CINEMA_SERIES", "Films & Séries", "Movies & Series", "الأفلام والمسلسلات"),
    SPORT_GAMES("SPORT_GAMES", "Sport & Jeux", "Sport & Games", "الرياضة والألعاب"),
    KIDS_REPLAY("KIDS_REPLAY", "Jeunesse & Replay", "Kids & Replay", "الأطفال والإعادة"),
    WORLD_COUNTRIES("WORLD_COUNTRIES", "World & Pays", "World & Countries", "العالم والدول"),
    SACRED_RADIO("SACRED_RADIO", "Coran, Ramadan & Radio", "Quran, Ramadan & Radio", "القرآن ورمضان والراديو");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
        AppLanguage.AR -> labelAr
    }
}

enum class WallpaperPattern {
    NONE,
    ROYAL_RAYS,
    CINEMA_CURTAIN,
    ARENA_SPOTLIGHT,
    ISLAMIC_STARS,
    CRESCENT_GLOW,
    WAVE_SPECTRUM,
    ARCADE_GRID,
    DIAMOND_ROYAL,
    GLASS_AURORA
}

data class RoyalWallpaperSpec(
    val id: String,
    val legacyStyle: BackdropStyle,
    val category: WallpaperCategory,
    val rubricKeys: List<String>,
    val titleFr: String,
    val titleEn: String,
    val titleAr: String,
    @DrawableRes val drawableRes: Int?,
    val gradientColors: List<Color>,
    val pattern: WallpaperPattern = WallpaperPattern.NONE,
    val imageAlpha: Float = 0.30f
) {
    fun title(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> titleFr
        AppLanguage.EN -> titleEn
        AppLanguage.AR -> titleAr
    }

    val isCorePreset: Boolean
        get() = id == legacyStyle.name
}

/**
 * Bounded LRU bitmap cache using downsampled RGB_565 decoding so 64+ wallpaper thumbnails
 * and fullscreen backdrops never exhaust device RAM or trigger OutOfMemoryError.
 */
object SampledBackdropCache {
    private const val MAX_CACHE_KB = 6 * 1024 // 6 MB cap

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // RGB_565 uses 2 bytes/pixel
            val kb = (value.width * value.height * 2) / 1024
            return kb.coerceAtLeast(1)
        }
    }

    fun getOrDecode(
        context: Context,
        @DrawableRes resId: Int,
        reqWidth: Int,
        reqHeight: Int
    ): ImageBitmap? {
        val bucketW = reqWidth.coerceIn(120, 1080)
        val bucketH = reqHeight.coerceIn(80, 720)
        val key = "${resId}_${bucketW}x${bucketH}"
        cache.get(key)?.let { return it }

        return try {
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(context.resources, resId, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return null
            }

            val sampleSize = calculateInSampleSize(boundsOpts, bucketW, bucketH)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
                ?: return null
            val imageBitmap = bitmap.asImageBitmap()
            cache.put(key, imageBitmap)
            imageBitmap
        } catch (_: OutOfMemoryError) {
            cache.evictAll()
            null
        } catch (_: Exception) {
            null
        }
    }

    fun clear() {
        cache.evictAll()
    }

    fun currentSizeKb(): Int = cache.size()

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

@Composable
fun SampledBackdropImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    reqWidth: Int,
    reqHeight: Int,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    val context = LocalContext.current
    val imageBitmapState = produceState<ImageBitmap?>(initialValue = null, resId, reqWidth, reqHeight) {
        value = withContext(Dispatchers.IO) {
            SampledBackdropCache.getOrDecode(context, resId, reqWidth, reqHeight)
        }
    }
    val bmp = imageBitmapState.value
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alpha = alpha,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier)
    }
}

@Composable
fun WallpaperPatternOverlay(
    pattern: WallpaperPattern,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    if (pattern == WallpaperPattern.NONE) return
    val baseAlpha = if (isLightTheme) 0.14f else 0.18f
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (pattern) {
            WallpaperPattern.NONE -> Unit
            WallpaperPattern.ROYAL_RAYS -> {
                val origin = Offset(w * 0.5f, 0f)
                for (i in 0..8) {
                    val xEnd = w * (i / 8f)
                    drawLine(
                        color = SubtleGold.copy(alpha = baseAlpha * 0.75f),
                        start = origin,
                        end = Offset(xEnd, h),
                        strokeWidth = 2f
                    )
                }
            }
            WallpaperPattern.CINEMA_CURTAIN -> {
                val step = (w / 10f).coerceAtLeast(16f)
                var x = 0f
                while (x < w) {
                    drawLine(
                        color = CrimsonDeep.copy(alpha = baseAlpha),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = step * 0.32f
                    )
                    x += step
                }
            }
            WallpaperPattern.ARENA_SPOTLIGHT -> {
                drawCircle(
                    color = SubtleGold.copy(alpha = baseAlpha * 0.8f),
                    radius = min(w, h) * 0.36f,
                    center = Offset(w * 0.5f, h * 0.42f),
                    style = Stroke(width = 3f)
                )
                drawLine(
                    color = SilverCrisp.copy(alpha = baseAlpha * 0.55f),
                    start = Offset(0f, h * 0.42f),
                    end = Offset(w, h * 0.42f),
                    strokeWidth = 2f
                )
            }
            WallpaperPattern.ISLAMIC_STARS -> {
                val rOuter = min(w, h) * 0.18f
                val rInner = rOuter * 0.48f
                val cx = w * 0.78f
                val cy = h * 0.28f
                val path = Path()
                for (i in 0 until 16) {
                    val angle = Math.toRadians(i * 22.5)
                    val r = if (i % 2 == 0) rOuter else rInner
                    val px = cx + (r * cos(angle)).toFloat()
                    val py = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color = SubtleGold.copy(alpha = baseAlpha * 1.05f), style = Stroke(width = 2.5f))
                drawCircle(
                    color = SilverCrisp.copy(alpha = baseAlpha * 0.5f),
                    radius = rOuter * 1.25f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f)
                )
            }
            WallpaperPattern.CRESCENT_GLOW -> {
                val center = Offset(w * 0.80f, h * 0.26f)
                val r = min(w, h) * 0.14f
                drawCircle(color = SubtleGold.copy(alpha = baseAlpha * 1.1f), radius = r, center = center)
                drawCircle(
                    color = CinemaObsidian.copy(alpha = 0.94f),
                    radius = r * 0.84f,
                    center = Offset(center.x + r * 0.36f, center.y - r * 0.14f)
                )
            }
            WallpaperPattern.WAVE_SPECTRUM -> {
                val barCount = 18
                val barW = (w / (barCount * 1.6f)).coerceAtLeast(4f)
                for (i in 0 until barCount) {
                    val x = (i + 0.5f) * (w / barCount)
                    val factor = (0.25f + 0.55f * kotlin.math.abs(sin(i * 0.65))).toFloat()
                    val barH = h * 0.35f * factor
                    drawRect(
                        color = (if (i % 3 == 0) CrimsonGlow else SilverText).copy(alpha = baseAlpha),
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH)
                    )
                }
            }
            WallpaperPattern.ARCADE_GRID -> {
                val cell = (min(w, h) / 7f).coerceAtLeast(18f)
                var x = 0f
                while (x < w) {
                    drawLine(SilverText.copy(alpha = baseAlpha * 0.55f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    x += cell
                }
                var y = 0f
                while (y < h) {
                    drawLine(CrimsonGlow.copy(alpha = baseAlpha * 0.45f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    y += cell
                }
            }
            WallpaperPattern.DIAMOND_ROYAL -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val dx = w * 0.28f
                val dy = h * 0.28f
                val path = Path().apply {
                    moveTo(cx, cy - dy)
                    lineTo(cx + dx, cy)
                    lineTo(cx, cy + dy)
                    lineTo(cx - dx, cy)
                    close()
                }
                drawPath(path, color = SubtleGold.copy(alpha = baseAlpha * 0.85f), style = Stroke(width = 2.5f))
            }
            WallpaperPattern.GLASS_AURORA -> {
                drawCircle(
                    color = CrimsonDeep.copy(alpha = baseAlpha * 0.95f),
                    radius = min(w, h) * 0.45f,
                    center = Offset(w * 0.18f, h * 0.22f)
                )
                drawCircle(
                    color = SubtleGold.copy(alpha = baseAlpha * 0.55f),
                    radius = min(w, h) * 0.38f,
                    center = Offset(w * 0.84f, h * 0.78f)
                )
            }
        }
    }
}

object WallpaperCatalog {

    private val imgHero = R.drawable.img_hero_royal_1797342859077
    private val imgCinema = R.drawable.img_cinema_royal_1797344424394
    private val imgSport = R.drawable.img_sport_royal_1797342861535
    private val imgKids = R.drawable.img_kids_royal_1797342862312
    private val imgLounge = R.drawable.img_lounge_royal_1797344426268
    private val imgSacred = R.drawable.royal_sacred_backdrop_1797346294602
    private val imgWorld = R.drawable.royal_world_backdrop_1797346299264
    private val imgDocumentary = R.drawable.img_bg_documentary_1797594974313
    private val imgRadio = R.drawable.img_bg_radio_studio_1797594975360
    private val imgGames = R.drawable.img_bg_games_arena_1797594973076
    private val imgDailyWorld = R.drawable.img_bg_daily_world_1797594976004
    private val imgRamadan = R.drawable.img_bg_ramadan_night_1797594975257

    // Every wallpaper family follows the approved bright royal-blue / sky-blue / purple identity.
    private val gRoyalBase = listOf(Color(0xFF2456C7), Color(0xFF6FA7F5), Color(0xFFE5EEFF))
    private val gRoyalCrimson = listOf(Color(0xFF315BA0), Color(0xFF7652D6), Color(0xFFDCD2FF))
    private val gRoyalGold = listOf(Color(0xFF3F70C8), Color(0xFFB9D5FF), Color(0xFFF0DDA5))
    private val gSacredEmerald = listOf(Color(0xFF254D9B), Color(0xFF6B8FD8), Color(0xFFE5EFFF))
    private val gWorldAtlas = listOf(Color(0xFF244887), Color(0xFF5F8DE0), Color(0xFFB8C9F5))
    private val gArenaNight = listOf(Color(0xFF1F4A9C), Color(0xFF4E7FE0), Color(0xFFB7CFFF))
    private val gKidsDream = listOf(Color(0xFF73B8F5), Color(0xFF9B8AF0), Color(0xFFE9E5FF))
    private val gPureMinimal = listOf(Color(0xFFEAF3FF), Color(0xFFDCE8FF), Color(0xFFEAE3FF))

    val wallpapers: List<RoyalWallpaperSpec> = buildList {
        // 1..7: Core official presets aligned 1:1 with BackdropStyle
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.AUTO_BY_RUBRIC.name,
                legacyStyle = BackdropStyle.AUTO_BY_RUBRIC,
                category = WallpaperCategory.HOME_LOUNGE,
                rubricKeys = listOf("HOME"),
                titleFr = "Cinéma par Rubrique (Origine)",
                titleEn = "Per-Rubric Cinema (Original)",
                titleAr = "خلفيات مخصصة لكل قسم",
                drawableRes = imgHero,
                gradientColors = gRoyalBase,
                pattern = WallpaperPattern.DIAMOND_ROYAL
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_GLASS.name,
                legacyStyle = BackdropStyle.ROYAL_GLASS,
                category = WallpaperCategory.HOME_LOUNGE,
                rubricKeys = listOf("HOME", "SUBSCRIPTIONS", "SETTINGS"),
                titleFr = "Verre Royal Blood",
                titleEn = "Royal Blood Glass",
                titleAr = "زجاج رويال بلود",
                drawableRes = imgHero,
                gradientColors = gRoyalBase,
                pattern = WallpaperPattern.GLASS_AURORA
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_CINEMA.name,
                legacyStyle = BackdropStyle.ROYAL_CINEMA,
                category = WallpaperCategory.CINEMA_SERIES,
                rubricKeys = listOf("MOVIES", "SERIES"),
                titleFr = "Salle Cinéma Royale",
                titleEn = "Royal Cinema Hall",
                titleAr = "صالة السينما الملكية",
                drawableRes = imgCinema,
                gradientColors = gRoyalCrimson,
                pattern = WallpaperPattern.CINEMA_CURTAIN
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_STADIUM.name,
                legacyStyle = BackdropStyle.ROYAL_STADIUM,
                category = WallpaperCategory.SPORT_GAMES,
                rubricKeys = listOf("SPORT", "GAMES"),
                titleFr = "Arène Sport Royale",
                titleEn = "Royal Sport Arena",
                titleAr = "ملعب الرياضة الملكي",
                drawableRes = imgSport,
                gradientColors = gArenaNight,
                pattern = WallpaperPattern.ARENA_SPOTLIGHT
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_THEATER.name,
                legacyStyle = BackdropStyle.ROYAL_THEATER,
                category = WallpaperCategory.KIDS_REPLAY,
                rubricKeys = listOf("KIDS"),
                titleFr = "Univers Jeunesse Royal",
                titleEn = "Royal Kids Theater",
                titleAr = "عالم الأطفال الملكي",
                drawableRes = imgKids,
                gradientColors = gKidsDream,
                pattern = WallpaperPattern.ROYAL_RAYS
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_LOUNGE.name,
                legacyStyle = BackdropStyle.ROYAL_LOUNGE,
                category = WallpaperCategory.LIVE_TV,
                rubricKeys = listOf("LIVE_TV", "STORE"),
                titleFr = "Salon Verre & Or",
                titleEn = "Royal Glass & Gold",
                titleAr = "الصالة الذهبية الملكية",
                drawableRes = imgLounge,
                gradientColors = gRoyalGold,
                pattern = WallpaperPattern.DIAMOND_ROYAL
            )
        )
        add(
            RoyalWallpaperSpec(
                id = BackdropStyle.ROYAL_MINIMAL.name,
                legacyStyle = BackdropStyle.ROYAL_MINIMAL,
                category = WallpaperCategory.HOME_LOUNGE,
                rubricKeys = listOf("SUPPORT", "ADMIN"),
                titleFr = "Dégradé Royal Pur",
                titleEn = "Pure Royal Gradient",
                titleAr = "تدرج ملكي نقي",
                drawableRes = null,
                gradientColors = gPureMinimal,
                pattern = WallpaperPattern.NONE
            )
        )

        // 8..15: Accueil, Salon & Luxe (8 additional -> total 15 so far)
        val homeThemes = listOf(
            Triple("wp_home_imperial", "Palais Royal Impérial", imgHero to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_home_crimson_velvet", "Velours Sang & Bleu", imgLounge to WallpaperPattern.GLASS_AURORA),
            Triple("wp_home_gold_horizon", "Horizon Or Royal", imgHero to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_home_aurora_blue", "Aurore Saphir", null to WallpaperPattern.GLASS_AURORA),
            Triple("wp_home_prism_glass", "Prisme Cristallin", imgLounge to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_home_sovereign", "Trône Souverain", imgHero to WallpaperPattern.NONE),
            Triple("wp_home_midnight_silk", "Soie de Minuit", null to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_home_crown_vault", "Voûte Couronne", imgLounge to WallpaperPattern.CINEMA_CURTAIN)
        )
        homeThemes.forEachIndexed { idx, (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = if (idx % 2 == 0) BackdropStyle.ROYAL_GLASS else BackdropStyle.ROYAL_LOUNGE,
                    category = WallpaperCategory.HOME_LOUNGE,
                    rubricKeys = listOf("HOME", "FAVORITES", "HISTORY", "SETTINGS", "QR_TRANSFER"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = if (idx % 3 == 0) gRoyalGold else gRoyalBase,
                    pattern = visual.second,
                    imageAlpha = if (visual.first != null) 0.28f else 0f
                )
            )
        }

        // 16..23: Live TV & Direct HD (8)
        val liveThemes = listOf(
            Triple("wp_live_studio_hd", "Studio Direct HD", imgLounge to WallpaperPattern.WAVE_SPECTRUM),
            Triple("wp_live_regie_4k", "Régie Broadcast 4K", imgHero to WallpaperPattern.ARCADE_GRID),
            Triple("wp_live_prime_evening", "Prime Time Royal", imgLounge to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_live_sat_link", "Liaison Satellite", imgWorld to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_live_crimson_on_air", "Plateau On-Air", imgLounge to WallpaperPattern.GLASS_AURORA),
            Triple("wp_live_newsroom", "Newsroom Saphir", null to WallpaperPattern.WAVE_SPECTRUM),
            Triple("wp_live_bouquet_pro", "Bouquet Prestige", imgHero to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_live_cable_master", "Master Câble TV", null to WallpaperPattern.ARCADE_GRID)
        )
        liveThemes.forEachIndexed { idx, (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_LOUNGE,
                    category = WallpaperCategory.LIVE_TV,
                    rubricKeys = listOf("LIVE_TV", "SEARCH", "SUBSCRIPTIONS"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = if (idx % 2 == 0) gRoyalBase else gRoyalCrimson,
                    pattern = visual.second
                )
            )
        }

        // 24..31: Cinéma & Séries (8)
        val cinemaThemes = listOf(
            Triple("wp_cinema_velvet_screen", "Grand Écran Velours", imgCinema to WallpaperPattern.CINEMA_CURTAIN),
            Triple("wp_cinema_premiere", "Soirée Avant-Première", imgCinema to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_cinema_oscar_gold", "Tapis Or & Sang", imgCinema to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_cinema_noir_cobalt", "Polar Cobalt", null to WallpaperPattern.CINEMA_CURTAIN),
            Triple("wp_series_drama_box", "Coffret Séries Royal", imgCinema to WallpaperPattern.GLASS_AURORA),
            Triple("wp_series_saga_night", "Nuit des Sagas", imgLounge to WallpaperPattern.CINEMA_CURTAIN),
            Triple("wp_cinema_imax_pro", "Salle IMAX Royale", imgHero to WallpaperPattern.ARENA_SPOTLIGHT),
            Triple("wp_cinema_crimson_loge", "Loge Impériale", null to WallpaperPattern.GLASS_AURORA)
        )
        cinemaThemes.forEachIndexed { idx, (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_CINEMA,
                    category = WallpaperCategory.CINEMA_SERIES,
                    rubricKeys = listOf("MOVIES", "SERIES"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = if (idx % 2 == 0) gRoyalCrimson else gRoyalGold,
                    pattern = visual.second
                )
            )
        }

        // 32..39: Sport & Jeux (8)
        val sportGamesThemes = listOf(
            Triple("wp_sport_champions", "Stade Champions", imgSport to WallpaperPattern.ARENA_SPOTLIGHT),
            Triple("wp_sport_derby_blood", "Derby Sang & Or", imgSport to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_sport_track_night", "Circuit Nocturne", imgSport to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_sport_boxing_ring", "Ring Royal Pro", null to WallpaperPattern.ARENA_SPOTLIGHT),
            Triple("wp_games_arcade_royal", "Arcade Royale N°3", imgGames to WallpaperPattern.ARCADE_GRID),
            Triple("wp_games_chess_gold", "Plateau d'Or", imgGames to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_games_neon_cobalt", "Matrice Cobalt", null to WallpaperPattern.ARCADE_GRID),
            Triple("wp_games_trophy_hall", "Hall des Trophées", imgHero to WallpaperPattern.DIAMOND_ROYAL)
        )
        sportGamesThemes.forEachIndexed { idx, (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_STADIUM,
                    category = WallpaperCategory.SPORT_GAMES,
                    rubricKeys = listOf("SPORT", "GAMES"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = gArenaNight,
                    pattern = visual.second
                )
            )
        }

        // 40..47: Jeunesse & Replay (8)
        val kidsReplayThemes = listOf(
            Triple("wp_kids_magic_castle", "Château Enchanté", imgKids to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_kids_starlight", "Pluie d'Étoiles", imgKids to WallpaperPattern.ISLAMIC_STARS),
            Triple("wp_kids_cartoon_stage", "Scène Animation", imgKids to WallpaperPattern.GLASS_AURORA),
            Triple("wp_kids_pastel_royal", "Azur & Or Doux", null to WallpaperPattern.GLASS_AURORA),
            Triple("wp_replay_time_vault", "Archives Replay HD", imgCinema to WallpaperPattern.WAVE_SPECTRUM),
            Triple("wp_replay_catchup_pro", "Catch-Up Chrono", imgLounge to WallpaperPattern.ARCADE_GRID),
            Triple("wp_replay_rewind_gold", "Rétrospective Or", imgHero to WallpaperPattern.CINEMA_CURTAIN),
            Triple("wp_replay_chrono_blue", "Ligne Temporelle", null to WallpaperPattern.WAVE_SPECTRUM)
        )
        kidsReplayThemes.forEach { (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_THEATER,
                    category = WallpaperCategory.KIDS_REPLAY,
                    rubricKeys = listOf("KIDS", "REPLAY"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = gKidsDream,
                    pattern = visual.second
                )
            )
        }

        // 48..55: World & Pays (8)
        val worldThemes = listOf(
            Triple("wp_world_atlas_royal", "Atlas Mondial Royal", imgWorld to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_world_stremio_hub", "Hub Stremio Global", imgWorld to WallpaperPattern.GLASS_AURORA),
            Triple("wp_world_orbit_4k", "Orbite Streaming", imgWorld to WallpaperPattern.ARENA_SPOTLIGHT),
            Triple("wp_world_meridian", "Horizons Documentaires", imgDocumentary to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_countries_nations", "Pavillons & Nations", imgWorld to WallpaperPattern.ARCADE_GRID),
            Triple("wp_countries_euromed", "Axe Euro-Méditerranée", imgHero to WallpaperPattern.GLASS_AURORA),
            Triple("wp_countries_diplomat", "Salon Diplomatique", imgLounge to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_countries_globe_cobalt", "Daily World • Globe Live", imgDailyWorld to WallpaperPattern.ARENA_SPOTLIGHT)
        )
        worldThemes.forEach { (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_GLASS,
                    category = WallpaperCategory.WORLD_COUNTRIES,
                    rubricKeys = listOf("WORLD", "COUNTRIES"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = gWorldAtlas,
                    pattern = visual.second
                )
            )
        }

        // 56..64: Coran, Ramadan & Radio (9 -> Total = 64 wallpapers!)
        val sacredRadioThemes = listOf(
            Triple("wp_quran_sanctuary", "Sanctuaire du Coran", imgSacred to WallpaperPattern.ISLAMIC_STARS),
            Triple("wp_quran_gold_calligraphy", "Enluminure Or & Bleu", imgSacred to WallpaperPattern.DIAMOND_ROYAL),
            Triple("wp_quran_mosque_arches", "Arcades Sacrées", imgSacred to WallpaperPattern.ROYAL_RAYS),
            Triple("wp_ramadan_hilal", "Croissant du Ramadan", imgRamadan to WallpaperPattern.CRESCENT_GLOW),
            Triple("wp_ramadan_laylat", "Nuit Sacrée & Étoiles", imgRamadan to WallpaperPattern.ISLAMIC_STARS),
            Triple("wp_ramadan_iftar_glow", "Lueur d'Iftar & Imsak", imgSacred to WallpaperPattern.GLASS_AURORA),
            Triple("wp_radio_fm_waves", "Ondes Radio FM", imgRadio to WallpaperPattern.WAVE_SPECTRUM),
            Triple("wp_radio_quran_station", "Station Coran Live", imgSacred to WallpaperPattern.WAVE_SPECTRUM),
            Triple("wp_radio_studio_blue", "Studio Audio Royal", imgRadio to WallpaperPattern.DIAMOND_ROYAL)
        )
        sacredRadioThemes.forEach { (id, title, visual) ->
            add(
                RoyalWallpaperSpec(
                    id = id,
                    legacyStyle = BackdropStyle.ROYAL_GLASS,
                    category = WallpaperCategory.SACRED_RADIO,
                    rubricKeys = listOf("QURAN", "RAMADAN", "RADIO"),
                    titleFr = title,
                    titleEn = title,
                    titleAr = title,
                    drawableRes = visual.first,
                    gradientColors = gSacredEmerald,
                    pattern = visual.second,
                    imageAlpha = if (visual.first != null) 0.32f else 0f
                )
            )
        }
    }

    fun byId(id: String): RoyalWallpaperSpec? = wallpapers.firstOrNull { it.id == id }

    fun resolveForRubric(
        style: BackdropStyle,
        selectedWallpaperId: String,
        activeRubricKey: String
    ): RoyalWallpaperSpec {
        // Explicit custom wallpaper ID selected by user
        if (selectedWallpaperId.isNotBlank() &&
            selectedWallpaperId != BackdropStyle.AUTO_BY_RUBRIC.name
        ) {
            byId(selectedWallpaperId)?.let { specific ->
                if (specific.legacyStyle == style || style == BackdropStyle.ORIGINAL_DEFAULT) {
                    return specific
                }
            }
        }

        // Core style override (e.g. preview or legacy style switch)
        if (style != BackdropStyle.AUTO_BY_RUBRIC) {
            return byId(style.name) ?: wallpapers.first()
        }

        // Original per-rubric cinema automatic assignment
        return when (activeRubricKey) {
            "QURAN" -> byId("wp_quran_sanctuary") ?: wallpapers.first()
            "RAMADAN" -> byId("wp_ramadan_hilal") ?: wallpapers.first()
            "RADIO" -> byId("wp_radio_fm_waves") ?: wallpapers.first()
            "DOCUMENTARY" -> byId("wp_world_meridian") ?: wallpapers.first()
            "DAILY_WORLD" -> byId("wp_countries_globe_cobalt") ?: wallpapers.first()
            "WORLD" -> byId("wp_world_stremio_hub") ?: wallpapers.first()
            "COUNTRIES" -> byId("wp_countries_nations") ?: wallpapers.first()
            "GAMES" -> byId("wp_games_arcade_royal") ?: wallpapers.first()
            "SPORT" -> byId(BackdropStyle.ROYAL_STADIUM.name) ?: wallpapers.first()
            "KIDS" -> byId(BackdropStyle.ROYAL_THEATER.name) ?: wallpapers.first()
            "MOVIES", "SERIES", "REPLAY" -> byId(BackdropStyle.ROYAL_CINEMA.name) ?: wallpapers.first()
            "LIVE_TV", "STORE", "SETTINGS", "QR_TRANSFER", "FAVORITES", "SEARCH" ->
                byId(BackdropStyle.ROYAL_LOUNGE.name) ?: wallpapers.first()
            else -> byId(BackdropStyle.AUTO_BY_RUBRIC.name) ?: wallpapers.first()
        }
    }
}
