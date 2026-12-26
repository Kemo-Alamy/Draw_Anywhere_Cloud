package com.shafra.app.feature.rooms

data class RoomPlayer(
    val uid: String = "",
    val displayName: String = "",
    val avatarBase64: String? = null,
    val micOn: Boolean = false
)

data class ChallengeRoom(
    val code: String = "",
    val name: String = "",
    val password: String = "",
    val hostUid: String = "",
    val difficulty: Int = 3,
    val riddleIndex: Int = 1,
    val players: List<RoomPlayer> = emptyList(),
    val scores: Map<String, Int> = emptyMap(),
    val wins: Map<String, Int> = emptyMap(),
    val currentTurnIndex: Int = 0,
    val status: String = "playing", // "playing" | "solved"
    val winnerUid: String? = null,
    val winnerName: String? = null,
    val lastGuessText: String = "",
    val lastGuessBy: String = "",
    val lastGuessCorrect: Boolean? = null,
    val hintRevealed: Boolean = false,
    val hintText: String = "",
    val hintUnlockedBy: String = "",
    val roundNumber: Int = 1,
    val targetRounds: Int = 0,
    val mode: String = "classic",
    val hearts: Map<String, Int> = emptyMap(),
    val streaks: Map<String, Int> = emptyMap(),
    val revealedIndices: List<Int> = emptyList(),
    val roundStartedAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isFull: Boolean get() = players.size >= MAX_PLAYERS
    val hasPassword: Boolean get() = password.isNotBlank()
    val activePlayer: RoomPlayer? get() = players.getOrNull(currentTurnIndex.coerceIn(0, (players.size - 1).coerceAtLeast(0)))
    val topWins: Int get() = wins.values.maxOrNull() ?: 0
    fun firstLetterDurationSec(): Int = when (difficulty) {
        2, 3 -> 30
        4 -> 45
        5 -> 60
        else -> 30
    }
    fun firstLetterBaseReward(): Int = when (difficulty) {
        2 -> 15
        3 -> 20
        4 -> 25
        5 -> 35
        else -> 20
    }

    companion object {
        const val MAX_PLAYERS = 4
        const val POINTS_PER_SOLVE = 10
        const val HINT_COST_POINTS = 20
    }
}
