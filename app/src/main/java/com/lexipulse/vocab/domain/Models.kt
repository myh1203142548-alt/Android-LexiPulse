package com.lexipulse.vocab.domain

enum class ExamBook(
    val code: String,
    val labelZh: String,
    val shortLabel: String,
    val descriptionZh: String
) {
    CET4("CET4", "CET-4 大学英语四级", "CET-4", "夯实核心基础词群与高频搭配"),
    CET6("CET6", "CET-6 大学英语六级", "CET-6", "拓展学术抽象词汇与近义辨析"),
    KY("KY", "考研英语（一/二）", "考研", "深度攻克熟词僻义、长难词根与高阶辨析");

    companion object {
        fun fromCode(code: String?): ExamBook =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CET4
    }
}

enum class PresentationStrategy(
    val code: String,
    val labelZh: String,
    val subtitleZh: String
) {
    SCIENTIFIC_CLUSTER(
        "SCIENTIFIC_CLUSTER",
        "科学逻辑编排",
        "低保留率抢救 + 同根聚类串联 + 易混错峰"
    ),
    HIGH_FREQ_SPRINT(
        "HIGH_FREQ_SPRINT",
        "考频冲刺排序",
        "按历年真题与双语料库词频由高到低推进"
    ),
    ROOT_FAMILY_WORKSHOP(
        "ROOT_FAMILY_WORKSHOP",
        "词根家族工坊",
        "优先打包同一拉丁/希腊词根家族集中突破"
    );

    companion object {
        fun fromCode(code: String?): PresentationStrategy =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SCIENTIFIC_CLUSTER
    }
}

enum class StudyMode(
    val code: String,
    val labelZh: String,
    val subtitleZh: String
) {
    SMART_LADDER("SMART_LADDER", "阶梯科学评测", "按掌握度自动递进：识词→听音→辨析→拼写"),
    FLASHCARD_FLIP("FLASHCARD_FLIP", "经典记忆翻卡", "先回想再翻卡自评，极速过词");

    companion object {
        fun fromCode(code: String?): StudyMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SMART_LADDER
    }
}

enum class ThemeMode(val code: String, val labelZh: String) {
    SYSTEM("SYSTEM", "跟随系统"),
    LIGHT("LIGHT", "素雅纸墨"),
    DARK("DARK", "深林护眼");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM
    }
}

data class InflectionItem(
    val labelZh: String,
    val form: String
)

fun parseExchange(exchange: String): List<InflectionItem> {
    if (exchange.isBlank()) return emptyList()
    val labels = mapOf(
        "p" to "过去式",
        "d" to "过去分词",
        "i" to "现在分词",
        "3" to "三单",
        "r" to "比较级",
        "t" to "最高级",
        "s" to "复数",
        "0" to "词元",
    )
    val result = mutableListOf<InflectionItem>()
    for (seg in exchange.split('/')) {
        val idx = seg.indexOf(':')
        if (idx <= 0 || idx >= seg.length - 1) continue
        val key = seg.substring(0, idx).trim()
        val form = seg.substring(idx + 1).trim()
        val label = labels[key] ?: continue
        if (form.isNotBlank()) {
            result += InflectionItem(labelZh = label, form = form)
        }
    }
    return result.distinctBy { it.labelZh to it.form }
}

data class WordEntry(
    val id: Long,
    val word: String,
    val wordLower: String,
    val phonetic: String,
    val translation: String,
    val translationShort: String,
    val definition: String,
    val posPrimary: String,
    val collins: Int,
    val oxford: Int,
    val bnc: Int,
    val frq: Int,
    val exchange: String,
    val isCet4: Boolean,
    val isCet6: Boolean,
    val isKy: Boolean,
    val freqScore: Double,
    val difficultyTier: Int,
    val primaryRootId: Long?,
    val synonymGroupId: Long?,
    val orderCet4: Int?,
    val orderCet6: Int?,
    val orderKy: Int?,
    val chapterCet4: Int?,
    val chapterCet6: Int?,
    val chapterKy: Int?
) {
    val examTags: List<String>
        get() = buildList {
            if (isCet4) add("四级")
            if (isCet6) add("六级")
            if (isKy) add("考研")
        }

    val tierLabelZh: String
        get() = when (difficultyTier) {
            1 -> "T1 核心高频"
            2 -> "T2 骨干进阶"
            3 -> "T3 深度拓展"
            else -> "T4 高阶冲刺"
        }

    val inflections: List<InflectionItem>
        get() = parseExchange(exchange)

    fun maskedDefinition(fallback: String = "Select the exact word matching this definition."): String {
        if (definition.isBlank()) return fallback
        val escaped = Regex.escape(word)
        val regex = Regex("\\b$escaped\\w*\\b", RegexOption.IGNORE_CASE)
        val masked = definition.replace(regex, "_____")
        return masked.lines().firstOrNull { it.isNotBlank() }?.take(140) ?: fallback
    }
}

data class WordRoot(
    val id: Long,
    val rootKey: String,
    val rootText: String,
    val rootClass: String,
    val origin: String,
    val meaningEn: String,
    val meaningZh: String,
    val wordCount: Int
) {
    val classLabelZh: String
        get() = when (rootClass) {
            "prefix" -> "前缀"
            "suffix" -> "后缀"
            else -> "词根"
        }
}

data class SynonymMember(
    val groupId: Long,
    val wordId: Long,
    val wordText: String,
    val nuanceZh: String
)

data class SynonymGroup(
    val id: Long,
    val title: String,
    val summaryZh: String,
    val memberCount: Int,
    val members: List<SynonymMember> = emptyList()
)

data class BookChapter(
    val book: ExamBook,
    val chapterIndex: Int,
    val titleZh: String,
    val subtitleZh: String,
    val tier: Int,
    val dominantRoot: String,
    val wordCount: Int,
    val learnedCount: Int = 0,
    val masteredCount: Int = 0
) {
    val completionFraction: Float
        get() = if (wordCount <= 0) 0f else (learnedCount.toFloat() / wordCount).coerceIn(0f, 1f)

    val masteryStars: Int
        get() = when {
            wordCount <= 0 -> 0
            masteredCount >= (wordCount * 0.85f).toInt() -> 3
            learnedCount >= wordCount -> 2
            learnedCount >= (wordCount * 0.4f).toInt() -> 1
            else -> 0
        }
}

data class ConfusableCandidate(
    val word: WordEntry,
    val score: Double,
    val reason: String
) {
    val reasonLabelZh: String
        get() = when (reason) {
            "synonym" -> "近义辨析"
            "same_root" -> "同根易混"
            "orthographic" -> "形近词"
            else -> "同词性高频"
        }
}

enum class FsrsState(val code: Int, val labelZh: String) {
    NEW(0, "新词"),
    LEARNING(1, "初学"),
    REVIEW(2, "复习"),
    RELEARNING(3, "重学");

    companion object {
        fun fromCode(code: Int): FsrsState =
            entries.firstOrNull { it.code == code } ?: NEW
    }
}

enum class FsrsRating(val grade: Int, val labelZh: String) {
    AGAIN(1, "忘记"),
    HARD(2, "困难"),
    GOOD(3, "良好"),
    EASY(4, "轻松");

    companion object {
        fun fromGrade(grade: Int): FsrsRating =
            entries.firstOrNull { it.grade == grade } ?: GOOD
    }
}

data class UserWordProgress(
    val wordId: Long,
    val state: FsrsState,
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val lastReviewEpochMs: Long,
    val dueEpochMs: Long,
    val isBookmarked: Boolean,
    val isLeech: Boolean,
    val totalCorrect: Int,
    val totalAttempts: Int
) {
    val accuracy: Float
        get() = if (totalAttempts <= 0) 0f else totalCorrect.toFloat() / totalAttempts
}

data class StudyQueueItem(
    val word: WordEntry,
    val progress: UserWordProgress?,
    val reasonBadge: String,
    val isNewIntro: Boolean,
    val rootClusterLabel: String? = null,
    val synonymAnchorWord: String? = null,
    val retrievability: Double = 1.0
)

enum class QuizType(val code: String, val labelZh: String, val levelTag: String) {
    LEARN_INTRO("LEARN_INTRO", "结构解码初识", "L0 解码"),
    RECOGNIZE_EN_TO_ZH("RECOGNIZE_EN_TO_ZH", "词形辨义 · 看英选义", "L1 识别"),
    RECALL_ZH_TO_EN("RECALL_ZH_TO_EN", "语义提取 · 看义选词", "L2 提取"),
    AUDIO_TO_WORD("AUDIO_TO_WORD", "听音辨词 · 语音解码", "L2 听辨"),
    DISCRIMINATE_NUANCE("DISCRIMINATE_NUANCE", "语境/近义精准辨析", "L3 辨析"),
    ACTIVE_SPELLING("ACTIVE_SPELLING", "主动拼写输出", "L4 产出")
}

data class QuizOption(
    val wordId: Long,
    val primaryText: String,
    val secondaryText: String,
    val tagText: String = ""
)

enum class CharDiffState { CORRECT, WRONG, MISSING }

data class CharFeedback(
    val char: Char,
    val state: CharDiffState
)

data class QuizQuestion(
    val word: WordEntry,
    val quizType: QuizType,
    val prompt: String,
    val subtitle: String,
    val hintText: String,
    val options: List<QuizOption> = emptyList(),
    val correctIndex: Int = 0,
    val spellingTarget: String = "",
    val letterTiles: List<Char> = emptyList(),
    val explanationSummary: String = ""
)

data class WordRichContext(
    val word: WordEntry,
    val progress: UserWordProgress?,
    val roots: List<WordRoot>,
    val rootSiblings: List<WordEntry>,
    val synonymGroup: SynonymGroup?,
    val confusables: List<ConfusableCandidate>
)

data class DailyStats(
    val dayEpoch: Long,
    val newCount: Int,
    val reviewCount: Int,
    val correctCount: Int,
    val totalCount: Int,
    val xpEarned: Int,
    val studySeconds: Int
) {
    val accuracy: Float
        get() = if (totalCount <= 0) 0f else correctCount.toFloat() / totalCount
}

data class UserProfile(
    val activeBook: ExamBook = ExamBook.CET4,
    val strategy: PresentationStrategy = PresentationStrategy.SCIENTIFIC_CLUSTER,
    val studyMode: StudyMode = StudyMode.SMART_LADDER,
    val dailyNewGoal: Int = 20,
    val dailyReviewCap: Int = 80,
    val desiredRetention: Double = 0.90,
    val accentUk: Boolean = false,
    val speechRate: Float = 1.0f,
    val autoSpeak: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val xp: Int = 0,
    val streakDays: Int = 0,
    val longestStreak: Int = 0,
    val lastCheckInDay: Long = 0L,
    val freezeShields: Int = 1
)

data class ScholarRank(
    val level: Int,
    val titleZh: String,
    val minXp: Int,
    val nextLevelXp: Int?
) {
    val progressToNext: Float
        get() {
            val next = nextLevelXp ?: return 1f
            val span = (next - minXp).coerceAtLeast(1)
            return ((0).toFloat() / span) // computed with current xp via helper
        }
}

data class AchievementBadge(
    val id: String,
    val titleZh: String,
    val descriptionZh: String,
    val iconKey: String,
    val unlocked: Boolean,
    val progressText: String,
    val progressFraction: Float
)

data class DailyQuest(
    val id: String,
    val titleZh: String,
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
    val claimed: Boolean
) {
    val isCompleted: Boolean get() = progress >= target
    val progressFraction: Float get() = if (target <= 0) 0f else (progress.toFloat() / target).coerceIn(0f, 1f)
}

data class BookProgressSummary(
    val book: ExamBook,
    val totalWords: Int,
    val learnedWords: Int,
    val masteredWords: Int,
    val dueWords: Int,
    val leechWords: Int
) {
    val learnedFraction: Float get() = if (totalWords <= 0) 0f else learnedWords.toFloat() / totalWords
    val masteredFraction: Float get() = if (totalWords <= 0) 0f else masteredWords.toFloat() / totalWords
}

data class TodayOverview(
    val todayStats: DailyStats,
    val dueCount: Int,
    val leechCount: Int,
    val wrongRecentCount: Int,
    val bookmarkedCount: Int,
    val averageRetrievability: Double,
    val activeBookSummary: BookProgressSummary
)

data class GameScoreRecord(
    val gameType: String,
    val score: Int,
    val bestCombo: Int,
    val accuracy: Float,
    val timestampMs: Long
)

data class SessionSummary(
    val totalAnswered: Int,
    val correctCount: Int,
    val newLearnedCount: Int,
    val reviewCompletedCount: Int,
    val maxCombo: Int,
    val xpEarned: Int,
    val durationSeconds: Int,
    val weakWordIds: List<Long>,
    val newlyUnlockedBadges: List<AchievementBadge>
) {
    val accuracy: Float
        get() = if (totalAnswered <= 0) 1f else correctCount.toFloat() / totalAnswered
}
