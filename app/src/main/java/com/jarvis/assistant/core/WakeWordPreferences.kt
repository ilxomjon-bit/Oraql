package com.jarvis.assistant.core

import android.content.Context

/**
 * Wake-word yoqilgan-yoqilmaganligini saqlaydi. Bu maxfiy ma'lumot emas
 * (faqat bitta boolean sozlama), shuning uchun oddiy SharedPreferences
 * yetarli — ApiKeyStore/SpeakerVerifier'dagi kabi shifrlash shart emas.
 */
object WakeWordPreferences {
    private const val PREFS = "jarvis_wakeword_prefs"
    private const val KEY_ENABLED = "wake_word_enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false) // standart: o'chiq

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }
}
