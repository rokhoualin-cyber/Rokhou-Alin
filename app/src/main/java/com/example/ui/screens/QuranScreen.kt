package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.RadioStationEntity
import com.example.data.services.AdhkarCatalog
import com.example.data.services.QiblaCalculator
import com.example.data.services.QuranIndexCatalog
import com.example.data.services.QuranReciter
import com.example.data.services.QuranVerse
import com.example.data.services.RamadanAstronomicalCalculator
import com.example.data.services.RamadanCity
import com.example.data.services.RamadanCityCatalog
import com.example.data.services.SurahInfo
import com.example.player.RadioPlaybackController
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import kotlinx.coroutines.delay
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val IslamicMidnight = Color(0xFF061614)
private val IslamicEmeraldDeep = Color(0xFF0C2B25)
private val IslamicEmerald = Color(0xFF134E43)
private val IslamicTealGlow = Color(0xFF2CB598)
private val IslamicGold = Color(0xFFE5C170)
private val IslamicParchment = Color(0xFFF6F1E3)

enum class QuranSectionTab(val labelAr: String) {
    MUSHAF("المصحف"),
    PRAYER("مواقيت الصلاة"),
    QIBLA("القبلة"),
    ADHKAR("الأذكار والأدعية"),
    RADIO("إذاعة القرآن")
}

enum class QuranListFilter(val labelAr: String) {
    ALL("114 سورة"),
    BOOKMARKS("المفضلة"),
    MAKKI("مكية"),
    MADANI("مدنية")
}

@Composable
fun QuranScreen(
    lastSurahNumber: Int,
    bookmarksCsv: String,
    verses: List<QuranVerse>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadSurah: (surahNumber: Int, reciter: QuranReciter) -> Unit,
    onToggleBookmark: (surahNumber: Int) -> Unit,
    quranRadioStations: List<RadioStationEntity> = emptyList(),
    onLoadQuranRadios: () -> Unit = {}
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(QuranSectionTab.MUSHAF) }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(QuranListFilter.ALL) }
    var selectedSurah by remember { mutableStateOf<SurahInfo?>(null) }
    var selectedReciter by remember { mutableStateOf(QuranReciter.ALAFASY) }
    var activeVerseIndex by remember { mutableIntStateOf(0) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }

    // City & optional runtime location for Prayer Times & Qibla
    var selectedCity by remember { mutableStateOf(RamadanCityCatalog.findById("algiers")) }
    var customCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationLabel by remember { mutableStateOf("الجزائر (تقديري)") }

    val bookmarks = remember(bookmarksCsv) {
        bookmarksCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchBestLastLocation(context)?.let { (lat, lon) ->
                customCoords = lat to lon
                locationLabel = String.format("موقعي الحالي (%.2f, %.2f)", lat, lon)
            }
        }
    }

    val requestLocation: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchBestLastLocation(context)?.let { (lat, lon) ->
                customCoords = lat to lon
                locationLabel = String.format("موقعي الحالي (%.2f, %.2f)", lat, lon)
            }
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    val audioPlayer = remember(context) {
        runCatching { ExoPlayer.Builder(context).build() }.getOrNull()
    }

    fun playVerseAt(index: Int, list: List<QuranVerse>) {
        val target = list.getOrNull(index) ?: return
        if (target.audioUrl.isBlank()) return
        activeVerseIndex = index
        audioPlayer?.let { p ->
            p.setMediaItem(MediaItem.fromUri(target.audioUrl))
            p.prepare()
            p.play()
        }
    }

    LaunchedEffect(isAudioPlaying) {
        while (isAudioPlaying && audioPlayer != null) {
            currentPositionMs = audioPlayer.currentPosition.coerceAtLeast(0L)
            totalDurationMs = audioPlayer.duration.coerceAtLeast(0L)
            delay(350L)
        }
    }

    DisposableEffect(audioPlayer, verses) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isAudioPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && activeVerseIndex + 1 < verses.size) {
                    playVerseAt(activeVerseIndex + 1, verses)
                }
            }
        }
        audioPlayer?.addListener(listener)
        onDispose {
            audioPlayer?.removeListener(listener)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioPlayer?.release()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(IslamicMidnight, IslamicEmeraldDeep.copy(alpha = 0.88f), IslamicMidnight)
                    )
                )
        ) {
            // Subtle Islamic Geometric Pattern Canvas
            IslamicGeometricBackdrop(modifier = Modifier.fillMaxSize())

            selectedSurah?.let { surah ->
                BackHandler {
                    audioPlayer?.stop()
                    selectedSurah = null
                }

                LaunchedEffect(surah.number, selectedReciter) {
                    activeVerseIndex = 0
                    currentPositionMs = 0L
                    totalDurationMs = 0L
                    onLoadSurah(surah.number, selectedReciter)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("quran_reader_view")
                ) {
                    Surface(
                        color = IslamicEmeraldDeep.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                        border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(
                                        onClick = {
                                            audioPlayer?.stop()
                                            selectedSurah = null
                                        },
                                        modifier = Modifier.testTag("quran_back_to_list")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = IslamicGold)
                                    }
                                    Column {
                                        Text(
                                            text = "سورة ${surah.arabicName}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = IslamicParchment,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${surah.number} • ${surah.ayahCount} آية • ${if (surah.revelationPlace.equals("Mecque", true)) "مكية" else "مدنية"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IslamicGold
                                        )
                                    }
                                }
                                IconButton(onClick = { onToggleBookmark(surah.number) }) {
                                    Icon(
                                        imageVector = if (bookmarks.contains(surah.number)) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "علامة مرجعية",
                                        tint = IslamicGold
                                    )
                                }
                            }

                            // Reciter Picker
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val reciterLabels = mapOf(
                                    QuranReciter.ALAFASY to "مشاري العفاسي",
                                    QuranReciter.ABDUL_BASIT to "عبد الباسط",
                                    QuranReciter.HUSARY to "محمود الحصري"
                                )
                                QuranReciter.entries.forEach { rec ->
                                    FilterChip(
                                        selected = selectedReciter == rec,
                                        onClick = { selectedReciter = rec },
                                        label = { Text(reciterLabels[rec] ?: rec.displayName) },
                                        shape = RoundedCornerShape(50),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = IslamicMidnight.copy(alpha = 0.7f),
                                            labelColor = SilverText,
                                            selectedContainerColor = IslamicEmerald,
                                            selectedLabelColor = IslamicGold
                                        ),
                                        modifier = Modifier.rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedReciter == rec)
                                    )
                                }
                            }

                            if (verses.isNotEmpty()) {
                                Surface(
                                    color = IslamicMidnight.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.35f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "تلاوة الآية ${verses.getOrNull(activeVerseIndex)?.numberInSurah ?: 1} من ${verses.size}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = IslamicParchment
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { if (activeVerseIndex > 0) playVerseAt(activeVerseIndex - 1, verses) },
                                                    enabled = activeVerseIndex > 0
                                                ) {
                                                    Icon(Icons.Default.SkipPrevious, contentDescription = "الآية السابقة", tint = SilverText)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (isAudioPlaying) audioPlayer?.pause()
                                                        else playVerseAt(activeVerseIndex, verses)
                                                    },
                                                    modifier = Modifier.testTag("quran_play_pause_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                        contentDescription = if (isAudioPlaying) "إيقاف مؤقت" else "استماع",
                                                        tint = IslamicGold
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { if (activeVerseIndex + 1 < verses.size) playVerseAt(activeVerseIndex + 1, verses) },
                                                    enabled = activeVerseIndex + 1 < verses.size
                                                ) {
                                                    Icon(Icons.Default.SkipNext, contentDescription = "الآية التالية", tint = SilverText)
                                                }
                                            }
                                        }
                                        if (totalDurationMs > 0L) {
                                            Slider(
                                                value = (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f),
                                                onValueChange = { frac ->
                                                    val pos = (frac * totalDurationMs).toLong()
                                                    currentPositionMs = pos
                                                    audioPlayer?.seekTo(pos)
                                                },
                                                colors = SliderDefaults.colors(
                                                    thumbColor = IslamicGold,
                                                    activeTrackColor = IslamicTealGlow,
                                                    inactiveTrackColor = IslamicEmerald
                                                ),
                                                modifier = Modifier.fillMaxWidth().height(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = IslamicGold)
                                Text("جاري تحميل الآيات والتلاوة...", color = IslamicParchment)
                            }
                        }
                    } else if (!errorMessage.isNullOrBlank()) {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                color = IslamicEmeraldDeep.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.3f))
                            ) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("يلزم الاتصال بالإنترنت لجلب نص السورة والصوت", style = MaterialTheme.typography.titleMedium, color = IslamicGold)
                                    Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = IslamicParchment)
                                    Button(
                                        onClick = { onLoadSurah(surah.number, selectedReciter) },
                                        colors = ButtonDefaults.buttonColors(containerColor = IslamicEmerald, contentColor = IslamicGold)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("إعادة المحاولة")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(verses, key = { _, v -> v.numberInSurah }) { idx, verse ->
                                val isActiveVerse = idx == activeVerseIndex && isAudioPlaying
                                Surface(
                                    color = if (isActiveVerse) IslamicEmerald.copy(alpha = 0.85f) else IslamicEmeraldDeep.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        width = if (isActiveVerse) 1.5.dp else 1.dp,
                                        color = if (isActiveVerse) IslamicGold else IslamicGold.copy(alpha = 0.18f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { playVerseAt(idx, verses) }
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = IslamicMidnight,
                                                shape = CircleShape,
                                                border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.55f))
                                            ) {
                                                Text(
                                                    text = "${verse.numberInSurah}",
                                                    color = IslamicGold,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            if (verse.audioUrl.isNotBlank()) {
                                                Icon(
                                                    Icons.Default.PlayArrow,
                                                    contentDescription = "تشغيل الآية",
                                                    tint = IslamicGold
                                                )
                                            }
                                        }
                                        Text(
                                            text = verse.arabicText,
                                            color = IslamicParchment,
                                            fontSize = 23.sp,
                                            lineHeight = 40.sp,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (verse.translationText.isNotBlank()) {
                                            Text(
                                                text = verse.translationText,
                                                color = SilverText.copy(alpha = 0.82f),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                return@Box
            }

            // Main Quran Hub
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("quran_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        color = IslamicEmeraldDeep.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = IslamicMidnight,
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, IslamicGold.copy(alpha = 0.6f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoStories,
                                        contentDescription = null,
                                        tint = IslamicGold,
                                        modifier = Modifier.padding(12.dp).size(26.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "القرآن الكريم والعبادات",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = IslamicParchment,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = RamadanAstronomicalCalculator.currentHijriDateLabel(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = IslamicGold
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Navigation Chips
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuranSectionTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                QuranSectionTab.MUSHAF -> Icons.Default.MenuBook
                                QuranSectionTab.PRAYER -> Icons.Default.AccessTime
                                QuranSectionTab.QIBLA -> Icons.Default.Explore
                                QuranSectionTab.ADHKAR -> Icons.Default.AutoStories
                                QuranSectionTab.RADIO -> Icons.Default.Radio
                            }
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = {
                                    activeTab = tab
                                    if (tab == QuranSectionTab.RADIO && quranRadioStations.isEmpty()) {
                                        onLoadQuranRadios()
                                    }
                                },
                                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(tab.labelAr) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = IslamicEmeraldDeep.copy(alpha = 0.8f),
                                    labelColor = SilverText,
                                    selectedContainerColor = IslamicEmerald,
                                    selectedLabelColor = IslamicGold
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = activeTab == tab,
                                    borderColor = IslamicGold.copy(alpha = 0.25f),
                                    selectedBorderColor = IslamicGold
                                ),
                                modifier = Modifier.testTag("quran_tab_${tab.name}")
                            )
                        }
                    }
                }

                when (activeTab) {
                    QuranSectionTab.MUSHAF -> {
                        val lastReadSurah = QuranIndexCatalog.surahs.firstOrNull { it.number == lastSurahNumber }
                            ?: QuranIndexCatalog.surahs.first()

                        item {
                            Surface(
                                color = IslamicEmerald.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.2.dp, IslamicGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSurah = lastReadSurah }
                                    .testTag("quran_resume_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("متابعة القراءة", style = MaterialTheme.typography.labelSmall, color = IslamicGold)
                                        Text(
                                            text = "سورة ${lastReadSurah.arabicName}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = IslamicParchment,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${lastReadSurah.ayahCount} آية • ${if (lastReadSurah.revelationPlace.equals("Mecque", true)) "مكية" else "مدنية"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SilverText
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { selectedSurah = lastReadSurah },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, IslamicGold)
                                    ) {
                                        Text("فتح", color = IslamicGold)
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("ابحث عن سورة بالاسم أو الرقم...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = IslamicGold) },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().testTag("quran_search_input")
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuranListFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = filter == f,
                                        onClick = { filter = f },
                                        label = { Text(f.labelAr) },
                                        shape = RoundedCornerShape(50),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = IslamicEmeraldDeep,
                                            labelColor = SilverText,
                                            selectedContainerColor = IslamicEmerald,
                                            selectedLabelColor = IslamicGold
                                        ),
                                        modifier = Modifier.testTag("quran_filter_${f.name}")
                                    )
                                }
                            }
                        }

                        val filteredSurahs = QuranIndexCatalog.surahs.filter { s ->
                            val matchesFilter = when (filter) {
                                QuranListFilter.ALL -> true
                                QuranListFilter.BOOKMARKS -> bookmarks.contains(s.number)
                                QuranListFilter.MAKKI -> s.revelationPlace.equals("Mecque", ignoreCase = true)
                                QuranListFilter.MADANI -> s.revelationPlace.equals("Médine", ignoreCase = true)
                            }
                            val q = searchQuery.trim()
                            val matchesSearch = q.isBlank() ||
                                s.number.toString() == q ||
                                s.arabicName.contains(q) ||
                                s.frenchName.contains(q, ignoreCase = true) ||
                                s.englishName.contains(q, ignoreCase = true)
                            matchesFilter && matchesSearch
                        }

                        items(filteredSurahs, key = { it.number }) { surah ->
                            val isBookmarked = bookmarks.contains(surah.number)
                            Surface(
                                color = IslamicEmeraldDeep.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSurah = surah }
                                    .testTag("quran_surah_${surah.number}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(IslamicMidnight)
                                            .border(1.dp, IslamicGold.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${surah.number}", color = IslamicGold, fontWeight = FontWeight.Bold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سورة ${surah.arabicName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IslamicParchment,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${surah.ayahCount} آية • ${if (surah.revelationPlace.equals("Mecque", true)) "مكية" else "مدنية"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SilverMuted
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleBookmark(surah.number) },
                                        modifier = Modifier.testTag("quran_bookmark_${surah.number}")
                                    ) {
                                        Icon(
                                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            contentDescription = "علامة مرجعية",
                                            tint = if (isBookmarked) IslamicGold else SilverMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    QuranSectionTab.PRAYER -> {
                        item {
                            val activeCity = remember(selectedCity, customCoords) {
                                customCoords?.let { (lat, lon) ->
                                    RamadanCity(
                                        id = "gps",
                                        name = locationLabel,
                                        countryFlag = "",
                                        latitude = lat,
                                        longitude = lon,
                                        timeZoneId = TimeZone.getDefault().id
                                    )
                                } ?: selectedCity
                            }
                            val schedule = remember(activeCity) {
                                RamadanAstronomicalCalculator.todaySchedule(activeCity)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(
                                    color = IslamicEmeraldDeep.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("مواقيت الصلاة اليوم", style = MaterialTheme.typography.titleMedium, color = IslamicGold, fontWeight = FontWeight.Bold)
                                                Text(activeCity.name, style = MaterialTheme.typography.bodySmall, color = IslamicParchment)
                                            }
                                            OutlinedButton(
                                                onClick = requestLocation,
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(1.dp, IslamicTealGlow),
                                                modifier = Modifier.testTag("quran_request_location_btn")
                                            ) {
                                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = IslamicTealGlow, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("موقعي", color = IslamicParchment)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            RamadanCityCatalog.cities.forEach { city ->
                                                FilterChip(
                                                    selected = customCoords == null && selectedCity.id == city.id,
                                                    onClick = {
                                                        customCoords = null
                                                        selectedCity = city
                                                        locationLabel = city.name
                                                    },
                                                    label = { Text(city.name, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }
                                }

                                val rows = listOf(
                                    "الفجر" to schedule.fajr,
                                    "الشروق" to schedule.sunrise,
                                    "الظهر" to schedule.dhuhr,
                                    "العصر" to schedule.asr,
                                    "المغرب" to schedule.maghribIftar,
                                    "العشاء" to schedule.isha
                                )
                                rows.forEach { (label, time) ->
                                    Surface(
                                        color = IslamicEmeraldDeep.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.2f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(label, color = IslamicParchment, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(time, color = IslamicGold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    QuranSectionTab.QIBLA -> {
                        item {
                            val lat = customCoords?.first ?: selectedCity.latitude
                            val lon = customCoords?.second ?: selectedCity.longitude
                            QiblaCompassCard(
                                latitude = lat,
                                longitude = lon,
                                cityName = if (customCoords != null) locationLabel else selectedCity.name,
                                onRequestLocation = requestLocation
                            )
                        }
                    }

                    QuranSectionTab.ADHKAR -> {
                        item {
                            AdhkarSectionContent()
                        }
                    }

                    QuranSectionTab.RADIO -> {
                        if (quranRadioStations.isEmpty()) {
                            item {
                                Surface(
                                    color = IslamicEmeraldDeep.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("إذاعة القرآن الكريم المباشرة", color = IslamicGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("اضغط لجلب إذاعات القرآن الرسمية والمباشرة وتشغيلها في الخلفية.", color = IslamicParchment, style = MaterialTheme.typography.bodySmall)
                                        Button(
                                            onClick = onLoadQuranRadios,
                                            colors = ButtonDefaults.buttonColors(containerColor = IslamicEmerald, contentColor = IslamicGold)
                                        ) {
                                            Text("تحميل إذاعات القرآن")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(quranRadioStations, key = { it.id }) { station ->
                                val radioState by RadioPlaybackController.state.collectAsStateWithLifecycle()
                                val isActive = radioState.activeStation?.id == station.id
                                Surface(
                                    color = if (isActive) IslamicEmerald else IslamicEmeraldDeep.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (isActive) IslamicGold else IslamicGold.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            RadioPlaybackController.playStation(context, station, quranRadioStations)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Default.Radio, contentDescription = null, tint = IslamicGold)
                                        Text(
                                            text = station.name,
                                            color = IslamicParchment,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = if (isActive && radioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "تشغيل",
                                            tint = IslamicGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QiblaCompassCard(
    latitude: Double,
    longitude: Double,
    cityName: String,
    onRequestLocation: () -> Unit
) {
    val context = LocalContext.current
    val qiblaBearing = remember(latitude, longitude) {
        QiblaCalculator.bearingToKaabaDegrees(latitude, longitude)
    }
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        hasSensor = rotSensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotMatrix, orientation)
                azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sm.unregisterListener(listener) }
    }

    val needleAngle = (qiblaBearing.toFloat() - azimuthDeg + 360f) % 360f

    Surface(
        color = IslamicEmeraldDeep.copy(alpha = 0.88f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, IslamicGold.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("qibla_compass_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("اتجاه القبلة", style = MaterialTheme.typography.titleLarge, color = IslamicGold, fontWeight = FontWeight.Bold)
            Text(
                text = "$cityName • ${qiblaBearing.roundToInt()}° (${QiblaCalculator.directionLabelAr(qiblaBearing)})",
                style = MaterialTheme.typography.bodyMedium,
                color = IslamicParchment
            )

            Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f - 10f
                    val c = center
                    drawCircle(color = IslamicMidnight, radius = r)
                    drawCircle(color = IslamicGold.copy(alpha = 0.55f), radius = r, style = Stroke(width = 3.dp.toPx()))
                    drawCircle(color = IslamicTealGlow.copy(alpha = 0.28f), radius = r * 0.72f, style = Stroke(width = 1.5.dp.toPx()))
                    for (deg in 0 until 360 step 30) {
                        val rad = Math.toRadians(deg.toDouble())
                        val start = Offset(c.x + (r * 0.88f * cos(rad)).toFloat(), c.y + (r * 0.88f * sin(rad)).toFloat())
                        val end = Offset(c.x + (r * cos(rad)).toFloat(), c.y + (r * sin(rad)).toFloat())
                        drawLine(IslamicGold.copy(alpha = 0.4f), start, end, strokeWidth = 2f)
                    }
                    rotate(degrees = needleAngle, pivot = c) {
                        val pointer = Path().apply {
                            moveTo(c.x, c.y - r * 0.78f)
                            lineTo(c.x - 14f, c.y + 18f)
                            lineTo(c.x + 14f, c.y + 18f)
                            close()
                        }
                        drawPath(pointer, color = IslamicGold)
                    }
                    drawCircle(color = IslamicParchment, radius = 8.dp.toPx())
                }
            }

            Text(
                text = if (hasSensor) {
                    "أدر الجهاز حتى يشير السهم الذهبي نحو الأعلى (مكة المكرمة)."
                } else {
                    "مستشعر البوصلة غير متوفر على هذا الجهاز؛ الزاوية الدقيقة من الشمال: ${qiblaBearing.roundToInt()}°."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
                textAlign = TextAlign.Center
            )

            OutlinedButton(
                onClick = onRequestLocation,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, IslamicTealGlow)
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = IslamicTealGlow, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("تحديث الموقع لحساب أدق", color = IslamicParchment)
            }
        }
    }
}

@Composable
private fun AdhkarSectionContent() {
    var selectedCat by remember { mutableStateOf(AdhkarCatalog.categories.first()) }
    val counts = remember { mutableStateMapOf<String, Int>() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdhkarCatalog.categories.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = IslamicEmeraldDeep,
                        labelColor = SilverText,
                        selectedContainerColor = IslamicEmerald,
                        selectedLabelColor = IslamicGold
                    )
                )
            }
        }

        AdhkarCatalog.items.filter { it.category == selectedCat }.forEach { item ->
            val current = counts[item.id] ?: 0
            val done = current >= item.repeatCount
            Surface(
                color = if (done) IslamicEmerald.copy(alpha = 0.65f) else IslamicEmeraldDeep.copy(alpha = 0.85f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (done) IslamicTealGlow else IslamicGold.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (current < item.repeatCount) counts[item.id] = current + 1
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = item.arabicText,
                        color = IslamicParchment,
                        fontSize = 19.sp,
                        lineHeight = 32.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.reference, color = SilverMuted, style = MaterialTheme.typography.labelSmall)
                        Surface(
                            color = if (done) IslamicTealGlow.copy(alpha = 0.25f) else IslamicMidnight,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (done) IslamicTealGlow else IslamicGold.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "$current / ${item.repeatCount}",
                                color = if (done) IslamicTealGlow else IslamicGold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslamicGeometricBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val step = 120.dp.toPx()
        val stroke = IslamicGold.copy(alpha = 0.045f)
        var y = 0f
        while (y < size.height + step) {
            var x = 0f
            while (x < size.width + step) {
                val r = step * 0.32f
                val path = Path().apply {
                    moveTo(x, y - r)
                    lineTo(x + r, y)
                    lineTo(x, y + r)
                    lineTo(x - r, y)
                    close()
                }
                drawPath(path, color = stroke, style = Stroke(width = 1.dp.toPx()))
                x += step
            }
            y += step
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchBestLastLocation(context: Context): Pair<Double, Double>? {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        val loc = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        loc?.let { it.latitude to it.longitude }
    }.getOrNull()
}
