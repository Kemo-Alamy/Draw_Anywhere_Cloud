package com.shafra.app.feature.dailyriddle.domain

import kotlinx.serialization.Serializable

@Serializable
data class Riddle(
    val index: Int,
    val question: String,
    val acceptedAnswers: List<String>,
    val canonicalAnswer: String,
    val difficulty: Int = 3,
    val hint: String = ""
)

@Serializable
enum class AttemptStatus {
    IN_PROGRESS,
    SOLVED,
    FAILED
}

@Serializable
data class DailyProgress(
    val dayKey: String,
    val riddleIndex: Int,
    val guesses: List<String> = emptyList(),
    val status: AttemptStatus = AttemptStatus.IN_PROGRESS,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalSolved: Int = 0,
    val completedDaysCount: Int = 0,
    val selectedDifficulty: Int? = null,
    val hintUsed: Boolean = false,
    val streakFreezes: Int = 0,
    val firstTrySolves: Int = 0,
    val hardFireSolved: Int = 0
)

enum class GuessOutcome {
    IGNORED_EMPTY,
    IGNORED_LOCKED,
    WRONG_TRY_AGAIN,
    SOLVED,
    FAILED_OUT_OF_ATTEMPTS
}

data class AttemptResult(
    val progress: DailyProgress,
    val outcome: GuessOutcome
)

data class UserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val profileLocked: Boolean = false,
    val avatarBase64: String? = null
)
