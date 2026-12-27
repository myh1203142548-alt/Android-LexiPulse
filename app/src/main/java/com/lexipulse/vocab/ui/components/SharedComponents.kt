package com.lexipulse.vocab.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexipulse.vocab.data.RootWithProgress
import com.lexipulse.vocab.domain.BookChapter
import com.lexipulse.vocab.domain.DailyStats
import com.lexipulse.vocab.domain.FsrsRating
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.FsrsState
import com.lexipulse.vocab.domain.LearningBackupEnvelope
import com.lexipulse.vocab.domain.RestoreMode
import com.lexipulse.vocab.domain.ReviewHistoryDisplayItem
import com.lexipulse.vocab.domain.UserWordProgress
import com.lexipulse.vocab.domain.WordEntry
import com.lexipulse.vocab.domain.WordRichContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.lexipulse.vocab.ui.theme.AmberSecondary
import com.lexipulse.vocab.ui.theme.CobaltTertiary
import com.lexipulse.vocab.ui.theme.CorrectGreen
import com.lexipulse.vocab.ui.theme.EmeraldPrimary
import com.lexipulse.vocab.ui.theme.GoldStar
import com.lexipulse.vocab.ui.theme.WrongCoral
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CircularGoalRing(
    progress: Float,
    centerTitle: String,
    centerSubtitle: String,
    size: Dp = 104.dp,
    strokeWidth: Dp = 10.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            val sweep = (progress.coerceIn(0f, 1f)) * 360f
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(activeColor, accentColor, activeColor)),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordRichContextContent(
    ctx: WordRichContext,
    onSpeak: (String) -> Unit,
    onWordClick: ((Long) -> Unit)? = null,
    onRootClick: ((Long) -> Unit)? = null,
    showWordHeader: Boolean = true,
    onToggleBookmark: (() -> Unit)? = null
) {
    val word = ctx.word
    val progress = ctx.progress
    val nowMs = remember(progress) { System.currentTimeMillis() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showWordHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = word.word,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (word.phonetic.isNotBlank()) {
                            Text(
                                text = "/${word.phonetic}/",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable { onSpeak(word.word) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "发音",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "朗读",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                if (onToggleBookmark != null) {
                    val bookmarked = progress?.isBookmarked == true
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "收藏",
                            tint = if (bookmarked) AmberSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                word.examTags.forEach { tag ->
                    SmallPillBadge(
                        text = tag,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                SmallPillBadge(
                    text = word.tierLabelZh,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (word.collins > 0) {
                    SmallPillBadge(
                        text = "柯林斯 ${"★".repeat(word.collins.coerceAtMost(5))}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (progress != null && progress.state != FsrsState.NEW) {
                    val r = (FsrsScheduler.currentRetrievability(progress, nowMs) * 100).toInt()
                    SmallPillBadge(
                        text = "${FsrsScheduler.masteryLabelZh(progress)} · 保留率$r%",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Core Chinese & English definition
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "核心释义",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = word.translation,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (word.definition.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text(
                        text = word.definition,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Morphological Roots & Affixes
        if (ctx.roots.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "词根词缀解码",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ctx.roots.forEach { r ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable(enabled = onRootClick != null) {
                                    onRootClick?.invoke(r.id)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = r.rootText.replace(Regex("\\d+$"), ""),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "[${r.classLabelZh}] ${r.meaningZh}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    if (ctx.rootSiblings.isNotEmpty()) {
                        Text(
                            text = "同源词家族串联（点击联想）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ctx.rootSiblings.forEach { sib ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.clickable(enabled = onWordClick != null) {
                                        onWordClick?.invoke(sib.id)
                                    }
                                ) {
                                    Text(
                                        text = "${sib.word} · ${sib.translationShort.take(12)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inflections
        if (word.inflections.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "词形变化",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        word.inflections.forEach { inf ->
                            SmallPillBadge(
                                text = "${inf.labelZh}: ${inf.form}",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Synonym discrimination group
        ctx.synonymGroup?.let { grp ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "近义词精准辨析 · ${grp.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = grp.summaryZh,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    grp.members.forEach { m ->
                        val isSelf = m.wordId == word.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelf) MaterialTheme.colorScheme.surface
                                    else Color.Transparent
                                )
                                .clickable(enabled = !isSelf && onWordClick != null) {
                                    onWordClick?.invoke(m.wordId)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = m.wordText,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = m.nuanceZh,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmallPillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordDetailBottomSheet(
    context: WordRichContext,
    onDismiss: () -> Unit,
    onSpeak: (String) -> Unit,
    onToggleBookmark: (Long) -> Unit,
    onWordClick: (Long) -> Unit,
    onRootClick: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            WordRichContextContent(
                ctx = context,
                onSpeak = onSpeak,
                onWordClick = onWordClick,
                onRootClick = onRootClick,
                showWordHeader = true,
                onToggleBookmark = { onToggleBookmark(context.word.id) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootConstellationBottomSheet(
    rootWithProgress: RootWithProgress,
    progressMap: Map<Long, UserWordProgress>,
    onDismiss: () -> Unit,
    onWordClick: (Long) -> Unit,
    onStartRootSession: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val root = rootWithProgress.root
    val orbitWords = remember(rootWithProgress) { rootWithProgress.words.take(10) }
    val measurer = rememberTextMeasurer()

    val primaryColor = MaterialTheme.colorScheme.primary
    val amberColor = AmberSecondary
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.surfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "词根星图 · ${root.rootText.replace(Regex("\\d+"), "")}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "[${root.classLabelZh} · ${root.origin}] ${root.meaningZh}（收录 ${root.wordCount} 考纲词）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }

            // Interactive Canvas Constellation Map
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
            ) {
                var nodeCenters by remember { mutableStateOf<List<Pair<Offset, WordEntry>>>(emptyList()) }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(orbitWords) {
                            detectTapGestures { tap ->
                                val hit = nodeCenters.minByOrNull { (pt, _) ->
                                    hypot((pt.x - tap.x).toDouble(), (pt.y - tap.y).toDouble())
                                }
                                if (hit != null && hypot((hit.first.x - tap.x).toDouble(), (hit.first.y - tap.y).toDouble()) < 56.0) {
                                    onWordClick(hit.second.id)
                                }
                            }
                        }
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val center = Offset(cx, cy)
                    val radius = (minOf(size.width, size.height) * 0.36f)
                    val points = mutableListOf<Pair<Offset, WordEntry>>()

                    orbitWords.forEachIndexed { idx, w ->
                        val angle = (2.0 * PI * idx / orbitWords.size.coerceAtLeast(1)) - PI / 2.0
                        val rScale = if (idx % 2 == 0) 1.0f else 0.86f
                        val px = cx + (cos(angle) * radius * rScale).toFloat()
                        val py = cy + (sin(angle) * radius * rScale).toFloat()
                        val pt = Offset(px, py)
                        points += pt to w

                        val p = progressMap[w.id]
                        val nodeColor = when {
                            FsrsScheduler.isMastered(p) -> CorrectGreen
                            p != null && p.state != FsrsState.NEW -> amberColor
                            else -> mutedColor
                        }
                        drawLine(
                            color = outlineColor.copy(alpha = 0.55f),
                            start = center,
                            end = pt,
                            strokeWidth = 2.5f
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = 18f,
                            center = pt
                        )
                        drawCircle(
                            color = surfaceColor,
                            radius = 15f,
                            center = pt,
                            style = Stroke(width = 2.5f)
                        )

                        val label = measurer.measure(
                            text = w.word,
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                        )
                        val labelX = (px - label.size.width / 2f).coerceIn(8f, size.width - label.size.width - 8f)
                        val labelY = if (py > cy) py + 20f else py - label.size.height - 20f
                        drawText(
                            textLayoutResult = label,
                            topLeft = Offset(labelX, labelY.coerceIn(4f, size.height - label.size.height - 4f))
                        )
                    }
                    nodeCenters = points

                    // Center Root Star sized dynamically to wrap label cleanly
                    val cleanRootText = root.rootText.replace(Regex("\\d+"), "")
                    val rootLayout = measurer.measure(
                        text = cleanRootText,
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    )
                    val centerRadius = maxOf(30.dp.toPx(), rootLayout.size.width / 2f + 12.dp.toPx())
                    drawCircle(color = primaryColor.copy(alpha = 0.16f), radius = centerRadius + 10.dp.toPx(), center = center)
                    drawCircle(color = primaryColor, radius = centerRadius, center = center)
                    drawText(
                        textLayoutResult = rootLayout,
                        topLeft = Offset(cx - rootLayout.size.width / 2f, cy - rootLayout.size.height / 2f)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = CorrectGreen, label = "已固化")
                LegendDot(color = AmberSecondary, label = "学习中")
                LegendDot(color = MaterialTheme.colorScheme.surfaceVariant, label = "未解锁")
                Spacer(Modifier.weight(1f))
                Text(
                    text = "点击节点查看详情",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { onStartRootSession(root.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("开启「${root.rootText}」词根家族专题记忆")
            }

            rootWithProgress.words.take(12).forEach { w ->
                val p = progressMap[w.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .clickable { onWordClick(w.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(w.word, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(w.translationShort, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SmallPillBadge(
                        text = FsrsScheduler.masteryLabelZh(p),
                        containerColor = if (FsrsScheduler.isMastered(p)) CorrectGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        contentColor = if (FsrsScheduler.isMastered(p)) CorrectGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterDetailBottomSheet(
    chapter: BookChapter,
    words: List<Pair<WordEntry, UserWordProgress?>>,
    onDismiss: () -> Unit,
    onWordClick: (Long) -> Unit,
    onStartChapter: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(chapter.titleZh, style = MaterialTheme.typography.headlineSmall)
            Text(chapter.subtitleZh, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = { onStartChapter(chapter.chapterIndex) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("开始本关科学记忆（${words.size} 词）")
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                words.forEach { (w, p) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .clickable { onWordClick(w.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.word, style = MaterialTheme.typography.titleMedium)
                            Text(w.translationShort, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SmallPillBadge(
                            text = if (FsrsScheduler.isMastered(p)) "已固化" else if (p != null && p.state != FsrsState.NEW) "学习中" else "待解锁",
                            containerColor = if (FsrsScheduler.isMastered(p)) CorrectGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            contentColor = if (FsrsScheduler.isMastered(p)) CorrectGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScienceGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("词脉科学记忆法原理", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrincipleBlock(
                    title = "1. FSRS-4.5 动态记忆建模（DSR 模型）",
                    body = "为每个单词独立追踪难度 D、记忆稳定性 S 与实时可提取率 R。系统优先抢救接近遗忘阈值（如 R ≈ 85%-90%）的词汇，避免对已记牢词无效刷屏。"
                )
                PrincipleBlock(
                    title = "2. 词频分层 + 词根同源聚类",
                    body = "依托 BNC、现代语料库与柯林斯星级构建 T1~T4 梯度，将共享同一拉丁/希腊词根（如 spect=看、tract=拉）的词汇按家族串联，建立长期记忆锚点。"
                )
                PrincipleBlock(
                    title = "3. 抗干扰错峰编排（Anti-Interference）",
                    body = "在初次学习阶段自动错开高度近义词（如 repeal / abolish），先建立独立词义表征；进入巩固期后再主动投放高干扰度易混辨析，实现精准区分。"
                )
                PrincipleBlock(
                    title = "4. 认知负荷阶梯考核",
                    body = "随记忆稳定性升级自动切换题型：结构解码初识 → 看英选义（识别）→ 看义选词/听音辨词（提取）→ 近义细微辨析 → 主动拼写产出。"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("明白") }
        }
    )
}

@Composable
private fun PrincipleBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ConfettiBurstCanvas(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(2200, easing = LinearEasing))
    }
    val particles = remember {
        val rng = Random(42)
        val palette = listOf(EmeraldPrimary, AmberSecondary, CobaltTertiary, GoldStar, CorrectGreen)
        List(36) {
            Triple(
                rng.nextFloat(), // x fraction
                rng.nextFloat() * 0.45f, // start y fraction
                palette[it % palette.size]
            )
        }
    }
    Canvas(modifier = modifier) {
        val t = progress.value
        particles.forEachIndexed { idx, (xf, yf, color) ->
            val drift = sin(t * 6f + idx) * 24f
            val x = xf * size.width + drift
            val y = (yf * size.height + t * size.height * 0.85f) % size.height
            val alpha = (1f - t * 0.7f).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = 5f + (idx % 4) * 2f,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun BackupRestoreDialog(
    envelope: LearningBackupEnvelope,
    onConfirm: (RestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(RestoreMode.MERGE) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val timeLabel = remember(envelope.exportedAtMs) {
        if (envelope.exportedAtMs > 0L) fmt.format(Date(envelope.exportedAtMs)) else "未知时间"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = CorrectGreen
            )
        },
        title = { Text("已通过 SHA-256 校验 · 准备恢复") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("备份时间：$timeLabel", style = MaterialTheme.typography.bodyMedium)
                        Text("来源设备：${envelope.deviceLabel.ifBlank { "Android 设备" }}", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        )
                        Text(
                            text = "包含 ${envelope.summary.wordCount} 个词卡 · ${envelope.summary.reviewLogCount} 条复习流水 · ${envelope.summary.studyDayCount} 个学习日",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "成就 ${envelope.summary.achievementCount} 枚 · 连续 ${envelope.summary.streakDays} 天 · 经验 ${envelope.summary.xp} XP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("选择恢复方式", style = MaterialTheme.typography.labelLarge)
                RestoreMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMode = mode },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = selected, onClick = { selectedMode = mode })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (mode == RestoreMode.MERGE) "${mode.labelZh}（推荐）" else mode.labelZh,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = mode.subtitleZh,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedMode) }) {
                Text("确认恢复")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningHistoryBottomSheet(
    dailyHistory: List<DailyStats>,
    reviewHistory: List<ReviewHistoryDisplayItem>,
    onDismiss: () -> Unit,
    onWordClick: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIdx by remember { mutableStateOf(0) }
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("历史学习记录明细", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }

            TabRow(selectedTabIndex = tabIdx) {
                Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("每日学习账本 (${dailyHistory.size})") })
                Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("复习流水 (${reviewHistory.size})") })
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tabIdx == 0) {
                    if (dailyHistory.isEmpty()) {
                        Text(
                            text = "暂无每日学习记录，完成单词记忆后将自动保存于此。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        dailyHistory.forEach { ds ->
                            val dateStr = dateFmt.format(Date(ds.dayEpoch * FsrsScheduler.DAY_MS))
                            val accPct = (ds.accuracy * 100f).roundToInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(dateStr, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "新学 ${ds.newCount} · 复习 ${ds.reviewCount} · 正确率 ${if (ds.totalCount > 0) "$accPct%" else "—"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "+${ds.xpEarned} XP",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${ds.studySeconds}s",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (reviewHistory.isEmpty()) {
                        Text(
                            text = "暂无复习流水记录。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        reviewHistory.forEach { item ->
                            val log = item.log
                            val ratingColor = when (log.rating) {
                                FsrsRating.AGAIN -> WrongCoral
                                FsrsRating.HARD -> AmberSecondary
                                FsrsRating.GOOD -> CorrectGreen
                                FsrsRating.EASY -> CobaltTertiary
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onWordClick(log.wordId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(item.wordText, style = MaterialTheme.typography.titleMedium)
                                            SmallPillBadge(
                                                text = log.quizType.levelTag,
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = item.translationShort.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${timeFmt.format(Date(log.timestampMs))} · S=${String.format(Locale.US, "%.1f", log.stabilityAfter)}天",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    SmallPillBadge(
                                        text = log.rating.labelZh,
                                        containerColor = ratingColor.copy(alpha = 0.16f),
                                        contentColor = ratingColor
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
