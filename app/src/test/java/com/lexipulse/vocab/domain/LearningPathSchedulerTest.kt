package com.lexipulse.vocab.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningPathSchedulerTest {

    private fun word(
        id: Long,
        text: String,
        freq: Double,
        rootId: Long? = null,
        synGroupId: Long? = null
    ) = WordEntry(
        id = id,
        word = text,
        wordLower = text.lowercase(),
        phonetic = "",
        translation = "n. 测试",
        translationShort = "n. 测试",
        definition = "",
        posPrimary = "n",
        collins = 3,
        oxford = 1,
        bnc = 1000,
        frq = 1000,
        exchange = "",
        isCet4 = true,
        isCet6 = false,
        isKy = false,
        freqScore = freq,
        difficultyTier = 1,
        primaryRootId = rootId,
        synonymGroupId = synGroupId,
        orderCet4 = id.toInt(),
        orderCet6 = null,
        orderKy = null,
        chapterCet4 = 1,
        chapterCet6 = null,
        chapterKy = null
    )

    @Test
    fun dueReviews_areSortedLowestRetrievabilityFirst() {
        val now = 1_700_000_000_000L
        val wHighR = word(1L, "alpha", 80.0)
        val wLowR = word(2L, "beta", 80.0)

        // Card 1 reviewed 1 day ago with S=10 -> high R (~0.97)
        val pHigh = UserWordProgress(1L, FsrsState.REVIEW, 10.0, 5.0, 2, 0, now - FsrsScheduler.DAY_MS, now, false, false, 2, 2)
        // Card 2 reviewed 15 days ago with S=5 -> low R (~0.76)
        val pLow = UserWordProgress(2L, FsrsState.REVIEW, 5.0, 5.0, 2, 0, now - 15L * FsrsScheduler.DAY_MS, now - 10L * FsrsScheduler.DAY_MS, false, false, 2, 2)

        val queue = LearningPathScheduler.buildDailySessionQueue(
            dueItems = listOf(wHighR to pHigh, wLowR to pLow),
            newCandidates = emptyList(),
            rootLabelsById = emptyMap(),
            strategy = PresentationStrategy.SCIENTIFIC_CLUSTER,
            newQuota = 10,
            reviewCap = 50,
            nowMs = now
        )

        assertEquals(2, queue.size)
        assertEquals(2L, queue.first().word.id)
        assertTrue(queue.first().retrievability < queue.last().retrievability)
        assertTrue(queue.first().reasonBadge.contains("临界遗忘抢救"))
    }

    @Test
    fun newWords_areInterleavedWithReviewsAndAnnotatedWithRootClusterBadge() {
        val now = 1_700_000_000_000L
        val due = (1L..4L).map { id ->
            word(id, "due$id", 90.0) to UserWordProgress(
                id, FsrsState.REVIEW, 5.0, 5.0, 2, 0, now - 6L * FsrsScheduler.DAY_MS, now, false, false, 2, 2
            )
        }
        val news = listOf(
            word(10L, "inspect", 85.0, rootId = 55L),
            word(11L, "prospect", 82.0, rootId = 55L),
            word(12L, "attract", 80.0, rootId = 56L)
        )
        val queue = LearningPathScheduler.buildDailySessionQueue(
            dueItems = due,
            newCandidates = news,
            rootLabelsById = mapOf(55L to "spect=看", 56L to "tract=拉"),
            strategy = PresentationStrategy.SCIENTIFIC_CLUSTER,
            newQuota = 3,
            reviewCap = 10,
            nowMs = now
        )

        assertEquals(7, queue.size)
        // First 3 should be reviews, then root-clustered new pair (10, 11), then review, then 12
        assertEquals(false, queue[0].isNewIntro)
        assertEquals(true, queue[3].isNewIntro)
        assertEquals(true, queue[4].isNewIntro)
        assertTrue(queue[3].reasonBadge.contains("词根聚类"))
    }
}
