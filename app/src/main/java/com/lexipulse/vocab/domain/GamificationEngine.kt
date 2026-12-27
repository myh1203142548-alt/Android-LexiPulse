package com.lexipulse.vocab.domain

import kotlin.math.roundToInt

/**
 * Computes scholar ranks, XP combo multipliers, streak freeze-shield updates,
 * daily quests, and achievement badges.
 */
object GamificationEngine {

    private val RANKS = listOf(
        ScholarRank(1, "词林初探", 0, 150),
        ScholarRank(2, "墨香学徒", 150, 450),
        ScholarRank(3, "词根解码师", 450, 1000),
        ScholarRank(4, "考场破壁者", 1000, 2000),
        ScholarRank(5, "长效记忆师", 2000, 4000),
        ScholarRank(6, "博闻翰林", 4000, 8000),
        ScholarRank(7, "词汇大宗师", 8000, null)
    )

    fun getScholarRank(xp: Int): ScholarRank {
        return RANKS.lastOrNull { xp >= it.minXp } ?: RANKS.first()
    }

    fun rankProgressFraction(xp: Int): Float {
        val rank = getScholarRank(xp)
        val next = rank.nextLevelXp ?: return 1f
        val span = (next - rank.minXp).coerceAtLeast(1)
        return ((xp - rank.minXp).toFloat() / span).coerceIn(0f, 1f)
    }

    fun comboMultiplier(combo: Int): Double = when {
        combo >= 15 -> 2.0
        combo >= 8 -> 1.5
        combo >= 4 -> 1.2
        else -> 1.0
    }

    fun calculateReviewXp(
        isCorrect: Boolean,
        combo: Int,
        difficultyTier: Int,
        quizType: QuizType
    ): Int {
        if (!isCorrect) return 2 // Participation resilience XP
        val base = when (quizType) {
            QuizType.LEARN_INTRO -> 6
            QuizType.RECOGNIZE_EN_TO_ZH -> 10
            QuizType.RECALL_ZH_TO_EN, QuizType.AUDIO_TO_WORD -> 13
            QuizType.DISCRIMINATE_NUANCE -> 16
            QuizType.ACTIVE_SPELLING -> 20
        }
        val tierBonus = (difficultyTier - 1).coerceAtLeast(0) * 2
        return ((base + tierBonus) * comboMultiplier(combo)).roundToInt()
    }

    data class StreakUpdateResult(
        val streakDays: Int,
        val longestStreak: Int,
        val lastCheckInDay: Long,
        val freezeShields: Int,
        val usedFreezeShield: Boolean,
        val earnedNewShield: Boolean
    )

    fun updateStreakOnActivity(
        currentProfile: UserProfile,
        todayEpochDay: Long
    ): StreakUpdateResult {
        val lastDay = currentProfile.lastCheckInDay
        if (lastDay == todayEpochDay) {
            return StreakUpdateResult(
                streakDays = currentProfile.streakDays.coerceAtLeast(1),
                longestStreak = maxOf(currentProfile.longestStreak, currentProfile.streakDays.coerceAtLeast(1)),
                lastCheckInDay = todayEpochDay,
                freezeShields = currentProfile.freezeShields,
                usedFreezeShield = false,
                earnedNewShield = false
            )
        }

        val gap = if (lastDay <= 0L) Long.MAX_VALUE else (todayEpochDay - lastDay)
        var shields = currentProfile.freezeShields
        var usedShield = false
        val newStreak = when {
            gap == 1L -> currentProfile.streakDays + 1
            gap == 2L && shields > 0 -> {
                shields -= 1
                usedShield = true
                currentProfile.streakDays + 1
            }
            else -> 1
        }
        var earnedShield = false
        if (newStreak > 1 && newStreak % 7 == 0 && shields < 3) {
            shields += 1
            earnedShield = true
        }
        return StreakUpdateResult(
            streakDays = newStreak,
            longestStreak = maxOf(currentProfile.longestStreak, newStreak),
            lastCheckInDay = todayEpochDay,
            freezeShields = shields,
            usedFreezeShield = usedShield,
            earnedNewShield = earnedShield
        )
    }

    fun buildDailyQuests(
        todayStats: DailyStats,
        rootAnsweredCount: Int,
        claimedIds: Set<String>
    ): List<DailyQuest> {
        val todayReviewed = todayStats.newCount + todayStats.reviewCount
        val accPct = (todayStats.accuracy * 100f).roundToInt()
        val highAccProgress = if (todayStats.totalCount >= 10 && accPct >= 85) 1 else 0
        return listOf(
            DailyQuest(
                id = "quest_daily_20",
                titleZh = "今日巩固 20 个词汇",
                progress = todayReviewed.coerceAtMost(20),
                target = 20,
                rewardXp = 50,
                claimed = "quest_daily_20" in claimedIds
            ),
            DailyQuest(
                id = "quest_accuracy_85",
                titleZh = "今日测试 ≥10 词且正确率 ≥85%",
                progress = highAccProgress,
                target = 1,
                rewardXp = 60,
                claimed = "quest_accuracy_85" in claimedIds
            ),
            DailyQuest(
                id = "quest_xp_150",
                titleZh = "单日累计获取 150 学术经验",
                progress = todayStats.xpEarned.coerceAtMost(150),
                target = 150,
                rewardXp = 45,
                claimed = "quest_xp_150" in claimedIds
            )
        )
    }

    data class AchievementContext(
        val totalLearned: Int,
        val totalMastered: Int,
        val streakDays: Int,
        val longestStreak: Int,
        val cet4Mastered: Int,
        val cet4Total: Int,
        val cet6Mastered: Int,
        val kyMastered: Int,
        val spellingCorrectCount: Int,
        val nuanceCorrectCount: Int,
        val bestGameScore: Int,
        val unlockedIds: Set<String>
    )

    fun evaluateAchievements(ctx: AchievementContext): List<AchievementBadge> {
        fun badge(
            id: String,
            title: String,
            desc: String,
            icon: String,
            current: Int,
            target: Int
        ): AchievementBadge {
            val done = (id in ctx.unlockedIds) || (current >= target)
            val clamped = current.coerceAtMost(target)
            return AchievementBadge(
                id = id,
                titleZh = title,
                descriptionZh = desc,
                iconKey = icon,
                unlocked = done,
                progressText = "$clamped/$target",
                progressFraction = if (target <= 0) 1f else clamped.toFloat() / target
            )
        }

        val maxStreak = maxOf(ctx.streakDays, ctx.longestStreak)
        return listOf(
            badge("first_seed", "破冰启程", "完成首个单词学习与巩固", "sprout", ctx.totalLearned, 1),
            badge("learned_50", "积跬步", "累计学习 50 个考纲单词", "menu_book", ctx.totalLearned, 50),
            badge("learned_300", "词海巡航", "累计学习 300 个考纲单词", "explore", ctx.totalLearned, 300),
            badge("learned_1000", "千词斩将", "累计学习 1000 个考纲单词", "military_tech", ctx.totalLearned, 1000),
            badge("mastered_30", "记忆结晶", "使 30 个单词进入长效固化（S≥14天）", "diamond", ctx.totalMastered, 30),
            badge("mastered_200", "过目不忘", "使 200 个单词进入长效固化（S≥14天）", "psychology", ctx.totalMastered, 200),
            badge("streak_3", "三日成习", "连续学习打卡达到 3 天", "local_fire_department", maxStreak, 3),
            badge("streak_7", "七日星火", "连续学习打卡 7 天，获赠冻结合约盾", "shield", maxStreak, 7),
            badge("streak_30", "月度自律者", "连续学习打卡 30 天", "workspace_premium", maxStreak, 30),
            badge("spelling_25", "拼写匠人", "主动拼写产出正确 25 次", "keyboard", ctx.spellingCorrectCount, 25),
            badge("nuance_30", "火眼金睛", "近义与易混词辨析正确 30 次", "compare_arrows", ctx.nuanceCorrectCount, 30),
            badge("blitz_150", "极速闪电", "在 60 秒词脉闪电战中突破 150 分", "bolt", ctx.bestGameScore, 150)
        )
    }
}
