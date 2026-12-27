package com.lexipulse.vocab.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun samplePayload(
        wordId: Long = 101L,
        wordLower: String = "provide",
        xp: Int = 240,
        lastReviewMs: Long = 1_700_000_000_000L
    ) = LearningBackupPayload(
        profile = BackupProfileDto(
            activeBook = ExamBook.CET6.code,
            strategy = PresentationStrategy.SCIENTIFIC_CLUSTER.code,
            studyMode = StudyMode.SMART_LADDER.code,
            dailyNewGoal = 30,
            dailyReviewCap = 100,
            desiredRetention = 0.93,
            accentUk = true,
            speechRate = 0.9,
            autoSpeak = false,
            themeMode = ThemeMode.DARK.code,
            xp = xp,
            streakDays = 5,
            longestStreak = 9,
            lastCheckInDay = 20010L,
            freezeShields = 2
        ),
        wordProgress = listOf(
            BackupWordProgressDto(
                wordId = wordId,
                wordLower = wordLower,
                state = FsrsState.REVIEW.code,
                stability = 14.5,
                difficulty = 4.25,
                reps = 4,
                lapses = 0,
                lastReviewEpochMs = lastReviewMs,
                dueEpochMs = lastReviewMs + 14L * FsrsScheduler.DAY_MS,
                isBookmarked = true,
                isLeech = false,
                totalCorrect = 4,
                totalAttempts = 4
            )
        ),
        reviewLogs = listOf(
            BackupReviewLogDto(
                wordId = wordId,
                wordLower = wordLower,
                rating = FsrsRating.GOOD.grade,
                quizType = QuizType.RECOGNIZE_EN_TO_ZH.code,
                isCorrect = true,
                responseTimeMs = 2450L,
                stabilityAfter = 14.5,
                timestampMs = lastReviewMs
            )
        ),
        dailyStats = listOf(
            BackupDailyStatsDto(
                dayEpoch = 20010L,
                newCount = 12,
                reviewCount = 8,
                correctCount = 18,
                totalCount = 20,
                xpEarned = 240,
                studySeconds = 360
            )
        ),
        achievements = listOf(
            BackupAchievementDto("first_seed", lastReviewMs - 1000L)
        ),
        claimedQuests = listOf(
            BackupClaimedQuestDto(20010L, "quest_daily_20")
        ),
        gameScores = listOf(
            BackupGameScoreDto("BLITZ", 180, 9, 0.88, lastReviewMs)
        )
    )

    @Test
    fun encodeAndDecode_roundTripsAllCategoriesWithValidSha256() {
        val payload = samplePayload()
        val json = BackupCodec.encode(
            payload = payload,
            exportedAtMs = 1_700_000_050_000L,
            deviceLabel = "Pixel 9",
            appVersionName = "1.0.0"
        )
        val result = BackupCodec.decodeAndVerify(json)
        assertTrue("Expected decode success, got: ${result.exceptionOrNull()}", result.isSuccess)
        val env = result.getOrThrow()
        assertEquals(BackupCodec.APP_ID, env.appId)
        assertEquals(1, env.summary.wordCount)
        assertEquals(1, env.summary.reviewLogCount)
        assertEquals(1, env.summary.studyDayCount)
        assertEquals(1, env.summary.achievementCount)
        assertEquals(240, env.summary.xp)
        assertEquals(1, env.payload.gameScores.size)
        assertEquals(1, env.payload.claimedQuests.size)
        assertEquals(0.93, env.payload.profile.desiredRetention, 1e-6)
    }

    @Test
    fun decodeAndVerify_rejectsTamperedChecksumAndWrongAppId() {
        val json = BackupCodec.encode(samplePayload(), 1_700_000_050_000L, "Test", "1.0.0")
        val tampered = json.replace("\"xp\": 240", "\"xp\": 9999")
        val tamperedRes = BackupCodec.decodeAndVerify(tampered)
        assertTrue(tamperedRes.isFailure)
        assertTrue(tamperedRes.exceptionOrNull()?.message?.contains("SHA-256") == true)

        val wrongApp = json.replace(BackupCodec.APP_ID, "com.other.app")
        val wrongAppRes = BackupCodec.decodeAndVerify(wrongApp)
        assertTrue(wrongAppRes.isFailure)
    }

    @Test
    fun remapToLocalSnapshot_prefersWordLowerOverShiftedId() {
        val incoming = samplePayload(wordId = 9999L, wordLower = "provide")
        val mapped = BackupMerger.remapToLocalSnapshot(
            incoming = incoming,
            wordLowerToId = mapOf("provide" to 42L),
            validWordIds = setOf(42L)
        )
        assertEquals(1, mapped.wordProgress.size)
        assertEquals(42L, mapped.wordProgress.first().wordId)
        assertEquals(42L, mapped.reviewLogs.first().wordId)
    }

    @Test
    fun merge_keepsNewerWordStateUnionsBookmarksAndDedupesLogs() {
        val olderTs = 1_700_000_000_000L
        val newerTs = 1_700_000_500_000L
        val localWord = UserWordProgress(
            wordId = 42L,
            state = FsrsState.LEARNING,
            stability = 1.2,
            difficulty = 6.0,
            reps = 1,
            lapses = 0,
            lastReviewEpochMs = olderTs,
            dueEpochMs = olderTs + 600_000L,
            isBookmarked = true,
            isLeech = false,
            totalCorrect = 1,
            totalAttempts = 2
        )
        val localLog = ReviewLogEntry(1L, 42L, FsrsRating.HARD, QuizType.RECOGNIZE_EN_TO_ZH, true, 1200L, 1.2, olderTs)
        val local = LocalProgressSnapshot(
            profile = UserProfile(activeBook = ExamBook.CET4, xp = 100, streakDays = 2, longestStreak = 3, lastCheckInDay = 20009L, freezeShields = 1),
            wordProgress = listOf(localWord),
            reviewLogs = listOf(localLog),
            dailyStats = listOf(DailyStats(20010L, 15, 2, 14, 17, 150, 200)),
            achievements = listOf(AchievementUnlockRecord("first_seed", olderTs)),
            claimedQuests = listOf(ClaimedQuestRecord(20010L, "quest_daily_20")),
            gameScores = listOf(GameScoreRecord("BLITZ", 100, 5, 0.8f, olderTs))
        )

        val incoming = BackupMerger.remapToLocalSnapshot(
            incoming = samplePayload(wordId = 42L, wordLower = "provide", xp = 240, lastReviewMs = newerTs),
            wordLowerToId = mapOf("provide" to 42L),
            validWordIds = setOf(42L)
        ).let { snap ->
            // Include duplicate of localLog to verify deduplication
            snap.copy(reviewLogs = snap.reviewLogs + localLog)
        }

        val merged = BackupMerger.merge(local, incoming, RestoreMode.MERGE)
        val wp = merged.wordProgress.single()
        assertEquals(FsrsState.REVIEW, wp.state)
        assertEquals(14.5, wp.stability, 1e-6)
        assertTrue("Bookmark union must stay true", wp.isBookmarked)
        assertEquals(4, wp.totalAttempts)
        assertEquals(2, merged.reviewLogs.size)
        // Daily stats takes max of each counter
        val ds = merged.dailyStats.single()
        assertEquals(15, ds.newCount)
        assertEquals(8, ds.reviewCount)
        assertEquals(240, ds.xpEarned)
        // Existing non-fresh local keeps local activeBook preference while merging xp/streak
        assertEquals(ExamBook.CET4, merged.profile.activeBook)
        assertEquals(240, merged.profile.xp)
        assertEquals(5, merged.profile.streakDays)
        assertEquals(9, merged.profile.longestStreak)
    }

    @Test
    fun merge_freshLocalAdoptsIncomingPreferencesAndReplaceOverwritesAll() {
        val freshLocal = LocalProgressSnapshot(
            profile = UserProfile(activeBook = ExamBook.CET4, xp = 0, streakDays = 0, longestStreak = 0, lastCheckInDay = 0L, freezeShields = 1),
            wordProgress = emptyList(),
            reviewLogs = emptyList(),
            dailyStats = emptyList(),
            achievements = emptyList(),
            claimedQuests = emptyList(),
            gameScores = emptyList()
        )
        val incoming = BackupMerger.remapToLocalSnapshot(
            incoming = samplePayload(wordId = 42L, wordLower = "provide"),
            wordLowerToId = mapOf("provide" to 42L),
            validWordIds = setOf(42L)
        )
        val mergedFresh = BackupMerger.merge(freshLocal, incoming, RestoreMode.MERGE)
        assertEquals(ExamBook.CET6, mergedFresh.profile.activeBook)
        assertEquals(ThemeMode.DARK, mergedFresh.profile.themeMode)
        assertFalse(mergedFresh.profile.autoSpeak)

        val nonEmptyLocal = freshLocal.copy(
            profile = UserProfile(activeBook = ExamBook.KY, xp = 999, streakDays = 20, longestStreak = 20, lastCheckInDay = 20020L, freezeShields = 3),
            wordProgress = listOf(UserWordProgress(1L, FsrsState.REVIEW, 20.0, 4.0, 5, 0, 100L, 200L, false, false, 5, 5))
        )
        val replaced = BackupMerger.merge(nonEmptyLocal, incoming, RestoreMode.REPLACE)
        assertEquals(ExamBook.CET6, replaced.profile.activeBook)
        assertEquals(240, replaced.profile.xp)
        assertEquals(listOf(42L), replaced.wordProgress.map { it.wordId })
    }
}
