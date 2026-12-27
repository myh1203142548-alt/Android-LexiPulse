package com.lexipulse.vocab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lexipulse.vocab.domain.DailyQuest
import com.lexipulse.vocab.domain.ExamBook
import com.lexipulse.vocab.domain.GameScoreRecord
import com.lexipulse.vocab.ui.components.SmallPillBadge
import com.lexipulse.vocab.ui.theme.AmberSecondary
import com.lexipulse.vocab.ui.theme.CobaltTertiary
import com.lexipulse.vocab.ui.theme.CorrectGreen
import com.lexipulse.vocab.ui.viewmodel.ActiveRoute
import kotlin.math.roundToInt

@Composable
fun ArenaScreen(
    activeBook: ExamBook,
    dailyQuests: List<DailyQuest>,
    recentScores: List<GameScoreRecord>,
    onClaimQuest: (String) -> Unit,
    onLaunchGame: (ActiveRoute) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "趣味挑战竞技场",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "围绕 ${activeBook.shortLabel} 考纲打造的离线快节奏训练，在游戏中巩固提取反射",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Daily Quests Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "每日学术悬赏任务",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    dailyQuests.forEach { q ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(q.titleZh, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${q.progress}/${q.target}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LinearProgressIndicator(
                                    progress = { q.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = if (q.isCompleted) CorrectGreen else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }

                            when {
                                q.claimed -> {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "已领取",
                                        tint = CorrectGreen,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                q.isCompleted -> {
                                    Button(
                                        onClick = { onClaimQuest(q.id) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberSecondary)
                                    ) {
                                        Text("+${q.rewardXp} XP", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                else -> {
                                    SmallPillBadge(
                                        text = "+${q.rewardXp} XP",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3 Mini-Games
        item {
            GameModeCard(
                title = "词脉闪电战 · 60s 极速",
                subtitle = "倒计时内高速辨析词义，每连续答对 5 题奖励 +2 秒与倍增积分！",
                tag = "提取速度训练",
                icon = Icons.Rounded.Bolt,
                accent = AmberSecondary,
                onClick = { onLaunchGame(ActiveRoute.WORD_BLITZ) }
            )
        }
        item {
            GameModeCard(
                title = "易混词擂台 · 10 轮对决",
                subtitle = "精选同义词群与高干扰近形词同台对决，每题附带细微语义对比卡。",
                tag = "精准辨析训练",
                icon = Icons.Rounded.CompareArrows,
                accent = CobaltTertiary,
                onClick = { onLaunchGame(ActiveRoute.CONFUSABLE_DUEL) }
            )
        }
        item {
            GameModeCard(
                title = "词根工坊 · 构词拼装挑战",
                subtitle = "根据词根源义与目标中文释义，从同源家族中锁定正确派生词。",
                tag = "构词推导训练",
                icon = Icons.Rounded.AccountTree,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { onLaunchGame(ActiveRoute.ROOT_FORGE) }
            )
        }

        if (recentScores.isNotEmpty()) {
            item {
                Text(
                    text = "最近战绩记录",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(recentScores.take(6)) { rec ->
                val gameName = when (rec.gameType) {
                    "BLITZ" -> "词脉闪电战"
                    "DUEL" -> "易混词擂台"
                    "ROOT_FORGE" -> "词根工坊"
                    else -> rec.gameType
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(gameName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "最高连击 x${rec.bestCombo} · 准确率 ${(rec.accuracy * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${rec.score} 分",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun GameModeCard(
    title: String,
    subtitle: String,
    tag: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallPillBadge(
                    text = tag,
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent
                )
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.PlayArrow, contentDescription = "开始", tint = accent)
        }
    }
}
