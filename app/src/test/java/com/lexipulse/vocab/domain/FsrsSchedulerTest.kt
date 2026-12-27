package com.lexipulse.vocab.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsSchedulerTest {

    @Test
    fun retrievability_atStabilityEqualsNinetyPercent() {
        val r = FsrsScheduler.retrievability(elapsedDays = 10.0, stability = 10.0)
        assertEquals(0.90, r, 0.005)
    }

    @Test
    fun retrievability_decaysMonotonicallyWithTime() {
        val r0 = FsrsScheduler.retrievability(0.0, 5.0)
        val r3 = FsrsScheduler.retrievability(3.0, 5.0)
        val r10 = FsrsScheduler.retrievability(10.0, 5.0)
        assertEquals(1.0, r0, 1e-6)
        assertTrue(r3 < r0)
        assertTrue(r10 < r3)
    }

    @Test
    fun ratingProgression_yieldsStrictlyIncreasingIntervalsOnReviewCard() {
        val now = 1_700_000_000_000L
        val card = UserWordProgress(
            wordId = 1L,
            state = FsrsState.REVIEW,
            stability = 8.0,
            difficulty = 5.0,
            reps = 3,
            lapses = 0,
            lastReviewEpochMs = now - 8L * FsrsScheduler.DAY_MS,
            dueEpochMs = now,
            isBookmarked = false,
            isLeech = false,
            totalCorrect = 3,
            totalAttempts = 3
        )
        val previews = FsrsScheduler.previewIntervals(card, wordId = 1L, nowMs = now, desiredRetention = 0.90)
        val again = previews.getValue(FsrsRating.AGAIN)
        val hard = previews.getValue(FsrsRating.HARD)
        val good = previews.getValue(FsrsRating.GOOD)
        val easy = previews.getValue(FsrsRating.EASY)

        assertTrue("AGAIN < HARD ($again < $hard)", again < hard)
        assertTrue("HARD < GOOD ($hard < $good)", hard < good)
        assertTrue("GOOD < EASY ($good < $easy)", good < easy)
    }

    @Test
    fun repeatedLapses_markWordAsLeech() {
        var now = 1_700_000_000_000L
        var card = FsrsScheduler.review(null, 99L, FsrsRating.GOOD, true, now)
        repeat(4) {
            now += 2L * FsrsScheduler.DAY_MS
            card = FsrsScheduler.review(card, 99L, FsrsRating.AGAIN, false, now)
            now += 10L * FsrsScheduler.MINUTE_MS
            card = FsrsScheduler.review(card, 99L, FsrsRating.GOOD, true, now)
        }
        assertTrue(card.lapses >= 4)
        assertTrue(card.isLeech)
    }

    @Test
    fun recommendRating_respectsCorrectnessHintsAndLatency() {
        assertEquals(FsrsRating.AGAIN, FsrsScheduler.recommendRating(false, 1000L, false))
        assertEquals(FsrsRating.HARD, FsrsScheduler.recommendRating(true, 7000L, false))
        assertEquals(FsrsRating.HARD, FsrsScheduler.recommendRating(true, 1500L, true))
        assertEquals(FsrsRating.EASY, FsrsScheduler.recommendRating(true, 1500L, false))
        assertEquals(FsrsRating.GOOD, FsrsScheduler.recommendRating(true, 3500L, false))
    }

    @Test
    fun newCardEasy_graduatesImmediately() {
        val now = 1_700_000_000_000L
        val next = FsrsScheduler.review(null, 10L, FsrsRating.EASY, true, now)
        assertEquals(FsrsState.REVIEW, next.state)
        assertFalse(next.isLeech)
        assertTrue(next.dueEpochMs - now >= 4L * FsrsScheduler.DAY_MS)
    }
}
