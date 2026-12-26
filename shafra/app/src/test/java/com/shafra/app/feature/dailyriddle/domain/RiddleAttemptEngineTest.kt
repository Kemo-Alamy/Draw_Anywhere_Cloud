package com.shafra.app.feature.dailyriddle.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RiddleAttemptEngineTest {

    private val sampleRiddle = Riddle(
        index = 1,
        question = "له عقارب ولا يلدغ، فما هو؟",
        acceptedAnswers = listOf("الساعة", "ساعة"),
        canonicalAnswer = "الساعة",
        difficulty = 2
    )

    @Test
    fun emptyGuessDoesNotConsumeAttempt() {
        val progress = DailyProgress(dayKey = "2026-12-22", riddleIndex = 1)
        val result = RiddleAttemptEngine.submitGuess(progress, sampleRiddle, "   ")
        assertEquals(GuessOutcome.IGNORED_EMPTY, result.outcome)
        assertEquals(0, result.progress.guesses.size)
    }

    @Test
    fun correctGuessSolvesAndIncrementsStreak() {
        val progress = DailyProgress(dayKey = "2026-12-22", riddleIndex = 1, currentStreak = 4, bestStreak = 4)
        val result = RiddleAttemptEngine.submitGuess(progress, sampleRiddle, "ساعه")
        assertEquals(GuessOutcome.SOLVED, result.outcome)
        assertEquals(AttemptStatus.SOLVED, result.progress.status)
        assertEquals(5, result.progress.currentStreak)
        assertEquals(5, result.progress.bestStreak)
    }

    @Test
    fun threeWrongGuessesLockAndResetStreak() {
        var progress = DailyProgress(dayKey = "2026-12-22", riddleIndex = 1, currentStreak = 6, bestStreak = 6)
        progress = RiddleAttemptEngine.submitGuess(progress, sampleRiddle, "قلم").progress
        progress = RiddleAttemptEngine.submitGuess(progress, sampleRiddle, "كتاب").progress
        val finalResult = RiddleAttemptEngine.submitGuess(progress, sampleRiddle, "هاتف")

        assertEquals(GuessOutcome.FAILED_OUT_OF_ATTEMPTS, finalResult.outcome)
        assertEquals(AttemptStatus.FAILED, finalResult.progress.status)
        assertEquals(0, finalResult.progress.currentStreak)
        assertEquals(6, finalResult.progress.bestStreak)

        val locked = RiddleAttemptEngine.submitGuess(finalResult.progress, sampleRiddle, "الساعة")
        assertEquals(GuessOutcome.IGNORED_LOCKED, locked.outcome)
    }
}
