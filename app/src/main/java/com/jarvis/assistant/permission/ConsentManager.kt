package com.jarvis.assistant.permission

import android.app.AlertDialog
import android.content.Context
import com.jarvis.assistant.R
import com.jarvis.assistant.privacy.AuditLog
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Har bir amal shu yerdan o'tadi: PENDING_CONFIRMATION -> CONFIRMED/DENIED -> EXECUTED.
 * Hech qanday Action to'g'ridan-to'g'ri bajarilmaydi — avval shu funksiya chaqiriladi.
 *
 * MEDIUM/HIGH xavfli va `leavesDevice = true` amallar uchun tasdiq matni
 * qo'shimcha ogohlantirish bilan ko'rsatiladi.
 */
object ConsentManager {

    suspend fun requestConsent(context: Context, action: Action): Boolean {
        val approved = suspendCancellableCoroutine<Boolean> { cont ->
            // context.getString(...) joriy ilova tiliga (LocaleManager.wrap) mos
            // resursdan o'qiydi, shuning uchun tasdiq dialogi ham tanlangan tilda chiqadi.
            val message = buildString {
                append(action.localizedDescription(context))
                if (action.leavesDevice) {
                    append("\n\n⚠️ ").append(context.getString(R.string.consent_warning_leaves_device))
                }
                if (action.riskLevel == RiskLevel.HIGH) {
                    append("\n⚠️ ").append(context.getString(R.string.consent_warning_high_risk))
                }
            }

            AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.app_name))
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(context.getString(R.string.action_approve)) { _, _ ->
                    if (cont.isActive) cont.resume(true)
                }
                .setNegativeButton(context.getString(R.string.action_deny)) { _, _ ->
                    if (cont.isActive) cont.resume(false)
                }
                .show()
        }

        // Room'ga yozish endi suspend (IO) — bu suspend funksiya ichida bo'lgani
        // uchun to'g'ridan-to'g'ri await qilinadi, alohida coroutine kerak emas.
        AuditLog.record(
            context = context,
            action = action.localizedDescription(context),
            riskLevel = action.riskLevel,
            approved = approved,
            leftDevice = action.leavesDevice
        )

        return approved
    }
}
