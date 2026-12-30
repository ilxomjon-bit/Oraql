package com.jarvis.assistant.plans

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * Reja vaqti kelganda PlanScheduler orqali tetiklanadi. Bildirishnoma
 * ko'rsatadi (ilova fonda/o'chiq bo'lsa ham ishlashi uchun eng ishonchli
 * yo'l — TTS faqat JarvisForegroundService ishlab turgandagina mumkin,
 * bu doim ham shunday bo'lavermaydi). Takrorlanadigan reja bo'lsa,
 * keyingi vaqtni hisoblab, qayta rejalashtiradi.
 */
class PlanReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PlanScheduler.ACTION_PLAN_REMINDER) return
        val planId = intent.getLongExtra(PlanScheduler.EXTRA_PLAN_ID, -1L)
        if (planId < 0) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val dao = PlanDatabase.getInstance(appContext).planDao()
                val plan = dao.getById(planId)
                if (plan != null && !plan.completed) {
                    showNotification(appContext, plan)

                    val next = PlanScheduler.nextOccurrence(plan.triggerMillis, plan.recurrence)
                    if (next != null) {
                        val updated = plan.copy(triggerMillis = next)
                        dao.update(updated)
                        PlanScheduler.schedule(appContext, updated)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, plan: PlanEntity) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.plan_reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java)
        val contentIntent = PendingIntent.getActivity(
            context, plan.id.toInt(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(context.getString(R.string.plan_reminder_title))
            .setContentText(plan.title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(plan.id.toInt(), notification)
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_plan_reminders"
    }
}
