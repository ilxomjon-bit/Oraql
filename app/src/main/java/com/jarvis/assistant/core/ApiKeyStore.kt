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
    private const val KEY_GEMINI = "gemini_api_key"
    private const val KEY_GROK = "grok_api_key"
    private const val KEY_DEEPSEEK = "deepseek_api_key"
    private const val KEY_MISTRAL = "mistral_api_key"
    private const val KEY_QWEN = "qwen_api_key"
    private const val KEY_GROQ = "groq_api_key"
    private const val KEY_PERPLEXITY = "perplexity_api_key"
    private const val KEY_COHERE = "cohere_api_key"
    private const val KEY_YANDEXGPT = "yandexgpt_api_key"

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

    fun getGeminiApiKey(context: Context): String? =
        prefs(context).getString(KEY_GEMINI, null)

    fun setGeminiApiKey(context: Context, apiKey: String) {
        prefs(context).edit().putString(KEY_GEMINI, apiKey).apply()
    }

    fun hasGeminiApiKey(context: Context): Boolean =
        !getGeminiApiKey(context).isNullOrBlank()

    fun clearGeminiApiKey(context: Context) {
        prefs(context).edit().remove(KEY_GEMINI).apply()
    }

    fun getGrokApiKey(context: Context): String? =
        prefs(context).getString(KEY_GROK, null)

    fun setGrokApiKey(context: Context, apiKey: String) {
        prefs(context).edit().putString(KEY_GROK, apiKey).apply()
    }

    fun hasGrokApiKey(context: Context): Boolean =
        !getGrokApiKey(context).isNullOrBlank()

    fun clearGrokApiKey(context: Context) {
        prefs(context).edit().remove(KEY_GROK).apply()
    }

    fun getDeepSeekApiKey(context: Context): String? =
        prefs(context).getString(KEY_DEEPSEEK, null)

    fun setDeepSeekApiKey(context: Context, apiKey: String) {
        prefs(context).edit().putString(KEY_DEEPSEEK, apiKey).apply()
    }

    fun hasDeepSeekApiKey(context: Context): Boolean =
        !getDeepSeekApiKey(context).isNullOrBlank()

    fun clearDeepSeekApiKey(context: Context) {
        prefs(context).edit().remove(KEY_DEEPSEEK).apply()
    }

    fun getMistralApiKey(context: Context): String? = prefs(context).getString(KEY_MISTRAL, null)
    fun setMistralApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_MISTRAL, apiKey).apply() }
    fun hasMistralApiKey(context: Context): Boolean = !getMistralApiKey(context).isNullOrBlank()
    fun clearMistralApiKey(context: Context) { prefs(context).edit().remove(KEY_MISTRAL).apply() }

    fun getQwenApiKey(context: Context): String? = prefs(context).getString(KEY_QWEN, null)
    fun setQwenApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_QWEN, apiKey).apply() }
    fun hasQwenApiKey(context: Context): Boolean = !getQwenApiKey(context).isNullOrBlank()
    fun clearQwenApiKey(context: Context) { prefs(context).edit().remove(KEY_QWEN).apply() }

    fun getGroqApiKey(context: Context): String? = prefs(context).getString(KEY_GROQ, null)
    fun setGroqApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_GROQ, apiKey).apply() }
    fun hasGroqApiKey(context: Context): Boolean = !getGroqApiKey(context).isNullOrBlank()
    fun clearGroqApiKey(context: Context) { prefs(context).edit().remove(KEY_GROQ).apply() }

    fun getPerplexityApiKey(context: Context): String? = prefs(context).getString(KEY_PERPLEXITY, null)
    fun setPerplexityApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_PERPLEXITY, apiKey).apply() }
    fun hasPerplexityApiKey(context: Context): Boolean = !getPerplexityApiKey(context).isNullOrBlank()
    fun clearPerplexityApiKey(context: Context) { prefs(context).edit().remove(KEY_PERPLEXITY).apply() }

    fun getCohereApiKey(context: Context): String? = prefs(context).getString(KEY_COHERE, null)
    fun setCohereApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_COHERE, apiKey).apply() }
    fun hasCohereApiKey(context: Context): Boolean = !getCohereApiKey(context).isNullOrBlank()
    fun clearCohereApiKey(context: Context) { prefs(context).edit().remove(KEY_COHERE).apply() }

    fun getYandexGptApiKey(context: Context): String? = prefs(context).getString(KEY_YANDEXGPT, null)
    fun setYandexGptApiKey(context: Context, apiKey: String) { prefs(context).edit().putString(KEY_YANDEXGPT, apiKey).apply() }
    fun hasYandexGptApiKey(context: Context): Boolean = !getYandexGptApiKey(context).isNullOrBlank()
    fun clearYandexGptApiKey(context: Context) { prefs(context).edit().remove(KEY_YANDEXGPT).apply() }
}
