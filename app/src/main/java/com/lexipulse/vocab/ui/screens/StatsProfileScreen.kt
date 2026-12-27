package com.lexipulse.vocab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lexipulse.vocab.data.UserProgressDb
import com.lexipulse.vocab.domain.AchievementBadge
import com.lexipulse.vocab.domain.BackupStatusInfo
import com.lexipulse.vocab.domain.BookProgressSummary
import com.lexipulse.vocab.domain.DailyStats
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.GamificationEngine
import com.lexipulse.vocab.domain.StudyMode
import com.lexipulse.vocab.domain.ThemeMode
import com.lexipulse.vocab.domain.TodayOverview
import com.lexipulse.vocab.domain.UserProfile
import com.lexipulse.vocab.ui.components.SmallPillBadge
import com.lexipulse.vocab.ui.theme.AmberSecondary
import com.lexipulse.vocab.ui.theme.CobaltTertiary
import com.lexipulse.vocab.ui.theme.CorrectGreen
import com.lexipulse.vocab.ui.theme.WrongCoral
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsProfileScreen(
    profile: UserProfile,
    overview: TodayOverview?,
    bookSummaries: List<BookProgressSummary>,
    achievements: List<AchievementBadge>,
    heatmapStats: List<DailyStats>,
    forecastCounts: List<Pair<Int, Int>>,
    backupStatus: BackupStatusInfo,
    ttsStatus: String,
    licenseText: String,
    onSetStudyMode: (StudyMode) -> Unit,
    onUpdateGoals: (Int, Int, Double) -> Unit,
    onUpdateAudio: (Boolean, Float, Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onOpenScienceGuide: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShareBackup: () -> Unit,
    onOpenHistory: () -> Unit,
    onResetProgress: () -> Unit
) {
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val rank = GamificationEngine.getScholarRank(profile.xp)
    val rankProg = GamificationEngine.rankProgressFraction(profile.xp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "记忆科学统计与设置",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Scholar Identity Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Lv.${rank.level} ${rank.titleZh}", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "累计 ${profile.xp} XP · 最长连续 ${profile.longestStreak} 天",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SmallPillBadge(
                            text = "保护盾 x${profile.freezeShields}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { rankProg },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Learning History Persistence & Anti-Loss Backup Card
        item {
            val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
            val lastBackupText = remember(backupStatus.lastBackupMs, backupStatus.lastBackupLocation) {
                if (backupStatus.lastBackupMs > 0L) {
                    "最近备份：${fmt.format(Date(backupStatus.lastBackupMs))} · ${backupStatus.lastBackupLocation}"
                } else {
                    "尚未生成备份文件，完成学习后将自动保存至本地下载目录"
                }
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("历史学习记录与防丢备份", style = MaterialTheme.typography.titleMedium)
                        }
                        SmallPillBadge(
                            text = if (backupStatus.autoBackupSupported && backupStatus.autoBackupEnabled) "保护中" else "手动模式",
                            containerColor = if (backupStatus.autoBackupSupported && backupStatus.autoBackupEnabled) {
                                CorrectGreen.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (backupStatus.autoBackupSupported && backupStatus.autoBackupEnabled) {
                                CorrectGreen
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Text(
                        text = "已跟踪 ${backupStatus.totalWordsTracked} 词 · ${backupStatus.totalReviewLogs} 条复习流水 · ${backupStatus.totalStudyDays} 个学习日",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = lastBackupText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (backupStatus.autoBackupSupported) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("防卸载自动备份（下载/LexiPulse）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "卸载重装后仍保留文件，换机时一键导入合并",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = backupStatus.autoBackupEnabled,
                                onCheckedChange = onToggleAutoBackup
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("导出备份文件", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onImportBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("从备份恢复", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onShareBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("分享到新手机", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("学习历史明细", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Custom Canvas FSRS Forgetting Curve
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("FSRS 遗忘曲线建模", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onOpenScienceGuide) { Text("原理") }
                    }

                    val curveFirst = remember { FsrsScheduler.sampleForgettingCurve(3.2, 21) }
                    val curveConsolidated = remember { FsrsScheduler.sampleForgettingCurve(14.5, 21) }
                    val targetR = profile.desiredRetention.toFloat()

                    val primaryColor = MaterialTheme.colorScheme.primary
                    val amberColor = AmberSecondary
                    val outlineColor = MaterialTheme.colorScheme.outline

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .padding(vertical = 6.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val dashY = h * (1f - targetR)
                        drawLine(
                            color = WrongCoral.copy(alpha = 0.65f),
                            start = Offset(0f, dashY),
                            end = Offset(w, dashY),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                        )
                        drawLine(color = outlineColor.copy(alpha = 0.4f), start = Offset(0f, h), end = Offset(w, h), strokeWidth = 2f)

                        fun drawCurve(points: List<Pair<Int, Double>>, color: Color) {
                            val path = Path()
                            points.forEachIndexed { i, (day, r) ->
                                val x = (day / 21f) * w
                                val y = ((1.0 - r) * h).toFloat().coerceIn(0f, h)
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path = path, color = color, style = Stroke(width = 5f, cap = StrokeCap.Round))
                        }
                        drawCurve(curveFirst, amberColor)
                        drawCurve(curveConsolidated, primaryColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("橙线：初学曲线 (S≈3.2天)", style = MaterialTheme.typography.labelSmall, color = AmberSecondary)
                        Text("绿线：固化曲线 (S≈14.5天)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("目标保留 ${(profile.desiredRetention * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = WrongCoral)
                    }
                }
            }
        }

        // 7-Day Due Forecast Bar Chart + 12-Week Activity Heatmap
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("未来 7 天复习负荷预测", style = MaterialTheme.typography.titleMedium)
                    val maxBar = (forecastCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                    val barColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    ) {
                        val cols = forecastCounts.size.coerceAtLeast(1)
                        val slotW = size.width / cols
                        val barW = slotW * 0.48f
                        forecastCounts.forEachIndexed { idx, (_, count) ->
                            val x = idx * slotW + (slotW - barW) / 2f
                            val ratio = (count.toFloat() / maxBar).coerceIn(0f, 1f)
                            val bh = (size.height - 8f) * ratio
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 4f),
                                size = Size(barW, size.height - 8f),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            if (bh > 2f) {
                                drawRoundRect(
                                    color = if (idx == 0) AmberSecondary else barColor,
                                    topLeft = Offset(x, size.height - 4f - bh),
                                    size = Size(barW, bh),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        forecastCounts.forEach { (dayOffset, cnt) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$cnt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(if (dayOffset == 0) "今天" else "+${dayOffset}d", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    Text("近 12 周学习热力图", style = MaterialTheme.typography.titleMedium)

                    val todayDay = remember { UserProgressDb.localEpochDay() }
                    val statsByDay = remember(heatmapStats) { heatmapStats.associateBy { it.dayEpoch } }
                    val emptyCell = MaterialTheme.colorScheme.surfaceVariant
                    val activeBase = MaterialTheme.colorScheme.primary

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                    ) {
                        val cols = 12
                        val rows = 7
                        val gap = 6f
                        val cellSize = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * (rows - 1)) / rows)
                        val startDay = todayDay - (cols * rows - 1)
                        for (c in 0 until cols) {
                            for (r in 0 until rows) {
                                val day = startDay + c * rows + r
                                val stat = statsByDay[day]
                                val count = (stat?.newCount ?: 0) + (stat?.reviewCount ?: 0)
                                val cellColor = when {
                                    count == 0 -> emptyCell
                                    count < 10 -> activeBase.copy(alpha = 0.35f)
                                    count < 25 -> activeBase.copy(alpha = 0.65f)
                                    else -> activeBase
                                }
                                drawRoundRect(
                                    color = cellColor,
                                    topLeft = Offset(c * (cellSize + gap), r * (cellSize + gap)),
                                    size = Size(cellSize, cellSize),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3-Book Overview
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("三库协同掌握总览（四级 / 六级 / 考研）", style = MaterialTheme.typography.titleMedium)
                    bookSummaries.forEach { bs ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(bs.book.labelZh, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "已学 ${bs.learnedWords} · 固化 ${bs.masteredWords} / ${bs.totalWords}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { bs.learnedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Achievements Grid
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.MilitaryTech, contentDescription = null, tint = AmberSecondary)
                            Text("成就勋章馆", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${achievements.count { it.unlocked }}/${achievements.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberSecondary
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2
                    ) {
                        achievements.forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (badge.unlocked) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (badge.unlocked) AmberSecondary.copy(alpha = 0.5f) else Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth(0.48f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = badge.titleZh,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = if (badge.unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (badge.unlocked) CorrectGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = badge.descriptionZh,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = badge.progressText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (badge.unlocked) AmberSecondary else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Preferences & Scientific Settings
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("学习偏好与离线语音设置", style = MaterialTheme.typography.titleMedium)
                    }

                    // Assessment Mode
                    Text("考核模式", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudyMode.entries.forEach { m ->
                            FilterChip(
                                selected = profile.studyMode == m,
                                onClick = { onSetStudyMode(m) },
                                label = { Text(m.labelZh) }
                            )
                        }
                    }
                    Text(profile.studyMode.subtitleZh, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    // Daily New Goal
                    Text("每日新词目标：${profile.dailyNewGoal} 词", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = profile.dailyNewGoal.toFloat(),
                        onValueChange = { onUpdateGoals(it.roundToInt(), profile.dailyReviewCap, profile.desiredRetention) },
                        valueRange = 5f..60f,
                        steps = 10
                    )

                    // Desired Retention
                    Text("FSRS 目标记忆保留率：${(profile.desiredRetention * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.85, 0.90, 0.93).forEach { r ->
                            FilterChip(
                                selected = kotlin.math.abs(profile.desiredRetention - r) < 0.01,
                                onClick = { onUpdateGoals(profile.dailyNewGoal, profile.dailyReviewCap, r) },
                                label = { Text("${(r * 100).roundToInt()}%") }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // Offline TTS settings
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = CobaltTertiary, modifier = Modifier.size(18.dp))
                        Text("离线发音：$ttsStatus", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !profile.accentUk,
                            onClick = { onUpdateAudio(false, profile.speechRate, profile.autoSpeak) },
                            label = { Text("美式发音 US") }
                        )
                        FilterChip(
                            selected = profile.accentUk,
                            onClick = { onUpdateAudio(true, profile.speechRate, profile.autoSpeak) },
                            label = { Text("英式发音 UK") }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("出词自动离线朗读", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = profile.autoSpeak,
                            onCheckedChange = { onUpdateAudio(profile.accentUk, profile.speechRate, it) }
                        )
                    }

                    // Theme mode
                    Text("界面主题", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { tm ->
                            FilterChip(
                                selected = profile.themeMode == tm,
                                onClick = { onSetThemeMode(tm) },
                                label = { Text(tm.labelZh) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showLicenseDialog = true }) {
                            Text("开源词库许可 (ECDICT MIT)")
                        }
                        TextButton(onClick = { showResetConfirm = true }) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = WrongCoral, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("重置进度", color = WrongCoral)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("开源词库致谢 · ECDICT") },
            text = {
                Text(
                    text = "本应用 100% 离线运行，不请求网络权限。内置四级/六级/考研词库、词根图谱与同义辨析基于开源项目 skywind3000/ECDICT（MIT License）构建：\n\n$licenseText",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("确认重置全部学习记录？") },
            text = { Text("将清除本地 FSRS 记忆卡片、复习日志、连续打卡与成就进度，离线词库本身不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress()
                    }
                ) { Text("确认重置", color = WrongCoral) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("取消") }
            }
        )
    }
}
