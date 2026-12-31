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
 * AiBridge uchun Perplexity orqali ishlaydigan AiProvider — javoblarini
 * internetdan qidiruv natijalari bilan boyitadigan AI xizmati.
 * OpenAI-moslashgan API.
 */
class PerplexityProvider(
    private val context: Context,
    private val model: String = "sonar",
    private val maxTokens: Int = 1024
) : AiProvider {

    override val id: String = "perplexity"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyStore.getPerplexityApiKey(this@PerplexityProvider.context)
            ?: throw IllegalStateException(
                "Perplexity API kaliti topilmadi. Avval ApiKeyStore.setPerplexityApiKey() orqali kiriting."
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
            .url("https://api.perplexity.ai/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Perplexity API xatosi (${response.code}): $responseBody")
            }
            val json = JSONObject(responseBody)
            val choices = json.optJSONArray("choices")
                ?: throw IOException("Perplexity API'dan noto'g'ri javob formati: $responseBody")
            if (choices.length() == 0) {
                throw IOException("Perplexity bo'sh javob qaytardi")
            }
            choices.getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "")
                .trim()
                .ifEmpty { throw IOException("Perplexity bo'sh javob qaytardi") }
        }
    }
}
