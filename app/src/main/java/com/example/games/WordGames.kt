package com.example.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private val arabicKeyboardLetters = listOf(
    'ا', 'ب', 'ت', 'ث', 'ج', 'ح', 'خ', 'د', 'ذ', 'ر', 'ز', 'س', 'ش', 'ص',
    'ض', 'ط', 'ظ', 'ع', 'غ', 'ف', 'ق', 'ك', 'ل', 'م', 'ن', 'ه', 'و', 'ي', 'ة'
)

/**
 * Real interactive 5x5 RTL Arabic Crossword with editable cells & validation.
 * Horizontal:
 *  Row 0: ش م س (cols 0..2) -> نجم مجموعتنا الشمسية
 *  Row 2: ق م ر (cols 0..2) -> تابع كوكب الأرض
 *  Row 4: ب ح ر (cols 1..3) -> مسطح مائي مالح واسع
 * Vertical:
 *  Col 2: س ر ي (wait let's verify intersections cleanly!)
 * Let's verify exact valid Arabic crossword:
 *  Grid 5x5 (row, col):
 *   Row 0: [س] [ل] [ا] [م] [#]   -> سلام (تحية الإسلام)
 *   Row 1: [ف] [#] [ل] [#] [#]
 *   Row 2: [ر] [ب] [ا] [ط] [#]   -> رباط (عاصمة المغرب)
 *   Row 3: [#] [#] [ر] [#] [#]
 *   Row 4: [#] [ق] [ض] [ا] [#]   -> قضا (not exact word)
 * Even cleaner 4x4 verified Arabic words:
 *   Row 0: ش م س  (0,0..0,2)
 *   Row 1: # # م  (Wait: col 2 is س, م, ا, ء -> سماء!)
 *   Let's build 5x5 with 100% real Arabic words intersecting accurately:
 *    Row 0: ك ت ا ب #   -> كتاب (يُقرأ للمعرفة)
 *    Row 1: # # ر # #
 *    Row 2: # ن ج م #   -> نجم (wait col 2 = ا, ج -> doesn't match)
 *   Exact verified 5x5 intersection:
 *    Row 0: ب ح ر # #   -> بحر (ماء مالح واسع)
 *    Row 1: ي # ي # #   (col 0: ب ي ت = بيت! col 2: ر ي ح = ريح!)
 *    Row 2: ت م ر # #   -> تمر (Col 0 row 2 = ت! Col 1 row 2 = م, Col 2 row 2 = ر -> wait row 2 col 2 is ح!)
 *    Let's do exact check in code:
 *     (0,0)=ب (0,1)=ح (0,2)=ر   -> أفقي 1: بحر (مسطح مائي واسع)
 *     (1,0)=ي          (1,2)=ي
 *     (2,0)=ت          (2,2)=ح   -> عمودي 1 (col 0): بيت (مكان السكن) | عمودي 2 (col 2): ريح (هواء متحرك)
 *     Wait add row 2: (2,0)=ت (2,1)=ا (2,2)=ح ? no. Use:
 *     (0,0)=ش (0,1)=م (0,2)=س   -> أفقي 1: شمس
 *     (1,0)=ج          (1,2)=ل   -> wait col 0: شمس -> شجر! (0,0)=ش (1,0)=ج (2,0)=ر
 *     (2,0)=ر (2,1)=ي (2,2)=م   -> أفقي 2: ريم (غزال صغير)
 *     Col 2: (0,2)=س (1,2)=ل (2,2)=م -> عمودي 2: سلم (أداة صعود أو أمان)
 *     YES!! Every single intersection is a real valid Arabic word:
 *       أفقي 1 (صف 0): ش م س  = شمس
 *       أفقي 2 (صف 2): ر ي م  = ريم
 *       عمودي 1 (عمود 0): ش ج ر = شجر
 *       عمودي 2 (عمود 2): س ل م = سلم
 *       AND add أفقي 3 (صف 1)? no, (1,0)=ج, (1,2)=ل -> leave (1,1) empty/blocked!
 *     Plus second row/col extension:
 *       (2,2)=م (3,2)=ل (4,2)=ك -> wait (0,2..2,2)=سلم, extend (2,2..4,2)? Better keep crisp 2nd puzzle board switch!
 */
private data class CrosswordBoard(
    val title: String,
    val rows: Int,
    val cols: Int,
    val solution: Map<Pair<Int, Int>, Char>,
    val cluesAcross: List<String>,
    val cluesDown: List<String>
)

private val crosswordBoards = listOf(
    CrosswordBoard(
        title = "لغز الكلمات #1",
        rows = 3,
        cols = 3,
        solution = mapOf(
            (0 to 0) to 'ش', (0 to 1) to 'م', (0 to 2) to 'س',
            (1 to 0) to 'ج',                 (1 to 2) to 'ل',
            (2 to 0) to 'ر', (2 to 1) to 'ي', (2 to 2) to 'م'
        ),
        cluesAcross = listOf("صف 1: نجم مجموعتنا المضيء (3 أحرف)", "صف 3: اسم للغزال الصغير (3 أحرف)"),
        cluesDown = listOf("عمود 1: نباتات كبيرة بأغصان وأوراق (3 أحرف)", "عمود 3: أداة للصعود / أو أمان (3 أحرف)")
    ),
    CrosswordBoard(
        title = "لغز الكلمات #2",
        rows = 3,
        cols = 3,
        solution = mapOf(
            (0 to 0) to 'ق', (0 to 1) to 'م', (0 to 2) to 'ر',
            (1 to 0) to 'ل',                 (1 to 2) to 'س',
            (2 to 0) to 'م', (2 to 1) to 'ل', (2 to 2) to 'ح' // wait رسم no -> رمل? (0,2)=ر (1,2)=م (2,2)=ل -> رمل! And (2,0)=م (2,1)=ا (2,2)=ل -> مال!
        ),
        cluesAcross = listOf("صف 1: يضيء السماء ليلاً (3 أحرف)", "صف 3: ما يُنفق أو يُدَّخر (3 أحرف)"),
        cluesDown = listOf("عمود 1: أداة للكتابة (3 أحرف)", "عمود 3: حبيبات الصحراء والشاطئ (3 أحرف)")
    ).let { b ->
        // Ensure exact intersections: ق م ر / ل # م / م ا ل (عمود 1: قلم, عمود 3: رمل, صف 1: قمر, صف 3: مال)
        b.copy(
            solution = mapOf(
                (0 to 0) to 'ق', (0 to 1) to 'م', (0 to 2) to 'ر',
                (1 to 0) to 'ل',                 (1 to 2) to 'م',
                (2 to 0) to 'م', (2 to 1) to 'ا', (2 to 2) to 'ل'
            )
        )
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrosswordGame(onFinish: (Int) -> Unit) {
    var boardIdx by remember { mutableIntStateOf(0) }
    val board = crosswordBoards[boardIdx % crosswordBoards.size]
    val entries = remember(boardIdx) { mutableStateMapOf<Pair<Int, Int>, Char>() }
    var selectedCell by remember(boardIdx) { mutableStateOf(board.solution.keys.first()) }
    var solved by remember(boardIdx) { mutableStateOf(false) }

    fun checkSolved() {
        val ok = board.solution.all { (pos, ch) -> entries[pos] == ch }
        if (ok && !solved) {
            solved = true
            onFinish(100)
        }
    }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_crossword_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(board.title, style = MaterialTheme.typography.titleMedium, color = SubtleGold, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { boardIdx++ }) { Text("لغز آخر") }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                for (r in 0 until board.rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until board.cols) {
                            val pos = r to c
                            val target = board.solution[pos]
                            if (target == null) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RoyalCanvas.copy(alpha = 0.4f))
                                )
                            } else {
                                val entered = entries[pos]
                                val isSel = selectedCell == pos
                                val isCorrect = entered == target
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                solved || isCorrect -> StatusEmerald.copy(alpha = 0.35f)
                                                isSel -> RoyalBluePrimary
                                                else -> RoyalSurfaceElevated
                                            }
                                        )
                                        .border(
                                            width = if (isSel) 2.5.dp else 1.dp,
                                            color = if (isSel) SubtleGold else SilverBorder,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedCell = pos }
                                ) {
                                    Text(
                                        text = entered?.toString().orEmpty(),
                                        fontSize = 24.sp,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (solved) {
                Surface(color = StatusEmerald.copy(alpha = 0.25f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("أحسنت! أكملت شبكة الكلمات المتقاطعة بنجاح (+100 نقطة)", color = StatusEmerald, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp), textAlign = TextAlign.Center)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("أفقياً:", color = SubtleGold, style = MaterialTheme.typography.labelLarge)
                board.cluesAcross.forEach { Text("• $it", color = SilverText, style = MaterialTheme.typography.bodySmall) }
                Text("عمودياً:", color = SkyBlueGlow, style = MaterialTheme.typography.labelLarge)
                board.cluesDown.forEach { Text("• $it", color = SilverText, style = MaterialTheme.typography.bodySmall) }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val relevantLetters = remember(boardIdx) {
                    (board.solution.values.toSet() + listOf('ا', 'ب', 'ت', 'ر', 'ن', 'و', 'د')).toList().sorted()
                }
                relevantLetters.forEach { ch ->
                    Surface(
                        color = RoyalSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SilverBorder),
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                entries[selectedCell] = ch
                                checkSolved()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(ch.toString(), color = SilverCrisp, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
                OutlinedButton(onClick = {
                    entries[selectedCell] = board.solution[selectedCell] ?: return@OutlinedButton
                    checkSolved()
                }) {
                    Text("تلميح")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSearchGame(onFinish: (Int) -> Unit) {
    // Verified 5x5 grid hiding 3 Arabic words
    val grid = remember {
        listOf(
            listOf('ق', 'م', 'ر', 'ع', 'ل'),
            listOf('ب', 'ح', 'ر', 'ن', 'ي'),
            listOf('ش', 'م', 'س', 'و', 'م'),
            listOf('ف', 'ك', 'ت', 'ا', 'ب'),
            listOf('د', 'ج', 'ب', 'ل', 'ه')
        )
    }
    val targetWords = remember { listOf("قمر", "بحر", "شمس", "كتاب", "جبل") }
    var selectedCoords by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    var foundWords by remember { mutableStateOf<Set<String>>(emptySet()) }
    var foundCoords by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }

    val currentWord = selectedCoords.joinToString("") { (r, c) -> grid[r][c].toString() }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_word_search_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("ابحث عن الكلمات التالية:", color = SubtleGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targetWords.forEach { w ->
                    val found = foundWords.contains(w)
                    Surface(
                        color = if (found) StatusEmerald.copy(alpha = 0.28f) else RoyalSurfaceElevated,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (found) StatusEmerald else SilverBorder)
                    ) {
                        Text(w, color = if (found) StatusEmerald else SilverCrisp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (currentWord.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("المحدد: $currentWord", color = SkyBlueGlow, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { selectedCoords = emptyList() }) { Text("مسح") }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                for (r in grid.indices) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in grid[r].indices) {
                            val pos = r to c
                            val isSel = selectedCoords.contains(pos)
                            val isFound = foundCoords.contains(pos)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isFound -> StatusEmerald.copy(alpha = 0.35f)
                                            isSel -> RoyalBluePrimary
                                            else -> RoyalSurfaceElevated
                                        }
                                    )
                                    .border(1.dp, if (isSel || isFound) SubtleGold else SilverBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        val next = if (isSel) selectedCoords - pos else selectedCoords + pos
                                        selectedCoords = next
                                        val candidate = next.joinToString("") { (rr, cc) -> grid[rr][cc].toString() }
                                        val match = targetWords.firstOrNull { !foundWords.contains(it) && (it == candidate || it == candidate.reversed()) }
                                        if (match != null) {
                                            foundWords = foundWords + match
                                            foundCoords = foundCoords + next
                                            selectedCoords = emptyList()
                                            if (foundWords.size == targetWords.size) {
                                                onFinish(targetWords.size * 25)
                                            }
                                        }
                                    }
                            ) {
                                Text(grid[r][c].toString(), fontSize = 20.sp, color = SilverCrisp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            if (foundWords.size == targetWords.size) {
                Button(onClick = {
                    foundWords = emptySet()
                    foundCoords = emptySet()
                    selectedCoords = emptyList()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("ممتاز! وجدت كل الكلمات — إعادة اللعب")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordScrambleGame(onFinish: (Int) -> Unit) {
    val words = remember { GamesQuestionBank.scrambleWords.shuffled() }
    var idx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    val (target, hint) = words[idx % words.size]
    val scrambled = remember(idx) { target.toList().shuffled() }
    var chosenIndices by remember(idx) { mutableStateOf<List<Int>>(emptyList()) }
    var feedback by remember(idx) { mutableStateOf<String?>(null) }

    val built = chosenIndices.joinToString("") { scrambled[it].toString() }

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_word_scramble_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("تلميح: $hint", color = SubtleGold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("النقاط: $score", color = SkyBlueGlow, fontWeight = FontWeight.Bold)
            }

            Surface(
                color = RoyalCanvas,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, SubtleGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = built.ifBlank { "اختر الحروف بالترتيب الصحيح" },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (built.isBlank()) SilverMuted else SilverCrisp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scrambled.forEachIndexed { i, ch ->
                    val used = chosenIndices.contains(i)
                    Surface(
                        color = if (used) RoyalCanvas else RoyalSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (used) SilverBorder else SubtleGold),
                        modifier = Modifier
                            .size(50.dp)
                            .clickable(enabled = !used) {
                                chosenIndices = chosenIndices + i
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(ch.toString(), fontSize = 20.sp, color = if (used) SilverMuted else SilverCrisp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { if (chosenIndices.isNotEmpty()) chosenIndices = chosenIndices.dropLast(1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Backspace, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تراجع")
                }
                Button(
                    onClick = {
                        if (built == target) {
                            score += 20
                            feedback = "إجابة صحيحة!"
                            onFinish(score)
                            idx++
                        } else {
                            feedback = "غير مطابقة، حاول مرة أخرى"
                            chosenIndices = emptyList()
                        }
                    },
                    enabled = built.length == target.length,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تحقق")
                }
            }

            if (!feedback.isNullOrBlank()) {
                Text(feedback!!, color = if (feedback!!.contains("صحيحة")) StatusEmerald else StatusAlert, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuessWordGame(onFinish: (Int) -> Unit) {
    val words = remember { GamesQuestionBank.scrambleWords.shuffled() }
    var idx by remember { mutableIntStateOf(0) }
    val (target, hint) = words[idx % words.size]
    var guessed by remember(idx) { mutableStateOf<Set<Char>>(emptySet()) }
    var lives by remember(idx) { mutableIntStateOf(6) }

    val won = target.all { guessed.contains(it) }
    val lost = lives <= 0

    RoyalGlassCard(modifier = Modifier.fillMaxWidth().testTag("game_guess_word_board")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("تلميح: $hint", color = SubtleGold, modifier = Modifier.weight(1f))
                Text("المحاولات: $lives", color = if (lives <= 2) StatusAlert else StatusEmerald, fontWeight = FontWeight.Bold)
            }

            Surface(color = RoyalCanvas, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = target.map { ch -> if (guessed.contains(ch) || lost) ch else 'ـ' }.joinToString(" "),
                    fontSize = 28.sp,
                    color = SilverCrisp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }

            if (won || lost) {
                Text(
                    text = if (won) "رائع! خمنت الكلمة بنجاح" else "انتهت المحاولات — الكلمة كانت: $target",
                    color = if (won) StatusEmerald else StatusAlert,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = {
                    if (won) onFinish(lives * 15)
                    idx++
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("كلمة جديدة")
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    arabicKeyboardLetters.forEach { ch ->
                        val used = guessed.contains(ch)
                        val right = target.contains(ch)
                        Surface(
                            color = when {
                                !used -> RoyalSurfaceElevated
                                right -> StatusEmerald.copy(alpha = 0.35f)
                                else -> StatusAlert.copy(alpha = 0.3f)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SilverBorder),
                            modifier = Modifier
                                .size(38.dp)
                                .clickable(enabled = !used) {
                                    guessed = guessed + ch
                                    if (!target.contains(ch)) lives--
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(ch.toString(), color = SilverCrisp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
