package com.example.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.RoyalGlassCard
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay

@Composable
fun MillionaireGame(
    onFinish: (Int) -> Unit
) {
    val questions = remember {
        val easy = GamesQuestionBank.trivia.filter { it.difficulty == GameDifficulty.EASY }.shuffled()
        val med = GamesQuestionBank.trivia.filter { it.difficulty == GameDifficulty.MEDIUM }.shuffled()
        val hard = GamesQuestionBank.trivia.filter { it.difficulty == GameDifficulty.HARD || it.difficulty == GameDifficulty.EXPERT }.shuffled()
        (easy.take(5) + med.take(5) + hard.take(5) + GamesQuestionBank.trivia.shuffled()).distinctBy { it.promptAr }.take(15)
    }
    var round by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }
    var wonPrize by remember { mutableIntStateOf(0) }
    var timerSec by remember { mutableIntStateOf(30) }

    var used5050 by remember { mutableStateOf(false) }
    var hiddenIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var usedAudience by remember { mutableStateOf(false) }
    var audienceHint by remember { mutableStateOf<String?>(null) }
    var usedSkip by remember { mutableStateOf(false) }

    LaunchedEffect(round, finished, selected) {
        if (!finished && selected == null) {
            timerSec = 30
            while (timerSec > 0 && selected == null && !finished) {
                delay(1000L)
                timerSec--
            }
            if (timerSec == 0 && selected == null && !finished) {
                finished = true
                onFinish(wonPrize)
            }
        }
    }

    fun restart() {
        round = 0
        selected = null
        finished = false
        wonPrize = 0
        used5050 = false
        usedAudience = false
        usedSkip = false
        hiddenIndices = emptySet()
        audienceHint = null
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_millionaire_board")) {
        if (finished) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(48.dp))
                Text(
                    text = if (wonPrize >= 1_000_000) "مبروك! فزت بالمليون!" else "انتهت المسابقة",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SubtleGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("الرصيد النهائي: $wonPrize نقطة", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                Button(
                    onClick = ::restart,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                    modifier = Modifier.testTag("millionaire_restart_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("العب من جديد")
                }
            }
        } else {
            val q = questions[round]
            val currentPrize = GamesQuestionBank.millionaireLadder.getOrElse(round) { 1_000_000 }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = SubtleGold.copy(alpha = 0.22f), shape = RoundedCornerShape(50)) {
                        Text(
                            text = "السؤال ${round + 1}/15 • $currentPrize",
                            color = SubtleGold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = if (timerSec <= 7) StatusAlert else SkyBlueGlow, modifier = Modifier.size(18.dp))
                        Text("${timerSec}ث", color = if (timerSec <= 7) StatusAlert else SilverCrisp, fontWeight = FontWeight.Bold)
                    }
                }

                // Prize ladder strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GamesQuestionBank.millionaireLadder.forEachIndexed { idx, prize ->
                        val active = idx == round
                        val passed = idx < round
                        Surface(
                            color = when {
                                active -> SubtleGold
                                passed -> StatusEmerald.copy(alpha = 0.28f)
                                else -> RoyalSurfaceElevated
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "$prize",
                                color = if (active) RoyalCanvas else SilverCrisp,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Lifelines
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            used5050 = true
                            val wrong = q.options.indices.filter { it != q.correctIndex }.shuffled().take(2)
                            hiddenIndices = wrong.toSet()
                        },
                        enabled = !used5050 && selected == null,
                        modifier = Modifier.weight(1f).testTag("lifeline_5050")
                    ) { Text("50:50") }
                    OutlinedButton(
                        onClick = {
                            usedAudience = true
                            val pctCorrect = (54..78).random()
                            audienceHint = "رأي الجمهور: الخيار (${q.options[q.correctIndex]}) بنسبة $pctCorrect%"
                        },
                        enabled = !usedAudience && selected == null,
                        modifier = Modifier.weight(1f).testTag("lifeline_audience")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("الجمهور")
                    }
                    OutlinedButton(
                        onClick = {
                            usedSkip = true
                            hiddenIndices = emptySet()
                            audienceHint = null
                            if (round + 1 < questions.size) round++ else {
                                finished = true
                                onFinish(wonPrize)
                            }
                        },
                        enabled = !usedSkip && selected == null,
                        modifier = Modifier.weight(1f).testTag("lifeline_skip")
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تخطي")
                    }
                }

                if (!audienceHint.isNullOrBlank()) {
                    Text(audienceHint!!, color = SkyBlueGlow, style = MaterialTheme.typography.bodySmall)
                }

                Text(q.promptAr, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)

                q.options.forEachIndexed { idx, opt ->
                    if (hiddenIndices.contains(idx)) return@forEachIndexed
                    val isChosen = selected == idx
                    val isRight = idx == q.correctIndex
                    var focused by remember { mutableStateOf(false) }
                    val bg = when {
                        selected == null -> RoyalSurfaceElevated
                        isRight -> StatusEmerald.copy(alpha = 0.35f)
                        isChosen -> StatusAlert.copy(alpha = 0.35f)
                        else -> RoyalCanvas
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(if (focused || isChosen) 2.dp else 1.dp, if (focused) SubtleGold else SilverBorder, RoundedCornerShape(16.dp))
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .clickable(enabled = selected == null) {
                                selected = idx
                                if (isRight) {
                                    wonPrize = currentPrize
                                }
                            }
                            .testTag("millionaire_option_$idx")
                    ) {
                        Text(opt, color = SilverCrisp, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }

                if (selected != null) {
                    val isRight = selected == q.correctIndex
                    Button(
                        onClick = {
                            if (isRight && round + 1 < questions.size) {
                                round++
                                selected = null
                                hiddenIndices = emptySet()
                                audienceHint = null
                            } else {
                                finished = true
                                onFinish(wonPrize)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isRight && round + 1 < questions.size) "السؤال التالي" else "عرض النتيجة النهائية")
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedQuizGame(
    difficulty: GameDifficulty,
    onFinish: (Int) -> Unit
) {
    val pool = remember { GamesQuestionBank.trivia.shuffled() }
    var idx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableIntStateOf(60) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(finished) {
        if (!finished) {
            while (timeLeft > 0) {
                delay(1000L)
                timeLeft--
            }
            finished = true
            onFinish(score)
        }
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_speed_quiz_board")) {
        if (finished) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text("انتهى الوقت!", style = MaterialTheme.typography.headlineSmall, color = SubtleGold, fontWeight = FontWeight.Bold)
                Text("النتيجة: $score نقطة", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                Button(onClick = {
                    idx = 0; score = 0; streak = 0; timeLeft = 60; finished = false
                }) { Text("إعادة التحدي") }
            }
        } else {
            val q = pool[idx % pool.size]
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("النقاط: $score (تتالي ×$streak)", color = SubtleGold, fontWeight = FontWeight.Bold)
                    Text("${timeLeft}ث", color = if (timeLeft <= 10) StatusAlert else SkyBlueGlow, fontWeight = FontWeight.ExtraBold)
                }
                LinearProgressIndicator(
                    progress = { timeLeft / 60f },
                    color = if (timeLeft <= 10) StatusAlert else SubtleGold,
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                Text(q.promptAr, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                q.options.forEachIndexed { oIdx, opt ->
                    Surface(
                        color = RoyalSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SilverBorder),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (oIdx == q.correctIndex) {
                                streak++
                                score += (10 + streak * 2) * difficulty.multiplier
                            } else {
                                streak = 0
                            }
                            idx++
                        }
                    ) {
                        Text(opt, color = SilverCrisp, modifier = Modifier.padding(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun GenericQuestionQuizGame(
    questions: List<TriviaQuestion>,
    showTopicChips: Boolean = false,
    onFinish: (Int) -> Unit
) {
    var selectedTopic by remember { mutableStateOf("الكل") }
    val filtered = remember(selectedTopic, questions) {
        if (!showTopicChips || selectedTopic == "الكل") questions.shuffled()
        else questions.filter { it.topicAr == selectedTopic }.ifEmpty { questions }.shuffled()
    }
    var idx by remember(selectedTopic) { mutableIntStateOf(0) }
    var score by remember(selectedTopic) { mutableIntStateOf(0) }
    var chosen by remember(selectedTopic) { mutableStateOf<Int?>(null) }
    var finished by remember(selectedTopic) { mutableStateOf(false) }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_quiz_generic_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showTopicChips) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GamesQuestionBank.topics.forEach { t ->
                        FilterChip(
                            selected = selectedTopic == t,
                            onClick = { selectedTopic = t },
                            label = { Text(t) }
                        )
                    }
                }
            }

            if (finished) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("النتيجة النهائية: $score / ${filtered.size * 10}", style = MaterialTheme.typography.titleLarge, color = SubtleGold, fontWeight = FontWeight.Bold)
                    Button(onClick = { idx = 0; score = 0; chosen = null; finished = false }) { Text("إعادة اللعب") }
                }
            } else {
                val q = filtered[idx]
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Surface(color = RoyalBluePrimary.copy(alpha = 0.6f), shape = RoundedCornerShape(50)) {
                        Text(q.topicAr, color = SilverCrisp, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Text("${idx + 1} / ${filtered.size} • $score نقطة", color = SilverMuted)
                }
                Text(q.promptAr, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                q.options.forEachIndexed { oIdx, opt ->
                    val bg = when {
                        chosen == null -> RoyalSurfaceElevated
                        oIdx == q.correctIndex -> StatusEmerald.copy(alpha = 0.35f)
                        chosen == oIdx -> StatusAlert.copy(alpha = 0.35f)
                        else -> RoyalCanvas
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (chosen == oIdx) SubtleGold else SilverBorder),
                        modifier = Modifier.fillMaxWidth().clickable(enabled = chosen == null) {
                            chosen = oIdx
                            if (oIdx == q.correctIndex) score += 10
                        }
                    ) {
                        Text(opt, color = SilverCrisp, modifier = Modifier.padding(14.dp))
                    }
                }
                if (chosen != null) {
                    if (q.explanationAr.isNotBlank()) {
                        Text(q.explanationAr, color = SkyBlueGlow, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (idx + 1 < filtered.size) {
                                idx++
                                chosen = null
                            } else {
                                finished = true
                                onFinish(score)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (idx + 1 < filtered.size) "التالي" else "إنهاء")
                    }
                }
            }
        }
    }
}
