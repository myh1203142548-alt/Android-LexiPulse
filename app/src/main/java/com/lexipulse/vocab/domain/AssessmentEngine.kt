package com.lexipulse.vocab.domain

import kotlin.random.Random

/**
 * Progressive Cognitive Load Assessment Engine.
 * Selects the optimal quiz format based on FSRS mastery stage and builds
 * high-interference distractors from precomputed confusable pairs.
 */
object AssessmentEngine {

    fun selectQuizType(
        item: StudyQueueItem,
        studyMode: StudyMode,
        hasAudio: Boolean = true,
        random: Random = Random.Default
    ): QuizType {
        if (item.isNewIntro) return QuizType.LEARN_INTRO
        if (studyMode == StudyMode.FLASHCARD_FLIP) return QuizType.RECOGNIZE_EN_TO_ZH

        val p = item.progress ?: return QuizType.RECOGNIZE_EN_TO_ZH
        val word = item.word

        // Level 4: High stability -> Active spelling recall
        if (p.state == FsrsState.REVIEW && p.stability >= 14.0 && word.word.length in 4..16 && word.word.all { it.isLetter() }) {
            return if (random.nextFloat() < 0.72f) QuizType.ACTIVE_SPELLING else QuizType.DISCRIMINATE_NUANCE
        }

        // Level 3: Moderate stability or leech with synonym group / English definition -> Nuance discrimination
        if ((p.stability >= 5.0 || p.isLeech) &&
            (word.synonymGroupId != null || word.definition.isNotBlank())
        ) {
            return if (random.nextFloat() < 0.65f) QuizType.DISCRIMINATE_NUANCE else QuizType.RECALL_ZH_TO_EN
        }

        // Level 2: Consolidation -> Audio-to-word or ZH-to-EN recall
        if (p.state == FsrsState.REVIEW && p.stability >= 2.0) {
            return if (hasAudio && random.nextFloat() < 0.45f) {
                QuizType.AUDIO_TO_WORD
            } else {
                QuizType.RECALL_ZH_TO_EN
            }
        }

        // Level 1: Early recognition
        return QuizType.RECOGNIZE_EN_TO_ZH
    }

    fun buildQuestion(
        word: WordEntry,
        quizType: QuizType,
        distractors: List<ConfusableCandidate>,
        synonymGroup: SynonymGroup?,
        rootText: String?,
        rootMeaningZh: String?,
        random: Random = Random.Default
    ): QuizQuestion {
        if (quizType == QuizType.LEARN_INTRO) {
            return QuizQuestion(
                word = word,
                quizType = QuizType.LEARN_INTRO,
                prompt = word.word,
                subtitle = word.phonetic,
                hintText = rootMeaningZh ?: "",
                explanationSummary = word.translation
            )
        }

        if (quizType == QuizType.ACTIVE_SPELLING) {
            val target = word.wordLower.filter { it.isLetter() }
            val extraChars = "etaoinshrdlcumwfgypbvkjxqz"
            val pool = target.toMutableList()
            val extraCount = (4 - (target.length / 4)).coerceIn(2, 4)
            repeat(extraCount) {
                pool += extraChars[random.nextInt(extraChars.length)]
            }
            pool.shuffle(random)
            val rootHint = if (rootText != null && rootMeaningZh != null) {
                "词根提示：$rootText ($rootMeaningZh)"
            } else {
                "首字母提示：${target.firstOrNull()?.uppercaseChar() ?: ""}，共 ${target.length} 个字母"
            }
            return QuizQuestion(
                word = word,
                quizType = QuizType.ACTIVE_SPELLING,
                prompt = word.translationShort,
                subtitle = if (word.phonetic.isNotBlank()) "/${word.phonetic}/" else word.posPrimary,
                hintText = rootHint,
                spellingTarget = target,
                letterTiles = pool,
                explanationSummary = "${word.word} · ${word.translationShort}"
            )
        }

        // Build 3 unique distractors + 1 target = 4 choices
        val uniqueDistractors = distractors
            .asSequence()
            .filter { it.word.id != word.id && it.word.wordLower != word.wordLower }
            .distinctBy { it.word.translationShort }
            .take(3)
            .toList()

        val allWords = (uniqueDistractors.map { it.word to it.reasonLabelZh } + (word to "目标词"))
            .shuffled(random)
        val correctIdx = allWords.indexOfFirst { it.first.id == word.id }.coerceAtLeast(0)

        return when (quizType) {
            QuizType.RECOGNIZE_EN_TO_ZH -> {
                val options = allWords.map { (w, tag) ->
                    QuizOption(
                        wordId = w.id,
                        primaryText = w.translationShort,
                        secondaryText = "${w.word}  /${w.phonetic}/",
                        tagText = if (w.id == word.id) "" else tag
                    )
                }
                QuizQuestion(
                    word = word,
                    quizType = quizType,
                    prompt = word.word,
                    subtitle = if (word.phonetic.isNotBlank()) "/${word.phonetic}/" else word.tierLabelZh,
                    hintText = rootMeaningZh?.let { "词根脉络：${rootText ?: ""} = $it" } ?: word.maskedDefinition(""),
                    options = options,
                    correctIndex = correctIdx,
                    explanationSummary = word.translation
                )
            }

            QuizType.RECALL_ZH_TO_EN -> {
                val options = allWords.map { (w, tag) ->
                    QuizOption(
                        wordId = w.id,
                        primaryText = w.word,
                        secondaryText = w.translationShort,
                        tagText = if (w.id == word.id) "" else tag
                    )
                }
                QuizQuestion(
                    word = word,
                    quizType = quizType,
                    prompt = word.translationShort,
                    subtitle = "根据中文释义提取对应英文单词",
                    hintText = rootMeaningZh?.let { "词根线索：${rootText ?: ""} ($it)" }
                        ?: "词首提示：${word.word.take(2)}...",
                    options = options,
                    correctIndex = correctIdx,
                    explanationSummary = "${word.word}：${word.translationShort}"
                )
            }

            QuizType.AUDIO_TO_WORD -> {
                val options = allWords.map { (w, tag) ->
                    QuizOption(
                        wordId = w.id,
                        primaryText = w.word,
                        secondaryText = w.translationShort,
                        tagText = if (w.id == word.id) "" else tag
                    )
                }
                QuizQuestion(
                    word = word,
                    quizType = quizType,
                    prompt = "点击喇叭聆听发音",
                    subtitle = "结合音标与语音识别正确拼写词形",
                    hintText = if (word.phonetic.isNotBlank()) "音标提示：/${word.phonetic}/" else word.translationShort,
                    options = options,
                    correctIndex = correctIdx,
                    explanationSummary = "${word.word} /${word.phonetic}/ · ${word.translationShort}"
                )
            }

            QuizType.DISCRIMINATE_NUANCE -> {
                val memberNuance = synonymGroup?.members
                    ?.firstOrNull { it.wordId == word.id }
                    ?.nuanceZh
                val maskedNuance = memberNuance
                    ?.replace(Regex("\\b${Regex.escape(word.word)}\\w*\\b", RegexOption.IGNORE_CASE), "_____")
                    ?.takeIf { it.isNotBlank() }

                val promptText = when {
                    maskedNuance != null -> "细微辨析：$maskedNuance"
                    word.definition.isNotBlank() -> word.maskedDefinition()
                    else -> word.translationShort
                }
                val subtitleText = synonymGroup?.summaryZh?.take(90)
                    ?: "从高度易混的词形或同根词中精准锁定答案"

                val options = allWords.map { (w, tag) ->
                    QuizOption(
                        wordId = w.id,
                        primaryText = w.word,
                        secondaryText = w.translationShort,
                        tagText = if (w.id == word.id) "" else tag
                    )
                }
                QuizQuestion(
                    word = word,
                    quizType = quizType,
                    prompt = promptText,
                    subtitle = subtitleText,
                    hintText = "目标释义：${word.translationShort}",
                    options = options,
                    correctIndex = correctIdx,
                    explanationSummary = synonymGroup?.let { "${it.title}\n${memberNuance ?: word.translationShort}" }
                        ?: word.translation
                )
            }

            else -> error("Unhandled quizType $quizType")
        }
    }

    fun evaluateSpelling(input: String, target: String): Pair<Boolean, List<CharFeedback>> {
        val cleanInput = input.trim().lowercase().filter { it.isLetter() }
        val cleanTarget = target.trim().lowercase().filter { it.isLetter() }
        val isCorrect = cleanInput == cleanTarget
        val feedback = cleanTarget.mapIndexed { idx, expected ->
            val actual = cleanInput.getOrNull(idx)
            when {
                actual == null -> CharFeedback(expected, CharDiffState.MISSING)
                actual == expected -> CharFeedback(expected, CharDiffState.CORRECT)
                else -> CharFeedback(actual, CharDiffState.WRONG)
            }
        }
        return isCorrect to feedback
    }
}
