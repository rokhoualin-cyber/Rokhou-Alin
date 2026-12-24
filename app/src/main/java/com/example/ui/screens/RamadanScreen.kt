package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.ChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.data.services.RamadanAstronomicalCalculator
import com.example.data.services.RamadanCityCatalog
import com.example.data.services.RamadanDaySchedule
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import androidx.compose.foundation.BorderStroke
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class RamadanModeTab(val label: String) {
    SCHEDULE_CALENDAR("Horaires, Prières & 30j"),
    ADHKAR_TASBIH("Adhkar & Tasbih"),
    RAMADAN_CATALOG("Séries & Chaînes Ramadan")
}

private data class DhikrEntry(
    val id: String,
    val category: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val targetCount: Int
)

private val authenticAdhkar = listOf(
    DhikrEntry(
        id = "sabah_1",
        category = "Matin",
        arabic = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ وَالْحَمْدُ لِلَّهِ",
        transliteration = "Asbahna wa asbahal-mulku lillah, wal-hamdu lillah.",
        translation = "Nous voici au matin et la royauté appartient à Allah ; louange à Allah.",
        targetCount = 1
    ),
    DhikrEntry(
        id = "masa_1",
        category = "Soir",
        arabic = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ وَالْحَمْدُ لِلَّهِ",
        transliteration = "Amsayna wa amsal-mulku lillah, wal-hamdu lillah.",
        translation = "Nous voici au soir et la royauté appartient à Allah ; louange à Allah.",
        targetCount = 1
    ),
    DhikrEntry(
        id = "istighfar",
        category = "Quotidien",
        arabic = "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ",
        transliteration = "Astaghfirullaha wa atubu ilayh.",
        translation = "Je demande pardon à Allah et je me repens auprès de Lui.",
        targetCount = 33
    ),
    DhikrEntry(
        id = "subhanallah_bi_hamdihi",
        category = "Après la prière",
        arabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
        transliteration = "SubhanAllahi wa bihamdihi, SubhanAllahil-Adhim.",
        translation = "Gloire et louange à Allah, Gloire à Allah l'Immense.",
        targetCount = 33
    ),
    DhikrEntry(
        id = "salat_ala_nabi",
        category = "Bénédiction",
        arabic = "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        transliteration = "Allahumma salli wa sallim 'ala nabiyyina Muhammad.",
        translation = "Ô Allah, prie sur notre Prophète Muhammad et accorde-lui la paix.",
        targetCount = 10
    )
)

@Composable
fun RamadanScreen(
    selectedCityId: String,
    imsakNotifyEnabled: Boolean,
    iftarNotifyEnabled: Boolean,
    onSelectCity: (String) -> Unit,
    onUpdateNotifications: (imsak: Boolean, iftar: Boolean) -> Unit,
    onTriggerNotification: (title: String, message: String) -> Unit,
    channels: List<ChannelEntity> = emptyList(),
    movies: List<VodEntity> = emptyList(),
    series: List<SeriesEntity> = emptyList(),
    onPlayChannel: (ChannelEntity) -> Unit = {},
    onPlayMovie: (VodEntity) -> Unit = {},
    onOpenSeries: (SeriesEntity) -> Unit = {},
    onOpenQuran: () -> Unit = {}
) {
    val context = LocalContext.current
    val city = remember(selectedCityId) { RamadanCityCatalog.findById(selectedCityId) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeMode by remember { mutableStateOf(RamadanModeTab.SCHEDULE_CALENDAR) }
    var selectedTasbihPhrase by remember { mutableStateOf("SubhanAllah") }
    var tasbihCount by remember { mutableIntStateOf(0) }
    var tasbihTotal by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val hijriToday = remember(nowMs / 60_000L) {
        RamadanAstronomicalCalculator.currentHijriDateLabel(nowMs)
    }
    val todaySchedule = remember(city, nowMs / 60_000L) {
        RamadanAstronomicalCalculator.todaySchedule(city, nowMs)
    }
    val monthCalendar = remember(city) {
        RamadanAstronomicalCalculator.generateRamadanMonthCalendar(city)
    }

    val countdownText = remember(city, todaySchedule, nowMs) {
        computeNextEventCountdown(city.timeZoneId, todaySchedule, nowMs)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTriggerNotification(
                "Alerte Ramadan • ${city.name}",
                "Imsak à ${todaySchedule.imsak} • Iftar (Maghrib) à ${todaySchedule.maghribIftar}"
            )
        } else {
            onTriggerNotification(
                "Rappel Ramadan • ${city.name}",
                "Imsak ${todaySchedule.imsak} / Iftar ${todaySchedule.maghribIftar}"
            )
        }
    }

    fun sendNotificationSafe() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        onTriggerNotification(
            "Horaires Ramadan • ${city.name}",
            "Imsak ${todaySchedule.imsak} • Fajr ${todaySchedule.fajr} • Iftar ${todaySchedule.maghribIftar}"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ramadan_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.RAMADAN,
                title = "Ramadan, Prières & Adhkar",
                subtitle = "$hijriToday • Calcul astronomique hors ligne & Tasbih",
                trailingAction = {
                    androidx.compose.material3.OutlinedButton(
                        onClick = onOpenQuran,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, SubtleGold),
                        modifier = Modifier.testTag("ramadan_open_quran_button")
                    ) {
                        Icon(Icons.Default.AutoStories, contentDescription = "Coran", tint = SubtleGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Coran", color = SilverCrisp)
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RamadanModeTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeMode == tab,
                        onClick = { activeMode = tab },
                        label = { Text(tab.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = RoyalSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = RoyalBluePrimary,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeMode == tab,
                            borderColor = SilverBorder,
                            selectedBorderColor = SkyBlueGlow
                        ),
                        modifier = Modifier.testTag("ramadan_tab_${tab.name}")
                    )
                }
            }
        }

        if (activeMode == RamadanModeTab.RAMADAN_CATALOG) {
            val ramadanKeywords = listOf(
                "ramadan", "islam", "quran", "coran", "iqraa", "makkah", "mekkah", "madinah",
                "medina", "majd", "sunnah", "muslim", "halal", "religion", "religieux", "mosque",
                "taraweeh", "tarawih", "رمضان", "قرآن", "إسلام", "السنة", "مكة", "المدينة", "مسلسل"
            )
            val ramadanChannels = channels.filter { ch ->
                val blob = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
                ramadanKeywords.any { blob.contains(it) }
            }
            val ramadanMovies = movies.filter { m ->
                val blob = "${m.title} ${m.genre} ${m.description}".lowercase()
                ramadanKeywords.any { blob.contains(it) }
            }
            val ramadanSeries = series.filter { s ->
                val blob = "${s.title} ${s.genre} ${s.summary}".lowercase()
                ramadanKeywords.any { blob.contains(it) }
            }

            if (ramadanChannels.isEmpty() && ramadanMovies.isEmpty() && ramadanSeries.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Aucun programme Ramadan ou chaîne islamique dans vos abonnements actifs",
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Lorsque votre abonnement Xtream, M3U/M3U8 ou Stalker contient des chaînes religieuses (Makkah, Madinah, Iqraa, Coran…) ou des séries Ramadan, elles s'affichent automatiquement ici.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                        }
                    }
                }
            }
            if (ramadanChannels.isNotEmpty()) {
                item {
                    SectionHeader("Chaînes Islamiques & Coran TV (${ramadanChannels.size})")
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ramadanChannels, key = { it.id }) { ch ->
                            MediaPosterCard(
                                title = ch.name,
                                subtitle = ch.currentProgram.ifBlank { ch.category },
                                posterUrl = ch.logoUrl,
                                isFavorite = false,
                                badgeText = "DIRECT",
                                onClick = { onPlayChannel(ch) }
                            )
                        }
                    }
                }
            }
            if (ramadanSeries.isNotEmpty()) {
                item {
                    SectionHeader("Séries & Feuilletons Ramadan (${ramadanSeries.size})")
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ramadanSeries, key = { it.id }) { s ->
                            MediaPosterCard(
                                title = s.title,
                                subtitle = s.genre.ifBlank { s.year },
                                posterUrl = s.posterUrl,
                                isFavorite = false,
                                badgeText = "SÉRIE",
                                onClick = { onOpenSeries(s) }
                            )
                        }
                    }
                }
            }
            if (ramadanMovies.isNotEmpty()) {
                item {
                    SectionHeader("Films & Récits Ramadan (${ramadanMovies.size})")
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ramadanMovies, key = { it.id }) { m ->
                            MediaPosterCard(
                                title = m.title,
                                subtitle = m.genre.ifBlank { m.year },
                                posterUrl = m.posterUrl,
                                isFavorite = false,
                                badgeText = "VOD",
                                onClick = { onPlayMovie(m) }
                            )
                        }
                    }
                }
            }
        } else if (activeMode == RamadanModeTab.ADHKAR_TASBIH) {
            item {
                RoyalGlassCard(
                    highlightAccent = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ramadan_tasbih_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Tasbih Numérique",
                            style = MaterialTheme.typography.titleLarge,
                            color = SilverCrisp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("SubhanAllah", "Alhamdulillah", "Allahu Akbar", "Astaghfirullah").forEach { phrase ->
                                FilterChip(
                                    selected = selectedTasbihPhrase == phrase,
                                    onClick = {
                                        selectedTasbihPhrase = phrase
                                        tasbihCount = 0
                                    },
                                    label = { Text(phrase) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RoyalSurfaceElevated,
                                        labelColor = SilverText,
                                        selectedContainerColor = RoyalBluePrimary,
                                        selectedLabelColor = SilverCrisp
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedTasbihPhrase == phrase,
                                        borderColor = SilverBorder,
                                        selectedBorderColor = SubtleGold
                                    ),
                                    modifier = Modifier.testTag("tasbih_phrase_$phrase")
                                )
                            }
                        }
                        Text(
                            text = "$selectedTasbihPhrase : $tasbihCount / 33",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("tasbih_counter_text")
                        )
                        Text(
                            text = "Total session : $tasbihTotal",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    tasbihCount++
                                    tasbihTotal++
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("tasbih_increment_button")
                            ) {
                                Text("+1 Compter", fontWeight = FontWeight.Bold)
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = { tasbihCount = 0 },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, SilverBorder),
                                modifier = Modifier.testTag("tasbih_reset_button")
                            ) {
                                Text("Réinitialiser", color = SilverText)
                            }
                        }
                    }
                }
            }

            items(authenticAdhkar, key = { it.id }) { dhikr ->
                RoyalGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dhikr_card_${dhikr.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${dhikr.category} • Répéter ${dhikr.targetCount}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = SubtleGold
                        )
                        Text(
                            text = dhikr.arabic,
                            style = MaterialTheme.typography.titleLarge,
                            color = SilverCrisp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                        Text(dhikr.transliteration, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        Text(dhikr.translation, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
                    }
                }
            }
        } else {
        // City Selector
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.LocationCity, contentDescription = null, tint = SubtleGold)
                        Text(
                            text = "Ville de référence : ${city.countryFlag} ${city.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RamadanCityCatalog.cities.forEach { c ->
                            FilterChip(
                                selected = c.id == city.id,
                                onClick = { onSelectCity(c.id) },
                                label = { Text("${c.countryFlag} ${c.name}") },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = RoyalSurfaceElevated,
                                    labelColor = SilverText,
                                    selectedContainerColor = RoyalBluePrimary,
                                    selectedLabelColor = SilverCrisp
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = c.id == city.id,
                                    borderColor = SilverBorder,
                                    selectedBorderColor = SkyBlueGlow
                                ),
                                modifier = Modifier.testTag("ramadan_city_${c.id}")
                            )
                        }
                    }
                }
            }
        }

        // Countdown & Today's Prayer & Ramadan Times
        item {
            RoyalGlassCard(
                highlightAccent = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ramadan_today_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("HORAIRES DE PRIÈRE & PROCHAINE ÉCHÉANCE", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.titleLarge,
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(Icons.Default.WbTwilight, contentDescription = null, tint = SubtleGold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RamadanHighlightBox(
                            label = "IMSAK",
                            time = todaySchedule.imsak,
                            modifier = Modifier.weight(1f)
                        )
                        RamadanHighlightBox(
                            label = "FAJR",
                            time = todaySchedule.fajr,
                            modifier = Modifier.weight(1f)
                        )
                        RamadanHighlightBox(
                            label = "IFTAR (MAGHRIB)",
                            time = todaySchedule.maghribIftar,
                            modifier = Modifier.weight(1f),
                            accentGold = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Chourouk : ${todaySchedule.sunrise}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                        Text("Dhuhr : ${todaySchedule.dhuhr}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                        Text("Asr : ${todaySchedule.asr}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                        Text("Icha : ${todaySchedule.isha}", style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                }
            }
        }

        // Notifications Config
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = SubtleGold)
                        Text("Notifications Imsak & Iftar", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rappel quotidien Imsak (${todaySchedule.imsak})", color = SilverText)
                        Switch(
                            checked = imsakNotifyEnabled,
                            onCheckedChange = { onUpdateNotifications(it, iftarNotifyEnabled) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SilverCrisp,
                                checkedTrackColor = RoyalBluePrimary,
                                uncheckedThumbColor = SilverMuted,
                                uncheckedTrackColor = RoyalSurfaceElevated
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rappel quotidien Iftar (${todaySchedule.maghribIftar})", color = SilverText)
                        Switch(
                            checked = iftarNotifyEnabled,
                            onCheckedChange = { onUpdateNotifications(imsakNotifyEnabled, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SilverCrisp,
                                checkedTrackColor = RoyalBluePrimary,
                                uncheckedThumbColor = SilverMuted,
                                uncheckedTrackColor = RoyalSurfaceElevated
                            )
                        )
                    }
                    Button(
                        onClick = { sendNotificationSafe() },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.testTag("ramadan_test_notification_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Envoyer alerte Imsak / Iftar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 30-Day Ramadan Calendar
        item {
            Text(
                text = "Calendrier complet du mois de Ramadan (30 jours)",
                style = MaterialTheme.typography.titleLarge,
                color = SilverCrisp
            )
        }

        item {
            Surface(
                color = RoyalPurple,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Jour", style = MaterialTheme.typography.labelLarge, color = SubtleGold, modifier = Modifier.weight(0.8f))
                    Text("Date", style = MaterialTheme.typography.labelLarge, color = SilverCrisp, modifier = Modifier.weight(1.3f))
                    Text("Imsak", style = MaterialTheme.typography.labelLarge, color = SilverCrisp, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                    Text("Fajr", style = MaterialTheme.typography.labelLarge, color = SilverText, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                    Text("Iftar", style = MaterialTheme.typography.labelLarge, color = SubtleGold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                }
            }
        }

        items(monthCalendar, key = { it.ramadanDay }) { day ->
            Surface(
                color = RoyalCanvas.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ramadan_day_${day.ramadanDay}")
            ) {
                Column {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${day.ramadanDay} Ram.",
                            style = MaterialTheme.typography.labelLarge,
                            color = SubtleGold,
                            modifier = Modifier.weight(0.8f)
                        )
                        Text(
                            text = day.gregorianLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverCrisp,
                            modifier = Modifier.weight(1.3f)
                        )
                        Text(
                            text = day.imsak,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverCrisp,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = day.fajr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = day.maghribIftar,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = SubtleGold,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.End
                        )
                    }
                    HorizontalDivider(color = SilverBorder.copy(alpha = 0.5f))
                }
            }
        }
        }
    }
}

@Composable
private fun RamadanHighlightBox(
    label: String,
    time: String,
    modifier: Modifier = Modifier,
    accentGold: Boolean = false
) {
    Column(
        modifier = modifier
            .background(RoyalCanvas.copy(alpha = 0.86f), RoundedCornerShape(18.dp))
            .border(1.dp, if (accentGold) SubtleGold.copy(alpha = 0.8f) else SilverBorder, RoundedCornerShape(18.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (accentGold) SubtleGold else SilverMuted, maxLines = 1)
        Text(time, style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
    }
}

private fun computeNextEventCountdown(
    timeZoneId: String,
    schedule: RamadanDaySchedule,
    nowMs: Long
): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply { timeInMillis = nowMs }
    val currentSec = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
    val imsakSec = schedule.imsakMinutes * 60
    val iftarSec = schedule.iftarMinutes * 60

    val (eventLabel, diffSec) = when {
        currentSec < imsakSec -> "Imsak" to (imsakSec - currentSec)
        currentSec < iftarSec -> "Iftar (Maghrib)" to (iftarSec - currentSec)
        else -> "Imsak (demain)" to ((24 * 3600 - currentSec) + imsakSec)
    }
    val h = diffSec / 3600
    val m = (diffSec % 3600) / 60
    val s = diffSec % 60
    return "$eventLabel dans " + String.format(Locale.US, "%02dh %02dm %02ds", h, m, s)
}
