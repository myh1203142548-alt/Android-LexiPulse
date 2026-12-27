package com.lexipulse.vocab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lexipulse.vocab.data.VocabRepository
import com.lexipulse.vocab.domain.QuizQuestion
import com.lexipulse.vocab.domain.SynonymGroup
import com.lexipulse.vocab.ui.components.ConfettiBurstCanvas
import com.lexipulse.vocab.ui.components.SmallPillBadge
import com.lexipulse.vocab.ui.theme.AmberSecondary
import com.lexipulse.vocab.ui.theme.CobaltTertiary
import com.lexipulse.vocab.ui.theme.CorrectGreen
import com.lexipulse.vocab.ui.theme.CorrectGreenBg
import com.lexipulse.vocab.ui.theme.WrongCoral
import com.lexipulse.vocab.ui.theme.WrongCoralBg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WordBlitzScreen(
    loadQuestions: suspend () -> List<QuizQuestion>,
    getBestScore: suspend (String) -> Int,
    onFinishScore: suspend (String, Int, Int, Float) -> Int,
    onSpeak: (String) -> Unit,
    onExit: () -> Unit
) {
    var questions by remember { mutableStateOf<List<QuizQuestion>>(emptyList()) }
    var bestScore by remember { mutableIntStateOf(0) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableIntStateOf(60) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var answeredCount by remember { mutableIntStateOf(0) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var timeBonusToast by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    var xpEarned by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        bestScore = getBestScore("BLITZ")
        questions = loadQuestions()
    }

    LaunchedEffect(questions.isNotEmpty(), finished) {
        if (questions.isEmpty() || finished) return@LaunchedEffect
        while (timeLeft > 0 && !finished) {
            delay(1000L)
            timeLeft -= 1
        }
        if (!finished) {
            finished = true
            val acc = if (answeredCount <= 0) 0f else correctCount.toFloat() / answeredCount
            xpEarned = onFinishScore("BLITZ", score, maxCombo, acc)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Rounded.Close, contentDescription = "退出") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = AmberSecondary)
                Text("词脉闪电战", style = MaterialTheme.typography.titleLarge)
            }
            SmallPillBadge(
                text = "最高 ${maxOf(bestScore, score)} 分",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        if (finished) {
            MiniGameSummaryCard(
                title = "60 秒闪电战结束！",
                score = score,
                maxCombo = maxCombo,
                accuracy = if (answeredCount <= 0) 0f else correctCount.toFloat() / answeredCount,
                xpEarned = xpEarned,
                onExit = onExit
            )
            return
        }

        val q = questions.getOrNull(currentIdx % questions.size.coerceAtLeast(1))
        if (q == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在装载闪电题库…")
            }
            return
        }

        // Timer & Score HUD
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (timeLeft <= 10) WrongCoralBg else MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${timeLeft}s",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (timeLeft <= 10) WrongCoral else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            if (timeBonusToast != null) {
                SmallPillBadge(timeBonusToast!!, CorrectGreenBg, CorrectGreen)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (combo >= 2) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AmberSecondary, modifier = Modifier.size(18.dp))
                        Text("x$combo", style = MaterialTheme.typography.titleMedium, color = AmberSecondary, fontWeight = FontWeight.Bold)
                    }
                }
                Text("$score 分", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        LinearProgressIndicator(
            progress = { (timeLeft / 60f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = if (timeLeft <= 10) WrongCoral else AmberSecondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(q.prompt, style = MaterialTheme.typography.displaySmall)
                    if (q.subtitle.isNotBlank()) {
                        Text(q.subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = { onSpeak(q.word.word) }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "发音", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            q.options.forEachIndexed { idx, opt ->
                val picked = selectedIdx != null
                val isSel = selectedIdx == idx
                val isRight = idx == q.correctIndex
                val bg = when {
                    !picked -> MaterialTheme.colorScheme.surface
                    isRight -> CorrectGreenBg
                    isSel -> WrongCoralBg
                    else -> MaterialTheme.colorScheme.surface
                }
                val border = when {
                    !picked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    isRight -> CorrectGreen
                    isSel -> WrongCoral
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !picked) {
                            selectedIdx = idx
                            answeredCount += 1
                            val ok = idx == q.correctIndex
                            if (ok) {
                                correctCount += 1
                                combo += 1
                                maxCombo = maxOf(maxCombo, combo)
                                val pts = 10 + (combo.coerceAtMost(10) * 2)
                                score += pts
                                if (combo % 5 == 0) {
                                    timeLeft = (timeLeft + 2).coerceAtMost(60)
                                    timeBonusToast = "5连击 +2s!"
                                } else {
                                    timeBonusToast = null
                                }
                            } else {
                                combo = 0
                                timeBonusToast = null
                            }
                            scope.launch {
                                delay(380L)
                                selectedIdx = null
                                currentIdx += 1
                                if (currentIdx >= questions.size) {
                                    finished = true
                                    val acc = correctCount.toFloat() / answeredCount.coerceAtLeast(1)
                                    xpEarned = onFinishScore("BLITZ", score, maxCombo, acc)
                                }
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    border = BorderStroke(1.2.dp, border)
                ) {
                    Text(
                        text = opt.primaryText,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ConfusableDuelScreen(
    loadQuestions: suspend () -> List<Pair<QuizQuestion, SynonymGroup?>>,
    onFinishScore: suspend (String, Int, Int, Float) -> Int,
    onSpeak: (String) -> Unit,
    onExit: () -> Unit
) {
    var rounds by remember { mutableStateOf<List<Pair<QuizQuestion, SynonymGroup?>>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var xpEarned by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        rounds = loadQuestions()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Rounded.Close, contentDescription = "退出") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = CobaltTertiary)
                Text("易混词擂台", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = if (rounds.isEmpty()) "" else "${(idx + 1).coerceAtMost(rounds.size)}/${rounds.size}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (finished) {
            val acc = if (rounds.isEmpty()) 0f else correctCount.toFloat() / rounds.size
            MiniGameSummaryCard(
                title = "易混词对决完成！",
                score = score,
                maxCombo = maxCombo,
                accuracy = acc,
                xpEarned = xpEarned,
                onExit = onExit
            )
            return
        }

        val current = rounds.getOrNull(idx)
        if (current == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在编排近义与形近对决题…")
            }
            return
        }
        val (q, synGroup) = current

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallPillBadge(
                        text = synGroup?.title ?: "高干扰辨析",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(q.prompt, style = MaterialTheme.typography.headlineSmall)
                    if (q.subtitle.isNotBlank()) {
                        Text(q.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            q.options.forEachIndexed { optIdx, opt ->
                val picked = selectedIdx != null
                val isSel = selectedIdx == optIdx
                val isRight = optIdx == q.correctIndex
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !picked) {
                            selectedIdx = optIdx
                            onSpeak(q.word.word)
                            if (isRight) {
                                correctCount += 1
                                combo += 1
                                maxCombo = maxOf(maxCombo, combo)
                                score += 20 + combo * 5
                            } else {
                                combo = 0
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        !picked -> MaterialTheme.colorScheme.surface
                        isRight -> CorrectGreenBg
                        isSel -> WrongCoralBg
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.2.dp,
                        when {
                            !picked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            isRight -> CorrectGreen
                            isSel -> WrongCoral
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(opt.primaryText, style = MaterialTheme.typography.titleMedium)
                        if (picked) {
                            Text(opt.secondaryText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (selectedIdx != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = q.explanationSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Button(
                    onClick = {
                        selectedIdx = null
                        if (idx + 1 >= rounds.size) {
                            finished = true
                            val acc = correctCount.toFloat() / rounds.size.coerceAtLeast(1)
                            scope.launch {
                                xpEarned = onFinishScore("DUEL", score, maxCombo, acc)
                            }
                        } else {
                            idx += 1
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (idx + 1 >= rounds.size) "查看结算" else "下一回合")
                }
            }
        }
    }
}

@Composable
fun RootForgeScreen(
    loadRounds: suspend () -> List<VocabRepository.RootForgeRound>,
    onFinishScore: suspend (String, Int, Int, Float) -> Int,
    onSpeak: (String) -> Unit,
    onExit: () -> Unit
) {
    var rounds by remember { mutableStateOf<List<VocabRepository.RootForgeRound>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var selectedWordId by remember { mutableStateOf<Long?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var xpEarned by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        rounds = loadRounds()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Rounded.Close, contentDescription = "退出") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("词根工坊挑战", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = if (rounds.isEmpty()) "" else "${(idx + 1).coerceAtMost(rounds.size)}/${rounds.size}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (finished) {
            val acc = if (rounds.isEmpty()) 0f else correctCount.toFloat() / rounds.size
            MiniGameSummaryCard(
                title = "词根工坊锻造完成！",
                score = score,
                maxCombo = maxCombo,
                accuracy = acc,
                xpEarned = xpEarned,
                onExit = onExit
            )
            return
        }

        val current = rounds.getOrNull(idx)
        if (current == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在装载词根家族谜题…")
            }
            return
        }

        val choices = remember(current) {
            (listOf(current.targetWord) + current.distractors).shuffled()
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallPillBadge(
                    text = "核心词根：${current.root.rootText} = ${current.root.meaningZh}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "目标释义：${current.targetWord.translationShort}",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "从同根家族中选出与目标释义匹配的派生词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        choices.forEach { cand ->
            val picked = selectedWordId != null
            val isSel = selectedWordId == cand.id
            val isRight = cand.id == current.targetWord.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !picked) {
                        selectedWordId = cand.id
                        onSpeak(current.targetWord.word)
                        if (isRight) {
                            correctCount += 1
                            combo += 1
                            maxCombo = maxOf(maxCombo, combo)
                            score += 25 + combo * 5
                        } else {
                            combo = 0
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                color = when {
                    !picked -> MaterialTheme.colorScheme.surface
                    isRight -> CorrectGreenBg
                    isSel -> WrongCoralBg
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.2.dp,
                    when {
                        !picked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        isRight -> CorrectGreen
                        isSel -> WrongCoral
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    }
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(cand.word, style = MaterialTheme.typography.titleLarge)
                    if (picked) {
                        Text(cand.translationShort, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (selectedWordId != null) {
            Button(
                onClick = {
                    selectedWordId = null
                    if (idx + 1 >= rounds.size) {
                        finished = true
                        val acc = correctCount.toFloat() / rounds.size.coerceAtLeast(1)
                        scope.launch {
                            xpEarned = onFinishScore("ROOT_FORGE", score, maxCombo, acc)
                        }
                    } else {
                        idx += 1
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (idx + 1 >= rounds.size) "查看结算" else "继续锻造")
            }
        }
    }
}

@Composable
private fun MiniGameSummaryCard(
    title: String,
    score: Int,
    maxCombo: Int,
    accuracy: Float,
    xpEarned: Int,
    onExit: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        ConfettiBurstCanvas(modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberSecondary, modifier = Modifier.size(44.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$score", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Text("总分", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(accuracy * 100f).roundToInt()}%", style = MaterialTheme.typography.headlineSmall, color = CorrectGreen)
                        Text("准确率", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("x$maxCombo", style = MaterialTheme.typography.headlineSmall, color = AmberSecondary)
                        Text("最高连击", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("+$xpEarned", style = MaterialTheme.typography.headlineSmall, color = CobaltTertiary)
                        Text("经验XP", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onExit,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("返回趣味挑战场")
            }
        }
    }
}
