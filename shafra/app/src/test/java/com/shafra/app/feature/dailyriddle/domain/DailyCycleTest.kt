package com.shafra.app.feature.dailyriddle.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class DailyCycleTest {

    @Test
    fun beforeFourAmStaysOnPreviousDayKey() {
        val lateNight = LocalDateTime.of(2026, 12, 22, 3, 55)
        assertEquals("2026-12-21", DailyCycle.dayKeyFor(lateNight))
    }

    @Test
    fun atFourAmFlipsToNewDayKey() {
        val dawn = LocalDateTime.of(2026, 12, 22, 4, 0)
        assertEquals("2026-12-22", DailyCycle.dayKeyFor(dawn))
    }

    @Test
    fun remainingUntilResetCalculatesCorrectDuration() {
        val lateNight = LocalDateTime.of(2026, 12, 22, 3, 55)
        val remaining = DailyCycle.remainingUntilReset(lateNight)
        assertEquals(300L, remaining.seconds)
    }

    @Test
    fun firstDayStartsAtRiddleOne() {
        assertEquals(1, DailyCycle.riddleIndexForUser(completedDaysCount = 0, totalRiddles = 5000))
        assertEquals(2, DailyCycle.riddleIndexForUser(completedDaysCount = 1, totalRiddles = 5000))
        assertEquals(1, DailyCycle.riddleIndexForUser(completedDaysCount = 5000, totalRiddles = 5000))
    }
}
