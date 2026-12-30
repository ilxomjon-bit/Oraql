package com.jarvis.assistant.core

import android.content.Context

/**
 * Ilovaning bosh ekranini ochishdan oldin barmoq izi/yuzni tanib olishni
 * talab qilish — API kalitlar, tarix va rejalarni begonalardan himoyalash
 * uchun qo'shimcha qatlam. Standart holatda O'CHIQ (foydalanuvchi o'zi
 * yoqadi), chunki bu qurilma qulfi (PIN/naqsh) ustiga qo'shimcha to'siq —
 * majburiy emas.
 */
object BiometricLockPreferences {
    private const val PREFS = "jarvis_biometric_prefs"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }
}
