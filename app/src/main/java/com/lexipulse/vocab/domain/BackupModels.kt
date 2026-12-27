package com.lexipulse.vocab.domain

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.security.MessageDigest

data class ReviewLogEntry(
    val id: Long,
    val wordId: Long,
    val rating: FsrsRating,
    val quizType: QuizType,
    val isCorrect: Boolean,
    val responseTimeMs: Long,
    val stabilityAfter: Double,
    val timestampMs: Long
)

data class ReviewHistoryDisplayItem(
    val log: ReviewLogEntry,
    val wordText: String,
    val translationShort: String
)

data class AchievementUnlockRecord(
    val badgeId: String,
    val unlockedAtMs: Long
)

data class ClaimedQuestRecord(
    val dayEpoch: Long,
    val questId: String
)

enum class RestoreMode(
    val labelZh: String,
    val subtitleZh: String
) {
    MERGE("智能合并恢复", "保留双方较新记忆状态，并集去重历史记录、每日统计与成就"),
    REPLACE("完整覆盖恢复", "使用备份文件完全替换当前设备上的所有学习记录与偏好")
}

data class BackupProfileDto(
    val activeBook: String,
    val strategy: String,
    val studyMode: String,
    val dailyNewGoal: Int,
    val dailyReviewCap: Int,
    val desiredRetention: Double,
    val accentUk: Boolean,
    val speechRate: Double,
    val autoSpeak: Boolean,
    val themeMode: String,
    val xp: Int,
    val streakDays: Int,
    val longestStreak: Int,
    val lastCheckInDay: Long,
    val freezeShields: Int
) {
    fun toUserProfile(): UserProfile = UserProfile(
        activeBook = ExamBook.fromCode(activeBook),
        strategy = PresentationStrategy.fromCode(strategy),
        studyMode = StudyMode.fromCode(studyMode),
        dailyNewGoal = dailyNewGoal.coerceIn(5, 100),
        dailyReviewCap = dailyReviewCap.coerceIn(20, 300),
        desiredRetention = desiredRetention.coerceIn(0.80, 0.95),
        accentUk = accentUk,
        speechRate = speechRate.toFloat().coerceIn(0.6f, 1.5f),
        autoSpeak = autoSpeak,
        themeMode = ThemeMode.fromCode(themeMode),
        xp = xp.coerceAtLeast(0),
        streakDays = streakDays.coerceAtLeast(0),
        longestStreak = longestStreak.coerceAtLeast(0),
        lastCheckInDay = lastCheckInDay.coerceAtLeast(0L),
        freezeShields = freezeShields.coerceIn(0, 3)
    )

    companion object {
        fun fromUserProfile(p: UserProfile): BackupProfileDto = BackupProfileDto(
            activeBook = p.activeBook.code,
            strategy = p.strategy.code,
            studyMode = p.studyMode.code,
            dailyNewGoal = p.dailyNewGoal,
            dailyReviewCap = p.dailyReviewCap,
            desiredRetention = p.desiredRetention,
            accentUk = p.accentUk,
            speechRate = p.speechRate.toDouble(),
            autoSpeak = p.autoSpeak,
            themeMode = p.themeMode.code,
            xp = p.xp,
            streakDays = p.streakDays,
            longestStreak = p.longestStreak,
            lastCheckInDay = p.lastCheckInDay,
            freezeShields = p.freezeShields
        )
    }
}

data class BackupWordProgressDto(
    val wordId: Long,
    val wordLower: String,
    val state: Int,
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
)

data class BackupReviewLogDto(
    val wordId: Long,
    val wordLower: String,
    val rating: Int,
    val quizType: String,
    val isCorrect: Boolean,
    val responseTimeMs: Long,
    val stabilityAfter: Double,
    val timestampMs: Long
)

data class BackupDailyStatsDto(
    val dayEpoch: Long,
    val newCount: Int,
    val reviewCount: Int,
    val correctCount: Int,
    val totalCount: Int,
    val xpEarned: Int,
    val studySeconds: Int
)

data class BackupAchievementDto(
    val badgeId: String,
    val unlockedAtMs: Long
)

data class BackupClaimedQuestDto(
    val dayEpoch: Long,
    val questId: String
)

data class BackupGameScoreDto(
    val gameType: String,
    val score: Int,
    val bestCombo: Int,
    val accuracy: Double,
    val timestampMs: Long
)

data class BackupSummaryMeta(
    val wordCount: Int,
    val reviewLogCount: Int,
    val studyDayCount: Int,
    val achievementCount: Int,
    val xp: Int,
    val streakDays: Int,
    val longestStreak: Int
)

data class LearningBackupPayload(
    val profile: BackupProfileDto,
    val wordProgress: List<BackupWordProgressDto>,
    val reviewLogs: List<BackupReviewLogDto>,
    val dailyStats: List<BackupDailyStatsDto>,
    val achievements: List<BackupAchievementDto>,
    val claimedQuests: List<BackupClaimedQuestDto>,
    val gameScores: List<BackupGameScoreDto>
)

data class LearningBackupEnvelope(
    val appId: String,
    val formatVersion: Int,
    val appVersionName: String,
    val exportedAtMs: Long,
    val deviceLabel: String,
    val checksumSha256: String,
    val summary: BackupSummaryMeta,
    val payload: LearningBackupPayload
)

data class BackupStatusInfo(
    val lastBackupMs: Long = 0L,
    val lastBackupLocation: String = "",
    val autoBackupEnabled: Boolean = true,
    val autoBackupSupported: Boolean = true,
    val totalWordsTracked: Int = 0,
    val totalReviewLogs: Int = 0,
    val totalStudyDays: Int = 0
)

data class RestoreResult(
    val restoredWords: Int,
    val restoredLogs: Int,
    val restoredDays: Int,
    val restoredBadges: Int,
    val mode: RestoreMode
)

data class LocalProgressSnapshot(
    val profile: UserProfile,
    val wordProgress: List<UserWordProgress>,
    val reviewLogs: List<ReviewLogEntry>,
    val dailyStats: List<DailyStats>,
    val achievements: List<AchievementUnlockRecord>,
    val claimedQuests: List<ClaimedQuestRecord>,
    val gameScores: List<GameScoreRecord>
)

object BackupCodec {
    const val APP_ID = "com.lexipulse.vocab"
    const val CURRENT_FORMAT_VERSION = 1

    private val canonicalGson: Gson = GsonBuilder()
        .disableHtmlEscaping()
        .create()

    private val prettyGson: Gson = GsonBuilder()
        .disableHtmlEscaping()
        .setPrettyPrinting()
        .create()

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computePayloadChecksum(payload: LearningBackupPayload): String {
        return sha256Hex(canonicalGson.toJson(payload))
    }

    fun encode(
        payload: LearningBackupPayload,
        exportedAtMs: Long,
        deviceLabel: String,
        appVersionName: String
    ): String {
        val summary = BackupSummaryMeta(
            wordCount = payload.wordProgress.size,
            reviewLogCount = payload.reviewLogs.size,
            studyDayCount = payload.dailyStats.size,
            achievementCount = payload.achievements.size,
            xp = payload.profile.xp,
            streakDays = payload.profile.streakDays,
            longestStreak = payload.profile.longestStreak
        )
        val envelope = LearningBackupEnvelope(
            appId = APP_ID,
            formatVersion = CURRENT_FORMAT_VERSION,
            appVersionName = appVersionName,
            exportedAtMs = exportedAtMs,
            deviceLabel = deviceLabel,
            checksumSha256 = computePayloadChecksum(payload),
            summary = summary,
            payload = payload
        )
        return prettyGson.toJson(envelope)
    }

    fun decodeAndVerify(jsonText: String): Result<LearningBackupEnvelope> {
        if (jsonText.isBlank()) {
            return Result.failure(IllegalArgumentException("备份文件内容为空"))
        }
        return runCatching {
            val env = canonicalGson.fromJson(jsonText, LearningBackupEnvelope::class.java)
                ?: throw IllegalArgumentException("无法解析备份文件 JSON 结构")
            if (env.appId != APP_ID) {
                throw IllegalArgumentException("不是词脉背单词（LexiPulse）的有效备份文件")
            }
            if (env.formatVersion !in 1..CURRENT_FORMAT_VERSION) {
                throw IllegalArgumentException("备份文件版本 (${env.formatVersion}) 不受当前版本支持，请升级应用")
            }
            @Suppress("USELESS_ELVIS")
            val payload = env.payload ?: throw IllegalArgumentException("备份文件缺少学习记录数据")
            @Suppress("USELESS_ELVIS")
            val profile = payload.profile ?: throw IllegalArgumentException("备份文件缺少档案信息")
            @Suppress("USELESS_ELVIS")
            val safePayload = payload.copy(
                profile = profile,
                wordProgress = payload.wordProgress ?: emptyList(),
                reviewLogs = payload.reviewLogs ?: emptyList(),
                dailyStats = payload.dailyStats ?: emptyList(),
                achievements = payload.achievements ?: emptyList(),
                claimedQuests = payload.claimedQuests ?: emptyList(),
                gameScores = payload.gameScores ?: emptyList()
            )
            val expectedChecksum = computePayloadChecksum(safePayload)
            if (env.checksumSha256.isBlank() || !env.checksumSha256.equals(expectedChecksum, ignoreCase = true)) {
                throw IllegalArgumentException("备份文件校验失败（SHA-256 不匹配），文件可能已损坏或被修改")
            }
            env.copy(payload = safePayload)
        }
    }
}

object BackupMerger {

    fun remapToLocalSnapshot(
        incoming: LearningBackupPayload,
        wordLowerToId: Map<String, Long>,
        validWordIds: Set<Long>
    ): LocalProgressSnapshot {
        fun resolveWordId(wordLower: String, fallbackId: Long): Long? {
            if (wordLower.isNotBlank()) {
                val mapped = wordLowerToId[wordLower.trim().lowercase()]
                if (mapped != null) return mapped
            }
            return if (fallbackId in validWordIds) fallbackId else null
        }

        val mappedProgress = incoming.wordProgress.mapNotNull { dto ->
            val resolvedId = resolveWordId(dto.wordLower, dto.wordId) ?: return@mapNotNull null
            val attempts = dto.totalAttempts.coerceAtLeast(0)
            val correct = dto.totalCorrect.coerceIn(0, attempts)
            val lapses = dto.lapses.coerceAtLeast(0)
            UserWordProgress(
                wordId = resolvedId,
                state = FsrsState.fromCode(dto.state),
                stability = dto.stability.coerceAtLeast(0.0),
                difficulty = dto.difficulty.coerceIn(1.0, 10.0),
                reps = dto.reps.coerceAtLeast(0),
                lapses = lapses,
                lastReviewEpochMs = dto.lastReviewEpochMs.coerceAtLeast(0L),
                dueEpochMs = dto.dueEpochMs.coerceAtLeast(0L),
                isBookmarked = dto.isBookmarked,
                isLeech = dto.isLeech || lapses >= 4,
                totalCorrect = correct,
                totalAttempts = attempts
            )
        }

        val mappedLogs = incoming.reviewLogs.mapNotNull { dto ->
            val resolvedId = resolveWordId(dto.wordLower, dto.wordId) ?: return@mapNotNull null
            val qt = QuizType.entries.firstOrNull { it.code == dto.quizType } ?: QuizType.RECOGNIZE_EN_TO_ZH
            ReviewLogEntry(
                id = 0L,
                wordId = resolvedId,
                rating = FsrsRating.fromGrade(dto.rating),
                quizType = qt,
                isCorrect = dto.isCorrect,
                responseTimeMs = dto.responseTimeMs.coerceAtLeast(0L),
                stabilityAfter = dto.stabilityAfter.coerceAtLeast(0.0),
                timestampMs = dto.timestampMs.coerceAtLeast(0L)
            )
        }

        val mappedStats = incoming.dailyStats.map { dto ->
            DailyStats(
                dayEpoch = dto.dayEpoch,
                newCount = dto.newCount.coerceAtLeast(0),
                reviewCount = dto.reviewCount.coerceAtLeast(0),
                correctCount = dto.correctCount.coerceAtLeast(0),
                totalCount = dto.totalCount.coerceAtLeast(0),
                xpEarned = dto.xpEarned.coerceAtLeast(0),
                studySeconds = dto.studySeconds.coerceAtLeast(0)
            )
        }

        val mappedBadges = incoming.achievements
            .filter { it.badgeId.isNotBlank() }
            .map { AchievementUnlockRecord(it.badgeId, it.unlockedAtMs.coerceAtLeast(0L)) }

        val mappedQuests = incoming.claimedQuests
            .filter { it.questId.isNotBlank() }
            .map { ClaimedQuestRecord(it.dayEpoch, it.questId) }

        val mappedScores = incoming.gameScores
            .filter { it.gameType.isNotBlank() }
            .map {
                GameScoreRecord(
                    gameType = it.gameType,
                    score = it.score.coerceAtLeast(0),
                    bestCombo = it.bestCombo.coerceAtLeast(0),
                    accuracy = it.accuracy.toFloat().coerceIn(0f, 1f),
                    timestampMs = it.timestampMs.coerceAtLeast(0L)
                )
            }

        return LocalProgressSnapshot(
            profile = incoming.profile.toUserProfile(),
            wordProgress = mappedProgress,
            reviewLogs = mappedLogs,
            dailyStats = mappedStats,
            achievements = mappedBadges,
            claimedQuests = mappedQuests,
            gameScores = mappedScores
        )
    }

    fun merge(
        local: LocalProgressSnapshot,
        incoming: LocalProgressSnapshot,
        mode: RestoreMode
    ): LocalProgressSnapshot {
        if (mode == RestoreMode.REPLACE) {
            return incoming.copy(
                wordProgress = incoming.wordProgress.associateBy { it.wordId }.values.sortedBy { it.wordId },
                reviewLogs = incoming.reviewLogs
                    .distinctBy { listOf(it.wordId, it.timestampMs, it.quizType.code, it.rating.grade) }
                    .sortedBy { it.timestampMs },
                dailyStats = incoming.dailyStats.associateBy { it.dayEpoch }.values.sortedBy { it.dayEpoch },
                achievements = incoming.achievements.associateBy { it.badgeId }.values.sortedBy { it.unlockedAtMs },
                claimedQuests = incoming.claimedQuests.distinct(),
                gameScores = incoming.gameScores
                    .distinctBy { Triple(it.gameType, it.timestampMs, it.score) }
                    .sortedBy { it.timestampMs }
            )
        }

        // 1. Word progress: newer lastReviewEpochMs wins (tie: higher reps), union bookmark, preserve max counters
        val progressByWord = LinkedHashMap<Long, UserWordProgress>()
        for (p in local.wordProgress) progressByWord[p.wordId] = p
        for (inc in incoming.wordProgress) {
            val cur = progressByWord[inc.wordId]
            if (cur == null) {
                progressByWord[inc.wordId] = inc
            } else {
                val pickIncoming = when {
                    inc.lastReviewEpochMs > cur.lastReviewEpochMs -> true
                    inc.lastReviewEpochMs < cur.lastReviewEpochMs -> false
                    inc.reps > cur.reps -> true
                    else -> false
                }
                val base = if (pickIncoming) inc else cur
                val maxAttempts = maxOf(cur.totalAttempts, inc.totalAttempts)
                val maxCorrect = maxOf(cur.totalCorrect, inc.totalCorrect).coerceAtMost(maxAttempts)
                progressByWord[inc.wordId] = base.copy(
                    isBookmarked = cur.isBookmarked || inc.isBookmarked,
                    totalAttempts = maxAttempts,
                    totalCorrect = maxCorrect
                )
            }
        }

        // 2. Review logs: deduplicated union sorted chronologically
        val mergedLogs = (local.reviewLogs + incoming.reviewLogs)
            .distinctBy { listOf(it.wordId, it.timestampMs, it.quizType.code, it.rating.grade) }
            .sortedBy { it.timestampMs }

        // 3. Daily stats: take max of every counter per dayEpoch
        val statsByDay = LinkedHashMap<Long, DailyStats>()
        for (s in local.dailyStats) statsByDay[s.dayEpoch] = s
        for (inc in incoming.dailyStats) {
            val cur = statsByDay[inc.dayEpoch]
            if (cur == null) {
                statsByDay[inc.dayEpoch] = inc
            } else {
                val total = maxOf(cur.totalCount, inc.totalCount)
                val correct = maxOf(cur.correctCount, inc.correctCount).coerceAtMost(total)
                statsByDay[inc.dayEpoch] = DailyStats(
                    dayEpoch = inc.dayEpoch,
                    newCount = maxOf(cur.newCount, inc.newCount),
                    reviewCount = maxOf(cur.reviewCount, inc.reviewCount),
                    correctCount = correct,
                    totalCount = total,
                    xpEarned = maxOf(cur.xpEarned, inc.xpEarned),
                    studySeconds = maxOf(cur.studySeconds, inc.studySeconds)
                )
            }
        }

        // 4. Achievements: keep earliest unlock timestamp
        val badgeById = LinkedHashMap<String, AchievementUnlockRecord>()
        for (a in local.achievements + incoming.achievements) {
            val cur = badgeById[a.badgeId]
            if (cur == null || (a.unlockedAtMs in 1 until cur.unlockedAtMs) || cur.unlockedAtMs == 0L) {
                badgeById[a.badgeId] = a
            }
        }

        // 5. Claimed quests & game scores
        val mergedQuests = (local.claimedQuests + incoming.claimedQuests).distinct()
        val mergedScores = (local.gameScores + incoming.gameScores)
            .distinctBy { Triple(it.gameType, it.timestampMs, it.score) }
            .sortedBy { it.timestampMs }

        // 6. Profile: adopt incoming preferences if local device is brand-new; merge progression counters
        val lp = local.profile
        val ip = incoming.profile
        val localIsFresh = lp.xp == 0 && lp.lastCheckInDay == 0L && local.wordProgress.isEmpty() && local.reviewLogs.isEmpty()
        val prefSource = if (localIsFresh) ip else lp
        val mergedStreakDay = maxOf(lp.lastCheckInDay, ip.lastCheckInDay)
        val mergedStreak = when {
            ip.lastCheckInDay > lp.lastCheckInDay -> ip.streakDays
            lp.lastCheckInDay > ip.lastCheckInDay -> lp.streakDays
            else -> maxOf(lp.streakDays, ip.streakDays)
        }
        val mergedProfile = prefSource.copy(
            xp = maxOf(lp.xp, ip.xp),
            streakDays = mergedStreak,
            longestStreak = maxOf(lp.longestStreak, ip.longestStreak),
            lastCheckInDay = mergedStreakDay,
            freezeShields = maxOf(lp.freezeShields, ip.freezeShields).coerceIn(0, 3)
        )

        return LocalProgressSnapshot(
            profile = mergedProfile,
            wordProgress = progressByWord.values.sortedBy { it.wordId },
            reviewLogs = mergedLogs,
            dailyStats = statsByDay.values.sortedBy { it.dayEpoch },
            achievements = badgeById.values.sortedBy { it.unlockedAtMs },
            claimedQuests = mergedQuests,
            gameScores = mergedScores
        )
    }
}
