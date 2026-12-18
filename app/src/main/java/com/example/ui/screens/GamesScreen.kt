package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import androidx.compose.foundation.BorderStroke
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold

enum class MiniGameTab(val label: String, val icon: ImageVector) {
    QUIZ("Quiz Royal", Icons.Default.EmojiEvents),
    MEMORY("Memory 4×4", Icons.Default.GridView),
    MORPION("Morpion Royal", Icons.Default.Extension)
}

@Composable
fun GamesScreen(
    bestQuizScore: Int,
    bestMemoryMoves: Int,
    totalWins: Int,
    onRecordQuizScore: (Int) -> Unit,
    onRecordMemoryMoves: (Int) -> Unit,
    onIncrementWin: () -> Unit
) {
    var activeGame by remember { mutableStateOf(MiniGameTab.QUIZ) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("games_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.GAMES,
                title = "Jeux & Divertissements",
                subtitle = "Mini-jeux hors ligne complets avec records sauvegardés"
            )
        }

        // Persisted Scoreboard
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GameStatBadge(label = "Record Quiz", value = "$bestQuizScore / 10")
                    GameStatBadge(
                        label = "Meilleur Memory",
                        value = if (bestMemoryMoves == 0) "--" else "$bestMemoryMoves coups"
                    )
                    GameStatBadge(label = "Victoires Morpion", value = "$totalWins")
                }
            }
        }

        // Game Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniGameTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeGame == tab,
                        onClick = { activeGame = tab },
                        leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tab.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeGame == tab,
                            borderColor = SilverBorder,
                            selectedBorderColor = CrimsonGlow
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("games_tab_${tab.name}")
                    )
                }
            }
        }

        item {
            when (activeGame) {
                MiniGameTab.QUIZ -> QuizRoyalGame(onFinish = onRecordQuizScore)
                MiniGameTab.MEMORY -> MemoryRoyalGame(onWin = onRecordMemoryMoves)
                MiniGameTab.MORPION -> MorpionRoyalGame(onWin = onIncrementWin)
            }
        }
    }
}

@Composable
private fun GameStatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = SubtleGold, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
    }
}

private data class QuizQuestion(
    val category: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int
)

private val royalQuizQuestions = listOf(
    QuizQuestion("Cinéma", "Quel format vidéo supporte les flux adaptatifs HLS dans IPTV ?", listOf("M3U8", "BMP", "WAV", "TXT"), 0),
    QuizQuestion("Sport", "Combien de joueurs composent une équipe de football sur le terrain ?", listOf("9", "11", "12", "15"), 1),
    QuizQuestion("Culture", "Combien de sourates contient le Saint Coran ?", listOf("99", "110", "114", "120"), 2),
    QuizQuestion("Monde", "Quelle ville abrite la tour Hassan et le Mausolée Mohammed V ?", listOf("Casablanca", "Rabat", "Marrakech", "Tanger"), 1),
    QuizQuestion("Cinéma", "Quel réalisateur a signé le film 'Inception' ?", listOf("Christopher Nolan", "Ridley Scott", "Denis Villeneuve", "James Cameron"), 0),
    QuizQuestion("Tech", "Quel lecteur multimédia natif Android équipe ROKHOU DIGITAL PRO ?", listOf("Media3 ExoPlayer", "QuickTime", "RealPlayer", "Winamp"), 0),
    QuizQuestion("Sport", "Quelle compétition oppose les meilleures sélections africaines de football ?", listOf("Euro", "CAN", "Copa América", "NBA"), 1),
    QuizQuestion("Culture", "Quel moment marque la rupture quotidienne du jeûne pendant le Ramadan ?", listOf("Fajr", "Dhuhr", "Iftar (Maghrib)", "Icha"), 2),
    QuizQuestion("Monde", "Quel protocole permet l'accès sécurisé aux portails STB / MAG ?", listOf("Stalker Portal", "FTP", "SMTP", "POP3"), 0),
    QuizQuestion("Cinéma", "Combien de secondes dure un flux 4K à 60 images/sec pour 300 images ?", listOf("3 secondes", "5 secondes", "10 secondes", "15 secondes"), 1)
)

@Composable
private fun QuizRoyalGame(onFinish: (Int) -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }

    RoyalGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_quiz_board")
    ) {
        if (finished) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(48.dp))
                Text("Quiz terminé !", style = MaterialTheme.typography.headlineSmall, color = SilverCrisp)
                Text("Score final : $score / ${royalQuizQuestions.size}", style = MaterialTheme.typography.titleLarge, color = SilverText)
                Button(
                    onClick = {
                        index = 0
                        score = 0
                        selectedAnswer = null
                        finished = false
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                    modifier = Modifier.testTag("quiz_restart_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Rejouer", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val q = royalQuizQuestions[index]
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(color = CrimsonSoft, shape = RoundedCornerShape(50)) {
                        Text(q.category, color = SilverCrisp, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Text("Question ${index + 1}/${royalQuizQuestions.size} • Score : $score", color = SilverMuted)
                }
                Text(q.prompt, style = MaterialTheme.typography.titleMedium, color = SilverCrisp, fontWeight = FontWeight.Bold)

                q.options.forEachIndexed { optIdx, text ->
                    val isChosen = selectedAnswer == optIdx
                    val isCorrect = optIdx == q.correctIndex
                    var optFocused by remember { mutableStateOf(false) }
                    val bgColor = when {
                        selectedAnswer == null -> CinemaSurfaceElevated
                        isCorrect -> StatusEmerald.copy(alpha = 0.30f)
                        isChosen -> CrimsonDeep
                        else -> CinemaObsidian
                    }
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (optFocused || isChosen) 2.dp else 1.dp,
                                color = if (optFocused || isChosen) SubtleGold else SilverBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .onFocusChanged { optFocused = it.isFocused }
                            .focusable()
                            .clickable(enabled = selectedAnswer == null) {
                                selectedAnswer = optIdx
                                if (optIdx == q.correctIndex) score++
                            }
                            .testTag("quiz_option_$optIdx")
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = SilverCrisp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (selectedAnswer != null) {
                    Button(
                        onClick = {
                            if (index + 1 < royalQuizQuestions.size) {
                                index++
                                selectedAnswer = null
                            } else {
                                finished = true
                                onFinish(score)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_next_button")
                    ) {
                        Text(if (index + 1 < royalQuizQuestions.size) "Question suivante" else "Voir le résultat", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class MemoryCardState(
    val id: Int,
    val symbolId: Int,
    val icon: ImageVector,
    val isRevealed: Boolean = false,
    val isMatched: Boolean = false
)

@Composable
private fun MemoryRoyalGame(onWin: (Int) -> Unit) {
    val iconPool = remember {
        listOf(
            Icons.Default.Star,
            Icons.Default.Movie,
            Icons.Default.LiveTv,
            Icons.Default.SportsSoccer,
            Icons.Default.MusicNote,
            Icons.Default.Public,
            Icons.Default.Favorite,
            Icons.Default.Bolt
        )
    }

    fun newDeck(): List<MemoryCardState> {
        val pairs = (0 until 8).flatMap { sym -> listOf(sym, sym) }.shuffled()
        return pairs.mapIndexed { idx, sym ->
            MemoryCardState(id = idx, symbolId = sym, icon = iconPool[sym])
        }
    }

    var cards by remember { mutableStateOf(newDeck()) }
    var firstIndex by remember { mutableStateOf<Int?>(null) }
    var secondIndex by remember { mutableStateOf<Int?>(null) }
    var moves by remember { mutableIntStateOf(0) }
    var hasWon by remember { mutableStateOf(false) }

    fun handleTap(idx: Int) {
        if (hasWon) return
        val tapped = cards[idx]
        if (tapped.isMatched || tapped.isRevealed) return

        // Close previous mismatch when user picks next card
        if (firstIndex != null && secondIndex != null) {
            val a = firstIndex!!
            val b = secondIndex!!
            cards = cards.mapIndexed { i, c ->
                if (i == a || i == b) c.copy(isRevealed = false) else c
            }
            firstIndex = null
            secondIndex = null
        }

        cards = cards.mapIndexed { i, c -> if (i == idx) c.copy(isRevealed = true) else c }

        val first = firstIndex
        if (first == null) {
            firstIndex = idx
        } else {
            moves++
            val firstCard = cards[first]
            if (firstCard.symbolId == tapped.symbolId) {
                cards = cards.mapIndexed { i, c ->
                    if (i == first || i == idx) c.copy(isMatched = true) else c
                }
                firstIndex = null
                secondIndex = null
                if (cards.all { it.isMatched }) {
                    hasWon = true
                    onWin(moves)
                }
            } else {
                secondIndex = idx
            }
        }
    }

    RoyalGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_memory_board")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasWon) "Bravo ! Résolu en $moves coups" else "Coups : $moves • Paires : ${cards.count { it.isMatched } / 2}/8",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (hasWon) SubtleGold else SilverCrisp
                )
                OutlinedButton(
                    onClick = {
                        cards = newDeck()
                        firstIndex = null
                        secondIndex = null
                        moves = 0
                        hasWon = false
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SilverBorder),
                    modifier = Modifier.testTag("memory_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nouveau", color = SilverCrisp)
                }
            }

            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        val card = cards[idx]
                        val faceUp = card.isRevealed || card.isMatched
                        var cardFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    when {
                                        card.isMatched -> CrimsonDeep
                                        faceUp -> CinemaSurfaceElevated
                                        else -> CinemaObsidian
                                    }
                                )
                                .border(
                                    if (cardFocused) 2.5.dp else 1.5.dp,
                                    if (cardFocused || faceUp) SubtleGold else SilverBorder,
                                    RoundedCornerShape(18.dp)
                                )
                                .onFocusChanged { cardFocused = it.isFocused }
                                .focusable()
                                .clickable { handleTap(idx) }
                                .testTag("memory_card_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (faceUp) card.icon else Icons.Default.QuestionMark,
                                contentDescription = if (faceUp) "Symbole ${card.symbolId}" else "Carte cachée",
                                tint = if (faceUp) SubtleGold else SilverMuted,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MorpionRoyalGame(onWin: () -> Unit) {
    var board by remember { mutableStateOf(List(9) { "" }) }
    var currentPlayer by remember { mutableStateOf("X") }
    var vsAi by remember { mutableStateOf(true) }
    var winner by remember { mutableStateOf<String?>(null) }

    fun checkWinner(b: List<String>): String? {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for ((a, c, d) in lines) {
            if (b[a].isNotEmpty() && b[a] == b[c] && b[a] == b[d]) return b[a]
        }
        return if (b.none { it.isEmpty() }) "DRAW" else null
    }

    fun minimax(b: MutableList<String>, isAiTurn: Boolean): Int {
        when (checkWinner(b)) {
            "O" -> return 10
            "X" -> return -10
            "DRAW" -> return 0
        }
        var best = if (isAiTurn) Int.MIN_VALUE else Int.MAX_VALUE
        for (i in 0 until 9) {
            if (b[i].isEmpty()) {
                b[i] = if (isAiTurn) "O" else "X"
                val score = minimax(b, !isAiTurn)
                b[i] = ""
                best = if (isAiTurn) maxOf(best, score) else minOf(best, score)
            }
        }
        return best
    }

    fun bestAiMove(b: List<String>): Int {
        val mut = b.toMutableList()
        var bestScore = Int.MIN_VALUE
        var move = -1
        for (i in 0 until 9) {
            if (mut[i].isEmpty()) {
                mut[i] = "O"
                val score = minimax(mut, false)
                mut[i] = ""
                if (score > bestScore) {
                    bestScore = score
                    move = i
                }
            }
        }
        return move
    }

    fun resetBoard() {
        board = List(9) { "" }
        currentPlayer = "X"
        winner = null
    }

    fun playCell(idx: Int) {
        if (board[idx].isNotEmpty() || winner != null) return
        val updated = board.toMutableList()
        updated[idx] = currentPlayer
        val w = checkWinner(updated)
        if (w != null) {
            board = updated
            winner = w
            if (w == "X" || (!vsAi && w == "O")) onWin()
            return
        }
        if (vsAi) {
            val aiIdx = bestAiMove(updated)
            if (aiIdx >= 0) {
                updated[aiIdx] = "O"
            }
            board = updated
            val w2 = checkWinner(updated)
            winner = w2
            if (w2 == "X") onWin()
        } else {
            board = updated
            currentPlayer = if (currentPlayer == "X") "O" else "X"
        }
    }

    RoyalGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_morpion_board")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = vsAi,
                        onClick = {
                            vsAi = true
                            resetBoard()
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = vsAi,
                            borderColor = SilverBorder,
                            selectedBorderColor = CrimsonGlow
                        ),
                        label = { Text("Vs IA Tactique") }
                    )
                    FilterChip(
                        selected = !vsAi,
                        onClick = {
                            vsAi = false
                            resetBoard()
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaSurfaceElevated,
                            labelColor = SilverText,
                            selectedContainerColor = CrimsonDeep,
                            selectedLabelColor = SilverCrisp
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !vsAi,
                            borderColor = SilverBorder,
                            selectedBorderColor = CrimsonGlow
                        ),
                        label = { Text("2 Joueurs") }
                    )
                }
                OutlinedButton(
                    onClick = { resetBoard() },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SilverBorder),
                    modifier = Modifier.testTag("morpion_reset_button")
                ) {
                    Text("Reset", color = SilverCrisp)
                }
            }

            val statusText = when (winner) {
                "X" -> "Victoire du joueur X !"
                "O" -> if (vsAi) "L'IA remporte la manche !" else "Victoire du joueur O !"
                "DRAW" -> "Match nul !"
                else -> if (vsAi) "À votre tour (X)" else "Tour du joueur $currentPlayer"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = if (winner == "X") SubtleGold else SilverCrisp
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in 0 until 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (c in 0 until 3) {
                            val idx = r * 3 + c
                            val mark = board[idx]
                            var cellFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(CinemaObsidian.copy(alpha = 0.92f))
                                    .border(
                                        if (cellFocused) 2.5.dp else 1.5.dp,
                                        when {
                                            cellFocused -> SilverCrisp
                                            mark == "X" -> SubtleGold
                                            mark == "O" -> CrimsonGlow
                                            else -> SilverBorder
                                        },
                                        RoundedCornerShape(20.dp)
                                    )
                                    .onFocusChanged { cellFocused = it.isFocused }
                                    .focusable()
                                    .clickable { playCell(idx) }
                                    .testTag("morpion_cell_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mark,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (mark == "X") SubtleGold else CrimsonGlow,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
