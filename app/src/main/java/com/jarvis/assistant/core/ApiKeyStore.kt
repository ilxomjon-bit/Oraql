package com.jarvis.assistant.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Tashqi AI xizmatlarining (Claude, GPT va h.k.) API kalitlarini qurilmada
 * shifrlangan holda saqlaydi (Android Keystore orqali). Kalitlar hech qachon
 * log'ga yoki AuditLog'ga yozilmaydi — faqat so'rov headerida ishlatiladi.
 *
 * Kalit UI orqali kiritiladi (hozircha: keyinroq Settings ekrani qo'shiladi,
 * hozir dev/test uchun setKey() to'g'ridan-to'g'ri chaqiriladi).
 */
object ApiKeyStore {

    private const val FILE_NAME = "jarvis_secure_keys"
    private const val KEY_CLAUDE = "claude_api_key"
    private const val KEY_OPENAI = "openai_api_key"

    private fun prefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun getClaudeApiKey(context: Context): String? =
        prefs(context).getString(KEY_CLAUDE, null)

    fun setClaudeApiKey(context: Context, apiKey: String) {
        prefs(context).edit().putString(KEY_CLAUDE, apiKey).apply()
    }

    fun hasClaudeApiKey(context: Context): Boolean =
        !getClaudeApiKey(context).isNullOrBlank()

    fun clearClaudeApiKey(context: Context) {
        prefs(context).edit().remove(KEY_CLAUDE).apply()
    }

    fun getOpenAiApiKey(context: Context): String? =
        prefs(context).getString(KEY_OPENAI, null)

    fun setOpenAiApiKey(context: Context, apiKey: String) {
        prefs(context).edit().putString(KEY_OPENAI, apiKey).apply()
    }

    fun hasOpenAiApiKey(context: Context): Boolean =
        !getOpenAiApiKey(context).isNullOrBlank()

    fun clearOpenAiApiKey(context: Context) {
        prefs(context).edit().remove(KEY_OPENAI).apply()
    }
}
