package com.jarvis.assistant.web

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.jarvis.assistant.permission.Action
import com.jarvis.assistant.permission.ConsentManager

/**
 * Har qanday veb-sahifa shu orqali ochiladi — to'g'ridan-to'g'ri Intent bilan emas.
 * Chrome Custom Tabs ishlatiladi: foydalanuvchi sahifani ko'radi, lekin ilova
 * sahifa ichidagi ma'lumotni (parol, forma) o'qiy olmaydi — bu qo'shimcha xavfsizlik qatlami.
 */
object WebGateway {

    suspend fun openUrl(context: Context, url: String): Boolean {
        val approved = ConsentManager.requestConsent(context, Action.OpenUrl(url))
        if (!approved) return false
        openUrlDirect(context, url)
        return true
    }

    /**
     * Rozilik ALLAQACHON olingan chaqiruvchilar uchun (masalan
     * JarvisAccessibilityService.requestExecute, u o'zi requestConsent'ni
     * chaqirgan bo'ladi) — shu yerda qayta so'ralmaydi, faqat ochadi.
     */
    fun openUrlDirect(context: Context, url: String) {
        CustomTabsIntent.Builder()
            .build()
            .launchUrl(context, Uri.parse(url))
    }
}
