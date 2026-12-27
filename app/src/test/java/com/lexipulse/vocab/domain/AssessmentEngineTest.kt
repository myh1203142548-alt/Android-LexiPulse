package com.lexipulse.vocab.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AssessmentEngineTest {

    private fun sampleWord(
        id: Long = 1L,
        word: String = "inspect",
        translationShort: String = "vt. 检查；视察",
        definition: String = "look at (someone or something) closely to inspect their condition",
        synGroupId: Long? = 7L
    ) = WordEntry(
        id = id,
        word = word,
        wordLower = word.lowercase(),
        phonetic = "ɪnˈspekt",
        translation = translationShort,
        translationShort = translationShort,
        definition = definition,
        posPrimary = "v",
        collins = 4,
        oxford = 1,
        bnc = 1500,
        frq = 1400,
        exchange = "p:inspected/d:inspected/i:inspecting/3:inspects",
        isCet4 = true,
        isCet6 = false,
        isKy = true,
        freqScore = 82.0,
        difficultyTier = 1,
        primaryRootId = 10L,
        synonymGroupId = synGroupId,
        orderCet4 = 1,
        orderCet6 = null,
        orderKy = 1,
        chapterCet4 = 1,
        chapterCet6 = null,
        chapterKy = 1
    )

    @Test
    fun selectQuizType_escalatesWithStability() {
        val w = sampleWord()
        val newIntro = StudyQueueItem(w, null, "新词", isNewIntro = true)
        assertEquals(QuizType.LEARN_INTRO, AssessmentEngine.selectQuizType(newIntro, StudyMode.SMART_LADDER))

        val early = StudyQueueItem(
            w,
            UserWordProgress(1L, FsrsState.LEARNING, 0.8, 5.0, 1, 0, 0L, 0L, false, false, 1, 1),
            "初学",
            isNewIntro = false
        )
        assertEquals(QuizType.RECOGNIZE_EN_TO_ZH, AssessmentEngine.selectQuizType(early, StudyMode.SMART_LADDER))

        val mid = StudyQueueItem(
            w,
            UserWordProgress(1L, FsrsState.REVIEW, 3.5, 5.0, 2, 0, 0L, 0L, false, false, 2, 2),
            "巩固",
            isNewIntro = false
        )
        val midType = AssessmentEngine.selectQuizType(mid, StudyMode.SMART_LADDER, hasAudio = true, random = Random(1))
        assertTrue(midType == QuizType.RECALL_ZH_TO_EN || midType == QuizType.AUDIO_TO_WORD)

        val mastered = StudyQueueItem(
            w,
            UserWordProgress(1L, FsrsState.REVIEW, 18.0, 4.0, 5, 0, 0L, 0L, false, false, 5, 5),
            "固化",
            isNewIntro = false
        )
        val advType = AssessmentEngine.selectQuizType(mastered, StudyMode.SMART_LADDER, random = Random(0))
        assertTrue(advType == QuizType.ACTIVE_SPELLING || advType == QuizType.DISCRIMINATE_NUANCE)
    }

    @Test
    fun buildQuestion_masksTargetWordInNuanceAndProvidesFourUniqueOptions() {
        val target = sampleWord()
        val distractors = listOf(
            ConfusableCandidate(sampleWord(2L, "suspect", "v. 怀疑；猜想", "", 7L), 95.0, "synonym"),
            ConfusableCandidate(sampleWord(3L, "respect", "vt. 尊敬；遵守", "", null), 82.0, "same_root"),
            ConfusableCandidate(sampleWord(4L, "expect", "vt. 期望；预期", "", null), 74.0, "orthographic")
        )
        val synGroup = SynonymGroup(
            id = 7L,
            title = "inspect · examine",
            summaryZh = "都有检查之意",
            memberCount = 2,
            members = listOf(SynonymMember(7L, 1L, "inspect", "inspect 指仔细查看细节以查明情况。"))
        )

        val q = AssessmentEngine.buildQuestion(
            word = target,
            quizType = QuizType.DISCRIMINATE_NUANCE,
            distractors = distractors,
            synonymGroup = synGroup,
            rootText = "spect",
            rootMeaningZh = "看",
            random = Random(42)
        )

        assertEquals(4, q.options.size)
        assertEquals(target.id, q.options[q.correctIndex].wordId)
        assertFalse("Prompt must mask target word", q.prompt.contains("inspect", ignoreCase = true))
        assertTrue(q.prompt.contains("_____"))
    }

    @Test
    fun evaluateSpelling_detectsCorrectAndWrongChars() {
        val (ok, fbOk) = AssessmentEngine.evaluateSpelling("Inspect", "inspect")
        assertTrue(ok)
        assertTrue(fbOk.all { it.state == CharDiffState.CORRECT })

        val (fail, fbFail) = AssessmentEngine.evaluateSpelling("inspact", "inspect")
        assertFalse(fail)
        assertEquals(CharDiffState.WRONG, fbFail[4].state)
    }
}
