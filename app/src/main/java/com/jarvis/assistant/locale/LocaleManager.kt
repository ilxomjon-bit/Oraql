package com.jarvis.assistant.locale

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

/**
 * Ilovaning tilini tizim tilidan mustaqil boshqaradi: foydalanuvchi Jarvis
 * bilan qaysi tilda gaplashmoqchi boʻlsa, shu tanlov saqlanadi va butun
 * ilova (UI matnlari + Persona javoblari + STT/TTS) shu tilga moslanadi.
 *
 * Qoʻllab-quvvatlanadigan tillar ochiq roʻyxat: yangi til qoʻshish uchun
 * faqat values-&lt;kod> resursini va SUPPORTED ro'yxatini kengaytirish kifoya.
 */
object LocaleManager {

    data class AppLanguage(val code: String, val displayName: String)

    val SUPPORTED = listOf(
        AppLanguage("uz", "O'zbekcha"),
        AppLanguage("en", "English"),
        AppLanguage("ru", "Русский"),
        AppLanguage("zh", "中文"),
        AppLanguage("ko", "한국어"),
        AppLanguage("ja", "日本語"),
        AppLanguage("es", "Español"),
        AppLanguage("pt", "Português"),
        AppLanguage("fr", "Français"),
        AppLanguage("de", "Deutsch"),
        AppLanguage("ar", "العربية"),
        AppLanguage("tr", "Türkçe"),
        AppLanguage("fa", "فارسی"),
        AppLanguage("hi", "हिन्दी"),
        AppLanguage("ur", "اردو"),
        AppLanguage("bn", "বাংলা"),
        AppLanguage("id", "Bahasa Indonesia"),
        AppLanguage("it", "Italiano")
    )

    private const val PREFS = "jarvis_locale_prefs"
    private const val KEY_LANG = "selected_language"
    private const val DEFAULT_LANG = "uz"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getSelectedLanguage(context: Context): String =
        prefs(context).getString(KEY_LANG, DEFAULT_LANG) ?: DEFAULT_LANG

    fun setSelectedLanguage(context: Context, languageCode: String) {
        prefs(context).edit().putString(KEY_LANG, languageCode).apply()
    }

    /** BCP-47 tegi, STT/TTS uchun (masalan "uz-UZ", "en-US", "ru-RU"). */
    fun toBcp47(languageCode: String): String = when (languageCode) {
        "en" -> "en-US"
        "ru" -> "ru-RU"
        "zh" -> "zh-CN"
        "ko" -> "ko-KR"
        "ja" -> "ja-JP"
        "es" -> "es-ES"
        "pt" -> "pt-PT"
        "fr" -> "fr-FR"
        "de" -> "de-DE"
        "ar" -> "ar-SA"
        "tr" -> "tr-TR"
        "fa" -> "fa-IR"
        "hi" -> "hi-IN"
        "ur" -> "ur-PK"
        "bn" -> "bn-BD"
        "id" -> "id-ID"
        "it" -> "it-IT"
        else -> "uz-UZ"
    }

    /**
     * Activity/Service kontekstini tanlangan tilga moslab qaytaradi.
     * MainActivity.attachBaseContext() ichida chaqiriladi, shunda
     * strings.xml resurslari (values-&lt;kod>) toʻgʻri tilda yuklanadi.
     */
    fun wrap(context: Context): Context {
        val langCode = getSelectedLanguage(context)
        val locale = Locale(langCode)
        Locale.setDefault(locale)

        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
