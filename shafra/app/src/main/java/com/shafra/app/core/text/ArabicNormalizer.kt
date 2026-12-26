package com.shafra.app.core.text

object ArabicNormalizer {

    private val DIACRITICS_AND_TATWEEL_REGEX = Regex("[\\u0610-\\u061A\\u0640\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]+")
    private val PUNCTUATION_REGEX = Regex("[\\p{Punct}،؟؛]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Normalizes Arabic text for forgiving, accurate riddle answer matching:
     * - Strips tashkeel/diacritics and tatweel (ـ) completely (no space)
     * - Unifies hamza forms (أ إ آ ٱ -> ا)
     * - Unifies taa marbuta (ة -> ه) and alif maqsura (ى -> ي)
     * - Collapses spaces and strips punctuation
     */
    fun normalize(input: String): String {
        val trimmed = input.trim().lowercase()
        if (trimmed.isEmpty()) return ""

        val noDiacritics = DIACRITICS_AND_TATWEEL_REGEX.replace(trimmed, "")
        val noPunct = PUNCTUATION_REGEX.replace(noDiacritics, " ")

        val unified = buildString(noPunct.length) {
            for (ch in noPunct) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                    'ؤ' -> append('و')
                    'ئ' -> append('ي')
                    'ة' -> append('ه')
                    'ى' -> append('ي')
                    else -> append(ch)
                }
            }
        }

        return MULTI_SPACE_REGEX.replace(unified.trim(), " ")
    }

    private fun stripDefiniteArticle(word: String): String {
        return if (word.startsWith("ال") && word.length > 3) {
            word.substring(2)
        } else {
            word
        }
    }

    /**
     * Returns true if [userInput] matches any item in [acceptedAnswers],
     * accounting for Arabic normalization and optional leading "ال".
     */
    fun isMatch(userInput: String, acceptedAnswers: List<String>): Boolean {
        val normalizedInput = normalize(userInput)
        if (normalizedInput.isEmpty()) return false

        val strippedInput = normalizedInput
            .split(" ")
            .joinToString(" ") { stripDefiniteArticle(it) }

        return acceptedAnswers.any { rawCandidate ->
            val candidate = normalize(rawCandidate)
            if (candidate.isEmpty()) return@any false
            val strippedCandidate = candidate
                .split(" ")
                .joinToString(" ") { stripDefiniteArticle(it) }

            normalizedInput == candidate || strippedInput == strippedCandidate
        }
    }
}
