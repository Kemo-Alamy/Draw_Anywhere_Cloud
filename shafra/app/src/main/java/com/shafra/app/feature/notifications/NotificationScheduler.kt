package com.shafra.app.feature.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class NotificationScheduler(private val context: Context) {

    fun syncForToday(isSolvedOrLocked: Boolean, now: LocalDateTime = LocalDateTime.now()) {
        val wm = WorkManager.getInstance(context)
        if (isSolvedOrLocked) {
            wm.cancelUniqueWork(workName(NotificationPlan.ID_NOON))
            wm.cancelUniqueWork(workName(NotificationPlan.ID_EVENING))
        }

        for (slot in NotificationPlan.slotsForToday(isSolvedOrLocked)) {
            var target = now.toLocalDate().atTime(slot.hour, slot.minute)
            if (!target.isAfter(now)) {
                target = target.plusDays(1)
            }
            val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(1_000L)

            val data = Data.Builder()
                .putInt(RiddleReminderWorker.KEY_ID, slot.id)
                .putString(RiddleReminderWorker.KEY_TITLE, slot.title)
                .putString(RiddleReminderWorker.KEY_BODY, slot.body)
                .build()

            val request = OneTimeWorkRequestBuilder<RiddleReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()

            wm.enqueueUniqueWork(
                workName(slot.id),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun workName(id: Int): String = "shafra_reminder_$id"
}
