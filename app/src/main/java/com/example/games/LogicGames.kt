package com.example.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.random.Random

/**
 * Real playable Sudoku (4x4 Easy, 6x6 Medium, 9x9 Hard/Expert) with live conflict validation.
 */
@Composable
fun SudokuGame(
    difficulty: GameDifficulty,
    onFinish: (Int) -> Unit
) {
    val size = when (difficulty) {
        GameDifficulty.EASY -> 4
        GameDifficulty.MEDIUM -> 6
        GameDifficulty.HARD, GameDifficulty.EXPERT -> 9
    }
    val boxRows = when (size) {
        4 -> 2
        6 -> 2
        else -> 3
    }
    val boxCols = when (size) {
        4 -> 2
        6 -> 3
        else -> 3
    }

    val solution = remember(size) {
        when (size) {
            4 -> listOf(
                listOf(1, 2, 3, 4),
                listOf(3, 4, 1, 2),
                listOf(2, 1, 4, 3),
                listOf(4, 3, 2, 1)
            )
            6 -> listOf(
                listOf(1, 2, 3, 4, 5, 6),
                listOf(4, 5, 6, 1, 2, 3),
                listOf(2, 3, 1, 5, 6, 4),
                listOf(5, 6, 4, 2, 3, 1),
                listOf(3, 1, 2, 6, 4, 5),
                listOf(6, 4, 5, 3, 1, 2)
            )
            else -> listOf(
                listOf(5, 3, 4, 6, 7, 8, 9, 1, 2),
                listOf(6, 7, 2, 1, 9, 5, 3, 4, 8),
                listOf(1, 9, 8, 3, 4, 2, 5, 6, 7),
                listOf(8, 5, 9, 7, 6, 1, 4, 2, 3),
                listOf(4, 2, 6, 8, 5, 3, 7, 9, 1),
                listOf(7, 1, 3, 9, 2, 4, 8, 5, 6),
                listOf(9, 6, 1, 5, 3, 7, 2, 8, 4),
                listOf(2, 8, 7, 4, 1, 9, 6, 3, 5),
                listOf(3, 4, 5, 2, 8, 6, 1, 7, 9)
            )
        }
    }

    val fixedMask = remember(size, difficulty) {
        val keepChance = when (difficulty) {
            GameDifficulty.EASY -> 0.55f
            GameDifficulty.MEDIUM -> 0.50f
            GameDifficulty.HARD -> 0.45f
            GameDifficulty.EXPERT -> 0.36f
        }
        val rng = Random(size * 100 + difficulty.ordinal)
        List(size) { r -> List(size) { c -> rng.nextFloat() < keepChance } }
    }

    var board by remember(size, difficulty) {
        mutableStateOf(List(size) { r -> List(size) { c -> if (fixedMask[r][c]) solution[r][c] else 0 } })
    }
    var selectedCell by remember(size) { mutableStateOf(0 to 0) }
    var solved by remember(size, difficulty) { mutableStateOf(false) }

    fun hasConflict(r: Int, c: Int, value: Int): Boolean {
        if (value == 0) return false
        for (i in 0 until size) {
            if (i != c && board[r][i] == value) return true
            if (i != r && board[i][c] == value) return true
        }
        val sr = (r / boxRows) * boxRows
        val sc = (c / boxCols) * boxCols
        for (rr in sr until sr + boxRows) {
            for (cc in sc until sc + boxCols) {
                if ((rr != r || cc != c) && board[rr][cc] == value) return true
            }
        }
        return false
    }

    fun placeDigit(digit: Int) {
        val (r, c) = selectedCell
        if (fixedMask[r][c] || solved) return
        val updated = board.mapIndexed { rr, row ->
            if (rr != r) row else row.mapIndexed { cc, v -> if (cc == c) digit else v }
        }
        board = updated
        if (updated.indices.all { rr -> updated[rr].indices.all { cc -> updated[rr][cc] == solution[rr][cc] } }) {
            solved = true
            onFinish(100 * difficulty.multiplier)
        }
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_sudoku_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("سودوكو ${size}×${size} • ${difficulty.labelAr}", color = SubtleGold, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = {
                    board = List(size) { r -> List(size) { c -> if (fixedMask[r][c]) solution[r][c] else 0 } }
                    solved = false
                }) { Text("إعادة") }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0 until size) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (c in 0 until size) {
                            val value = board[r][c]
                            val isFixed = fixedMask[r][c]
                            val isSel = selectedCell == (r to c)
                            val conflict = hasConflict(r, c, value)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(
                                        when {
                                            isSel -> RoyalBluePrimary
                                            conflict -> StatusAlert.copy(alpha = 0.35f)
                                            isFixed -> RoyalCanvas.copy(alpha = 0.9f)
                                            else -> RoyalSurfaceElevated
                                        }
                                    )
                                    .border(
                                        width = if (isSel) 2.dp else 0.7.dp,
                                        color = if (isSel) SubtleGold else SilverBorder.copy(alpha = 0.55f)
                                    )
                                    .clickable { selectedCell = r to c }
                            ) {
                                Text(
                                    text = if (value == 0) "" else "$value",
                                    fontSize = if (size == 9) 14.sp else 18.sp,
                                    fontWeight = if (isFixed) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = when {
                                        conflict -> StatusAlert
                                        isFixed -> SubtleGold
                                        else -> SilverCrisp
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (solved) {
                Text("أحسنت! حللت شبكة السودوكو بالكامل (+${100 * difficulty.multiplier} نقطة)", color = StatusEmerald, fontWeight = FontWeight.Bold)
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (d in 1..size) {
                        Surface(
                            color = RoyalSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SilverBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable { placeDigit(d) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("$d", color = SilverCrisp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { placeDigit(0) }, modifier = Modifier.fillMaxWidth()) {
                    Text("مسح الخانة المحددة")
                }
            }
        }
    }
}

@Composable
fun NumberSequenceGame(difficulty: GameDifficulty, onFinish: (Int) -> Unit) {
    val sequences = remember(difficulty) {
        when (difficulty) {
            GameDifficulty.EASY -> listOf(
                Triple(listOf(2, 4, 6, 8), 10, listOf(9, 10, 12, 14)),
                Triple(listOf(5, 10, 15, 20), 25, listOf(22, 24, 25, 30)),
                Triple(listOf(3, 6, 9, 12), 15, listOf(14, 15, 16, 18))
            )
            GameDifficulty.MEDIUM -> listOf(
                Triple(listOf(1, 2, 4, 8, 16), 32, listOf(24, 30, 32, 36)),
                Triple(listOf(1, 4, 9, 16), 25, listOf(20, 23, 25, 28)),
                Triple(listOf(2, 5, 11, 23), 47, listOf(35, 45, 47, 49))
            )
            else -> listOf(
                Triple(listOf(1, 1, 2, 3, 5, 8), 13, listOf(11, 12, 13, 15)),
                Triple(listOf(3, 9, 27, 81), 243, listOf(162, 243, 270, 324)),
                Triple(listOf(2, 6, 12, 20, 30), 42, listOf(40, 42, 44, 46))
            )
        }
    }
    var idx by remember(difficulty) { mutableIntStateOf(0) }
    var score by remember(difficulty) { mutableIntStateOf(0) }
    var chosen by remember(idx, difficulty) { mutableStateOf<Int?>(null) }

    val (seq, ans, opts) = sequences[idx % sequences.size]

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_number_sequence_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("أكمل المتتالية الرقمية:", color = SubtleGold, fontWeight = FontWeight.Bold)
                Text("النقاط: $score", color = SkyBlueGlow, fontWeight = FontWeight.Bold)
            }
            Surface(color = RoyalCanvas, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = seq.joinToString("  ←  ") + "  ←  ؟",
                    fontSize = 22.sp,
                    color = SilverCrisp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                opts.forEach { opt ->
                    val bg = when {
                        chosen == null -> RoyalSurfaceElevated
                        opt == ans -> StatusEmerald.copy(alpha = 0.35f)
                        chosen == opt -> StatusAlert.copy(alpha = 0.35f)
                        else -> RoyalCanvas
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SilverBorder),
                        modifier = Modifier.weight(1f).clickable(enabled = chosen == null) {
                            chosen = opt
                            if (opt == ans) {
                                score += 20 * difficulty.multiplier
                                onFinish(score)
                            }
                        }
                    ) {
                        Text("$opt", color = SilverCrisp, textAlign = TextAlign.Center, modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (chosen != null) {
                Button(onClick = { idx++ }, modifier = Modifier.fillMaxWidth()) { Text("المتتالية التالية") }
            }
        }
    }
}

@Composable
fun MentalMathGame(difficulty: GameDifficulty, onFinish: (Int) -> Unit) {
    var round by remember(difficulty) { mutableIntStateOf(0) }
    var score by remember(difficulty) { mutableIntStateOf(0) }

    val (expr, ans, options) = remember(round, difficulty) {
        val maxVal = when (difficulty) {
            GameDifficulty.EASY -> 15
            GameDifficulty.MEDIUM -> 35
            GameDifficulty.HARD -> 75
            GameDifficulty.EXPERT -> 120
        }
        val a = Random.nextInt(3, maxVal)
        val b = Random.nextInt(2, (maxVal / 2).coerceAtLeast(4))
        val op = when (Random.nextInt(if (difficulty == GameDifficulty.EASY) 2 else 3)) {
            0 -> "+"
            1 -> "−"
            else -> "×"
        }
        val res = when (op) {
            "+" -> a + b
            "−" -> a - b
            else -> a * (b.coerceAtMost(12))
        }
        val shownB = if (op == "×") b.coerceAtMost(12) else b
        val choices = (setOf(res) + setOf(res + 2, res - 3, res + 5, res - 1)).take(4).shuffled()
        Triple("$a $op $shownB = ؟", res, choices)
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_mental_math_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("جولة ${round + 1} • ${difficulty.labelAr}", color = SubtleGold, fontWeight = FontWeight.Bold)
                Text("النقاط: $score", color = SkyBlueGlow, fontWeight = FontWeight.Bold)
            }
            Text(expr, fontSize = 30.sp, color = SilverCrisp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                options.forEach { opt ->
                    Surface(
                        color = RoyalSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SilverBorder),
                        modifier = Modifier.weight(1f).clickable {
                            if (opt == ans) {
                                score += 10 * difficulty.multiplier
                                onFinish(score)
                            }
                            round++
                        }
                    ) {
                        Text("$opt", color = SilverCrisp, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

private data class MemCard(val id: Int, val symbol: Int, val isRevealed: Boolean = false, val isMatched: Boolean = false)

@Composable
fun MemoryMatchGame(difficulty: GameDifficulty, onWin: (Int) -> Unit) {
    val pairCount = when (difficulty) {
        GameDifficulty.EASY -> 6
        GameDifficulty.MEDIUM -> 8
        else -> 10
    }
    val cols = if (pairCount == 6) 3 else 4
    val icons = remember {
        listOf(
            Icons.Default.Star, Icons.Default.Movie, Icons.Default.LiveTv, Icons.Default.SportsSoccer,
            Icons.Default.MusicNote, Icons.Default.Public, Icons.Default.Favorite, Icons.Default.Bolt,
            Icons.Default.Refresh, Icons.Default.QuestionMark
        )
    }

    fun newDeck(): List<MemCard> = (0 until pairCount).flatMap { listOf(it, it) }.shuffled().mapIndexed { i, sym -> MemCard(i, sym) }

    var cards by remember(pairCount) { mutableStateOf(newDeck()) }
    var first by remember(pairCount) { mutableStateOf<Int?>(null) }
    var second by remember(pairCount) { mutableStateOf<Int?>(null) }
    var moves by remember(pairCount) { mutableIntStateOf(0) }
    var won by remember(pairCount) { mutableStateOf(false) }

    fun tap(idx: Int) {
        if (won || cards[idx].isMatched || cards[idx].isRevealed) return
        if (first != null && second != null) {
            val a = first!!; val b = second!!
            cards = cards.mapIndexed { i, c -> if (i == a || i == b) c.copy(isRevealed = false) else c }
            first = null; second = null
        }
        cards = cards.mapIndexed { i, c -> if (i == idx) c.copy(isRevealed = true) else c }
        val f = first
        if (f == null) first = idx
        else {
            moves++
            if (cards[f].symbol == cards[idx].symbol) {
                cards = cards.mapIndexed { i, c -> if (i == f || i == idx) c.copy(isMatched = true) else c }
                first = null; second = null
                if (cards.all { it.isMatched }) {
                    won = true
                    onWin(maxOf(20, 120 - moves * 2))
                }
            } else second = idx
        }
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_memory_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (won) "ممتاز! أنجزتها في $moves محاولة" else "المحاولات: $moves", color = if (won) SubtleGold else SilverCrisp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { cards = newDeck(); first = null; second = null; moves = 0; won = false }) { Text("جديد") }
            }
            val rows = (cards.size + cols - 1) / cols
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        if (idx >= cards.size) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val card = cards[idx]
                            val face = card.isRevealed || card.isMatched
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (card.isMatched) RoyalBluePrimary else if (face) RoyalSurfaceElevated else RoyalCanvas)
                                    .border(1.5.dp, if (face) SubtleGold else SilverBorder, RoundedCornerShape(14.dp))
                                    .clickable { tap(idx) }
                            ) {
                                Icon(
                                    imageVector = if (face) icons[card.symbol % icons.size] else Icons.Default.QuestionMark,
                                    contentDescription = null,
                                    tint = if (face) SubtleGold else SilverMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SlidingTilePuzzleGame(difficulty: GameDifficulty, onWin: (Int) -> Unit) {
    val dim = if (difficulty == GameDifficulty.EASY || difficulty == GameDifficulty.MEDIUM) 3 else 4
    val goal = remember(dim) { (1 until dim * dim).toList() + 0 }

    fun generateSolvableBoard(): List<Int> {
        val arr = goal.toMutableList()
        var emptyIdx = arr.lastIndex
        repeat(dim * 24) {
            val er = emptyIdx / dim
            val ec = emptyIdx % dim
            val neighbors = listOf(er - 1 to ec, er + 1 to ec, er to ec - 1, er to ec + 1)
                .filter { (rr, cc) -> rr in 0 until dim && cc in 0 until dim }
            val (nr, nc) = neighbors.random()
            val nIdx = nr * dim + nc
            arr[emptyIdx] = arr[nIdx]
            arr[nIdx] = 0
            emptyIdx = nIdx
        }
        return arr
    }

    var tiles by remember(dim) { mutableStateOf(generateSolvableBoard()) }
    var moves by remember(dim) { mutableIntStateOf(0) }
    var won by remember(dim) { mutableStateOf(false) }

    fun tapTile(idx: Int) {
        if (won) return
        val emptyIdx = tiles.indexOf(0)
        val r1 = idx / dim; val c1 = idx % dim
        val r2 = emptyIdx / dim; val c2 = emptyIdx % dim
        if (kotlin.math.abs(r1 - r2) + kotlin.math.abs(c1 - c2) == 1) {
            val copy = tiles.toMutableList()
            copy[emptyIdx] = copy[idx]
            copy[idx] = 0
            tiles = copy
            moves++
            if (copy == goal) {
                won = true
                onWin(maxOf(40, 200 - moves))
            }
        }
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_sliding_puzzle_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (won) "رائع! رتّبت اللوحة في $moves نقلة" else "النقلات: $moves", color = if (won) StatusEmerald else SubtleGold, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { tiles = generateSolvableBoard(); moves = 0; won = false }) { Text("خلط") }
            }
            for (r in 0 until dim) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until dim) {
                        val idx = r * dim + c
                        val value = tiles[idx]
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (value == 0) RoyalCanvas.copy(alpha = 0.4f) else RoyalSurfaceElevated)
                                .border(1.5.dp, if (value == 0) SilverBorder.copy(alpha = 0.25f) else SubtleGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .clickable(enabled = value != 0) { tapTile(idx) }
                        ) {
                            if (value != 0) {
                                Text("$value", fontSize = if (dim == 4) 20.sp else 24.sp, fontWeight = FontWeight.ExtraBold, color = SilverCrisp)
                            }
                        }
                    }
                }
            }
        }
    }
}
