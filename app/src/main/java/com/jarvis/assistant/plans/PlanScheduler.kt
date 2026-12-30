package com.jarvis.assistant.plans

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import java.util.Calendar

/**
 * Eslatma vaqtini rejalashtiradi. ATAYLAB "aniq" (exact) alarm EMAS —
 * SCHEDULE_EXACT_ALARM ruxsati Android 12+'da alohida, Play Store
 * tomonidan qattiq tekshiriladigan "cheklangan ruxsat" (xuddi avvalgi
 * SEND_SMS kabi — docs/play-store/permissions-justification.md'ga
 * qarang). Eslatma bir necha daqiqa kech kelishi muhim emas, shuning
 * uchun hech qanday maxsus ruxsatsiz ishlaydigan setWindow() ishlatiladi
 * (5 daqiqalik oyna).
 */
object PlanScheduler {

    private const val WINDOW_MILLIS = 5 * 60 * 1000L

    private fun pendingIntent(context: Context, planId: Long): PendingIntent {
        val intent = Intent(context, PlanReminderReceiver::class.java).apply {
            action = ACTION_PLAN_REMINDER
            putExtra(EXTRA_PLAN_ID, planId)
        }
        return PendingIntent.getBroadcast(
            context,
            planId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, plan: PlanEntity) {
        val reminderMillis = plan.triggerMillis - plan.reminderMinutesBefore * 60_000L
        // O'tib ketgan vaqt uchun eslatma qo'ymaymiz.
        if (reminderMillis <= System.currentTimeMillis()) return

        val alarmManager = ContextCompat.getSystemService(context, AlarmManager::class.java) ?: return
        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            reminderMillis,
            WINDOW_MILLIS,
            pendingIntent(context, plan.id)
        )
    }

    fun cancel(context: Context, planId: Long) {
        val alarmManager = ContextCompat.getSystemService(context, AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context, planId))
    }

    /** Takrorlanadigan reja uchun [after]dan keyingi birinchi vaqtni hisoblaydi. */
    fun nextOccurrence(after: Long, recurrence: PlanRecurrence): Long? {
        if (recurrence == PlanRecurrence.NONE) return null
        val cal = Calendar.getInstance().apply { timeInMillis = after }
        when (recurrence) {
            PlanRecurrence.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            PlanRecurrence.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            PlanRecurrence.MONTHLY -> cal.add(Calendar.MONTH, 1)
            PlanRecurrence.YEARLY -> cal.add(Calendar.YEAR, 1)
            PlanRecurrence.NONE -> {}
        }
        return cal.timeInMillis
    }

    const val ACTION_PLAN_REMINDER = "com.jarvis.assistant.ACTION_PLAN_REMINDER"
    const val EXTRA_PLAN_ID = "plan_id"
}
