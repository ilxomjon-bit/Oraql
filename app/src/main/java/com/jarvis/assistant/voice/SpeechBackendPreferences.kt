package com.jarvis.assistant.voice

import android.content.Context

enum class SpeechBackend { ONLINE, OFFLINE }

/**
 * Qaysi nutq-tanish usuli ishlatilishini saqlaydi:
 *  - ONLINE (standart) — Android/Google xizmati (SpeechToText.kt), internet talab qiladi.
 *  - OFFLINE — Vosk (VoskOfflineRecognizer.kt), internetsiz, lekin faqat
 *    model yuklab olingan va shu til qo'llab-quvvatlansa (hozircha en/ru).
 */
object SpeechBackendPreferences {
    private const val PREFS = "jarvis_speech_backend_prefs"
    private const val KEY_BACKEND = "backend"

    fun get(context: Context): SpeechBackend {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_BACKEND, SpeechBackend.ONLINE.name)
        return runCatching { SpeechBackend.valueOf(value ?: SpeechBackend.ONLINE.name) }
            .getOrDefault(SpeechBackend.ONLINE)
    }

    fun set(context: Context, backend: SpeechBackend) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_BACKEND, backend.name).apply()
    }
}
