package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.games.CrosswordGame
import com.example.games.GameCategory
import com.example.games.GameDifficulty
import com.example.games.GameId
import com.example.games.GamesProgressStore
import com.example.games.GamesQuestionBank
import com.example.games.GenericQuestionQuizGame
import com.example.games.GuessWordGame
import com.example.games.MemoryMatchGame
import com.example.games.MentalMathGame
import com.example.games.MillionaireGame
import com.example.games.NumberSequenceGame
import com.example.games.SlidingTilePuzzleGame
import com.example.games.SpeedQuizGame
import com.example.games.SudokuGame
import com.example.games.WordSearchGame
import com.example.games.WordScrambleGame
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SubtleGold

@Composable
fun GamesScreen(
    bestQuizScore: Int,
    bestMemoryMoves: Int,
    totalWins: Int,
    onRecordQuizScore: (Int) -> Unit,
    onRecordMemoryMoves: (Int) -> Unit,
    onIncrementWin: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context) { GamesProgressStore(context) }
    var stats by remember { mutableStateOf(store.load()) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var selectedDifficulty by remember { mutableStateOf(GameDifficulty.MEDIUM) }
    var previewGame by remember { mutableStateOf<GameId?>(null) }
    var activeGame by remember { mutableStateOf<GameId?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    fun saveGameResult(gameId: GameId, score: Int) {
        stats = store.recordResult(gameId, score, selectedDifficulty)
        if (gameId == GameId.MILLIONAIRE || gameId == GameId.CULTURE_QUIZ || gameId == GameId.SPEED_QUIZ) {
            onRecordQuizScore(score)
        }
        onIncrementWin()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        // Active Game Play Screen
        activeGame?.let { game ->
            BackHandler {
                activeGame = null
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("games_active_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { activeGame = null },
                            modifier = Modifier.testTag("games_back_to_hub")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للمركز", tint = SubtleGold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.titleAr, style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "أفضل نتيجة: ${stats.bestScores[game.name] ?: 0} • المستوى: ${selectedDifficulty.labelAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubtleGold
                            )
                        }
                    }
                }
                item {
                    when (game) {
                        GameId.MILLIONAIRE -> MillionaireGame(onFinish = { saveGameResult(game, it) })
                        GameId.SPEED_QUIZ -> SpeedQuizGame(difficulty = selectedDifficulty, onFinish = { saveGameResult(game, it) })
                        GameId.CULTURE_QUIZ -> GenericQuestionQuizGame(questions = GamesQuestionBank.trivia, showTopicChips = true, onFinish = { saveGameResult(game, it) })
                        GameId.SYNONYMS_ANTONYMS -> GenericQuestionQuizGame(questions = GamesQuestionBank.synonymsAntonyms, onFinish = { saveGameResult(game, it) })
                        GameId.ODD_ONE_OUT -> GenericQuestionQuizGame(questions = GamesQuestionBank.oddOneOut, onFinish = { saveGameResult(game, it) })
                        GameId.CROSSWORD -> CrosswordGame(onFinish = { saveGameResult(game, it) })
                        GameId.WORD_SEARCH -> WordSearchGame(onFinish = { saveGameResult(game, it) })
                        GameId.WORD_SCRAMBLE -> WordScrambleGame(onFinish = { saveGameResult(game, it) })
                        GameId.GUESS_WORD -> GuessWordGame(onFinish = { saveGameResult(game, it) })
                        GameId.SUDOKU -> SudokuGame(difficulty = selectedDifficulty, onFinish = { saveGameResult(game, it) })
                        GameId.NUMBER_SEQUENCE -> NumberSequenceGame(difficulty = selectedDifficulty, onFinish = { saveGameResult(game, it) })
                        GameId.MENTAL_MATH -> MentalMathGame(difficulty = selectedDifficulty, onFinish = { saveGameResult(game, it) })
                        GameId.MEMORY_MATCH -> MemoryMatchGame(difficulty = selectedDifficulty, onWin = {
                            onRecordMemoryMoves(it)
                            saveGameResult(game, it)
                        })
                        GameId.SLIDING_PUZZLE -> SlidingTilePuzzleGame(difficulty = selectedDifficulty, onWin = { saveGameResult(game, it) })
                        GameId.LOGIC_RIDDLES -> GenericQuestionQuizGame(questions = GamesQuestionBank.logicRiddles, onFinish = { saveGameResult(game, it) })
                    }
                }
            }
            return@CompositionLocalProvider
        }

        // Main Hub Library
        val filteredGames = remember(searchQuery, selectedCategory) {
            val q = searchQuery.trim()
            GameId.entries.filter { g ->
                val catOk = selectedCategory == GameCategory.ALL || g.category == selectedCategory
                val searchOk = q.isBlank() || g.titleAr.contains(q, true) || g.subtitleAr.contains(q, true)
                catOk && searchOk
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("games_screen"),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                RubricIdentityBanner(
                    spec = RubricVisualSpec.GAMES,
                    title = "مركز ألعاب الذكاء والمسابقات للكبار",
                    subtitle = "15 لعبة حقيقية تعمل دون إنترنت • مسابقات تلفزيونية، كلمات ولغة، منطق واستراتيجية"
                )
            }

            // Summary Stats
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${stats.bestScores.values.sum()}", style = MaterialTheme.typography.titleLarge, color = SubtleGold, fontWeight = FontWeight.Bold)
                            Text("مجموع الأرقام", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${stats.playsCount.values.sum() + totalWins}", style = MaterialTheme.typography.titleLarge, color = SkyBlueGlow, fontWeight = FontWeight.Bold)
                            Text("الجولات", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
                        }
                        TextButton(onClick = { showHistory = !showHistory }) {
                            Icon(Icons.Default.History, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showHistory) "الألعاب" else "السجل", color = SubtleGold)
                        }
                    }
                }
            }

            if (showHistory) {
                if (stats.history.isEmpty()) {
                    item {
                        RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("لا يوجد سجل جولات بعد. ابدأ أي لعبة وسيتم حفظ نتائجك تلقائياً.", color = SilverText)
                        }
                    }
                } else {
                    items(stats.history) { h ->
                        RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(h.titleAr, color = SilverCrisp, fontWeight = FontWeight.Bold)
                                    Text("المستوى: ${h.difficulty}", color = SilverMuted, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("${h.score} نقطة", color = SubtleGold, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ابحث عن لعبة أو مسابقة...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("games_search_input")
                )
            }

            // Category Filter Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelAr) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = RoyalSurfaceElevated,
                                labelColor = SilverText,
                                selectedContainerColor = RoyalBluePrimary,
                                selectedLabelColor = SilverCrisp
                            ),
                            modifier = Modifier
                                .rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedCategory == cat)
                                .testTag("games_cat_${cat.name}")
                        )
                    }
                }
            }

            // Difficulty selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("المستوى:", color = SubtleGold, style = MaterialTheme.typography.labelLarge)
                    GameDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = selectedDifficulty == diff,
                            onClick = { selectedDifficulty = diff },
                            label = { Text(diff.labelAr) },
                            shape = RoundedCornerShape(50),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedDifficulty == diff,
                                borderColor = SilverBorder,
                                selectedBorderColor = SubtleGold
                            ),
                            modifier = Modifier
                                .rokhouFocusFrame(cornerRadius = 24.dp, selected = selectedDifficulty == diff)
                                .testTag("games_diff_${diff.name}")
                        )
                    }
                }
            }

            // Playable Games Cards
            items(filteredGames, key = { it.name }) { game ->
                val best = stats.bestScores[game.name] ?: 0
                var focused by remember { mutableStateOf(false) }
                RoyalGlassCard(
                    highlightAccent = focused,
                    onClick = { previewGame = game },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .testTag("game_card_${game.name}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = when (game.category) {
                                GameCategory.TV_QUIZ -> Icons.Default.EmojiEvents
                                GameCategory.WORD_LANGUAGE -> Icons.Default.Extension
                                else -> Icons.Default.SportsEsports
                            },
                            contentDescription = null,
                            tint = SubtleGold,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(game.titleAr, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)
                            Text(game.subtitleAr, style = MaterialTheme.typography.bodySmall, color = SilverText)
                            Text(
                                text = "${game.category.labelAr} • أفضل نتيجة: $best",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                        Surface(
                            color = RoyalBluePrimary,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, SkyBlueGlow.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "ابدأ",
                                tint = SubtleGold,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // How-to-Play Preview Modal before launching
        previewGame?.let { game ->
            AlertDialog(
                onDismissRequest = { previewGame = null },
                containerColor = RoyalCanvas,
                shape = RoundedCornerShape(24.dp),
                title = { Text(game.titleAr, color = SubtleGold, fontWeight = FontWeight.ExtraBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(game.subtitleAr, color = SilverCrisp, fontWeight = FontWeight.Bold)
                        Text("طريقة اللعب:", color = SkyBlueGlow, style = MaterialTheme.typography.labelLarge)
                        Text(game.howToPlayAr, color = SilverText, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "المستوى المختار: ${selectedDifficulty.labelAr} • أفضل رقم سابق: ${stats.bestScores[game.name] ?: 0}",
                            color = SilverMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            previewGame = null
                            activeGame = game
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.testTag("game_preview_start_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ابدأ اللعب", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { previewGame = null }) {
                        Text("إلغاء", color = SilverMuted)
                    }
                }
            )
        }
    }
}
