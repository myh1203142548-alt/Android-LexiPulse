package com.lexipulse.vocab.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamificationEngineTest {

    @Test
    fun streakUpdate_usesFreezeShieldForSingleMissedDayAndAwardsEverySevenDays() {
        val base = UserProfile(streakDays = 6, longestStreak = 6, lastCheckInDay = 100L, freezeShields = 1)
        // Missed day 101, checking in on day 102 -> consumes 1 shield and continues streak to 7 -> earns 1 shield back!
        val res = GamificationEngine.updateStreakOnActivity(base, todayEpochDay = 102L)
        assertEquals(7, res.streakDays)
        assertTrue(res.usedFreezeShield)
        assertTrue(res.earnedNewShield)
        assertEquals(1, res.freezeShields)
    }

    @Test
    fun streakUpdate_resetsAfterTwoMissedDaysWithoutShieldCoverage() {
        val base = UserProfile(streakDays = 10, longestStreak = 10, lastCheckInDay = 100L, freezeShields = 2)
        val res = GamificationEngine.updateStreakOnActivity(base, todayEpochDay = 103L)
        assertEquals(1, res.streakDays)
        assertEquals(10, res.longestStreak)
        assertFalse(res.usedFreezeShield)
    }

    @Test
    fun comboMultiplier_scalesXpRewards() {
        val baseXp = GamificationEngine.calculateReviewXp(isCorrect = true, combo = 1, difficultyTier = 2, quizType = QuizType.ACTIVE_SPELLING)
        val maxComboXp = GamificationEngine.calculateReviewXp(isCorrect = true, combo = 16, difficultyTier = 2, quizType = QuizType.ACTIVE_SPELLING)
        assertEquals(baseXp * 2, maxComboXp)
    }
}
