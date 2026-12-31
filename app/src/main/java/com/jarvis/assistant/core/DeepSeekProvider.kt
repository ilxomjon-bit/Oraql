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
 * AiBridge uchun DeepSeek orqali ishlaydigan AiProvider. DeepSeek'ning
 * so'rov/javob formati ham OpenAI's Chat Completions bilan bir xil
 * (OpenAI-moslashgan API) — tuzilishi GptProvider/GrokProvider'ga
 * o'xshash, faqat manzil (baseURL), model nomi va kalit boshqacha.
 *
 * Boshqa provayderlar (Claude, GPT, Gemini, Grok) ishlamay qolsa,
 * AiBridge navbat bilan shu provayderga o'tadi; Jarvisning o'zi
 * (Persona, qaror qabul qilish) o'zgarmaydi.
 */
class DeepSeekProvider(
    private val context: Context,
    private val model: String = "deepseek-chat",
    private val maxTokens: Int = 1024
) : AiProvider {

    override val id: String = "deepseek"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyStore.getDeepSeekApiKey(this@DeepSeekProvider.context)
            ?: throw IllegalStateException(
                "DeepSeek API kaliti topilmadi. Avval ApiKeyStore.setDeepSeekApiKey() orqali kiriting."
            )

        val messagesArray = JSONArray()
        messagesArray.put(JSONObject().put("role", "system").put("content", systemIdentity))
        context.forEach { line ->
            when {
                line.startsWith("Foydalanuvchi:") -> messagesArray.put(
                    JSONObject().put("role", "user").put("content", line.removePrefix("Foydalanuvchi:").trim())
                )
                line.startsWith("Jarvis:") || line.startsWith("Oraql:") -> messagesArray.put(
                    JSONObject().put("role", "assistant").put("content", line.substringAfter(":").trim())
                )
            }
        }
        messagesArray.put(JSONObject().put("role", "user").put("content", userMessage))

        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", maxTokens)
            .put("messages", messagesArray)
            .toString()

        val request = Request.Builder()
            .url("https://api.deepseek.com/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("DeepSeek API xatosi (${response.code}): $responseBody")
            }
            val json = JSONObject(responseBody)
            val choices = json.optJSONArray("choices")
                ?: throw IOException("DeepSeek API'dan noto'g'ri javob formati: $responseBody")
            if (choices.length() == 0) {
                throw IOException("DeepSeek bo'sh javob qaytardi")
            }
            choices.getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "")
                .trim()
                .ifEmpty { throw IOException("DeepSeek bo'sh javob qaytardi") }
        }
    }
}
