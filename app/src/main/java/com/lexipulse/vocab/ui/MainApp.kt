package com.lexipulse.vocab.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lexipulse.vocab.domain.UserWordProgress
import com.lexipulse.vocab.ui.components.BackupRestoreDialog
import com.lexipulse.vocab.ui.components.ChapterDetailBottomSheet
import com.lexipulse.vocab.ui.components.LearningHistoryBottomSheet
import com.lexipulse.vocab.ui.components.RootConstellationBottomSheet
import com.lexipulse.vocab.ui.components.ScienceGuideDialog
import com.lexipulse.vocab.ui.components.WordDetailBottomSheet
import com.lexipulse.vocab.ui.screens.ArenaScreen
import com.lexipulse.vocab.ui.screens.ConfusableDuelScreen
import com.lexipulse.vocab.ui.screens.HomeScreen
import com.lexipulse.vocab.ui.screens.LexiconScreen
import com.lexipulse.vocab.ui.screens.RootForgeScreen
import com.lexipulse.vocab.ui.screens.StatsProfileScreen
import com.lexipulse.vocab.ui.screens.StudySessionScreen
import com.lexipulse.vocab.ui.screens.WordBlitzScreen
import com.lexipulse.vocab.ui.theme.LexiPulseTheme
import com.lexipulse.vocab.ui.viewmodel.ActiveRoute
import com.lexipulse.vocab.ui.viewmodel.LexiPulseViewModel

@Composable
fun LexiPulseApp(vm: LexiPulseViewModel) {
    val profile by vm.profile.collectAsState()
    val isInitializing by vm.isInitializing.collectAsState()
    val selectedTab by vm.selectedTab.collectAsState()
    val activeRoute by vm.activeRoute.collectAsState()
    val overview by vm.todayOverview.collectAsState()
    val bookSummaries by vm.allBookSummaries.collectAsState()
    val chapters by vm.chapters.collectAsState()
    val studyUi by vm.studyUi.collectAsState()

    val lexiconSubTab by vm.lexiconSubTab.collectAsState()
    val lexiconQuery by vm.lexiconQuery.collectAsState()
    val lexiconFilter by vm.lexiconFilter.collectAsState()
    val lexiconWords by vm.lexiconWords.collectAsState()
    val lexiconRoots by vm.lexiconRoots.collectAsState()
    val lexiconSynonyms by vm.lexiconSynonyms.collectAsState()

    val achievements by vm.achievements.collectAsState()
    val dailyQuests by vm.dailyQuests.collectAsState()
    val heatmapStats by vm.heatmapStats.collectAsState()
    val forecastCounts by vm.forecastCounts.collectAsState()
    val recentGameScores by vm.recentGameScores.collectAsState()
    val progressMap by vm.progressMap.collectAsState()
    val backupStatus by vm.backupStatus.collectAsState()
    val allDailyHistory by vm.allDailyHistory.collectAsState()
    val recentReviewHistory by vm.recentReviewHistory.collectAsState()
    val pendingRestoreEnvelope by vm.pendingRestoreEnvelope.collectAsState()
    val showHistorySheet by vm.showHistorySheet.collectAsState()

    val inspectedWord by vm.inspectedWord.collectAsState()
    val inspectedRoot by vm.inspectedRoot.collectAsState()
    val inspectedChapter by vm.inspectedChapter.collectAsState()
    val snackMessage by vm.snackMessage.collectAsState()
    val ttsStatus by vm.tts.statusMessage.collectAsState()

    val context = LocalContext.current
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            vm.exportBackupToUri(uri)
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.loadBackupForPreview(uri)
        }
    }

    var showScienceGuide by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackMessage) {
        val msg = snackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeSnackMessage()
    }

    LexiPulseTheme(themeMode = profile.themeMode) {
        if (isInitializing) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(40.dp))
                    Text("正在初始化离线科学词库…", style = MaterialTheme.typography.titleMedium)
                }
            }
            return@LexiPulseTheme
        }

        when (activeRoute) {
            ActiveRoute.STUDY_SESSION -> {
                BackHandler { vm.exitStudySession() }
                StudySessionScreen(
                    uiState = studyUi,
                    profile = profile,
                    onExit = vm::exitStudySession,
                    onSpeak = vm::speakWord,
                    onToggleBookmark = vm::toggleBookmark,
                    onStartQuizAfterIntro = vm::startQuizAfterIntro,
                    onFlipFlashcard = vm::flipFlashcard,
                    onToggleHint = vm::toggleHint,
                    onSelectOption = vm::submitOptionAnswer,
                    onTapSpellingTile = vm::tapSpellingTile,
                    onBackspaceSpelling = vm::backspaceSpellingTile,
                    onUpdateSpellingText = vm::updateSpellingText,
                    onSubmitSpelling = vm::submitSpellingAnswer,
                    onSubmitRating = vm::submitFsrsRating,
                    onRetryWeakWords = vm::retryWeakWordsFromSummary,
                    onInspectWord = vm::inspectWord,
                    onInspectRoot = vm::inspectRoot
                )
            }

            ActiveRoute.WORD_BLITZ -> {
                BackHandler { vm.closeMiniGame() }
                WordBlitzScreen(
                    loadQuestions = vm::loadBlitzQuestions,
                    getBestScore = vm::getBestGameScore,
                    onFinishScore = vm::recordMiniGameFinish,
                    onSpeak = vm::speakWord,
                    onExit = vm::closeMiniGame
                )
            }

            ActiveRoute.CONFUSABLE_DUEL -> {
                BackHandler { vm.closeMiniGame() }
                ConfusableDuelScreen(
                    loadQuestions = vm::loadDuelQuestions,
                    onFinishScore = vm::recordMiniGameFinish,
                    onSpeak = vm::speakWord,
                    onExit = vm::closeMiniGame
                )
            }

            ActiveRoute.ROOT_FORGE -> {
                BackHandler { vm.closeMiniGame() }
                RootForgeScreen(
                    loadRounds = vm::loadRootForgeRounds,
                    onFinishScore = vm::recordMiniGameFinish,
                    onSpeak = vm::speakWord,
                    onExit = vm::closeMiniGame
                )
            }

            ActiveRoute.MAIN_TABS -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { vm.selectTab(0) },
                                icon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                                label = { Text("今日学习") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { vm.selectTab(1) },
                                icon = { Icon(Icons.Rounded.AccountTree, contentDescription = null) },
                                label = { Text("词脉图谱") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { vm.selectTab(2) },
                                icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                                label = { Text("趣味挑战") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { vm.selectTab(3) },
                                icon = { Icon(Icons.Rounded.AutoGraph, contentDescription = null) },
                                label = { Text("统计与我") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                profile = profile,
                                overview = overview,
                                bookSummaries = bookSummaries,
                                chapters = chapters,
                                onSelectBook = vm::switchBook,
                                onSelectStrategy = vm::setStrategy,
                                onStartDailyStudy = vm::startDailyStudySession,
                                onStartSpecialDrill = vm::startSpecialDrill,
                                onInspectChapter = vm::inspectChapter,
                                onOpenScienceGuide = { showScienceGuide = true }
                            )
                            1 -> LexiconScreen(
                                subTab = lexiconSubTab,
                                query = lexiconQuery,
                                filter = lexiconFilter,
                                words = lexiconWords,
                                roots = lexiconRoots,
                                synonyms = lexiconSynonyms,
                                chapters = chapters,
                                onSelectSubTab = vm::selectLexiconSubTab,
                                onQueryChange = vm::updateLexiconQuery,
                                onFilterChange = vm::updateLexiconFilter,
                                onWordClick = vm::inspectWord,
                                onRootClick = vm::inspectRoot,
                                onSpeak = vm::speakWord,
                                onStartSynonymSession = vm::startSynonymGroupSession,
                                onInspectChapter = vm::inspectChapter
                            )
                            2 -> ArenaScreen(
                                activeBook = profile.activeBook,
                                dailyQuests = dailyQuests,
                                recentScores = recentGameScores,
                                onClaimQuest = vm::claimQuest,
                                onLaunchGame = vm::openMiniGame
                            )
                            else -> StatsProfileScreen(
                                profile = profile,
                                overview = overview,
                                bookSummaries = bookSummaries,
                                achievements = achievements,
                                heatmapStats = heatmapStats,
                                forecastCounts = forecastCounts,
                                backupStatus = backupStatus,
                                ttsStatus = ttsStatus,
                                licenseText = remember { vm.readEcdicLicense() },
                                onSetStudyMode = vm::setStudyMode,
                                onUpdateGoals = vm::updateGoals,
                                onUpdateAudio = vm::updateAudioSettings,
                                onSetThemeMode = vm::setThemeMode,
                                onOpenScienceGuide = { showScienceGuide = true },
                                onToggleAutoBackup = vm::setAutoBackupEnabled,
                                onExportBackup = {
                                    exportBackupLauncher.launch(vm.defaultBackupFileName())
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onShareBackup = {
                                    vm.prepareShareBackup { shareUri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, shareUri)
                                            putExtra(Intent.EXTRA_SUBJECT, "词脉背单词学习记录备份")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "分享备份文件到新手机"))
                                    }
                                },
                                onOpenHistory = vm::openHistorySheet,
                                onResetProgress = vm::resetAllProgress
                            )
                        }
                    }
                }
            }
        }

        // Global Modals
        inspectedWord?.let { ctx ->
            WordDetailBottomSheet(
                context = ctx,
                onDismiss = vm::closeWordInspect,
                onSpeak = vm::speakWord,
                onToggleBookmark = vm::toggleBookmark,
                onWordClick = vm::inspectWord,
                onRootClick = vm::inspectRoot
            )
        }

        inspectedRoot?.let { rwp ->
            RootConstellationBottomSheet(
                rootWithProgress = rwp,
                progressMap = progressMap,
                onDismiss = vm::closeRootInspect,
                onWordClick = vm::inspectWord,
                onStartRootSession = vm::startRootSession
            )
        }

        inspectedChapter?.let { (ch, words) ->
            ChapterDetailBottomSheet(
                chapter = ch,
                words = words,
                onDismiss = vm::closeChapterInspect,
                onWordClick = vm::inspectWord,
                onStartChapter = vm::startChapterSession
            )
        }

        if (showScienceGuide) {
            ScienceGuideDialog(onDismiss = { showScienceGuide = false })
        }

        pendingRestoreEnvelope?.let { env ->
            BackupRestoreDialog(
                envelope = env,
                onConfirm = vm::confirmRestore,
                onDismiss = vm::dismissRestorePreview
            )
        }

        if (showHistorySheet) {
            LearningHistoryBottomSheet(
                dailyHistory = allDailyHistory,
                reviewHistory = recentReviewHistory,
                onDismiss = vm::closeHistorySheet,
                onWordClick = { wordId ->
                    vm.closeHistorySheet()
                    vm.inspectWord(wordId)
                }
            )
        }
    }
}
