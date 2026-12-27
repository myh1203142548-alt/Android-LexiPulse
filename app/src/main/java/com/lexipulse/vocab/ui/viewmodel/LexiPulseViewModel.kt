package com.lexipulse.vocab.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lexipulse.vocab.data.OfflineTtsManager
import com.lexipulse.vocab.data.RootWithProgress
import com.lexipulse.vocab.data.VocabRepository
import com.lexipulse.vocab.data.WordListFilter
import com.lexipulse.vocab.domain.AchievementBadge
import com.lexipulse.vocab.domain.AssessmentEngine
import com.lexipulse.vocab.domain.BackupStatusInfo
import com.lexipulse.vocab.domain.BookChapter
import com.lexipulse.vocab.domain.BookProgressSummary
import com.lexipulse.vocab.domain.CharFeedback
import com.lexipulse.vocab.domain.DailyQuest
import com.lexipulse.vocab.domain.DailyStats
import com.lexipulse.vocab.domain.ExamBook
import com.lexipulse.vocab.domain.FsrsRating
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.GameScoreRecord
import com.lexipulse.vocab.domain.LearningBackupEnvelope
import com.lexipulse.vocab.domain.PresentationStrategy
import com.lexipulse.vocab.domain.QuizQuestion
import com.lexipulse.vocab.domain.QuizType
import com.lexipulse.vocab.domain.RestoreMode
import com.lexipulse.vocab.domain.ReviewHistoryDisplayItem
import com.lexipulse.vocab.domain.SessionSummary
import com.lexipulse.vocab.domain.StudyMode
import com.lexipulse.vocab.domain.StudyQueueItem
import com.lexipulse.vocab.domain.SynonymGroup
import com.lexipulse.vocab.domain.ThemeMode
import com.lexipulse.vocab.domain.TodayOverview
import com.lexipulse.vocab.domain.UserProfile
import com.lexipulse.vocab.domain.UserWordProgress
import com.lexipulse.vocab.domain.WordEntry
import com.lexipulse.vocab.domain.WordRichContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveRoute {
    MAIN_TABS,
    STUDY_SESSION,
    WORD_BLITZ,
    CONFUSABLE_DUEL,
    ROOT_FORGE
}

data class StudyUiState(
    val isActive: Boolean = false,
    val sessionTitle: String = "",
    val queue: List<StudyQueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val totalInitialCount: Int = 0,
    val currentQuestion: QuizQuestion? = null,
    val currentRichContext: WordRichContext? = null,
    val intervalPreviews: Map<FsrsRating, Long> = emptyMap(),
    val selectedOptionIndex: Int? = null,
    val spellingInput: String = "",
    val usedTileIndices: List<Int> = emptyList(),
    val spellingFeedback: List<CharFeedback>? = null,
    val isAnswerSubmitted: Boolean = false,
    val isCurrentCorrect: Boolean = true,
    val recommendedRating: FsrsRating = FsrsRating.GOOD,
    val showHint: Boolean = false,
    val flashcardFlipped: Boolean = false,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val correctCount: Int = 0,
    val answeredCount: Int = 0,
    val newLearnedCount: Int = 0,
    val reviewCompletedCount: Int = 0,
    val sessionXpEarned: Int = 0,
    val weakWordIds: Set<Long> = emptySet(),
    val newlyUnlockedBadges: List<AchievementBadge> = emptyList(),
    val sessionStartedMs: Long = 0L,
    val cardShownMs: Long = 0L,
    val summary: SessionSummary? = null,
    val toastXp: String? = null
)

class LexiPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = VocabRepository(application)
    val tts = OfflineTtsManager(application)

    val profile: StateFlow<UserProfile> = repo.profile
    val todayOverview: StateFlow<TodayOverview?> = repo.todayOverview
    val allBookSummaries: StateFlow<List<BookProgressSummary>> = repo.allBookSummaries
    val chapters: StateFlow<List<BookChapter>> = repo.chapters
    val achievements: StateFlow<List<AchievementBadge>> = repo.achievements
    val dailyQuests: StateFlow<List<DailyQuest>> = repo.dailyQuests
    val heatmapStats: StateFlow<List<DailyStats>> = repo.heatmapStats
    val forecastCounts: StateFlow<List<Pair<Int, Int>>> = repo.forecastCounts
    val recentGameScores: StateFlow<List<GameScoreRecord>> = repo.recentGameScores
    val progressMap: StateFlow<Map<Long, UserWordProgress>> = repo.progressMap
    val backupStatus: StateFlow<BackupStatusInfo> = repo.backupStatus
    val allDailyHistory: StateFlow<List<DailyStats>> = repo.allDailyHistory
    val recentReviewHistory: StateFlow<List<ReviewHistoryDisplayItem>> = repo.recentReviewHistory

    private val _pendingRestoreEnvelope = MutableStateFlow<LearningBackupEnvelope?>(null)
    val pendingRestoreEnvelope: StateFlow<LearningBackupEnvelope?> = _pendingRestoreEnvelope.asStateFlow()

    private val _showHistorySheet = MutableStateFlow(false)
    val showHistorySheet: StateFlow<Boolean> = _showHistorySheet.asStateFlow()

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _activeRoute = MutableStateFlow(ActiveRoute.MAIN_TABS)
    val activeRoute: StateFlow<ActiveRoute> = _activeRoute.asStateFlow()

    private val _studyUi = MutableStateFlow(StudyUiState())
    val studyUi: StateFlow<StudyUiState> = _studyUi.asStateFlow()

    // Lexicon screen state
    private val _lexiconSubTab = MutableStateFlow(0) // 0=Roots, 1=Synonyms, 2=Search/Chapters
    val lexiconSubTab: StateFlow<Int> = _lexiconSubTab.asStateFlow()

    private val _lexiconQuery = MutableStateFlow("")
    val lexiconQuery: StateFlow<String> = _lexiconQuery.asStateFlow()

    private val _lexiconFilter = MutableStateFlow(WordListFilter.ALL)
    val lexiconFilter: StateFlow<WordListFilter> = _lexiconFilter.asStateFlow()

    private val _lexiconWords = MutableStateFlow<List<Pair<WordEntry, UserWordProgress?>>>(emptyList())
    val lexiconWords: StateFlow<List<Pair<WordEntry, UserWordProgress?>>> = _lexiconWords.asStateFlow()

    private val _lexiconRoots = MutableStateFlow<List<RootWithProgress>>(emptyList())
    val lexiconRoots: StateFlow<List<RootWithProgress>> = _lexiconRoots.asStateFlow()

    private val _lexiconSynonyms = MutableStateFlow<List<SynonymGroup>>(emptyList())
    val lexiconSynonyms: StateFlow<List<SynonymGroup>> = _lexiconSynonyms.asStateFlow()

    // Detail sheets
    private val _inspectedWord = MutableStateFlow<WordRichContext?>(null)
    val inspectedWord: StateFlow<WordRichContext?> = _inspectedWord.asStateFlow()

    private val _inspectedRoot = MutableStateFlow<RootWithProgress?>(null)
    val inspectedRoot: StateFlow<RootWithProgress?> = _inspectedRoot.asStateFlow()

    private val _inspectedChapter = MutableStateFlow<Pair<BookChapter, List<Pair<WordEntry, UserWordProgress?>>>?>(null)
    val inspectedChapter: StateFlow<Pair<BookChapter, List<Pair<WordEntry, UserWordProgress?>>>?> =
        _inspectedChapter.asStateFlow()

    private val _snackMessage = MutableStateFlow<String?>(null)
    val snackMessage: StateFlow<String?> = _snackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repo.initialize()
            val prof = repo.profile.value
            tts.applySettings(prof.accentUk, prof.speechRate)
            refreshLexiconLists()
            _isInitializing.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts.shutdown()
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
        if (index == 1) {
            refreshLexiconLists()
        }
    }

    fun selectLexiconSubTab(index: Int) {
        _lexiconSubTab.value = index
        refreshLexiconLists()
    }

    fun updateLexiconQuery(query: String) {
        _lexiconQuery.value = query
        refreshLexiconLists()
    }

    fun updateLexiconFilter(filter: WordListFilter) {
        _lexiconFilter.value = filter
        refreshLexiconLists()
    }

    fun refreshLexiconLists() {
        viewModelScope.launch {
            val q = _lexiconQuery.value
            val filter = _lexiconFilter.value
            val activeBook = repo.profile.value.activeBook
            val bookFilter = if (q.isBlank() && filter == WordListFilter.ALL) activeBook else null
            _lexiconWords.value = repo.searchLexicon(q, bookFilter, filter)
            _lexiconRoots.value = repo.getRootsWithProgress(q)
            _lexiconSynonyms.value = repo.getSynonymGroups(activeBook, q)
        }
    }

    fun switchBook(book: ExamBook) {
        viewModelScope.launch {
            repo.updateProfileSettings { it.copy(activeBook = book) }
            refreshLexiconLists()
        }
    }

    fun setStrategy(strategy: PresentationStrategy) {
        viewModelScope.launch {
            repo.updateProfileSettings { it.copy(strategy = strategy) }
        }
    }

    fun setStudyMode(mode: StudyMode) {
        viewModelScope.launch {
            repo.updateProfileSettings { it.copy(studyMode = mode) }
        }
    }

    fun updateGoals(dailyNew: Int, dailyReview: Int, desiredRetention: Double) {
        viewModelScope.launch {
            repo.updateProfileSettings {
                it.copy(
                    dailyNewGoal = dailyNew.coerceIn(5, 100),
                    dailyReviewCap = dailyReview.coerceIn(20, 300),
                    desiredRetention = desiredRetention.coerceIn(0.80, 0.95)
                )
            }
        }
    }

    fun updateAudioSettings(accentUk: Boolean, speechRate: Float, autoSpeak: Boolean) {
        viewModelScope.launch {
            repo.updateProfileSettings {
                it.copy(accentUk = accentUk, speechRate = speechRate, autoSpeak = autoSpeak)
            }
            tts.applySettings(accentUk, speechRate)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repo.updateProfileSettings { it.copy(themeMode = mode) }
        }
    }

    fun speakWord(word: String) {
        val prof = profile.value
        tts.applySettings(prof.accentUk, prof.speechRate)
        tts.speak(word)
    }

    fun inspectWord(wordId: Long) {
        viewModelScope.launch {
            _inspectedWord.value = repo.getWordRichContext(wordId)
        }
    }

    fun closeWordInspect() {
        _inspectedWord.value = null
    }

    fun inspectRoot(rootId: Long) {
        viewModelScope.launch {
            _inspectedRoot.value = repo.getRootDetail(rootId)
        }
    }

    fun closeRootInspect() {
        _inspectedRoot.value = null
    }

    fun inspectChapter(chapter: BookChapter) {
        viewModelScope.launch {
            val words = repo.getChapterWordsWithProgress(chapter.book, chapter.chapterIndex)
            _inspectedChapter.value = chapter to words
        }
    }

    fun closeChapterInspect() {
        _inspectedChapter.value = null
    }

    fun toggleBookmark(wordId: Long) {
        viewModelScope.launch {
            val next = repo.toggleBookmark(wordId)
            _inspectedWord.update { ctx ->
                if (ctx?.word?.id == wordId) {
                    val p = ctx.progress?.copy(isBookmarked = next)
                    ctx.copy(progress = p)
                } else ctx
            }
            _studyUi.update { st ->
                val cur = st.currentRichContext
                if (cur?.word?.id == wordId) {
                    val p = cur.progress?.copy(isBookmarked = next) ?: UserWordProgress(
                        wordId = wordId,
                        state = com.lexipulse.vocab.domain.FsrsState.NEW,
                        stability = 0.0,
                        difficulty = 5.0,
                        reps = 0,
                        lapses = 0,
                        lastReviewEpochMs = 0L,
                        dueEpochMs = 0L,
                        isBookmarked = next,
                        isLeech = false,
                        totalCorrect = 0,
                        totalAttempts = 0
                    )
                    st.copy(currentRichContext = cur.copy(progress = p))
                } else st
            }
            refreshLexiconLists()
        }
    }

    fun startDailyStudySession() {
        viewModelScope.launch {
            val queue = repo.buildDailyStudySession()
            launchSession("今日科学记背 · ${profile.value.activeBook.shortLabel}", queue)
        }
    }

    fun startChapterSession(chapterIndex: Int) {
        viewModelScope.launch {
            _inspectedChapter.value = null
            val queue = repo.buildChapterStudySession(chapterIndex)
            launchSession("第 $chapterIndex 关 · 单元闯关", queue)
        }
    }

    fun startRootSession(rootId: Long) {
        viewModelScope.launch {
            _inspectedRoot.value = null
            val queue = repo.buildRootStudySession(rootId)
            launchSession("词根家族工坊", queue)
        }
    }

    fun startSpecialDrill(filter: WordListFilter) {
        viewModelScope.launch {
            val queue = repo.buildSpecialDrillSession(filter)
            if (queue.isEmpty()) {
                _snackMessage.value = "暂无满足「${filter.labelZh}」条件的词汇"
                return@launch
            }
            launchSession("${filter.labelZh}专项突破", queue)
        }
    }

    fun startSynonymGroupSession(group: SynonymGroup) {
        viewModelScope.launch {
            val ids = group.members.map { it.wordId }
            val queue = repo.buildWordIdsSession(ids, "易混辨析")
            launchSession("辨析：${group.title}", queue)
        }
    }

    fun retryWeakWordsFromSummary() {
        val weakIds = _studyUi.value.summary?.weakWordIds.orEmpty()
        if (weakIds.isEmpty()) return
        viewModelScope.launch {
            val queue = repo.buildWordIdsSession(weakIds, "错词复盘")
            launchSession("本轮薄弱词强效复盘", queue)
        }
    }

    private suspend fun launchSession(title: String, queue: List<StudyQueueItem>) {
        if (queue.isEmpty()) {
            _snackMessage.value = "当前词库暂无可学习条目"
            return
        }
        val now = System.currentTimeMillis()
        _studyUi.value = StudyUiState(
            isActive = true,
            sessionTitle = title,
            queue = queue,
            currentIndex = 0,
            totalInitialCount = queue.size,
            sessionStartedMs = now,
            cardShownMs = now
        )
        _activeRoute.value = ActiveRoute.STUDY_SESSION
        prepareCurrentCard()
    }

    private suspend fun prepareCurrentCard() {
        val st = _studyUi.value
        val item = st.queue.getOrNull(st.currentIndex)
        if (item == null) {
            finalizeStudySession()
            return
        }
        val q = repo.buildQuestionForItem(item)
        val ctx = repo.getWordRichContext(item.word.id)
        val previews = FsrsScheduler.previewIntervals(
            current = item.progress,
            wordId = item.word.id,
            nowMs = System.currentTimeMillis(),
            desiredRetention = profile.value.desiredRetention
        )
        val isAutoSpeak = profile.value.autoSpeak &&
            (q.quizType == QuizType.LEARN_INTRO ||
                q.quizType == QuizType.AUDIO_TO_WORD ||
                q.quizType == QuizType.RECOGNIZE_EN_TO_ZH)
        if (isAutoSpeak) {
            speakWord(item.word.word)
        }
        _studyUi.update {
            it.copy(
                currentQuestion = q,
                currentRichContext = ctx,
                intervalPreviews = previews,
                selectedOptionIndex = null,
                spellingInput = "",
                usedTileIndices = emptyList(),
                spellingFeedback = null,
                isAnswerSubmitted = false,
                isCurrentCorrect = true,
                recommendedRating = FsrsRating.GOOD,
                showHint = false,
                flashcardFlipped = false,
                cardShownMs = System.currentTimeMillis(),
                toastXp = null
            )
        }
    }

    fun startQuizAfterIntro() {
        val st = _studyUi.value
        val item = st.queue.getOrNull(st.currentIndex) ?: return
        viewModelScope.launch {
            val q = repo.buildQuizQuestionForMode(item.word, QuizType.RECOGNIZE_EN_TO_ZH)
            _studyUi.update {
                it.copy(
                    currentQuestion = q,
                    selectedOptionIndex = null,
                    isAnswerSubmitted = false,
                    showHint = false,
                    cardShownMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun toggleHint() {
        _studyUi.update { it.copy(showHint = !it.showHint) }
    }

    fun flipFlashcard() {
        _studyUi.update {
            val flipped = !it.flashcardFlipped
            it.copy(
                flashcardFlipped = flipped,
                isAnswerSubmitted = flipped,
                isCurrentCorrect = true,
                recommendedRating = FsrsRating.GOOD
            )
        }
        _studyUi.value.currentQuestion?.word?.word?.let { speakWord(it) }
    }

    fun submitOptionAnswer(optionIndex: Int) {
        val st = _studyUi.value
        val q = st.currentQuestion ?: return
        if (st.isAnswerSubmitted) return

        val isCorrect = optionIndex == q.correctIndex
        val elapsed = (System.currentTimeMillis() - st.cardShownMs).coerceAtLeast(300L)
        val rec = FsrsScheduler.recommendRating(isCorrect, elapsed, st.showHint)

        speakWord(q.word.word)
        _studyUi.update {
            it.copy(
                selectedOptionIndex = optionIndex,
                isAnswerSubmitted = true,
                isCurrentCorrect = isCorrect,
                recommendedRating = rec
            )
        }
    }

    fun tapSpellingTile(tileIndex: Int) {
        val st = _studyUi.value
        val q = st.currentQuestion ?: return
        if (st.isAnswerSubmitted || tileIndex in st.usedTileIndices) return
        val ch = q.letterTiles.getOrNull(tileIndex) ?: return
        _studyUi.update {
            it.copy(
                spellingInput = it.spellingInput + ch,
                usedTileIndices = it.usedTileIndices + tileIndex
            )
        }
    }

    fun backspaceSpellingTile() {
        val st = _studyUi.value
        if (st.isAnswerSubmitted || st.spellingInput.isEmpty()) return
        _studyUi.update {
            it.copy(
                spellingInput = it.spellingInput.dropLast(1),
                usedTileIndices = if (it.usedTileIndices.isNotEmpty()) it.usedTileIndices.dropLast(1) else emptyList()
            )
        }
    }

    fun updateSpellingText(text: String) {
        val st = _studyUi.value
        if (st.isAnswerSubmitted) return
        _studyUi.update { it.copy(spellingInput = text.filter { ch -> ch.isLetter() }.take(24), usedTileIndices = emptyList()) }
    }

    fun submitSpellingAnswer() {
        val st = _studyUi.value
        val q = st.currentQuestion ?: return
        if (st.isAnswerSubmitted) return

        val (isCorrect, diff) = AssessmentEngine.evaluateSpelling(st.spellingInput, q.spellingTarget)
        val elapsed = (System.currentTimeMillis() - st.cardShownMs).coerceAtLeast(500L)
        val rec = FsrsScheduler.recommendRating(isCorrect, elapsed, st.showHint)

        speakWord(q.word.word)
        _studyUi.update {
            it.copy(
                spellingFeedback = diff,
                isAnswerSubmitted = true,
                isCurrentCorrect = isCorrect,
                recommendedRating = rec
            )
        }
    }

    fun submitFsrsRating(rating: FsrsRating) {
        val st = _studyUi.value
        val item = st.queue.getOrNull(st.currentIndex) ?: return
        val q = st.currentQuestion ?: return
        val isCorrect = if (rating == FsrsRating.AGAIN) false else st.isCurrentCorrect
        val elapsed = (System.currentTimeMillis() - st.cardShownMs).coerceAtLeast(400L)
        val nextCombo = if (isCorrect) st.combo + 1 else 0
        val nextMaxCombo = maxOf(st.maxCombo, nextCombo)

        viewModelScope.launch {
            val res = repo.commitReviewAnswer(
                word = item.word,
                rating = rating,
                quizType = q.quizType,
                isCorrect = isCorrect,
                responseTimeMs = elapsed,
                combo = nextCombo
            )

            // Intra-session consolidation re-queue if user forgot ("AGAIN") and queue isn't huge
            val updatedQueue = st.queue.toMutableList()
            val shouldRequeue = rating == FsrsRating.AGAIN && updatedQueue.size < st.totalInitialCount + 10
            if (shouldRequeue) {
                val insertAt = (st.currentIndex + 4).coerceAtMost(updatedQueue.size)
                updatedQueue.add(
                    insertAt,
                    item.copy(
                        progress = res.updatedProgress,
                        isNewIntro = false,
                        reasonBadge = "错词即时回炉巩固"
                    )
                )
            }

            val nextWeak = if (!isCorrect) st.weakWordIds + item.word.id else st.weakWordIds
            val nextBadges = (st.newlyUnlockedBadges + res.newlyUnlockedBadges).distinctBy { it.id }

            _studyUi.update {
                it.copy(
                    queue = updatedQueue,
                    currentIndex = it.currentIndex + 1,
                    combo = nextCombo,
                    maxCombo = nextMaxCombo,
                    correctCount = it.correctCount + if (isCorrect) 1 else 0,
                    answeredCount = it.answeredCount + 1,
                    newLearnedCount = it.newLearnedCount + if (item.isNewIntro) 1 else 0,
                    reviewCompletedCount = it.reviewCompletedCount + if (!item.isNewIntro) 1 else 0,
                    sessionXpEarned = it.sessionXpEarned + res.xpEarned,
                    weakWordIds = nextWeak,
                    newlyUnlockedBadges = nextBadges,
                    toastXp = "+${res.xpEarned} XP"
                )
            }
            prepareCurrentCard()
        }
    }

    private fun finalizeStudySession() {
        val st = _studyUi.value
        val dur = ((System.currentTimeMillis() - st.sessionStartedMs) / 1000L).toInt().coerceAtLeast(1)
        val summary = SessionSummary(
            totalAnswered = st.answeredCount,
            correctCount = st.correctCount,
            newLearnedCount = st.newLearnedCount,
            reviewCompletedCount = st.reviewCompletedCount,
            maxCombo = st.maxCombo,
            xpEarned = st.sessionXpEarned,
            durationSeconds = dur,
            weakWordIds = st.weakWordIds.toList(),
            newlyUnlockedBadges = st.newlyUnlockedBadges
        )
        _studyUi.update { it.copy(summary = summary, currentQuestion = null) }
    }

    fun exitStudySession() {
        _studyUi.value = StudyUiState()
        _activeRoute.value = ActiveRoute.MAIN_TABS
        viewModelScope.launch {
            repo.refreshAllState()
            refreshLexiconLists()
        }
    }

    fun openMiniGame(route: ActiveRoute) {
        _activeRoute.value = route
    }

    fun closeMiniGame() {
        _activeRoute.value = ActiveRoute.MAIN_TABS
        viewModelScope.launch { repo.refreshAllState() }
    }

    suspend fun loadBlitzQuestions(): List<QuizQuestion> =
        repo.getBlitzQuestions(profile.value.activeBook, 50)

    suspend fun loadDuelQuestions(): List<Pair<QuizQuestion, SynonymGroup?>> =
        repo.getConfusableDuelQuestions(profile.value.activeBook, 10)

    suspend fun loadRootForgeRounds(): List<VocabRepository.RootForgeRound> =
        repo.getRootForgeRounds(8)

    suspend fun recordMiniGameFinish(gameType: String, score: Int, bestCombo: Int, accuracy: Float): Int =
        repo.finishMiniGame(gameType, score, bestCombo, accuracy)

    suspend fun getBestGameScore(gameType: String): Int =
        repo.getBestGameScore(gameType)

    fun claimQuest(questId: String) {
        viewModelScope.launch {
            val xp = repo.claimDailyQuest(questId)
            if (xp > 0) {
                _snackMessage.value = "任务完成！获得 +$xp 学术经验"
            }
        }
    }

    fun consumeSnackMessage() {
        _snackMessage.value = null
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            repo.resetAllProgress()
            refreshLexiconLists()
            _snackMessage.value = "学习数据已重置"
        }
    }

    fun readEcdicLicense(): String = repo.readEcdicLicenseText(getApplication())

    fun defaultBackupFileName(): String = repo.defaultBackupFileName()

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            repo.exportToUri(uri).fold(
                onSuccess = { meta ->
                    _snackMessage.value = "备份成功：已保存 ${meta.wordCount} 词与 ${meta.reviewLogCount} 条历史记录"
                },
                onFailure = { err ->
                    _snackMessage.value = "备份导出失败：${err.message ?: "未知错误"}"
                }
            )
        }
    }

    fun triggerManualAutoBackup() {
        viewModelScope.launch {
            repo.runAutoBackupIfEnabled(force = true).fold(
                onSuccess = { loc ->
                    _snackMessage.value = if (loc != null) "已保存本地防卸载备份：$loc" else "当前设备不支持自动备份至下载目录"
                },
                onFailure = { err ->
                    _snackMessage.value = "本地自动备份失败：${err.message ?: "未知错误"}"
                }
            )
        }
    }

    fun prepareShareBackup(onReady: (Uri) -> Unit) {
        viewModelScope.launch {
            repo.prepareShareBackupUri().fold(
                onSuccess = onReady,
                onFailure = { err ->
                    _snackMessage.value = "生成分享文件失败：${err.message ?: "未知错误"}"
                }
            )
        }
    }

    fun loadBackupForPreview(uri: Uri) {
        viewModelScope.launch {
            repo.parseBackupFromUri(uri).fold(
                onSuccess = { env ->
                    _pendingRestoreEnvelope.value = env
                },
                onFailure = { err ->
                    _snackMessage.value = "无法恢复：${err.message ?: "备份文件无效"}"
                }
            )
        }
    }

    fun dismissRestorePreview() {
        _pendingRestoreEnvelope.value = null
    }

    fun confirmRestore(mode: RestoreMode) {
        val env = _pendingRestoreEnvelope.value ?: return
        viewModelScope.launch {
            repo.restoreFromEnvelope(env, mode).fold(
                onSuccess = { res ->
                    _pendingRestoreEnvelope.value = null
                    refreshLexiconLists()
                    _snackMessage.value = "恢复成功（${res.mode.labelZh}）：共 ${res.restoredWords} 词、${res.restoredLogs} 条流水、${res.restoredDays} 天记录"
                },
                onFailure = { err ->
                    _pendingRestoreEnvelope.value = null
                    _snackMessage.value = "恢复失败：${err.message ?: "写入本地数据库出错"}"
                }
            )
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAutoBackupEnabled(enabled)
            _snackMessage.value = if (enabled) "已开启防卸载自动备份（下载/LexiPulse）" else "已关闭自动备份"
        }
    }

    fun openHistorySheet() {
        _showHistorySheet.value = true
    }

    fun closeHistorySheet() {
        _showHistorySheet.value = false
    }
}
