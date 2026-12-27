package com.lexipulse.vocab.domain

import kotlin.math.roundToInt

/**
 * Schedules a scientifically ordered study queue:
 * 1. Due reviews ordered by lowest current Retrievability R first ("临界遗忘抢救").
 * 2. New words ordered via morphological root clustering (or high-freq/workshop strategy),
 *    interleaved with due reviews (3 reviews : 1 new cluster) and anti-interference spacing
 *    for synonym pairs.
 * 3. Attaches a transparent `reasonBadge` to every item so learners see the underlying logic.
 */
object LearningPathScheduler {

    fun buildDailySessionQueue(
        dueItems: List<Pair<WordEntry, UserWordProgress>>,
        newCandidates: List<WordEntry>,
        rootLabelsById: Map<Long, String>,
        strategy: PresentationStrategy,
        newQuota: Int,
        reviewCap: Int,
        nowMs: Long
    ): List<StudyQueueItem> {
        // 1. Prioritize reviews closest to forgetting threshold (lowest R first)
        val sortedDue = dueItems
            .map { (word, prog) ->
                val r = FsrsScheduler.currentRetrievability(prog, nowMs)
                Triple(word, prog, r)
            }
            .sortedWith(
                compareBy<Triple<WordEntry, UserWordProgress, Double>> { it.third }
                    .thenByDescending { it.second.isLeech }
                    .thenBy { it.second.dueEpochMs }
            )
            .take(reviewCap)
            .map { (word, prog, r) ->
                val pct = (r * 100.0).roundToInt().coerceIn(0, 100)
                val badge = when {
                    prog.isLeech -> "顽固词攻坚 · 保留率 ${pct}%"
                    prog.state == FsrsState.RELEARNING -> "遗忘重塑 · 保留率 ${pct}%"
                    r < 0.86 -> "临界遗忘抢救 · 保留率 ${pct}%"
                    else -> "黄金复习点 · 保留率 ${pct}%"
                }
                StudyQueueItem(
                    word = word,
                    progress = prog,
                    reasonBadge = badge,
                    isNewIntro = false,
                    rootClusterLabel = word.primaryRootId?.let { rootLabelsById[it] },
                    retrievability = r
                )
            }

        // 2. Shape new words according to chosen scientific strategy
        val shapedNew = orderNewWords(
            candidates = newCandidates.take(newQuota * 2),
            rootLabelsById = rootLabelsById,
            strategy = strategy,
            limit = newQuota
        )

        if (sortedDue.isEmpty()) return shapedNew
        if (shapedNew.isEmpty()) return sortedDue

        // 3. Interleave: 3 review words -> 1 morphological batch (up to 2 new words)
        val merged = mutableListOf<StudyQueueItem>()
        var rIdx = 0
        var nIdx = 0
        while (rIdx < sortedDue.size || nIdx < shapedNew.size) {
            repeat(3) {
                if (rIdx < sortedDue.size) {
                    merged += sortedDue[rIdx++]
                }
            }
            if (nIdx < shapedNew.size) {
                val firstNew = shapedNew[nIdx++]
                merged += firstNew
                // Keep tight 2-word root pair together if they share the same root
                if (nIdx < shapedNew.size &&
                    firstNew.word.primaryRootId != null &&
                    shapedNew[nIdx].word.primaryRootId == firstNew.word.primaryRootId
                ) {
                    merged += shapedNew[nIdx++]
                }
            }
        }
        return merged
    }

    fun buildFocusedQueue(
        words: List<WordEntry>,
        progressMap: Map<Long, UserWordProgress>,
        rootLabelsById: Map<Long, String>,
        customBadgePrefix: String,
        nowMs: Long
    ): List<StudyQueueItem> {
        return words.map { w ->
            val p = progressMap[w.id]
            val r = FsrsScheduler.currentRetrievability(p, nowMs)
            val isNew = p == null || p.state == FsrsState.NEW
            val rootLabel = w.primaryRootId?.let { rootLabelsById[it] }
            val badge = if (isNew) {
                if (rootLabel != null) "$customBadgePrefix · 词根[$rootLabel]" else "$customBadgePrefix · 初次解码"
            } else {
                "$customBadgePrefix · 保留率 ${(r * 100).roundToInt()}%"
            }
            StudyQueueItem(
                word = w,
                progress = p,
                reasonBadge = badge,
                isNewIntro = isNew,
                rootClusterLabel = rootLabel,
                retrievability = r
            )
        }
    }

    private fun orderNewWords(
        candidates: List<WordEntry>,
        rootLabelsById: Map<Long, String>,
        strategy: PresentationStrategy,
        limit: Int
    ): List<StudyQueueItem> {
        if (candidates.isEmpty() || limit <= 0) return emptyList()

        val ordered = when (strategy) {
            PresentationStrategy.HIGH_FREQ_SPRINT -> {
                candidates.sortedByDescending { it.freqScore }.take(limit)
            }
            PresentationStrategy.ROOT_FAMILY_WORKSHOP -> {
                val grouped = candidates
                    .filter { it.primaryRootId != null }
                    .groupBy { it.primaryRootId!! }
                    .values
                    .sortedByDescending { grp -> grp.size * 10.0 + grp.maxOf { it.freqScore } }
                    .flatten()
                val ungrouped = candidates.filter { it.primaryRootId == null }
                (grouped + ungrouped).take(limit)
            }
            PresentationStrategy.SCIENTIFIC_CLUSTER -> {
                // Keep book order (which already tiers & clusters roots), then apply local anti-interference check
                val picked = candidates.take(limit).toMutableList()
                val lastSynPos = mutableMapOf<Long, Int>()
                var i = 0
                var guard = 0
                while (i < picked.size && guard < picked.size * 2) {
                    val synId = picked[i].synonymGroupId
                    if (synId != null && lastSynPos[synId]?.let { i - it < 6 } == true) {
                        val swapIdx = ((i + 6) until picked.size).firstOrNull { picked[it].synonymGroupId != synId }
                        if (swapIdx != null) {
                            val tmp = picked[i]
                            picked[i] = picked[swapIdx]
                            picked[swapIdx] = tmp
                            guard++
                            continue
                        }
                    }
                    if (synId != null) lastSynPos[synId] = i
                    i++
                }
                picked
            }
        }

        // Annotate with rich logical reason badges
        val rootFreqInBatch = ordered.mapNotNull { it.primaryRootId }.groupingBy { it }.eachCount()
        return ordered.mapIndexed { index, w ->
            val rootLabel = w.primaryRootId?.let { rootLabelsById[it] }
            val countInBatch = w.primaryRootId?.let { rootFreqInBatch[it] ?: 0 } ?: 0
            val badge = when {
                strategy == PresentationStrategy.HIGH_FREQ_SPRINT ->
                    "${w.tierLabelZh} · 高频词序"
                rootLabel != null && countInBatch >= 2 ->
                    "词根聚类 [$rootLabel]"
                rootLabel != null ->
                    "${w.tierLabelZh} · 词根[$rootLabel]"
                index > 0 && ordered[index - 1].difficultyTier == w.difficultyTier ->
                    "${w.tierLabelZh} · 阶梯推进"
                else ->
                    "${w.tierLabelZh} · 核心新词"
            }
            StudyQueueItem(
                word = w,
                progress = null,
                reasonBadge = badge,
                isNewIntro = true,
                rootClusterLabel = rootLabel,
                retrievability = 1.0
            )
        }
    }
}
