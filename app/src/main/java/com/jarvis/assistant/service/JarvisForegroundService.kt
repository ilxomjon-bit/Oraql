package com.jarvis.assistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.R
import com.jarvis.assistant.core.JarvisOrchestrator
import com.jarvis.assistant.core.WakeWordPreferences

/**
 * Jarvis'ni ekran o'chirilgan yoki ilova fonga o'tgan holatda ham "tirik"
 * ushlab turadigan xizmat. Android 8+ da uzoq muddat ishlaydigan har qanday
 * fon ishi — foreground service va doimiy bildirishnoma orqali bo'lishi
 * shart, aks holda tizim jarayonni istalgan payt o'ldiradi.
 *
 * MUHIM: bu xizmat o'zi hech qanday maxfiy amal bajarmaydi — u faqat
 * JarvisOrchestrator'ni (va u orqali butun consent/audit zanjirini) tirik
 * ushlab turadi. Haqiqiy xavfsizlik qoidalari (ConsentManager, SpeakerVerifier,
 * PrivacyPolicy) o'zgarishsiz qoladi.
 */
class JarvisForegroundService : Service() {

    private var orchestrator: JarvisOrchestrator? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        orchestrator = JarvisOrchestrator(applicationContext)
        isRunning = true
        // Foydalanuvchi MainActivity'da avval yoqqan bo'lsa, xizmat qayta
        // ishga tushganda ham wake-word holatini tiklaymiz.
        if (WakeWordPreferences.isEnabled(applicationContext)) {
            orchestrator?.enableWakeWord()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Har bir onStartCommand chaqiruvida bildirishnomani qayta ko'rsatamiz —
        // bu Android'ning "foreground service 5 soniya ichida startForeground
        // chaqirishi kerak" talabini qondiradi, hatto xizmat allaqachon
        // ishlab turgan bo'lsa ham xavfsiz (startForeground idempotent).
        startForeground(NOTIFICATION_ID, buildNotification())

        when (intent?.action) {
            ACTION_PUSH_TO_TALK -> orchestrator?.onPushToTalk()
            ACTION_ENABLE_WAKE_WORD -> {
                WakeWordPreferences.setEnabled(applicationContext, true)
                orchestrator?.enableWakeWord()
            }
            ACTION_DISABLE_WAKE_WORD -> {
                WakeWordPreferences.setEnabled(applicationContext, false)
                orchestrator?.disableWakeWord()
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        // START_STICKY: tizim xotira yetishmovchiligi tufayli xizmatni
        // o'ldirsa, keyinroq uni (intent'siz) qayta tiklashga harakat qiladi —
        // Jarvis "fonda tayyor" rejimiga qaytishi uchun.
        return START_STICKY
    }

    override fun onDestroy() {
        orchestrator?.shutdown()
        orchestrator = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null // bu xizmatga bog'lanish (bind) kerak emas

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.foreground_channel_name),
            NotificationManager.IMPORTANCE_LOW // ovozsiz, lekin doim ko'rinadigan bildirishnoma
        ).apply {
            description = getString(R.string.foreground_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val pushToTalkIntent = PendingIntent.getService(
            this, 0,
            Intent(this, JarvisForegroundService::class.java).setAction(ACTION_PUSH_TO_TALK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, JarvisForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.foreground_notification_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.foreground_action_talk), pushToTalkIntent)
            .addAction(0, getString(R.string.foreground_action_stop), stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_foreground"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_PUSH_TO_TALK = "com.jarvis.assistant.action.PUSH_TO_TALK"
        const val ACTION_STOP = "com.jarvis.assistant.action.STOP"
        const val ACTION_ENABLE_WAKE_WORD = "com.jarvis.assistant.action.ENABLE_WAKE_WORD"
        const val ACTION_DISABLE_WAKE_WORD = "com.jarvis.assistant.action.DISABLE_WAKE_WORD"

        // MainActivity'da statusni ko'rsatish uchun oddiy bayroq — bu xizmat
        // va Activity bir xil jarayonda (process) ishlaganligi uchun yetarli;
        // alohida jarayon kerak bo'lsa, buning o'rniga bind/broadcast kerak bo'lardi.
        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
