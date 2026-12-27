package com.lexipulse.vocab.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexipulse.vocab.domain.CharDiffState
import com.lexipulse.vocab.domain.FsrsRating
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.GamificationEngine
import com.lexipulse.vocab.domain.QuizQuestion
import com.lexipulse.vocab.domain.QuizType
import com.lexipulse.vocab.domain.SessionSummary
import com.lexipulse.vocab.domain.StudyMode
import com.lexipulse.vocab.domain.UserProfile
import com.lexipulse.vocab.ui.components.ConfettiBurstCanvas
import com.lexipulse.vocab.ui.components.SmallPillBadge
import com.lexipulse.vocab.ui.components.WordRichContextContent
import com.lexipulse.vocab.ui.theme.AmberSecondary
import com.lexipulse.vocab.ui.theme.CobaltTertiary
import com.lexipulse.vocab.ui.theme.CorrectGreen
import com.lexipulse.vocab.ui.theme.CorrectGreenBg
import com.lexipulse.vocab.ui.theme.WrongCoral
import com.lexipulse.vocab.ui.theme.WrongCoralBg
import com.lexipulse.vocab.ui.viewmodel.StudyUiState
import kotlin.math.roundToInt

@Composable
fun StudySessionScreen(
    uiState: StudyUiState,
    profile: UserProfile,
    onExit: () -> Unit,
    onSpeak: (String) -> Unit,
    onToggleBookmark: (Long) -> Unit,
    onStartQuizAfterIntro: () -> Unit,
    onFlipFlashcard: () -> Unit,
    onToggleHint: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onTapSpellingTile: (Int) -> Unit,
    onBackspaceSpelling: () -> Unit,
    onUpdateSpellingText: (String) -> Unit,
    onSubmitSpelling: () -> Unit,
    onSubmitRating: (FsrsRating) -> Unit,
    onRetryWeakWords: () -> Unit,
    onInspectWord: (Long) -> Unit,
    onInspectRoot: (Long) -> Unit
) {
    val summary = uiState.summary
    if (summary != null) {
        SessionSummaryView(
            summary = summary,
            profile = profile,
            onRetryWeakWords = onRetryWeakWords,
            onDone = onExit
        )
        return
    }

    val item = uiState.queue.getOrNull(uiState.currentIndex)
    val question = uiState.currentQuestion
    val richContext = uiState.currentRichContext

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onExit) {
                Icon(Icons.Rounded.Close, contentDescription = "退出学习")
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.sessionTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(uiState.currentIndex + 1).coerceAtMost(uiState.queue.size)}/${uiState.queue.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val prog = if (uiState.queue.isEmpty()) 0f else (uiState.currentIndex.toFloat() / uiState.queue.size).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { prog },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            if (uiState.combo >= 2) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = "连击",
                            tint = AmberSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "x${uiState.combo}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (item != null) {
                val bookmarked = richContext?.progress?.isBookmarked == true
                IconButton(onClick = { onToggleBookmark(item.word.id) }) {
                    Icon(
                        imageVector = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "收藏单词",
                        tint = if (bookmarked) AmberSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (item == null || question == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在编排科学记忆队列…", style = MaterialTheme.typography.bodyLarge)
            }
            return
        }

        // Scrollable Study Card Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Logic Context Ribbon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallPillBadge(
                    text = item.reasonBadge,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                SmallPillBadge(
                    text = if (profile.studyMode == StudyMode.FLASHCARD_FLIP && !item.isNewIntro) {
                        "翻卡模式"
                    } else {
                        question.quizType.levelTag
                    },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            if (question.quizType == QuizType.LEARN_INTRO) {
                // Decode & Intro Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (richContext != null) {
                            WordRichContextContent(
                                ctx = richContext,
                                onSpeak = onSpeak,
                                onWordClick = onInspectWord,
                                onRootClick = onInspectRoot,
                                showWordHeader = true,
                                onToggleBookmark = null
                            )
                        }
                    }
                }
            } else if (profile.studyMode == StudyMode.FLASHCARD_FLIP && !item.isNewIntro) {
                // Classic Flashcard Mode
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (!uiState.flashcardFlipped) onFlipFlashcard() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = item.word.word,
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item.word.phonetic.isNotBlank()) {
                                Text(
                                    text = "/${item.word.phonetic}/",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onSpeak(item.word.word) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "发音", tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        if (!uiState.flashcardFlipped) {
                            Spacer(Modifier.height(24.dp))
                            FilledTonalButton(onClick = onFlipFlashcard) {
                                Icon(Icons.Rounded.Flip, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("点击翻转核对释义")
                            }
                        } else if (richContext != null) {
                            HorizontalDivider()
                            WordRichContextContent(
                                ctx = richContext,
                                onSpeak = onSpeak,
                                onWordClick = onInspectWord,
                                onRootClick = onInspectRoot,
                                showWordHeader = false
                            )
                        }
                    }
                }
            } else if (question.quizType == QuizType.ACTIVE_SPELLING) {
                SpellingQuizCard(
                    question = question,
                    uiState = uiState,
                    onSpeak = onSpeak,
                    onToggleHint = onToggleHint,
                    onTapTile = onTapSpellingTile,
                    onBackspace = onBackspaceSpelling,
                    onUpdateText = onUpdateSpellingText,
                    onSubmit = onSubmitSpelling
                )
                AnimatedVisibility(visible = uiState.isAnswerSubmitted && richContext != null, enter = fadeIn()) {
                    if (richContext != null) {
                        PostAnswerDetailCard(
                            ctx = richContext,
                            onSpeak = onSpeak,
                            onInspectWord = onInspectWord,
                            onInspectRoot = onInspectRoot
                        )
                    }
                }
            } else {
                // 4-Option Interactive Quiz
                MultipleChoiceQuizCard(
                    question = question,
                    uiState = uiState,
                    onSpeak = onSpeak,
                    onToggleHint = onToggleHint,
                    onSelectOption = onSelectOption
                )
                AnimatedVisibility(visible = uiState.isAnswerSubmitted && richContext != null, enter = fadeIn()) {
                    if (richContext != null) {
                        PostAnswerDetailCard(
                            ctx = richContext,
                            onSpeak = onSpeak,
                            onInspectWord = onInspectWord,
                            onInspectRoot = onInspectRoot
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        // Sticky bottom CTA for LEARN_INTRO decoding card
        AnimatedVisibility(visible = question.quizType == QuizType.LEARN_INTRO) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onStartQuizAfterIntro,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("完成结构解码 · 进入即时检验", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        // Bottom FSRS Rating Bar
        AnimatedVisibility(visible = uiState.isAnswerSubmitted) {
            FsrsRatingBar(
                previews = uiState.intervalPreviews,
                recommended = uiState.recommendedRating,
                isCorrect = uiState.isCurrentCorrect,
                onRate = onSubmitRating
            )
        }
    }
}

@Composable
private fun MultipleChoiceQuizCard(
    question: QuizQuestion,
    uiState: StudyUiState,
    onSpeak: (String) -> Unit,
    onToggleHint: () -> Unit,
    onSelectOption: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = question.quizType.labelZh,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (question.hintText.isNotBlank()) {
                            TextButton(
                                onClick = onToggleHint,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("提示", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (question.quizType != QuizType.RECALL_ZH_TO_EN) {
                            IconButton(
                                onClick = { onSpeak(question.word.word) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "朗读", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (question.quizType == QuizType.AUDIO_TO_WORD) {
                    FilledTonalButton(
                        onClick = { onSpeak(question.word.word) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("播放目标单词读音")
                    }
                }

                Text(
                    text = question.prompt,
                    style = if (question.quizType == QuizType.RECOGNIZE_EN_TO_ZH) {
                        MaterialTheme.typography.displaySmall
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (question.subtitle.isNotBlank()) {
                    Text(
                        text = question.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.showHint && question.hintText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = question.hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 4 Options
        val optionLabels = listOf("A", "B", "C", "D")
        question.options.forEachIndexed { idx, opt ->
            val isSubmitted = uiState.isAnswerSubmitted
            val isSelected = uiState.selectedOptionIndex == idx
            val isCorrectOpt = idx == question.correctIndex

            val bgColor = when {
                !isSubmitted -> MaterialTheme.colorScheme.surface
                isCorrectOpt -> CorrectGreenBg.copy(alpha = 0.72f)
                isSelected -> WrongCoralBg.copy(alpha = 0.75f)
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
            }
            val borderColor = when {
                !isSubmitted -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                isCorrectOpt -> CorrectGreen
                isSelected -> WrongCoral
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            }
            val titleColor = when {
                !isSubmitted -> MaterialTheme.colorScheme.onSurface
                isCorrectOpt -> Color(0xFF0E4D24)
                isSelected -> Color(0xFF7F1D1D)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isSubmitted) { onSelectOption(idx) },
                shape = RoundedCornerShape(16.dp),
                color = bgColor,
                border = BorderStroke(if (isSubmitted && (isCorrectOpt || isSelected)) 1.5.dp else 1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSubmitted && isCorrectOpt -> CorrectGreen
                                    isSubmitted && isSelected -> WrongCoral
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = optionLabels.getOrElse(idx) { "${idx + 1}" },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSubmitted && (isCorrectOpt || isSelected)) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = opt.primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            color = titleColor
                        )
                        if (isSubmitted) {
                            Text(
                                text = opt.secondaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = titleColor.copy(alpha = 0.85f)
                            )
                        }
                    }

                    if (isSubmitted && opt.tagText.isNotBlank()) {
                        SmallPillBadge(
                            text = opt.tagText,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpellingQuizCard(
    question: QuizQuestion,
    uiState: StudyUiState,
    onSpeak: (String) -> Unit,
    onToggleHint: () -> Unit,
    onTapTile: (Int) -> Unit,
    onBackspace: () -> Unit,
    onUpdateText: (String) -> Unit,
    onSubmit: () -> Unit
) {
    var useKeyboard by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = question.quizType.labelZh,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { useKeyboard = !useKeyboard },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            if (useKeyboard) Icons.Rounded.TouchApp else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (useKeyboard) "拼块模式" else "键盘输入", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = onToggleHint,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("提示", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(question.prompt, style = MaterialTheme.typography.headlineSmall)
                    Text(question.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onSpeak(question.word.word) }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "听发音拼写", tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (uiState.showHint && question.hintText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = question.hintText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Character diff / input readout
            if (uiState.isAnswerSubmitted && uiState.spellingFeedback != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.spellingFeedback.forEach { fb ->
                        val bg = when (fb.state) {
                            CharDiffState.CORRECT -> CorrectGreenBg
                            CharDiffState.WRONG -> WrongCoralBg
                            CharDiffState.MISSING -> MaterialTheme.colorScheme.secondaryContainer
                        }
                        val fg = when (fb.state) {
                            CharDiffState.CORRECT -> CorrectGreen
                            CharDiffState.WRONG -> WrongCoral
                            CharDiffState.MISSING -> AmberSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = bg,
                            border = BorderStroke(1.dp, fg)
                        ) {
                            Text(
                                text = fb.char.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (uiState.isCurrentCorrect) "拼写完全正确！" else "标准拼写：${question.word.word}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (uiState.isCurrentCorrect) CorrectGreen else WrongCoral
                )
            } else if (useKeyboard) {
                OutlinedTextField(
                    value = uiState.spellingInput,
                    onValueChange = onUpdateText,
                    label = { Text("输入完整英文拼写") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Visual Letter Slot Row
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.spellingInput.isEmpty()) {
                                "_ ".repeat(question.spellingTarget.length).trim()
                            } else {
                                uiState.spellingInput.toCharArray().joinToString(" ")
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp),
                            color = if (uiState.spellingInput.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onBackspace, enabled = uiState.spellingInput.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "退格")
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    question.letterTiles.forEachIndexed { idx, ch ->
                        val used = idx in uiState.usedTileIndices
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clickable(enabled = !used) { onTapTile(idx) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (used) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, if (used) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ch.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (used) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f) else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.isAnswerSubmitted) {
                Button(
                    onClick = onSubmit,
                    enabled = uiState.spellingInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("提交拼写检验")
                }
            }
        }
    }
}

@Composable
private fun PostAnswerDetailCard(
    ctx: com.lexipulse.vocab.domain.WordRichContext,
    onSpeak: (String) -> Unit,
    onInspectWord: (Long) -> Unit,
    onInspectRoot: (Long) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            WordRichContextContent(
                ctx = ctx,
                onSpeak = onSpeak,
                onWordClick = onInspectWord,
                onRootClick = onInspectRoot,
                showWordHeader = true
            )
        }
    }
}

@Composable
private fun FsrsRatingBar(
    previews: Map<FsrsRating, Long>,
    recommended: FsrsRating,
    isCorrect: Boolean,
    onRate: (FsrsRating) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isCorrect) {
                    "选择记忆反馈 · FSRS 自动计算下次复习间隔"
                } else {
                    "本词将加入本轮回炉强化，建议选择「忘记」重塑"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FsrsRating.entries.forEach { rating ->
                    val isRec = rating == recommended
                    val accent = when (rating) {
                        FsrsRating.AGAIN -> WrongCoral
                        FsrsRating.HARD -> AmberSecondary
                        FsrsRating.GOOD -> MaterialTheme.colorScheme.primary
                        FsrsRating.EASY -> CobaltTertiary
                    }
                    val intervalLabel = previews[rating]?.let { FsrsScheduler.formatIntervalZh(it) } ?: "—"

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onRate(rating) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isRec) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(if (isRec) 1.8.dp else 1.dp, if (isRec) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = rating.labelZh,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = intervalLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isRec) {
                                Text(
                                    text = "推荐",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = accent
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
private fun SessionSummaryView(
    summary: SessionSummary,
    profile: UserProfile,
    onRetryWeakWords: () -> Unit,
    onDone: () -> Unit
) {
    val rank = GamificationEngine.getScholarRank(profile.xp)
    val rankProg = GamificationEngine.rankProgressFraction(profile.xp)
    val accPct = (summary.accuracy * 100f).roundToInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ConfettiBurstCanvas(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = AmberSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Text("本轮科学记背达成！", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "精准巩固 ${summary.totalAnswered} 词 · 耗时 ${summary.durationSeconds} 秒",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Stats Grid Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryMetric("准确率", "${accPct}%", CorrectGreen)
                    SummaryMetric("新学/复习", "${summary.newLearnedCount}/${summary.reviewCompletedCount}", MaterialTheme.colorScheme.primary)
                    SummaryMetric("最高连击", "x${summary.maxCombo}", AmberSecondary)
                    SummaryMetric("获得XP", "+${summary.xpEarned}", CobaltTertiary)
                }
            }

            // Rank Progression
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("当前段位：${rank.titleZh}", style = MaterialTheme.typography.titleMedium)
                        Text("${profile.xp} XP", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { rankProg },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = rank.nextLevelXp?.let { "距离下一段位还需 ${(it - profile.xp).coerceAtLeast(0)} XP" }
                            ?: "已达最高学术段位！",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (summary.newlyUnlockedBadges.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("新解锁成就徽章", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                        summary.newlyUnlockedBadges.forEach { badge ->
                            Text("• ${badge.titleZh}：${badge.descriptionZh}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (summary.weakWordIds.isNotEmpty()) {
                OutlinedButton(
                    onClick = onRetryWeakWords,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("立即复盘本轮 ${summary.weakWordIds.size} 个薄弱词")
                }
            }

            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("返回学习主页", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
