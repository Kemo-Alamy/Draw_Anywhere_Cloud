package com.shafra.app.feature.dailyriddle.domain

import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object DailyCycle {
    const val RESET_HOUR = 4
    private val DAY_KEY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    /**
     * Shifts time back by 4 hours so 00:00..03:59 still counts as the previous day's riddle.
     */
    fun dayKeyFor(localNow: LocalDateTime): String {
        return localNow.minusHours(RESET_HOUR.toLong()).toLocalDate().format(DAY_KEY_FORMATTER)
    }

    /**
     * Returns the upcoming 04:00 AM reset timestamp strictly after [localNow].
     */
    fun nextResetAt(localNow: LocalDateTime): LocalDateTime {
        val todayReset = localNow.toLocalDate().atTime(RESET_HOUR, 0)
        return if (localNow.isBefore(todayReset)) {
            todayReset
        } else {
            todayReset.plusDays(1)
        }
    }

    fun remainingUntilReset(localNow: LocalDateTime): Duration {
        val remaining = Duration.between(localNow, nextResetAt(localNow))
        return if (remaining.isNegative) Duration.ZERO else remaining
    }

    /**
     * Maps completed days (0 on first install) to 1-based riddle index within 1..totalRiddles.
     */
    fun riddleIndexForUser(completedDaysCount: Int, totalRiddles: Int = 5000): Int {
        require(totalRiddles > 0) { "totalRiddles must be positive" }
        val safeCount = completedDaysCount.coerceAtLeast(0)
        return (safeCount % totalRiddles) + 1
    }

    fun formatCountdown(duration: Duration): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }
}
