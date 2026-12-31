package com.jarvis.assistant.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * AiBridge uchun Yandex GPT orqali ishlaydigan AiProvider (rus tilida kuchli).
 * Yandex Cloud API ikkita narsa talab qiladi: API kalit VA folder ID.
 * Shuning uchun ApiKeyStore'da "kalit:folderId" formatida bitta satr sifatida
 * saqlanadi (MainActivity'dagi kiritish maydonida ham shunday izoh beriladi).
 */
class YandexGptProvider(
    private val context: Context,
    private val model: String = "yandexgpt-lite",
    private val maxTokens: Int = 1024
) : AiProvider {

    override val id: String = "yandexgpt"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val combined = ApiKeyStore.getYandexGptApiKey(this@YandexGptProvider.context)
            ?: throw IllegalStateException(
                "Yandex GPT API kaliti topilmadi. Avval ApiKeyStore.setYandexGptApiKey() orqali kiriting."
            )
        val parts = combined.split(":", limit = 2)
        if (parts.size != 2) {
            throw IllegalStateException(
                "Yandex GPT kaliti noto'g'ri formatda. \"API_KALIT:FOLDER_ID\" shaklida kiritilishi kerak."
            )
        }
        val apiKey = parts[0]
        val folderId = parts[1]

        val messagesArray = JSONArray()
        messagesArray.put(JSONObject().put("role", "system").put("text", systemIdentity))
        context.forEach { line ->
            when {
                line.startsWith("Foydalanuvchi:") -> messagesArray.put(
                    JSONObject().put("role", "user").put("text", line.removePrefix("Foydalanuvchi:").trim())
                )
                line.startsWith("Jarvis:") || line.startsWith("Oraql:") -> messagesArray.put(
                    JSONObject().put("role", "assistant").put("text", line.substringAfter(":").trim())
                )
            }
        }
        messagesArray.put(JSONObject().put("role", "user").put("text", userMessage))

        val body = JSONObject()
            .put("modelUri", "gpt://$folderId/$model")
            .put(
                "completionOptions",
                JSONObject()
                    .put("stream", false)
                    .put("temperature", 0.6)
                    .put("maxTokens", maxTokens.toString())
            )
            .put("messages", messagesArray)
            .toString()

        val request = Request.Builder()
            .url("https://llm.api.cloud.yandex.net/foundationModels/v1/completion")
            .addHeader("Authorization", "Api-Key $apiKey")
            .addHeader("x-folder-id", folderId)
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Yandex GPT API xatosi (${response.code}): $responseBody")
            }
            val json = JSONObject(responseBody)
            val alternatives = json.optJSONObject("result")?.optJSONArray("alternatives")
                ?: throw IOException("Yandex GPT API'dan noto'g'ri javob formati: $responseBody")
            if (alternatives.length() == 0) {
                throw IOException("Yandex GPT bo'sh javob qaytardi")
            }
            alternatives.getJSONObject(0)
                .getJSONObject("message")
                .optString("text", "")
                .trim()
                .ifEmpty { throw IOException("Yandex GPT bo'sh javob qaytardi") }
        }
    }
}
