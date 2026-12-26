package com.shafra.app.feature.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NotificationPlanTest {

    @Test
    fun unsolvedSchedulesNineTwelveAndTwentyOneNeverFourAm() {
        val slots = NotificationPlan.slotsForToday(isSolvedOrLocked = false)
        assertEquals(listOf(9, 12, 21), slots.map { it.hour })
        assertFalse(slots.any { it.hour == 4 })
    }

    @Test
    fun solvedKeepsOnlyNextMorningNineAm() {
        val slots = NotificationPlan.slotsForToday(isSolvedOrLocked = true)
        assertEquals(listOf(9), slots.map { it.hour })
    }
}
