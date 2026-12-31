package com.jarvis.assistant.core

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/**
 * Mavzu (kun/tun) tanlovi — avval ilova faqat tizim sozlamasiga
 * ("Avtomatik jadval" ham shu yerda ishlaydi) qarab kun/tun o'rtasida
 * o'tardi, lekin ilova ICHIDA buni qo'lda almashtirish uchun tugma yo'q
 * edi. Endi foydalanuvchi "Kunduzgi / Tungi / Tizimga mos" orasidan
 * tanlashi mumkin — tanlov qurilmada saqlanadi va ilova har ochilganda
 * (JarvisApplication.onCreate) qayta qo'llaniladi.
 */
object ThemePreferences {

    enum class Mode { LIGHT, DARK, SYSTEM }

    private const val PREFS_NAME = "jarvis_theme_prefs"
    private const val KEY_MODE = "theme_mode"

    fun getMode(context: Context): Mode {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODE, Mode.SYSTEM.name)
        return try {
            Mode.valueOf(stored ?: Mode.SYSTEM.name)
        } catch (e: IllegalArgumentException) {
            Mode.SYSTEM
        }
    }

    fun setMode(context: Context, mode: Mode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.name)
            .apply()
        applyMode(mode)
    }

    /**
     * Saqlangan tanlovni AppCompatDelegate'ga qo'llaydi. Ilova boshlanishida
     * (JarvisApplication.onCreate, har qanday ekran ochilishidan OLDIN)
     * chaqiriladi, shuning uchun foydalanuvchi oldingi tanlovi darhol
     * qo'llanadi (yarqillash/boshqa mavzuda bir lahza ko'rinib ketish yo'q).
     */
    fun applySavedMode(context: Context) {
        applyMode(getMode(context))
    }

    private fun applyMode(mode: Mode) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                Mode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                Mode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                Mode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
