package com.lexipulse.vocab.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.lexipulse.vocab.domain.AchievementBadge
import com.lexipulse.vocab.domain.AssessmentEngine
import com.lexipulse.vocab.domain.BackupAchievementDto
import com.lexipulse.vocab.domain.BackupClaimedQuestDto
import com.lexipulse.vocab.domain.BackupCodec
import com.lexipulse.vocab.domain.BackupDailyStatsDto
import com.lexipulse.vocab.domain.BackupGameScoreDto
import com.lexipulse.vocab.domain.BackupMerger
import com.lexipulse.vocab.domain.BackupProfileDto
import com.lexipulse.vocab.domain.BackupReviewLogDto
import com.lexipulse.vocab.domain.BackupStatusInfo
import com.lexipulse.vocab.domain.BackupSummaryMeta
import com.lexipulse.vocab.domain.BackupWordProgressDto
import com.lexipulse.vocab.domain.BookChapter
import com.lexipulse.vocab.domain.BookProgressSummary
import com.lexipulse.vocab.domain.ConfusableCandidate
import com.lexipulse.vocab.domain.DailyQuest
import com.lexipulse.vocab.domain.DailyStats
import com.lexipulse.vocab.domain.ExamBook
import com.lexipulse.vocab.domain.FsrsRating
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.FsrsState
import com.lexipulse.vocab.domain.GameScoreRecord
import com.lexipulse.vocab.domain.GamificationEngine
import com.lexipulse.vocab.domain.LearningBackupEnvelope
import com.lexipulse.vocab.domain.LearningBackupPayload
import com.lexipulse.vocab.domain.LearningPathScheduler
import com.lexipulse.vocab.domain.PresentationStrategy
import com.lexipulse.vocab.domain.QuizQuestion
import com.lexipulse.vocab.domain.QuizType
import com.lexipulse.vocab.domain.RestoreMode
import com.lexipulse.vocab.domain.RestoreResult
import com.lexipulse.vocab.domain.ReviewHistoryDisplayItem
import com.lexipulse.vocab.domain.StudyMode
import com.lexipulse.vocab.domain.StudyQueueItem
import com.lexipulse.vocab.domain.SynonymGroup
import com.lexipulse.vocab.domain.ThemeMode
import com.lexipulse.vocab.domain.TodayOverview
import com.lexipulse.vocab.domain.UserProfile
import com.lexipulse.vocab.domain.UserWordProgress
import com.lexipulse.vocab.domain.WordEntry
import com.lexipulse.vocab.domain.WordRichContext
import com.lexipulse.vocab.domain.WordRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class WordListFilter(val labelZh: String) {
    ALL("全部"),
    LEARNING("学习中"),
    MASTERED("已掌握"),
    LEECH("顽固词"),
    BOOKMARKED("已收藏")
}

data class RootWithProgress(
    val root: WordRoot,
    val words: List<WordEntry>,
    val learnedCount: Int,
    val masteredCount: Int
)

class VocabRepository(context: Context) {

    private val appContext = context.applicationContext
    private val lexiconDb = LexiconAssetDb(appContext)
    private val userDb = UserProgressDb(appContext)
    private val backupStorage = BackupStorageManager(appContext)

    private val _profile = MutableStateFlow(UserProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _todayOverview = MutableStateFlow<TodayOverview?>(null)
    val todayOverview: StateFlow<TodayOverview?> = _todayOverview.asStateFlow()

    private val _allBookSummaries = MutableStateFlow<List<BookProgressSummary>>(emptyList())
    val allBookSummaries: StateFlow<List<BookProgressSummary>> = _allBookSummaries.asStateFlow()

    private val _chapters = MutableStateFlow<List<BookChapter>>(emptyList())
    val chapters: StateFlow<List<BookChapter>> = _chapters.asStateFlow()

    private val _achievements = MutableStateFlow<List<AchievementBadge>>(emptyList())
    val achievements: StateFlow<List<AchievementBadge>> = _achievements.asStateFlow()

    private val _dailyQuests = MutableStateFlow<List<DailyQuest>>(emptyList())
    val dailyQuests: StateFlow<List<DailyQuest>> = _dailyQuests.asStateFlow()

    private val _heatmapStats = MutableStateFlow<List<DailyStats>>(emptyList())
    val heatmapStats: StateFlow<List<DailyStats>> = _heatmapStats.asStateFlow()

    private val _forecastCounts = MutableStateFlow<List<Pair<Int, Int>>>(emptyList())
    val forecastCounts: StateFlow<List<Pair<Int, Int>>> = _forecastCounts.asStateFlow()

    private val _recentGameScores = MutableStateFlow<List<GameScoreRecord>>(emptyList())
    val recentGameScores: StateFlow<List<GameScoreRecord>> = _recentGameScores.asStateFlow()

    private val _progressMap = MutableStateFlow<Map<Long, UserWordProgress>>(emptyMap())
    val progressMap: StateFlow<Map<Long, UserWordProgress>> = _progressMap.asStateFlow()

    private val _backupStatus = MutableStateFlow(BackupStatusInfo())
    val backupStatus: StateFlow<BackupStatusInfo> = _backupStatus.asStateFlow()

    private val _allDailyHistory = MutableStateFlow<List<DailyStats>>(emptyList())
    val allDailyHistory: StateFlow<List<DailyStats>> = _allDailyHistory.asStateFlow()

    private val _recentReviewHistory = MutableStateFlow<List<ReviewHistoryDisplayItem>>(emptyList())
    val recentReviewHistory: StateFlow<List<ReviewHistoryDisplayItem>> = _recentReviewHistory.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        lexiconDb.warmup()
        refreshAllState()
    }

    suspend fun refreshAllState() = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val todayDay = UserProgressDb.localEpochDay(nowMs)
        val prof = userDb.getUserProfile()
        val progressMap = userDb.getAllProgressMap()

        val bookSummaries = ExamBook.entries.map { book ->
            val bookWordIds = lexiconDb.getBookWordIds(book)
            var learned = 0
            var mastered = 0
            var due = 0
            var leech = 0
            for (wid in bookWordIds) {
                val p = progressMap[wid] ?: continue
                if (p.state != FsrsState.NEW) learned++
                if (FsrsScheduler.isMastered(p)) mastered++
                if (p.state != FsrsState.NEW && p.dueEpochMs <= nowMs) due++
                if (p.isLeech) leech++
            }
            BookProgressSummary(
                book = book,
                totalWords = bookWordIds.size,
                learnedWords = learned,
                masteredWords = mastered,
                dueWords = due,
                leechWords = leech
            )
        }

        val activeSummary = bookSummaries.first { it.book == prof.activeBook }
        val activeIds = lexiconDb.getBookWordIds(prof.activeBook)
        val activeLearnedProgress = progressMap.values.filter { it.wordId in activeIds && it.state != FsrsState.NEW }
        val avgR = if (activeLearnedProgress.isEmpty()) {
            1.0
        } else {
            activeLearnedProgress.map { FsrsScheduler.currentRetrievability(it, nowMs) }.average()
        }

        val todayStats = userDb.getDailyStats(todayDay)
        val wrongCount = userDb.getRecentWrongWordIds(50).size
        val bookmarkedCount = progressMap.values.count { it.isBookmarked }

        val rawChapters = lexiconDb.getChapters(prof.activeBook)
        val chapWordMap = lexiconDb.getChapterWordIdsByChapter(prof.activeBook)
        val hydratedChapters = rawChapters.map { ch ->
            val ids = chapWordMap[ch.chapterIndex].orEmpty()
            var learned = 0
            var mastered = 0
            for (wid in ids) {
                val p = progressMap[wid] ?: continue
                if (p.state != FsrsState.NEW) learned++
                if (FsrsScheduler.isMastered(p)) mastered++
            }
            ch.copy(learnedCount = learned, masteredCount = mastered)
        }

        // Achievements
        val (spellCorrect, nuanceCorrect) = userDb.getQuizCorrectCounts()
        val cet4Sum = bookSummaries.first { it.book == ExamBook.CET4 }
        val cet6Sum = bookSummaries.first { it.book == ExamBook.CET6 }
        val kySum = bookSummaries.first { it.book == ExamBook.KY }
        val totalLearnedAll = progressMap.values.count { it.state != FsrsState.NEW }
        val totalMasteredAll = progressMap.values.count { FsrsScheduler.isMastered(it) }
        val unlockedIds = userDb.getUnlockedAchievementIds()
        val badges = GamificationEngine.evaluateAchievements(
            GamificationEngine.AchievementContext(
                totalLearned = totalLearnedAll,
                totalMastered = totalMasteredAll,
                streakDays = prof.streakDays,
                longestStreak = prof.longestStreak,
                cet4Mastered = cet4Sum.masteredWords,
                cet4Total = cet4Sum.totalWords,
                cet6Mastered = cet6Sum.masteredWords,
                kyMastered = kySum.masteredWords,
                spellingCorrectCount = spellCorrect,
                nuanceCorrectCount = nuanceCorrect,
                bestGameScore = userDb.getOverallBestGameScore(),
                unlockedIds = unlockedIds
            )
        )
        val newlyUnlocked = badges.filter { it.unlocked && it.id !in unlockedIds }.map { it.id }
        if (newlyUnlocked.isNotEmpty()) {
            userDb.unlockAchievements(newlyUnlocked, nowMs)
        }

        val claimed = userDb.getClaimedQuestIds(todayDay)
        val quests = GamificationEngine.buildDailyQuests(todayStats, 0, claimed)

        val heatmap = userDb.getDailyStatsRange(todayDay - 83, todayDay)

        // 7-day due forecast
        val forecast = (0..6).map { offset ->
            val start = nowMs + offset * FsrsScheduler.DAY_MS
            val end = start + FsrsScheduler.DAY_MS
            val count = progressMap.values.count { p ->
                p.state != FsrsState.NEW &&
                    if (offset == 0) p.dueEpochMs <= end else p.dueEpochMs in (start + 1)..end
            }
            offset to count
        }

        _profile.value = prof
        _allBookSummaries.value = bookSummaries
        _todayOverview.value = TodayOverview(
            todayStats = todayStats,
            dueCount = activeSummary.dueWords,
            leechCount = activeSummary.leechWords,
            wrongRecentCount = wrongCount,
            bookmarkedCount = bookmarkedCount,
            averageRetrievability = avgR,
            activeBookSummary = activeSummary
        )
        _chapters.value = hydratedChapters
        _achievements.value = badges
        _dailyQuests.value = quests
        _heatmapStats.value = heatmap
        _forecastCounts.value = forecast
        val allDaily = userDb.getAllDailyStats(descending = true)
        val recentLogs = userDb.getRecentReviewLogs(120)
        val logWords = lexiconDb.getWordsByIds(recentLogs.map { it.wordId }.distinct())
        val reviewDisplay = recentLogs.map { log ->
            val w = logWords[log.wordId]
            ReviewHistoryDisplayItem(
                log = log,
                wordText = w?.word ?: "#${log.wordId}",
                translationShort = w?.translationShort ?: ""
            )
        }
        val reviewLogCount = userDb.getReviewLogCount()

        _recentGameScores.value = userDb.getRecentGameScores(10)
        _progressMap.value = progressMap
        _allDailyHistory.value = allDaily
        _recentReviewHistory.value = reviewDisplay
        _backupStatus.value = BackupStatusInfo(
            lastBackupMs = backupStorage.getLastBackupMs(),
            lastBackupLocation = backupStorage.getLastBackupLocation(),
            autoBackupEnabled = backupStorage.isAutoBackupEnabled(),
            autoBackupSupported = backupStorage.isAutoBackupSupported,
            totalWordsTracked = progressMap.size,
            totalReviewLogs = reviewLogCount,
            totalStudyDays = allDaily.size
        )
    }

    suspend fun updateProfileSettings(transform: (UserProfile) -> UserProfile) = withContext(Dispatchers.IO) {
        val updated = transform(userDb.getUserProfile())
        userDb.saveUserProfile(updated)
        refreshAllState()
    }

    suspend fun buildDailyStudySession(): List<StudyQueueItem> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val prof = userDb.getUserProfile()
        val progressMap = userDb.getAllProgressMap()
        val activeIds = lexiconDb.getBookWordIds(prof.activeBook)

        val dueProgress = progressMap.values.filter {
            it.wordId in activeIds && it.state != FsrsState.NEW && it.dueEpochMs <= nowMs
        }
        val dueWords = lexiconDb.getWordsByIds(dueProgress.map { it.wordId })
        val duePairs = dueProgress.mapNotNull { p -> dueWords[p.wordId]?.let { w -> w to p } }

        val todayStats = userDb.getDailyStats(UserProgressDb.localEpochDay(nowMs))
        val remainingNewQuota = (prof.dailyNewGoal - todayStats.newCount).coerceIn(5, prof.dailyNewGoal)
        val remainingReviewCap = (prof.dailyReviewCap - todayStats.reviewCount).coerceIn(10, prof.dailyReviewCap)

        val learnedIds = progressMap.values.filter { it.state != FsrsState.NEW }.map { it.wordId }.toSet()
        val newCandidates = lexiconDb.getNewWordCandidates(
            book = prof.activeBook,
            excludeWordIds = learnedIds,
            strategy = prof.strategy,
            limit = remainingNewQuota * 2
        )
        val rootLabels = lexiconDb.getAllRootLabels()
        val queue = LearningPathScheduler.buildDailySessionQueue(
            dueItems = duePairs,
            newCandidates = newCandidates,
            rootLabelsById = rootLabels,
            strategy = prof.strategy,
            newQuota = remainingNewQuota,
            reviewCap = remainingReviewCap,
            nowMs = nowMs
        )
        if (queue.isNotEmpty()) return@withContext queue

        // If user finished everything due & new goal for today, offer an extra consolidation sprint of 15 words
        val extraNew = lexiconDb.getNewWordCandidates(prof.activeBook, learnedIds, prof.strategy, 15)
        if (extraNew.isNotEmpty()) {
            return@withContext LearningPathScheduler.buildFocusedQueue(
                words = extraNew,
                progressMap = progressMap,
                rootLabelsById = rootLabels,
                customBadgePrefix = "超额加练",
                nowMs = nowMs
            )
        }
        val reviewFallback = progressMap.values
            .filter { it.wordId in activeIds && it.state != FsrsState.NEW }
            .sortedBy { FsrsScheduler.currentRetrievability(it, nowMs) }
            .take(15)
        val fallbackWords = lexiconDb.getWordsByIds(reviewFallback.map { it.wordId }).values.toList()
        LearningPathScheduler.buildFocusedQueue(
            words = fallbackWords,
            progressMap = progressMap,
            rootLabelsById = rootLabels,
            customBadgePrefix = "巩固复习",
            nowMs = nowMs
        )
    }

    suspend fun buildChapterStudySession(chapterIndex: Int): List<StudyQueueItem> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val prof = userDb.getUserProfile()
        val progressMap = userDb.getAllProgressMap()
        val words = lexiconDb.getChapterWords(prof.activeBook, chapterIndex)
        val rootLabels = lexiconDb.getAllRootLabels()
        LearningPathScheduler.buildFocusedQueue(
            words = words,
            progressMap = progressMap,
            rootLabelsById = rootLabels,
            customBadgePrefix = "第 $chapterIndex 关",
            nowMs = nowMs
        )
    }

    suspend fun buildRootStudySession(rootId: Long): List<StudyQueueItem> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val progressMap = userDb.getAllProgressMap()
        val root = lexiconDb.getRootById(rootId)
        val words = lexiconDb.getWordsForRoot(rootId, 20)
        val rootLabels = lexiconDb.getAllRootLabels()
        LearningPathScheduler.buildFocusedQueue(
            words = words,
            progressMap = progressMap,
            rootLabelsById = rootLabels,
            customBadgePrefix = "词根工坊 ${root?.rootText ?: ""}".trim(),
            nowMs = nowMs
        )
    }

    suspend fun buildSpecialDrillSession(type: WordListFilter): List<StudyQueueItem> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val prof = userDb.getUserProfile()
        val progressMap = userDb.getAllProgressMap()
        val activeIds = lexiconDb.getBookWordIds(prof.activeBook)
        val rootLabels = lexiconDb.getAllRootLabels()

        val targetIds = when (type) {
            WordListFilter.LEECH -> progressMap.values
                .filter { it.isLeech && it.wordId in activeIds }
                .ifEmpty { progressMap.values.filter { it.isLeech } }
                .sortedByDescending { it.lapses }
                .take(25)
                .map { it.wordId }
            WordListFilter.BOOKMARKED -> progressMap.values
                .filter { it.isBookmarked }
                .take(25)
                .map { it.wordId }
            WordListFilter.LEARNING -> userDb.getRecentWrongWordIds(25)
                .ifEmpty {
                    progressMap.values
                        .filter { it.state != FsrsState.NEW && it.wordId in activeIds }
                        .sortedBy { FsrsScheduler.currentRetrievability(it, nowMs) }
                        .take(20)
                        .map { it.wordId }
                }
            else -> emptyList()
        }
        val wordMap = lexiconDb.getWordsByIds(targetIds)
        val words = targetIds.mapNotNull { wordMap[it] }
        LearningPathScheduler.buildFocusedQueue(
            words = words,
            progressMap = progressMap,
            rootLabelsById = rootLabels,
            customBadgePrefix = type.labelZh,
            nowMs = nowMs
        )
    }

    suspend fun buildWordIdsSession(wordIds: List<Long>, prefix: String): List<StudyQueueItem> =
        withContext(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            val progressMap = userDb.getAllProgressMap()
            val wordMap = lexiconDb.getWordsByIds(wordIds)
            val words = wordIds.mapNotNull { wordMap[it] }
            val rootLabels = lexiconDb.getAllRootLabels()
            LearningPathScheduler.buildFocusedQueue(
                words = words,
                progressMap = progressMap,
                rootLabelsById = rootLabels,
                customBadgePrefix = prefix,
                nowMs = nowMs
            )
        }

    suspend fun buildQuestionForItem(item: StudyQueueItem): QuizQuestion = withContext(Dispatchers.IO) {
        val prof = userDb.getUserProfile()
        val quizType = AssessmentEngine.selectQuizType(item, prof.studyMode, hasAudio = true)
        val distractors = lexiconDb.getConfusableWords(item.word.id, 6)
        val synGroup = item.word.synonymGroupId?.let { lexiconDb.getSynonymGroupById(it) }
        val roots = lexiconDb.getRootsForWord(item.word.id)
        val primaryRoot = roots.firstOrNull()
        AssessmentEngine.buildQuestion(
            word = item.word,
            quizType = quizType,
            distractors = distractors,
            synonymGroup = synGroup,
            rootText = primaryRoot?.rootText,
            rootMeaningZh = primaryRoot?.meaningZh
        )
    }

    suspend fun buildQuizQuestionForMode(word: WordEntry, forcedType: QuizType): QuizQuestion =
        withContext(Dispatchers.IO) {
            val distractors = lexiconDb.getConfusableWords(word.id, 6)
            val synGroup = word.synonymGroupId?.let { lexiconDb.getSynonymGroupById(it) }
            val roots = lexiconDb.getRootsForWord(word.id)
            val primaryRoot = roots.firstOrNull()
            AssessmentEngine.buildQuestion(
                word = word,
                quizType = forcedType,
                distractors = distractors,
                synonymGroup = synGroup,
                rootText = primaryRoot?.rootText,
                rootMeaningZh = primaryRoot?.meaningZh
            )
        }

    suspend fun getWordRichContext(wordId: Long): WordRichContext? = withContext(Dispatchers.IO) {
        val word = lexiconDb.getWordById(wordId) ?: return@withContext null
        val progress = userDb.getProgress(wordId)
        val roots = lexiconDb.getRootsForWord(wordId)
        val siblings = roots.firstOrNull()?.let { r ->
            lexiconDb.getWordsForRoot(r.id, 9).filter { it.id != wordId }.take(6)
        }.orEmpty()
        val synGroup = word.synonymGroupId?.let { lexiconDb.getSynonymGroupById(it) }
        val confusables = lexiconDb.getConfusableWords(wordId, 6)
        WordRichContext(
            word = word,
            progress = progress,
            roots = roots,
            rootSiblings = siblings,
            synonymGroup = synGroup,
            confusables = confusables
        )
    }

    data class CommitAnswerResult(
        val updatedProgress: UserWordProgress,
        val xpEarned: Int,
        val newlyUnlockedBadges: List<AchievementBadge>
    )

    suspend fun commitReviewAnswer(
        word: WordEntry,
        rating: FsrsRating,
        quizType: QuizType,
        isCorrect: Boolean,
        responseTimeMs: Long,
        combo: Int
    ): CommitAnswerResult = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val todayDay = UserProgressDb.localEpochDay(nowMs)
        val prof = userDb.getUserProfile()
        val prevProgress = userDb.getProgress(word.id)
        val wasNew = prevProgress == null || prevProgress.state == FsrsState.NEW

        val nextProgress = FsrsScheduler.review(
            current = prevProgress,
            wordId = word.id,
            rating = rating,
            isCorrect = isCorrect,
            nowMs = nowMs,
            desiredRetention = prof.desiredRetention
        )

        userDb.upsertProgress(nextProgress)
        userDb.logReview(
            wordId = word.id,
            rating = rating,
            quizType = quizType,
            isCorrect = isCorrect,
            responseTimeMs = responseTimeMs,
            stabilityAfter = nextProgress.stability,
            timestampMs = nowMs
        )

        val xpGain = GamificationEngine.calculateReviewXp(isCorrect, combo, word.difficultyTier, quizType)
        val streakRes = GamificationEngine.updateStreakOnActivity(prof, todayDay)
        val updatedProf = prof.copy(
            xp = prof.xp + xpGain,
            streakDays = streakRes.streakDays,
            longestStreak = streakRes.longestStreak,
            lastCheckInDay = streakRes.lastCheckInDay,
            freezeShields = streakRes.freezeShields
        )
        userDb.saveUserProfile(updatedProf)

        val studySec = ((responseTimeMs / 1000L).toInt()).coerceIn(2, 45)
        userDb.incrementDailyStats(
            dayEpoch = todayDay,
            addNew = if (wasNew) 1 else 0,
            addReview = if (wasNew) 0 else 1,
            addCorrect = if (isCorrect) 1 else 0,
            addTotal = 1,
            addXp = xpGain,
            addSeconds = studySec
        )

        val beforeUnlocked = userDb.getUnlockedAchievementIds()
        runCatching { runAutoBackupIfEnabled(force = false) }
        refreshAllState()
        val afterBadges = _achievements.value
        val newlyUnlocked = afterBadges.filter { it.unlocked && it.id !in beforeUnlocked }

        CommitAnswerResult(
            updatedProgress = nextProgress,
            xpEarned = xpGain,
            newlyUnlockedBadges = newlyUnlocked
        )
    }

    suspend fun toggleBookmark(wordId: Long): Boolean = withContext(Dispatchers.IO) {
        val res = userDb.toggleBookmark(wordId)
        runCatching { runAutoBackupIfEnabled(force = false) }
        refreshAllState()
        res
    }

    suspend fun claimDailyQuest(questId: String): Int = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val todayDay = UserProgressDb.localEpochDay(nowMs)
        val quest = _dailyQuests.value.firstOrNull { it.id == questId } ?: return@withContext 0
        if (!quest.isCompleted || quest.claimed) return@withContext 0

        userDb.markQuestClaimed(todayDay, questId)
        val prof = userDb.getUserProfile()
        userDb.saveUserProfile(prof.copy(xp = prof.xp + quest.rewardXp))
        userDb.incrementDailyStats(todayDay, 0, 0, 0, 0, quest.rewardXp, 0)
        runCatching { runAutoBackupIfEnabled(force = false) }
        refreshAllState()
        quest.rewardXp
    }

    suspend fun searchLexicon(query: String, bookFilter: ExamBook?, filter: WordListFilter): List<Pair<WordEntry, UserWordProgress?>> =
        withContext(Dispatchers.IO) {
            val progressMap = userDb.getAllProgressMap()
            val rawWords = if (filter == WordListFilter.ALL || query.isNotBlank()) {
                lexiconDb.searchWords(query, bookFilter, 120)
            } else {
                val filteredIds = when (filter) {
                    WordListFilter.MASTERED -> progressMap.values.filter { FsrsScheduler.isMastered(it) }.map { it.wordId }
                    WordListFilter.LEARNING -> progressMap.values.filter { it.state != FsrsState.NEW && !FsrsScheduler.isMastered(it) }.map { it.wordId }
                    WordListFilter.LEECH -> progressMap.values.filter { it.isLeech }.map { it.wordId }
                    WordListFilter.BOOKMARKED -> progressMap.values.filter { it.isBookmarked }.map { it.wordId }
                    WordListFilter.ALL -> emptyList()
                }
                val map = lexiconDb.getWordsByIds(filteredIds.take(150))
                filteredIds.mapNotNull { map[it] }.filter { w ->
                    when (bookFilter) {
                        ExamBook.CET4 -> w.isCet4
                        ExamBook.CET6 -> w.isCet6
                        ExamBook.KY -> w.isKy
                        null -> true
                    }
                }
            }
            rawWords
                .filter { w ->
                    val p = progressMap[w.id]
                    when (filter) {
                        WordListFilter.ALL -> true
                        WordListFilter.MASTERED -> FsrsScheduler.isMastered(p)
                        WordListFilter.LEARNING -> p != null && p.state != FsrsState.NEW && !FsrsScheduler.isMastered(p)
                        WordListFilter.LEECH -> p?.isLeech == true
                        WordListFilter.BOOKMARKED -> p?.isBookmarked == true
                    }
                }
                .take(80)
                .map { it to progressMap[it.id] }
        }

    suspend fun getRootsWithProgress(query: String): List<RootWithProgress> = withContext(Dispatchers.IO) {
        val progressMap = userDb.getAllProgressMap()
        val roots = lexiconDb.getRoots(query, 60)
        roots.map { r ->
            val words = lexiconDb.getWordsForRoot(r.id, 18)
            var learned = 0
            var mastered = 0
            for (w in words) {
                val p = progressMap[w.id] ?: continue
                if (p.state != FsrsState.NEW) learned++
                if (FsrsScheduler.isMastered(p)) mastered++
            }
            RootWithProgress(r, words, learned, mastered)
        }
    }

    suspend fun getRootDetail(rootId: Long): RootWithProgress? = withContext(Dispatchers.IO) {
        val r = lexiconDb.getRootById(rootId) ?: return@withContext null
        val progressMap = userDb.getAllProgressMap()
        val words = lexiconDb.getWordsForRoot(rootId, 24)
        val learned = words.count { progressMap[it.id]?.let { p -> p.state != FsrsState.NEW } == true }
        val mastered = words.count { FsrsScheduler.isMastered(progressMap[it.id]) }
        RootWithProgress(r, words, learned, mastered)
    }

    suspend fun getSynonymGroups(bookFilter: ExamBook?, query: String): List<SynonymGroup> =
        withContext(Dispatchers.IO) {
            lexiconDb.getSynonymGroups(bookFilter, query, 60)
        }

    suspend fun getChapterWordsWithProgress(book: ExamBook, chapterIndex: Int): List<Pair<WordEntry, UserWordProgress?>> =
        withContext(Dispatchers.IO) {
            val progressMap = userDb.getAllProgressMap()
            lexiconDb.getChapterWords(book, chapterIndex).map { it to progressMap[it.id] }
        }

    suspend fun getBlitzQuestions(book: ExamBook, count: Int = 45): List<QuizQuestion> = withContext(Dispatchers.IO) {
        val words = lexiconDb.getRandomExamWords(book, count)
        words.map { w ->
            val distractors = lexiconDb.getConfusableWords(w.id, 6)
            AssessmentEngine.buildQuestion(
                word = w,
                quizType = QuizType.RECOGNIZE_EN_TO_ZH,
                distractors = distractors,
                synonymGroup = null,
                rootText = null,
                rootMeaningZh = null
            )
        }
    }

    suspend fun getConfusableDuelQuestions(book: ExamBook, count: Int = 10): List<Pair<QuizQuestion, SynonymGroup?>> =
        withContext(Dispatchers.IO) {
            val groups = lexiconDb.getSynonymGroups(book, "", 80).shuffled().take(count)
            val questions = mutableListOf<Pair<QuizQuestion, SynonymGroup?>>()
            for (grp in groups) {
                val member = grp.members.randomOrNull() ?: continue
                val word = lexiconDb.getWordById(member.wordId) ?: continue
                val distractors = lexiconDb.getConfusableWords(word.id, 6)
                val q = AssessmentEngine.buildQuestion(
                    word = word,
                    quizType = QuizType.DISCRIMINATE_NUANCE,
                    distractors = distractors,
                    synonymGroup = grp,
                    rootText = null,
                    rootMeaningZh = null
                )
                questions += q to grp
            }
            if (questions.size < count) {
                val extra = lexiconDb.getRandomExamWords(book, count - questions.size)
                for (w in extra) {
                    val distractors = lexiconDb.getConfusableWords(w.id, 6)
                    val q = AssessmentEngine.buildQuestion(
                        word = w,
                        quizType = QuizType.RECOGNIZE_EN_TO_ZH,
                        distractors = distractors,
                        synonymGroup = null,
                        rootText = null,
                        rootMeaningZh = null
                    )
                    questions += q to null
                }
            }
            questions
        }

    data class RootForgeRound(
        val root: WordRoot,
        val targetWord: WordEntry,
        val distractors: List<WordEntry>
    )

    suspend fun getRootForgeRounds(count: Int = 8): List<RootForgeRound> = withContext(Dispatchers.IO) {
        val roots = lexiconDb.getRoots("", 80).filter { it.rootClass == "root" && it.wordCount >= 4 }.shuffled()
        val rounds = mutableListOf<RootForgeRound>()
        for (root in roots) {
            if (rounds.size >= count) break
            val words = lexiconDb.getWordsForRoot(root.id, 12)
            if (words.size < 4) continue
            val shuffled = words.shuffled()
            rounds += RootForgeRound(
                root = root,
                targetWord = shuffled.first(),
                distractors = shuffled.drop(1).take(3)
            )
        }
        rounds
    }

    suspend fun finishMiniGame(gameType: String, score: Int, bestCombo: Int, accuracy: Float): Int =
        withContext(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            val todayDay = UserProgressDb.localEpochDay(nowMs)
            userDb.recordGameScore(gameType, score, bestCombo, accuracy, nowMs)

            val xpGain = (score / 4).coerceIn(10, 120)
            val prof = userDb.getUserProfile()
            val streakRes = GamificationEngine.updateStreakOnActivity(prof, todayDay)
            userDb.saveUserProfile(
                prof.copy(
                    xp = prof.xp + xpGain,
                    streakDays = streakRes.streakDays,
                    longestStreak = streakRes.longestStreak,
                    lastCheckInDay = streakRes.lastCheckInDay,
                    freezeShields = streakRes.freezeShields
                )
            )
            userDb.incrementDailyStats(todayDay, 0, 0, 0, 0, xpGain, 45)
            runCatching { runAutoBackupIfEnabled(force = false) }
            refreshAllState()
            xpGain
        }

    fun defaultBackupFileName(): String = backupStorage.defaultBackupFileName()

    private fun buildBackupPayloadAndJson(): Pair<LearningBackupPayload, String> {
        userDb.checkpointWal()
        val snapshot = userDb.captureSnapshot()
        val idToLower = lexiconDb.getAllWordLowerMap()

        val payload = LearningBackupPayload(
            profile = BackupProfileDto.fromUserProfile(snapshot.profile),
            wordProgress = snapshot.wordProgress.map { wp ->
                BackupWordProgressDto(
                    wordId = wp.wordId,
                    wordLower = idToLower[wp.wordId].orEmpty(),
                    state = wp.state.code,
                    stability = wp.stability,
                    difficulty = wp.difficulty,
                    reps = wp.reps,
                    lapses = wp.lapses,
                    lastReviewEpochMs = wp.lastReviewEpochMs,
                    dueEpochMs = wp.dueEpochMs,
                    isBookmarked = wp.isBookmarked,
                    isLeech = wp.isLeech,
                    totalCorrect = wp.totalCorrect,
                    totalAttempts = wp.totalAttempts
                )
            },
            reviewLogs = snapshot.reviewLogs.map { log ->
                BackupReviewLogDto(
                    wordId = log.wordId,
                    wordLower = idToLower[log.wordId].orEmpty(),
                    rating = log.rating.grade,
                    quizType = log.quizType.code,
                    isCorrect = log.isCorrect,
                    responseTimeMs = log.responseTimeMs,
                    stabilityAfter = log.stabilityAfter,
                    timestampMs = log.timestampMs
                )
            },
            dailyStats = snapshot.dailyStats.map { ds ->
                BackupDailyStatsDto(
                    dayEpoch = ds.dayEpoch,
                    newCount = ds.newCount,
                    reviewCount = ds.reviewCount,
                    correctCount = ds.correctCount,
                    totalCount = ds.totalCount,
                    xpEarned = ds.xpEarned,
                    studySeconds = ds.studySeconds
                )
            },
            achievements = snapshot.achievements.map { a ->
                BackupAchievementDto(a.badgeId, a.unlockedAtMs)
            },
            claimedQuests = snapshot.claimedQuests.map { q ->
                BackupClaimedQuestDto(q.dayEpoch, q.questId)
            },
            gameScores = snapshot.gameScores.map { g ->
                BackupGameScoreDto(
                    gameType = g.gameType,
                    score = g.score,
                    bestCombo = g.bestCombo,
                    accuracy = g.accuracy.toDouble(),
                    timestampMs = g.timestampMs
                )
            }
        )

        val appVersion = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android" }
        val json = BackupCodec.encode(
            payload = payload,
            exportedAtMs = System.currentTimeMillis(),
            deviceLabel = deviceLabel,
            appVersionName = appVersion
        )
        return payload to json
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        buildBackupPayloadAndJson().second
    }

    suspend fun exportToUri(uri: Uri): Result<BackupSummaryMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val (payload, json) = buildBackupPayloadAndJson()
            backupStorage.writeToUri(uri, json).getOrThrow()
            refreshAllState()
            BackupSummaryMeta(
                wordCount = payload.wordProgress.size,
                reviewLogCount = payload.reviewLogs.size,
                studyDayCount = payload.dailyStats.size,
                achievementCount = payload.achievements.size,
                xp = payload.profile.xp,
                streakDays = payload.profile.streakDays,
                longestStreak = payload.profile.longestStreak
            )
        }
    }

    suspend fun prepareShareBackupUri(): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val (_, json) = buildBackupPayloadAndJson()
            val uri = backupStorage.createShareableBackupUri(json).getOrThrow()
            refreshAllState()
            uri
        }
    }

    suspend fun runAutoBackupIfEnabled(force: Boolean = false): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!force && !backupStorage.isAutoBackupEnabled()) return@runCatching null
            if (!backupStorage.isAutoBackupSupported) return@runCatching null

            val snapshot = userDb.captureSnapshot()
            // Critical guard: never overwrite an existing uninstall backup with an empty fresh state
            val isEmpty = snapshot.profile.xp == 0 &&
                snapshot.wordProgress.isEmpty() &&
                snapshot.reviewLogs.isEmpty() &&
                snapshot.gameScores.isEmpty()
            if (!force && isEmpty) return@runCatching null

            val (_, json) = buildBackupPayloadAndJson()
            val location = backupStorage.saveAutoBackupToDownloads(json).getOrThrow()
            if (force) refreshAllState()
            location
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        backupStorage.setAutoBackupEnabled(enabled)
        if (enabled) {
            runCatching { runAutoBackupIfEnabled(force = false) }
        }
        refreshAllState()
    }

    suspend fun parseBackupFromUri(uri: Uri): Result<LearningBackupEnvelope> = withContext(Dispatchers.IO) {
        backupStorage.readFromUri(uri).fold(
            onSuccess = { json -> BackupCodec.decodeAndVerify(json) },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun restoreFromEnvelope(
        envelope: LearningBackupEnvelope,
        mode: RestoreMode
    ): Result<RestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val lowerToId = lexiconDb.getWordLowerToIdMap()
            val validIds = lexiconDb.getAllWordLowerMap().keys
            val incoming = BackupMerger.remapToLocalSnapshot(envelope.payload, lowerToId, validIds)
            val local = userDb.captureSnapshot()
            val merged = BackupMerger.merge(local, incoming, mode)
            userDb.replaceAllUserData(merged)
            runCatching { runAutoBackupIfEnabled(force = false) }
            refreshAllState()
            RestoreResult(
                restoredWords = merged.wordProgress.size,
                restoredLogs = merged.reviewLogs.size,
                restoredDays = merged.dailyStats.size,
                restoredBadges = merged.achievements.size,
                mode = mode
            )
        }
    }

    suspend fun getBestGameScore(gameType: String): Int = withContext(Dispatchers.IO) {
        userDb.getBestGameScore(gameType)
    }

    suspend fun getProgressMapSnapshot(): Map<Long, UserWordProgress> = withContext(Dispatchers.IO) {
        userDb.getAllProgressMap()
    }

    suspend fun resetAllProgress() = withContext(Dispatchers.IO) {
        userDb.resetAllProgress()
        refreshAllState()
    }

    fun readEcdicLicenseText(context: Context): String = runCatching {
        context.assets.open("ECDICT_LICENSE.txt").bufferedReader().use { it.readText() }
    }.getOrDefault("MIT License - skywind3000/ECDICT")
}
