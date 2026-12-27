package com.lexipulse.vocab.domain

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Pure Kotlin FSRS-4.5 (Free Spaced Repetition Scheduler) DSR engine.
 * Models Memory Stability (S), Difficulty (D), and Retrievability (R) on a power-law forgetting curve.
 */
object FsrsScheduler {
    const val MINUTE_MS = 60_000L
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 86_400_000L

    // FSRS-4.5 default 17 weights
    private val W = doubleArrayOf(
        0.40255, // w0: initial stability for Again
        1.18385, // w1: initial stability for Hard
        3.17300, // w2: initial stability for Good
        15.69105, // w3: initial stability for Easy
        7.19490, // w4: initial difficulty anchor
        0.53450, // w5: initial difficulty slope
        1.46040, // w6: difficulty delta weight
        0.00460, // w7: mean reversion weight
        1.54575, // w8: recall stability exp scale
        0.11920, // w9: recall stability decay exponent
        1.01925, // w10: recall retrievability factor
        1.93950, // w11: forget stability base
        0.11000, // w12: forget difficulty exponent
        0.29605, // w13: forget stability exponent
        2.26980, // w14: forget retrievability factor
        0.23150, // w15: hard penalty
        2.98980  // w16: easy bonus
    )

    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0 // ensures R(S, S) == 0.9

    fun retrievability(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        if (elapsedDays <= 0.0) return 1.0
        return (1.0 + FACTOR * (elapsedDays / stability)).pow(DECAY).coerceIn(0.0, 1.0)
    }

    fun currentRetrievability(progress: UserWordProgress?, nowMs: Long): Double {
        if (progress == null || progress.state == FsrsState.NEW || progress.lastReviewEpochMs <= 0L) {
            return 1.0
        }
        val elapsedDays = max(0.0, (nowMs - progress.lastReviewEpochMs).toDouble() / DAY_MS)
        return retrievability(elapsedDays, progress.stability)
    }

    fun nextIntervalDays(stability: Double, desiredRetention: Double = 0.90): Double {
        val r = desiredRetention.coerceIn(0.75, 0.97)
        val raw = (stability / FACTOR) * (r.pow(1.0 / DECAY) - 1.0)
        return raw.coerceIn(1.0, 3650.0)
    }

    fun initStability(grade: Int): Double = W[(grade - 1).coerceIn(0, 3)].coerceAtLeast(0.1)

    fun initDifficulty(grade: Int): Double =
        (W[4] - exp(W[5] * (grade - 1)) + 1.0).coerceIn(1.0, 10.0)

    fun review(
        current: UserWordProgress?,
        wordId: Long,
        rating: FsrsRating,
        isCorrect: Boolean,
        nowMs: Long,
        desiredRetention: Double = 0.90
    ): UserWordProgress {
        val prevState = current?.state ?: FsrsState.NEW
        val prevReps = current?.reps ?: 0
        val prevLapses = current?.lapses ?: 0
        val prevBookmarked = current?.isBookmarked ?: false
        val prevCorrect = current?.totalCorrect ?: 0
        val prevAttempts = current?.totalAttempts ?: 0

        val grade = rating.grade
        val nextReps = prevReps + 1
        val nextCorrect = prevCorrect + if (isCorrect) 1 else 0
        val nextAttempts = prevAttempts + 1

        if (current == null || prevState == FsrsState.NEW) {
            val s = initStability(grade)
            val d = initDifficulty(grade)
            val (nextState, delayMs) = when (rating) {
                FsrsRating.AGAIN -> FsrsState.LEARNING to (1L * MINUTE_MS)
                FsrsRating.HARD -> FsrsState.LEARNING to (6L * MINUTE_MS)
                FsrsRating.GOOD -> {
                    val days = max(1L, nextIntervalDays(s, desiredRetention).roundToLong())
                    FsrsState.REVIEW to (days * DAY_MS)
                }
                FsrsRating.EASY -> {
                    val days = max(4L, nextIntervalDays(s, desiredRetention).roundToLong())
                    FsrsState.REVIEW to (days * DAY_MS)
                }
            }
            val lapses = if (rating == FsrsRating.AGAIN) prevLapses + 1 else prevLapses
            return UserWordProgress(
                wordId = wordId,
                state = nextState,
                stability = s,
                difficulty = d,
                reps = nextReps,
                lapses = lapses,
                lastReviewEpochMs = nowMs,
                dueEpochMs = nowMs + delayMs,
                isBookmarked = prevBookmarked,
                isLeech = lapses >= 4,
                totalCorrect = nextCorrect,
                totalAttempts = nextAttempts
            )
        }

        val elapsedDays = if (current.lastReviewEpochMs > 0L) {
            max(0.0, (nowMs - current.lastReviewEpochMs).toDouble() / DAY_MS)
        } else {
            0.0
        }
        val prevS = current.stability.coerceAtLeast(0.1)
        val prevD = current.difficulty.coerceIn(1.0, 10.0)
        val r = retrievability(elapsedDays, prevS)

        val d0Easy = initDifficulty(4)
        val deltaD = -W[6] * (grade - 3)
        val dPrime = prevD + deltaD * (10.0 - prevD) / 9.0
        val newD = (W[7] * d0Easy + (1.0 - W[7]) * dPrime).coerceIn(1.0, 10.0)

        val newS = if (rating == FsrsRating.AGAIN) {
            (W[11] * newD.pow(-W[12]) * ((prevS + 1.0).pow(W[13]) - 1.0) * exp(W[14] * (1.0 - r)))
                .coerceIn(0.1, prevS)
        } else if (elapsedDays < 0.05 && prevState != FsrsState.REVIEW) {
            // Short-term intra-day graduation step
            when (rating) {
                FsrsRating.HARD -> max(prevS, initStability(2))
                FsrsRating.GOOD -> max(prevS * 1.4, initStability(3))
                FsrsRating.EASY -> max(prevS * 2.2, initStability(4))
                FsrsRating.AGAIN -> prevS
            }
        } else {
            val hardPenalty = if (rating == FsrsRating.HARD) W[15] else 1.0
            val easyBonus = if (rating == FsrsRating.EASY) W[16] else 1.0
            val sInc = exp(W[8]) *
                (11.0 - newD) *
                prevS.pow(-W[9]) *
                (exp(W[10] * (1.0 - r)) - 1.0) *
                hardPenalty *
                easyBonus
            (prevS * (1.0 + sInc)).coerceAtLeast(0.1)
        }

        val lapses = if (rating == FsrsRating.AGAIN && prevState == FsrsState.REVIEW) {
            prevLapses + 1
        } else {
            prevLapses
        }

        val (nextState, delayMs) = when (prevState) {
            FsrsState.LEARNING, FsrsState.RELEARNING -> when (rating) {
                FsrsRating.AGAIN -> prevState to (1L * MINUTE_MS)
                FsrsRating.HARD -> prevState to (10L * MINUTE_MS)
                FsrsRating.GOOD -> {
                    val days = max(1L, nextIntervalDays(newS, desiredRetention).roundToLong())
                    FsrsState.REVIEW to (days * DAY_MS)
                }
                FsrsRating.EASY -> {
                    val days = max(3L, nextIntervalDays(newS, desiredRetention).roundToLong())
                    FsrsState.REVIEW to (days * DAY_MS)
                }
            }
            FsrsState.REVIEW -> {
                if (rating == FsrsRating.AGAIN) {
                    FsrsState.RELEARNING to (5L * MINUTE_MS)
                } else {
                    val hardDays = max(1L, nextIntervalDays(
                        computeReviewStability(prevS, prevD, r, FsrsRating.HARD), desiredRetention
                    ).roundToLong())
                    val goodDays = max(
                        hardDays + 1L,
                        nextIntervalDays(computeReviewStability(prevS, prevD, r, FsrsRating.GOOD), desiredRetention).roundToLong()
                    )
                    val easyDays = max(
                        goodDays + 1L,
                        nextIntervalDays(computeReviewStability(prevS, prevD, r, FsrsRating.EASY), desiredRetention).roundToLong()
                    )
                    val chosenDays = when (rating) {
                        FsrsRating.HARD -> hardDays
                        FsrsRating.GOOD -> goodDays
                        FsrsRating.EASY -> easyDays
                        FsrsRating.AGAIN -> 1L
                    }
                    FsrsState.REVIEW to (chosenDays * DAY_MS)
                }
            }
            FsrsState.NEW -> FsrsState.REVIEW to DAY_MS
        }

        return UserWordProgress(
            wordId = wordId,
            state = nextState,
            stability = newS,
            difficulty = newD,
            reps = nextReps,
            lapses = lapses,
            lastReviewEpochMs = nowMs,
            dueEpochMs = nowMs + delayMs,
            isBookmarked = prevBookmarked,
            isLeech = lapses >= 4,
            totalCorrect = nextCorrect,
            totalAttempts = nextAttempts
        )
    }

    private fun computeReviewStability(
        prevS: Double,
        prevD: Double,
        r: Double,
        rating: FsrsRating
    ): Double {
        val d0Easy = initDifficulty(4)
        val deltaD = -W[6] * (rating.grade - 3)
        val dPrime = prevD + deltaD * (10.0 - prevD) / 9.0
        val newD = (W[7] * d0Easy + (1.0 - W[7]) * dPrime).coerceIn(1.0, 10.0)
        val hardPenalty = if (rating == FsrsRating.HARD) W[15] else 1.0
        val easyBonus = if (rating == FsrsRating.EASY) W[16] else 1.0
        val sInc = exp(W[8]) *
            (11.0 - newD) *
            prevS.pow(-W[9]) *
            (exp(W[10] * (1.0 - r)) - 1.0) *
            hardPenalty *
            easyBonus
        return (prevS * (1.0 + sInc)).coerceAtLeast(0.1)
    }

    fun previewIntervals(
        current: UserWordProgress?,
        wordId: Long,
        nowMs: Long,
        desiredRetention: Double = 0.90
    ): Map<FsrsRating, Long> {
        return FsrsRating.entries.associateWith { rating ->
            val simulated = review(current, wordId, rating, rating != FsrsRating.AGAIN, nowMs, desiredRetention)
            (simulated.dueEpochMs - nowMs).coerceAtLeast(MINUTE_MS)
        }
    }

    fun formatIntervalZh(durationMs: Long): String {
        val minutes = (durationMs / MINUTE_MS).coerceAtLeast(1)
        if (minutes < 60) return "${minutes}分钟"
        val hours = durationMs / HOUR_MS
        if (hours < 24) return "${hours}小时"
        val days = (durationMs.toDouble() / DAY_MS).roundToLong().coerceAtLeast(1)
        return when {
            days < 30 -> "${days}天"
            days < 365 -> "${(days / 30.0).roundToLong().coerceAtLeast(1)}个月"
            else -> "${String.format("%.1f", days / 365.0)}年"
        }
    }

    fun recommendRating(isCorrect: Boolean, responseTimeMs: Long, usedHint: Boolean): FsrsRating {
        if (!isCorrect) return FsrsRating.AGAIN
        if (usedHint || responseTimeMs >= 6500L) return FsrsRating.HARD
        if (responseTimeMs <= 2200L) return FsrsRating.EASY
        return FsrsRating.GOOD
    }

    fun isMastered(progress: UserWordProgress?): Boolean =
        progress != null && progress.state == FsrsState.REVIEW && progress.stability >= 14.0

    fun masteryLevel(progress: UserWordProgress?): Int = when {
        progress == null || progress.state == FsrsState.NEW -> 0
        progress.state == FsrsState.LEARNING || progress.state == FsrsState.RELEARNING || progress.stability < 2.0 -> 1
        progress.stability < 7.0 -> 2
        progress.stability < 21.0 -> 3
        else -> 4
    }

    fun masteryLabelZh(progress: UserWordProgress?): String = when (masteryLevel(progress)) {
        0 -> "Lv.0 初次解码"
        1 -> "Lv.1 短期记忆"
        2 -> "Lv.2 巩固提升"
        3 -> "Lv.3 深度熟练"
        else -> "Lv.4 长效固化"
    }

    fun sampleForgettingCurve(stability: Double, maxDays: Int = 30): List<Pair<Int, Double>> {
        val s = stability.coerceAtLeast(0.5)
        return (0..maxDays).map { day -> day to retrievability(day.toDouble(), s) }
    }
}
