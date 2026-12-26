package com.shafra.app.feature.notifications

data class ReminderSlot(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val title: String,
    val body: String
)

object NotificationPlan {
    const val ID_MORNING = 901
    const val ID_NOON = 1201
    const val ID_EVENING = 2101

    /**
     * Never schedules a noisy 04:00 AM ping!
     * - 09:00 AM: Announces today's riddle
     * - 12:00 PM: Reminder (only if unsolved)
     * - 09:00 PM: Final warning (only if unsolved)
     */
    fun slotsForToday(isSolvedOrLocked: Boolean): List<ReminderSlot> {
        val morning = ReminderSlot(
            id = ID_MORNING,
            hour = 9,
            minute = 0,
            title = "شفرة اليوم جاهزة 🔮",
            body = "لغز جديد نزل! فكّه قبل الفجر وحافظ على سلسلتك."
        )
        if (isSolvedOrLocked) {
            return listOf(morning)
        }
        return listOf(
            morning,
            ReminderSlot(
                id = ID_NOON,
                hour = 12,
                minute = 0,
                title = "لسه مفكتش الشفرة؟",
                body = "الوقت بيجري.. جرب محاولتك في لغز النهارده."
            ),
            ReminderSlot(
                id = ID_EVENING,
                hour = 21,
                minute = 0,
                title = "باقي ساعات والشفرة تتقفل!",
                body = "الحق حل لغز اليوم قبل الساعة 4 الفجر."
            )
        )
    }
}
