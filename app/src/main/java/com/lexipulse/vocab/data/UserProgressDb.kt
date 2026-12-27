package com.lexipulse.vocab.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lexipulse.vocab.domain.AchievementUnlockRecord
import com.lexipulse.vocab.domain.ClaimedQuestRecord
import com.lexipulse.vocab.domain.DailyStats
import com.lexipulse.vocab.domain.ExamBook
import com.lexipulse.vocab.domain.FsrsRating
import com.lexipulse.vocab.domain.FsrsScheduler
import com.lexipulse.vocab.domain.FsrsState
import com.lexipulse.vocab.domain.GameScoreRecord
import com.lexipulse.vocab.domain.LocalProgressSnapshot
import com.lexipulse.vocab.domain.PresentationStrategy
import com.lexipulse.vocab.domain.QuizType
import com.lexipulse.vocab.domain.ReviewLogEntry
import com.lexipulse.vocab.domain.StudyMode
import com.lexipulse.vocab.domain.ThemeMode
import com.lexipulse.vocab.domain.UserProfile
import com.lexipulse.vocab.domain.UserWordProgress
import java.util.TimeZone

class UserProgressDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE user_word_progress (
                word_id INTEGER PRIMARY KEY,
                state INTEGER NOT NULL,
                stability REAL NOT NULL,
                difficulty REAL NOT NULL,
                reps INTEGER NOT NULL,
                lapses INTEGER NOT NULL,
                last_review_ms INTEGER NOT NULL,
                due_ms INTEGER NOT NULL,
                is_bookmarked INTEGER NOT NULL DEFAULT 0,
                is_leech INTEGER NOT NULL DEFAULT 0,
                total_correct INTEGER NOT NULL DEFAULT 0,
                total_attempts INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_uwp_due ON user_word_progress(due_ms)")
        db.execSQL("CREATE INDEX idx_uwp_state ON user_word_progress(state)")

        db.execSQL(
            """
            CREATE TABLE review_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                word_id INTEGER NOT NULL,
                rating INTEGER NOT NULL,
                quiz_type TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                response_time_ms INTEGER NOT NULL,
                stability_after REAL NOT NULL,
                timestamp_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_rlog_time ON review_logs(timestamp_ms)")

        db.execSQL(
            """
            CREATE TABLE daily_stats (
                day_epoch INTEGER PRIMARY KEY,
                new_count INTEGER NOT NULL,
                review_count INTEGER NOT NULL,
                correct_count INTEGER NOT NULL,
                total_count INTEGER NOT NULL,
                xp_earned INTEGER NOT NULL,
                study_seconds INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE user_profile (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                active_book TEXT NOT NULL,
                strategy TEXT NOT NULL,
                study_mode TEXT NOT NULL,
                daily_new_goal INTEGER NOT NULL,
                daily_review_cap INTEGER NOT NULL,
                desired_retention REAL NOT NULL,
                accent_uk INTEGER NOT NULL,
                speech_rate REAL NOT NULL,
                auto_speak INTEGER NOT NULL,
                theme_mode TEXT NOT NULL,
                xp INTEGER NOT NULL,
                streak_days INTEGER NOT NULL,
                longest_streak INTEGER NOT NULL,
                last_check_in_day INTEGER NOT NULL,
                freeze_shields INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO user_profile (
                id, active_book, strategy, study_mode, daily_new_goal, daily_review_cap,
                desired_retention, accent_uk, speech_rate, auto_speak, theme_mode,
                xp, streak_days, longest_streak, last_check_in_day, freeze_shields
            ) VALUES (1, 'CET4', 'SCIENTIFIC_CLUSTER', 'SMART_LADDER', 20, 80, 0.90, 0, 1.0, 1, 'SYSTEM', 0, 0, 0, 0, 1)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE achievements (
                badge_id TEXT PRIMARY KEY,
                unlocked_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE daily_quests_claimed (
                day_epoch INTEGER NOT NULL,
                quest_id TEXT NOT NULL,
                PRIMARY KEY (day_epoch, quest_id)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE game_scores (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                game_type TEXT NOT NULL,
                score INTEGER NOT NULL,
                best_combo INTEGER NOT NULL,
                accuracy REAL NOT NULL,
                timestamp_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version 1
    }

    fun getUserProfile(): UserProfile {
        val db = readableDatabase
        db.rawQuery(
            """
            SELECT active_book, strategy, study_mode, daily_new_goal, daily_review_cap,
                   desired_retention, accent_uk, speech_rate, auto_speak, theme_mode,
                   xp, streak_days, longest_streak, last_check_in_day, freeze_shields
            FROM user_profile WHERE id = 1
            """.trimIndent(),
            null
        ).use { c ->
            if (!c.moveToFirst()) return UserProfile()
            return UserProfile(
                activeBook = ExamBook.fromCode(c.getString(0)),
                strategy = PresentationStrategy.fromCode(c.getString(1)),
                studyMode = StudyMode.fromCode(c.getString(2)),
                dailyNewGoal = c.getInt(3),
                dailyReviewCap = c.getInt(4),
                desiredRetention = c.getDouble(5),
                accentUk = c.getInt(6) == 1,
                speechRate = c.getFloat(7),
                autoSpeak = c.getInt(8) == 1,
                themeMode = ThemeMode.fromCode(c.getString(9)),
                xp = c.getInt(10),
                streakDays = c.getInt(11),
                longestStreak = c.getInt(12),
                lastCheckInDay = c.getLong(13),
                freezeShields = c.getInt(14)
            )
        }
    }

    fun saveUserProfile(profile: UserProfile) {
        val cv = ContentValues().apply {
            put("id", 1)
            put("active_book", profile.activeBook.code)
            put("strategy", profile.strategy.code)
            put("study_mode", profile.studyMode.code)
            put("daily_new_goal", profile.dailyNewGoal)
            put("daily_review_cap", profile.dailyReviewCap)
            put("desired_retention", profile.desiredRetention)
            put("accent_uk", if (profile.accentUk) 1 else 0)
            put("speech_rate", profile.speechRate)
            put("auto_speak", if (profile.autoSpeak) 1 else 0)
            put("theme_mode", profile.themeMode.code)
            put("xp", profile.xp)
            put("streak_days", profile.streakDays)
            put("longest_streak", profile.longestStreak)
            put("last_check_in_day", profile.lastCheckInDay)
            put("freeze_shields", profile.freezeShields)
        }
        writableDatabase.insertWithOnConflict("user_profile", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllProgressMap(): Map<Long, UserWordProgress> {
        val map = HashMap<Long, UserWordProgress>(512)
        readableDatabase.rawQuery("SELECT $UWP_COLUMNS FROM user_word_progress", null).use { c ->
            while (c.moveToNext()) {
                val p = readProgress(c)
                map[p.wordId] = p
            }
        }
        return map
    }

    fun getProgress(wordId: Long): UserWordProgress? {
        readableDatabase.rawQuery(
            "SELECT $UWP_COLUMNS FROM user_word_progress WHERE word_id = ? LIMIT 1",
            arrayOf(wordId.toString())
        ).use { c ->
            return if (c.moveToFirst()) readProgress(c) else null
        }
    }

    fun upsertProgress(progress: UserWordProgress) {
        val cv = ContentValues().apply {
            put("word_id", progress.wordId)
            put("state", progress.state.code)
            put("stability", progress.stability)
            put("difficulty", progress.difficulty)
            put("reps", progress.reps)
            put("lapses", progress.lapses)
            put("last_review_ms", progress.lastReviewEpochMs)
            put("due_ms", progress.dueEpochMs)
            put("is_bookmarked", if (progress.isBookmarked) 1 else 0)
            put("is_leech", if (progress.isLeech) 1 else 0)
            put("total_correct", progress.totalCorrect)
            put("total_attempts", progress.totalAttempts)
        }
        writableDatabase.insertWithOnConflict("user_word_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun toggleBookmark(wordId: Long): Boolean {
        val existing = getProgress(wordId)
        val nextBookmarked = !(existing?.isBookmarked ?: false)
        val next = existing?.copy(isBookmarked = nextBookmarked) ?: UserWordProgress(
            wordId = wordId,
            state = FsrsState.NEW,
            stability = 0.0,
            difficulty = 5.0,
            reps = 0,
            lapses = 0,
            lastReviewEpochMs = 0L,
            dueEpochMs = 0L,
            isBookmarked = nextBookmarked,
            isLeech = false,
            totalCorrect = 0,
            totalAttempts = 0
        )
        upsertProgress(next)
        return nextBookmarked
    }

    fun logReview(
        wordId: Long,
        rating: FsrsRating,
        quizType: QuizType,
        isCorrect: Boolean,
        responseTimeMs: Long,
        stabilityAfter: Double,
        timestampMs: Long
    ) {
        val cv = ContentValues().apply {
            put("word_id", wordId)
            put("rating", rating.grade)
            put("quiz_type", quizType.code)
            put("is_correct", if (isCorrect) 1 else 0)
            put("response_time_ms", responseTimeMs)
            put("stability_after", stabilityAfter)
            put("timestamp_ms", timestampMs)
        }
        writableDatabase.insert("review_logs", null, cv)
    }

    fun getDailyStats(dayEpoch: Long): DailyStats {
        readableDatabase.rawQuery(
            "SELECT day_epoch, new_count, review_count, correct_count, total_count, xp_earned, study_seconds FROM daily_stats WHERE day_epoch = ? LIMIT 1",
            arrayOf(dayEpoch.toString())
        ).use { c ->
            if (!c.moveToFirst()) {
                return DailyStats(dayEpoch, 0, 0, 0, 0, 0, 0)
            }
            return readDailyStats(c)
        }
    }

    fun getDailyStatsRange(startDayEpoch: Long, endDayEpoch: Long): List<DailyStats> {
        val list = mutableListOf<DailyStats>()
        readableDatabase.rawQuery(
            """
            SELECT day_epoch, new_count, review_count, correct_count, total_count, xp_earned, study_seconds
            FROM daily_stats
            WHERE day_epoch BETWEEN ? AND ?
            ORDER BY day_epoch ASC
            """.trimIndent(),
            arrayOf(startDayEpoch.toString(), endDayEpoch.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readDailyStats(c)
            }
        }
        return list
    }

    fun incrementDailyStats(
        dayEpoch: Long,
        addNew: Int,
        addReview: Int,
        addCorrect: Int,
        addTotal: Int,
        addXp: Int,
        addSeconds: Int
    ) {
        val current = getDailyStats(dayEpoch)
        val cv = ContentValues().apply {
            put("day_epoch", dayEpoch)
            put("new_count", current.newCount + addNew)
            put("review_count", current.reviewCount + addReview)
            put("correct_count", current.correctCount + addCorrect)
            put("total_count", current.totalCount + addTotal)
            put("xp_earned", current.xpEarned + addXp)
            put("study_seconds", current.studySeconds + addSeconds)
        }
        writableDatabase.insertWithOnConflict("daily_stats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getUnlockedAchievementIds(): Set<String> {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT badge_id FROM achievements", null).use { c ->
            while (c.moveToNext()) {
                set += c.getString(0)
            }
        }
        return set
    }

    fun unlockAchievements(ids: Collection<String>, nowMs: Long) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        for (id in ids) {
            val cv = ContentValues().apply {
                put("badge_id", id)
                put("unlocked_at_ms", nowMs)
            }
            db.insertWithOnConflict("achievements", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun getClaimedQuestIds(dayEpoch: Long): Set<String> {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery(
            "SELECT quest_id FROM daily_quests_claimed WHERE day_epoch = ?",
            arrayOf(dayEpoch.toString())
        ).use { c ->
            while (c.moveToNext()) {
                set += c.getString(0)
            }
        }
        return set
    }

    fun markQuestClaimed(dayEpoch: Long, questId: String) {
        val cv = ContentValues().apply {
            put("day_epoch", dayEpoch)
            put("quest_id", questId)
        }
        writableDatabase.insertWithOnConflict("daily_quests_claimed", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun recordGameScore(gameType: String, score: Int, bestCombo: Int, accuracy: Float, timestampMs: Long) {
        val cv = ContentValues().apply {
            put("game_type", gameType)
            put("score", score)
            put("best_combo", bestCombo)
            put("accuracy", accuracy)
            put("timestamp_ms", timestampMs)
        }
        writableDatabase.insert("game_scores", null, cv)
    }

    fun getBestGameScore(gameType: String): Int {
        readableDatabase.rawQuery(
            "SELECT MAX(score) FROM game_scores WHERE game_type = ?",
            arrayOf(gameType)
        ).use { c ->
            return if (c.moveToFirst() && !c.isNull(0)) c.getInt(0) else 0
        }
    }

    fun getOverallBestGameScore(): Int {
        readableDatabase.rawQuery("SELECT MAX(score) FROM game_scores", null).use { c ->
            return if (c.moveToFirst() && !c.isNull(0)) c.getInt(0) else 0
        }
    }

    fun getRecentGameScores(limit: Int = 10): List<GameScoreRecord> {
        val list = mutableListOf<GameScoreRecord>()
        readableDatabase.rawQuery(
            "SELECT game_type, score, best_combo, accuracy, timestamp_ms FROM game_scores ORDER BY timestamp_ms DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += GameScoreRecord(
                    gameType = c.getString(0),
                    score = c.getInt(1),
                    bestCombo = c.getInt(2),
                    accuracy = c.getFloat(3),
                    timestampMs = c.getLong(4)
                )
            }
        }
        return list
    }

    fun getQuizCorrectCounts(): Pair<Int, Int> {
        var spelling = 0
        var nuance = 0
        readableDatabase.rawQuery(
            """
            SELECT quiz_type, COUNT(*) FROM review_logs
            WHERE is_correct = 1 AND quiz_type IN (?, ?)
            GROUP BY quiz_type
            """.trimIndent(),
            arrayOf(QuizType.ACTIVE_SPELLING.code, QuizType.DISCRIMINATE_NUANCE.code)
        ).use { c ->
            while (c.moveToNext()) {
                when (c.getString(0)) {
                    QuizType.ACTIVE_SPELLING.code -> spelling = c.getInt(1)
                    QuizType.DISCRIMINATE_NUANCE.code -> nuance = c.getInt(1)
                }
            }
        }
        return spelling to nuance
    }

    fun getRecentWrongWordIds(limit: Int = 40): List<Long> {
        val ids = mutableListOf<Long>()
        readableDatabase.rawQuery(
            """
            SELECT word_id FROM review_logs
            WHERE is_correct = 0
            GROUP BY word_id
            ORDER BY MAX(timestamp_ms) DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                ids += c.getLong(0)
            }
        }
        return ids
    }

    fun getAllReviewLogs(): List<ReviewLogEntry> {
        val list = mutableListOf<ReviewLogEntry>()
        readableDatabase.rawQuery(
            """
            SELECT id, word_id, rating, quiz_type, is_correct, response_time_ms, stability_after, timestamp_ms
            FROM review_logs
            ORDER BY timestamp_ms ASC, id ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += readReviewLog(c)
            }
        }
        return list
    }

    fun getRecentReviewLogs(limit: Int = 120): List<ReviewLogEntry> {
        val list = mutableListOf<ReviewLogEntry>()
        readableDatabase.rawQuery(
            """
            SELECT id, word_id, rating, quiz_type, is_correct, response_time_ms, stability_after, timestamp_ms
            FROM review_logs
            ORDER BY timestamp_ms DESC, id DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readReviewLog(c)
            }
        }
        return list
    }

    fun getReviewLogCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM review_logs", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun getAllDailyStats(descending: Boolean = false): List<DailyStats> {
        val order = if (descending) "DESC" else "ASC"
        val list = mutableListOf<DailyStats>()
        readableDatabase.rawQuery(
            """
            SELECT day_epoch, new_count, review_count, correct_count, total_count, xp_earned, study_seconds
            FROM daily_stats
            ORDER BY day_epoch $order
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += readDailyStats(c)
            }
        }
        return list
    }

    fun getAllAchievementRecords(): List<AchievementUnlockRecord> {
        val list = mutableListOf<AchievementUnlockRecord>()
        readableDatabase.rawQuery(
            "SELECT badge_id, unlocked_at_ms FROM achievements ORDER BY unlocked_at_ms ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += AchievementUnlockRecord(
                    badgeId = c.getString(0),
                    unlockedAtMs = c.getLong(1)
                )
            }
        }
        return list
    }

    fun getAllClaimedQuests(): List<ClaimedQuestRecord> {
        val list = mutableListOf<ClaimedQuestRecord>()
        readableDatabase.rawQuery(
            "SELECT day_epoch, quest_id FROM daily_quests_claimed ORDER BY day_epoch ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += ClaimedQuestRecord(
                    dayEpoch = c.getLong(0),
                    questId = c.getString(1)
                )
            }
        }
        return list
    }

    fun getAllGameScores(): List<GameScoreRecord> {
        val list = mutableListOf<GameScoreRecord>()
        readableDatabase.rawQuery(
            "SELECT game_type, score, best_combo, accuracy, timestamp_ms FROM game_scores ORDER BY timestamp_ms ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += GameScoreRecord(
                    gameType = c.getString(0),
                    score = c.getInt(1),
                    bestCombo = c.getInt(2),
                    accuracy = c.getFloat(3),
                    timestampMs = c.getLong(4)
                )
            }
        }
        return list
    }

    fun captureSnapshot(): LocalProgressSnapshot = LocalProgressSnapshot(
        profile = getUserProfile(),
        wordProgress = getAllProgressMap().values.sortedBy { it.wordId },
        reviewLogs = getAllReviewLogs(),
        dailyStats = getAllDailyStats(descending = false),
        achievements = getAllAchievementRecords(),
        claimedQuests = getAllClaimedQuests(),
        gameScores = getAllGameScores()
    )

    fun replaceAllUserData(snapshot: LocalProgressSnapshot) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("user_word_progress", null, null)
            db.delete("review_logs", null, null)
            db.delete("daily_stats", null, null)
            db.delete("achievements", null, null)
            db.delete("daily_quests_claimed", null, null)
            db.delete("game_scores", null, null)

            val p = snapshot.profile
            val profCv = ContentValues().apply {
                put("id", 1)
                put("active_book", p.activeBook.code)
                put("strategy", p.strategy.code)
                put("study_mode", p.studyMode.code)
                put("daily_new_goal", p.dailyNewGoal)
                put("daily_review_cap", p.dailyReviewCap)
                put("desired_retention", p.desiredRetention)
                put("accent_uk", if (p.accentUk) 1 else 0)
                put("speech_rate", p.speechRate)
                put("auto_speak", if (p.autoSpeak) 1 else 0)
                put("theme_mode", p.themeMode.code)
                put("xp", p.xp)
                put("streak_days", p.streakDays)
                put("longest_streak", p.longestStreak)
                put("last_check_in_day", p.lastCheckInDay)
                put("freeze_shields", p.freezeShields)
            }
            db.insertWithOnConflict("user_profile", null, profCv, SQLiteDatabase.CONFLICT_REPLACE)

            for (wp in snapshot.wordProgress) {
                val cv = ContentValues().apply {
                    put("word_id", wp.wordId)
                    put("state", wp.state.code)
                    put("stability", wp.stability)
                    put("difficulty", wp.difficulty)
                    put("reps", wp.reps)
                    put("lapses", wp.lapses)
                    put("last_review_ms", wp.lastReviewEpochMs)
                    put("due_ms", wp.dueEpochMs)
                    put("is_bookmarked", if (wp.isBookmarked) 1 else 0)
                    put("is_leech", if (wp.isLeech) 1 else 0)
                    put("total_correct", wp.totalCorrect)
                    put("total_attempts", wp.totalAttempts)
                }
                db.insertWithOnConflict("user_word_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (log in snapshot.reviewLogs) {
                val cv = ContentValues().apply {
                    put("word_id", log.wordId)
                    put("rating", log.rating.grade)
                    put("quiz_type", log.quizType.code)
                    put("is_correct", if (log.isCorrect) 1 else 0)
                    put("response_time_ms", log.responseTimeMs)
                    put("stability_after", log.stabilityAfter)
                    put("timestamp_ms", log.timestampMs)
                }
                db.insert("review_logs", null, cv)
            }

            for (ds in snapshot.dailyStats) {
                val cv = ContentValues().apply {
                    put("day_epoch", ds.dayEpoch)
                    put("new_count", ds.newCount)
                    put("review_count", ds.reviewCount)
                    put("correct_count", ds.correctCount)
                    put("total_count", ds.totalCount)
                    put("xp_earned", ds.xpEarned)
                    put("study_seconds", ds.studySeconds)
                }
                db.insertWithOnConflict("daily_stats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (a in snapshot.achievements) {
                val cv = ContentValues().apply {
                    put("badge_id", a.badgeId)
                    put("unlocked_at_ms", a.unlockedAtMs)
                }
                db.insertWithOnConflict("achievements", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (q in snapshot.claimedQuests) {
                val cv = ContentValues().apply {
                    put("day_epoch", q.dayEpoch)
                    put("quest_id", q.questId)
                }
                db.insertWithOnConflict("daily_quests_claimed", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            }

            for (g in snapshot.gameScores) {
                val cv = ContentValues().apply {
                    put("game_type", g.gameType)
                    put("score", g.score)
                    put("best_combo", g.bestCombo)
                    put("accuracy", g.accuracy)
                    put("timestamp_ms", g.timestampMs)
                }
                db.insert("game_scores", null, cv)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        checkpointWal()
    }

    fun checkpointWal() {
        runCatching {
            writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }
    }

    fun resetAllProgress() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("user_word_progress", null, null)
            db.delete("review_logs", null, null)
            db.delete("daily_stats", null, null)
            db.delete("achievements", null, null)
            db.delete("daily_quests_claimed", null, null)
            db.delete("game_scores", null, null)
            db.execSQL(
                """
                UPDATE user_profile SET
                    xp = 0,
                    streak_days = 0,
                    longest_streak = 0,
                    last_check_in_day = 0,
                    freeze_shields = 1
                WHERE id = 1
                """.trimIndent()
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun readProgress(c: Cursor): UserWordProgress = UserWordProgress(
        wordId = c.getLong(0),
        state = FsrsState.fromCode(c.getInt(1)),
        stability = c.getDouble(2),
        difficulty = c.getDouble(3),
        reps = c.getInt(4),
        lapses = c.getInt(5),
        lastReviewEpochMs = c.getLong(6),
        dueEpochMs = c.getLong(7),
        isBookmarked = c.getInt(8) == 1,
        isLeech = c.getInt(9) == 1,
        totalCorrect = c.getInt(10),
        totalAttempts = c.getInt(11)
    )

    private fun readDailyStats(c: Cursor): DailyStats = DailyStats(
        dayEpoch = c.getLong(0),
        newCount = c.getInt(1),
        reviewCount = c.getInt(2),
        correctCount = c.getInt(3),
        totalCount = c.getInt(4),
        xpEarned = c.getInt(5),
        studySeconds = c.getInt(6)
    )

    private fun readReviewLog(c: Cursor): ReviewLogEntry {
        val qtCode = c.getString(3)
        val qt = QuizType.entries.firstOrNull { it.code == qtCode } ?: QuizType.RECOGNIZE_EN_TO_ZH
        return ReviewLogEntry(
            id = c.getLong(0),
            wordId = c.getLong(1),
            rating = FsrsRating.fromGrade(c.getInt(2)),
            quizType = qt,
            isCorrect = c.getInt(4) == 1,
            responseTimeMs = c.getLong(5),
            stabilityAfter = c.getDouble(6),
            timestampMs = c.getLong(7)
        )
    }

    companion object {
        private const val DB_NAME = "lexipulse_user.db"
        private const val DB_VERSION = 1

        private const val UWP_COLUMNS =
            "word_id, state, stability, difficulty, reps, lapses, last_review_ms, due_ms, " +
                "is_bookmarked, is_leech, total_correct, total_attempts"

        fun localEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
            val offset = TimeZone.getDefault().getOffset(nowMs)
            return (nowMs + offset) / FsrsScheduler.DAY_MS
        }
    }
}
