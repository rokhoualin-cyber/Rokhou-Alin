package com.example.ui.screens

import com.example.ui.components.dpadKeyboardOnOk
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.AiDoctorDiagnosis
import com.example.ai.AiLoadState
import com.example.ai.AiRecommendationItem
import com.example.data.iptv.SubscriptionDoctorReport
import com.example.data.local.ChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodEntity
import com.example.ui.components.LocalSpectralPalette
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.SpectralLivePulseDot
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold

enum class AiHubTab(val labelAr: String, val testTag: String) {
    CONCIERGE("المساعد الذكي", "ai_tab_concierge"),
    DISCOVER("اكتشف بالذكاء", "ai_tab_discover"),
    DOCTOR("طبيب الاشتراكات", "ai_tab_doctor")
}

@Composable
fun AiHubScreen(
    subscriptions: List<SubscriptionEntity>,
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    chatMessages: List<AiChatMessage>,
    chatLoading: Boolean,
    chatError: String?,
    recsState: AiLoadState<List<AiRecommendationItem>>,
    doctorReport: SubscriptionDoctorReport?,
    doctorRunning: Boolean,
    doctorAiState: AiLoadState<AiDoctorDiagnosis>,
    initialTab: AiHubTab = AiHubTab.CONCIERGE,
    initialDoctorSubId: Long? = null,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onGenerateRecs: (String) -> Unit,
    onRunDoctor: (Long) -> Unit,
    onSyncSubscription: (Long) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onNavigateSubscriptions: () -> Unit
) {
    val spectral = LocalSpectralPalette.current
    var activeTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var selectedSubId by rememberSaveable(initialDoctorSubId, subscriptions.size) {
        mutableStateOf(
            initialDoctorSubId
                ?: subscriptions.firstOrNull { !it.isActive || it.lastError.isNotBlank() }?.id
                ?: subscriptions.firstOrNull()?.id
                ?: 0L
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Spectral AI Header
        RoyalGlassCard(
            highlightAccent = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(spectral.primaryGlow, RoyalPurple, SoftGold))
                        )
                        .border(1.dp, SilverCrisp.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = RoyalCanvas,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "الذكاء الطيفي • ROKHOU AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = SilverCrisp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SpectralLivePulseDot(size = 8.dp, color = spectral.primaryGlow)
                    }
                    Text(
                        text = "${channels.size} قناة • ${movies.size} فيلم • ${series.size} مسلسل • تشخيص فوري وترشيحات ذكية",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Sleek 3-Tab Switcher
        LazyRow(
            modifier = Modifier.focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(AiHubTab.entries) { tab ->
                val selected = activeTab == tab
                val icon = when (tab) {
                    AiHubTab.CONCIERGE -> Icons.Rounded.Psychology
                    AiHubTab.DISCOVER -> Icons.Rounded.AutoAwesome
                    AiHubTab.DOCTOR -> Icons.Rounded.Healing
                }
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = tab },
                    label = { Text(tab.labelAr, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = spectral.primaryGlow.copy(alpha = 0.28f),
                        selectedLabelColor = SilverCrisp,
                        selectedLeadingIconColor = SoftGold,
                        containerColor = RoyalCanvas.copy(alpha = 0.55f),
                        labelColor = SilverText,
                        iconColor = SkyBlueBright
                    ),
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }

        when (activeTab) {
            AiHubTab.CONCIERGE -> AiConciergePane(
                messages = chatMessages,
                isLoading = chatLoading,
                error = chatError,
                onSend = onSendChat,
                onClear = onClearChat,
                modifier = Modifier.weight(1f)
            )
            AiHubTab.DISCOVER -> AiDiscoverPane(
                movies = movies,
                series = series,
                channels = channels,
                state = recsState,
                onSelectMood = onGenerateRecs,
                onPlayMovie = onPlayMovie,
                onOpenSeries = onOpenSeries,
                onPlayChannel = onPlayChannel,
                modifier = Modifier.weight(1f)
            )
            AiHubTab.DOCTOR -> AiDoctorPane(
                subscriptions = subscriptions,
                selectedSubId = selectedSubId,
                onSelectSub = { selectedSubId = it },
                report = doctorReport,
                isRunning = doctorRunning,
                aiState = doctorAiState,
                onRunDoctor = onRunDoctor,
                onSyncSub = onSyncSubscription,
                onManageSubs = onNavigateSubscriptions,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AiConciergePane(
    messages: List<AiChatMessage>,
    isLoading: Boolean,
    error: String?,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spectral = LocalSpectralPalette.current
    var inputText by rememberSaveable { mutableStateOf("") }
    val quickPrompts = listOf(
        "اقترح لي فيلم سهرة رائع من مكتبتي",
        "أين أجد قنوات الرياضة والمباريات؟",
        "كيف أحل مشكل انقطاع القنوات؟",
        "اقترح لي مسلسل قصير ومشوّق"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickPrompts) { prompt ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RoyalCanvas.copy(alpha = 0.62f),
                    modifier = Modifier
                        .border(1.dp, spectral.rimBrush(0.5f), RoundedCornerShape(18.dp))
                        .clickable(enabled = !isLoading) { onSend(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverCrisp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        maxLines = 1
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "مرحباً بك في مساعد ROKHOU الذكي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SoftGold
                            )
                            Text(
                                text = "اسألني بالدارجة أو العربية أو الفرنسية عن أي فيلم أو مسلسل أو قناة في اشتراكك، أو اطلب مني تشخيص أي عطل.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    RoyalGlassCard(
                        highlightAccent = !msg.isUser,
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (msg.isUser) "أنت" else "ROKHOU AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) SkyBlueGlow else SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = msg.text.ifBlank { "..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverCrisp
                            )
                        }
                    }
                }
            }
            if (isLoading && messages.none { it.isStreaming }) {
                item {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = spectral.primaryGlow
                        )
                        Text("جاري التفكير...", style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                }
            }
            if (!error.isNullOrBlank()) {
                item {
                    AiErrorBanner(message = error)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("ai_chat_clear_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "محادثة جديدة", tint = SilverText)
                }
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("اكتب سؤالك هنا...", color = SilverMuted) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = spectral.primaryGlow,
                    unfocusedBorderColor = SilverBorder.copy(alpha = 0.45f),
                    focusedTextColor = SilverCrisp,
                    unfocusedTextColor = SilverCrisp,
                    focusedContainerColor = RoyalCanvas.copy(alpha = 0.65f),
                    unfocusedContainerColor = RoyalCanvas.copy(alpha = 0.50f)
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty() && !isLoading) {
                        inputText = ""
                        onSend(trimmed)
                    }
                }),
                modifier = Modifier.dpadKeyboardOnOk()
                    .weight(1f)
                    .testTag("ai_chat_input")
            )
            Button(
                onClick = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty() && !isLoading) {
                        inputText = ""
                        onSend(trimmed)
                    }
                },
                enabled = !isLoading && inputText.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = spectral.primaryGlow, contentColor = RoyalCanvas),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ai_chat_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
            }
        }
    }
}

@Composable
private fun AiDiscoverPane(
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    channels: List<ChannelEntity>,
    state: AiLoadState<List<AiRecommendationItem>>,
    onSelectMood: (String) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val spectral = LocalSpectralPalette.current
    val moods = listOf(
        "أكشن وإثارة",
        "سهرة عائلية",
        "خيال علمي",
        "رياضة ومباريات",
        "دراما مشوّقة",
        "وثائقيات مبهرة"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "اختر مزاجك الآن ليرشّح لك الذكاء الاصطناعي أفضل 6 خيارات:",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverText
        )
        LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(moods) { mood ->
                Button(
                    onClick = { onSelectMood(mood) },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalBluePrimary.copy(alpha = 0.78f),
                        contentColor = SilverCrisp
                    ),
                    modifier = Modifier.testTag("ai_mood_${mood.hashCode()}")
                ) {
                    Text(mood, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when (state) {
            is AiLoadState.Idle -> {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("اكتشاف ذكي فوري", style = MaterialTheme.typography.titleSmall, color = SoftGold, fontWeight = FontWeight.Bold)
                        Text("اضغط على أي مزاج بالأعلى ليحلل الذكاء الاصطناعي مكتبتك ويقترح عليك أمتع الخيارات مع نسبة التوافق.", style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    }
                }
            }
            is AiLoadState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = spectral.primaryGlow)
                        Text("جاري اختيار أفضل الترشيحات لك...", color = SilverText)
                    }
                }
            }
            is AiLoadState.Error -> AiErrorBanner(message = state.message)
            is AiLoadState.Success -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(state.data) { item ->
                        val matchedMovie = movies.firstOrNull { it.title.contains(item.title, ignoreCase = true) || item.title.contains(it.title, ignoreCase = true) }
                        val matchedSeries = series.firstOrNull { it.title.contains(item.title, ignoreCase = true) || item.title.contains(it.title, ignoreCase = true) }
                        val matchedChannel = channels.firstOrNull { it.name.contains(item.title, ignoreCase = true) || item.title.contains(it.name, ignoreCase = true) }
                        val canPlay = matchedMovie != null || matchedSeries != null || matchedChannel != null

                        RoyalGlassCard(highlightAccent = canPlay, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(spectral.primaryGlow.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (item.mediaType) {
                                            "LIVE" -> Icons.Rounded.LiveTv
                                            "SERIES" -> Icons.Rounded.Tv
                                            else -> Icons.Rounded.Movie
                                        },
                                        contentDescription = null,
                                        tint = SoftGold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SilverCrisp,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = SoftGold.copy(alpha = 0.20f)
                                        ) {
                                            Text(
                                                text = "${item.matchScore}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SoftGold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (item.category.isNotBlank()) {
                                        Text(item.category, style = MaterialTheme.typography.labelSmall, color = SkyBlueGlow)
                                    }
                                    Text(item.reason, style = MaterialTheme.typography.bodySmall, color = SilverText)
                                }
                                if (canPlay) {
                                    IconButton(
                                        onClick = {
                                            when {
                                                matchedMovie != null -> onPlayMovie(matchedMovie)
                                                matchedSeries != null -> onOpenSeries(matchedSeries)
                                                matchedChannel != null -> onPlayChannel(matchedChannel)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(spectral.primaryGlow.copy(alpha = 0.25f))
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل", tint = SilverCrisp)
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
private fun AiDoctorPane(
    subscriptions: List<SubscriptionEntity>,
    selectedSubId: Long,
    onSelectSub: (Long) -> Unit,
    report: SubscriptionDoctorReport?,
    isRunning: Boolean,
    aiState: AiLoadState<AiDoctorDiagnosis>,
    onRunDoctor: (Long) -> Unit,
    onSyncSub: (Long) -> Unit,
    onManageSubs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spectral = LocalSpectralPalette.current
    if (subscriptions.isEmpty()) {
        RoyalGlassCard(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Healing, contentDescription = null, tint = SoftGold, modifier = Modifier.size(40.dp))
                Text("لا توجد اشتراكات مضافة بعد", style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                Text("أضف اشتراك Xtream أو M3U أو Stalker ليقوم طبيب الاشتراكات الذكي بفحصه وإصلاحه تلقائياً.", color = SilverText)
                Button(onClick = onManageSubs, modifier = Modifier.testTag("doctor_add_sub_btn")) {
                    Text("إضافة اشتراك")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Text("اختر الاشتراك لتشخيصه بذكاء:", style = MaterialTheme.typography.bodyMedium, color = SilverText)
            Spacer(Modifier.height(8.dp))
            LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subscriptions, key = { it.id }) { sub ->
                    val selected = sub.id == selectedSubId
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSub(sub.id) },
                        label = { Text("${sub.name} (${sub.type})", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = spectral.primaryGlow.copy(alpha = 0.28f),
                            selectedLabelColor = SilverCrisp,
                            containerColor = RoyalCanvas.copy(alpha = 0.55f),
                            labelColor = SilverText
                        )
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { if (selectedSubId > 0L) onRunDoctor(selectedSubId) },
                    enabled = !isRunning && selectedSubId > 0L,
                    colors = ButtonDefaults.buttonColors(containerColor = spectral.primaryGlow, contentColor = RoyalCanvas),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_doctor_run_btn")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = RoyalCanvas)
                    } else {
                        Icon(Icons.Rounded.Healing, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "جاري الفحص..." else "تشخيص ذكي شامل", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { if (selectedSubId > 0L) onSyncSub(selectedSubId) },
                    enabled = !isRunning && selectedSubId > 0L,
                    modifier = Modifier.testTag("ai_doctor_sync_btn")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مزامنة ذكية")
                }
            }
        }

        if (report != null) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "نتائج الفحص الفني المباشر • ${report.subscriptionName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SoftGold
                        )
                        Text(
                            text = "الاستراتيجية الناجحة: ${report.winningStrategy.ifBlank { "لم يتم تحديدها بعد" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyBlueGlow
                        )
                        report.probes.forEach { probe ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (probe.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (probe.ok) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    val codeTag = probe.httpCode?.let { " • HTTP $it" }.orEmpty()
                                    val msTag = if (probe.latencyMs > 0L) " • ${probe.latencyMs}ms" else ""
                                    Text(
                                        text = "${probe.stage}$codeTag$msTag",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SilverCrisp
                                    )
                                    Text(
                                        text = probe.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = aiState is AiLoadState.Loading) {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SoftGold)
                        Text("الذكاء الاصطناعي يحلل التقرير ويجهّز الحل...", color = SilverCrisp)
                    }
                }
            }
        }

        when (aiState) {
            is AiLoadState.Error -> item { AiErrorBanner(message = aiState.message) }
            is AiLoadState.Success -> {
                val diag = aiState.data
                item {
                    RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when (diag.severity) {
                                        "OK" -> Icons.Rounded.CheckCircle
                                        "CRITICAL" -> Icons.Rounded.ErrorOutline
                                        else -> Icons.Rounded.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = when (diag.severity) {
                                        "OK" -> Color(0xFF4ADE80)
                                        "CRITICAL" -> Color(0xFFFDA4AF)
                                        else -> SoftGold
                                    }
                                )
                                Text(
                                    text = diag.headline,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SilverCrisp
                                )
                            }
                            Text(diag.rootCause, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                            Text(
                                text = "أفضل إجراء: ${diag.recommendedAction}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SkyBlueGlow
                            )
                            diag.steps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverCrisp
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun AiErrorBanner(message: String) {
    RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFFBBF24))
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = SilverCrisp)
        }
    }
}
