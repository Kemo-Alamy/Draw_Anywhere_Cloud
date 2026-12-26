package com.shafra.app.feature.dailyriddle.domain

import com.shafra.app.core.text.ArabicNormalizer

object RiddleAttemptEngine {
    const val MAX_ATTEMPTS = 3
    const val MAX_STREAK_FREEZES = 2

    fun submitGuess(
        progress: DailyProgress,
        riddle: Riddle,
        rawInput: String
    ): AttemptResult {
        if (progress.status != AttemptStatus.IN_PROGRESS) {
            return AttemptResult(progress, GuessOutcome.IGNORED_LOCKED)
        }

        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            return AttemptResult(progress, GuessOutcome.IGNORED_EMPTY)
        }

        val updatedGuesses = progress.guesses + cleaned
        val isCorrect = ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)

        if (isCorrect) {
            val newStreak = progress.currentStreak + 1
            val earnedFreeze = if (newStreak % 7 == 0) 1 else 0
            val updated = progress.copy(
                guesses = updatedGuesses,
                status = AttemptStatus.SOLVED,
                currentStreak = newStreak,
                bestStreak = maxOf(progress.bestStreak, newStreak),
                totalSolved = progress.totalSolved + 1,
                streakFreezes = (progress.streakFreezes + earnedFreeze).coerceAtMost(MAX_STREAK_FREEZES),
                firstTrySolves = progress.firstTrySolves + if (updatedGuesses.size == 1) 1 else 0,
                hardFireSolved = progress.hardFireSolved + if (riddle.difficulty == 5) 1 else 0
            )
            return AttemptResult(updated, GuessOutcome.SOLVED)
        }

        return if (updatedGuesses.size >= MAX_ATTEMPTS) {
            val updated = progress.copy(
                guesses = updatedGuesses,
                status = AttemptStatus.FAILED,
                currentStreak = 0
            )
            AttemptResult(updated, GuessOutcome.FAILED_OUT_OF_ATTEMPTS)
        } else {
            val updated = progress.copy(guesses = updatedGuesses)
            AttemptResult(updated, GuessOutcome.WRONG_TRY_AGAIN)
        }
    }
}
