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
 * AiBridge uchun Claude (Anthropic Messages API) orqali ishlaydigan AiProvider.
 *
 * MUHIM: bu provider faqat "maslahatchi" — natija AiBridge.think() orqali
 * Persona'ning systemIdentity'siga o'raladi, va chaqiruvdan oldin
 * ConsentManager allaqachon foydalanuvchidan ruxsat olgan bo'ladi
 * (JarvisOrchestrator.handleUserMessage ichida Action.SendTextToAi uchun).
 * Shu klassning o'zi hech qanday qo'shimcha so'rov-ruxsat so'ramaydi —
 * "ma'lumot qurilmadan chiqishi" haqidagi qaror allaqachon yuqorida qabul
 * qilingan bo'ladi.
 */
class ClaudeProvider(
    private val context: Context,
    private val model: String = "claude-sonnet-4-5-20250929",
    private val maxTokens: Int = 1024
) : AiProvider {

    override val id: String = "claude"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyStore.getClaudeApiKey(this@ClaudeProvider.context)
            ?: throw IllegalStateException(
                "Claude API kaliti topilmadi. Avval ApiKeyStore.setClaudeApiKey() orqali kiriting."
            )

        val messagesArray = JSONArray()

        // Oldingi suhbat tarixini Claude'ning user/assistant formatiga o'giramiz.
        // JarvisOrchestrator tarixni "Foydalanuvchi: ..." / "Jarvis: ..." satrlari
        // sifatida saqlaydi (core/JarvisOrchestrator.kt, conversationHistory).
        context.forEach { line ->
            when {
                line.startsWith("Foydalanuvchi:") -> messagesArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", line.removePrefix("Foydalanuvchi:").trim())
                )
                line.startsWith("Jarvis:") || line.startsWith("Oraql:") -> messagesArray.put(
                    JSONObject()
                        .put("role", "assistant")
                        .put("content", line.substringAfter(":").trim())
                )
                // Boshqa format satrlari e'tiborsiz qoldiriladi — Claude API faqat
                // user/assistant turlarini qabul qiladi.
            }
        }

        messagesArray.put(
            JSONObject()
                .put("role", "user")
                .put("content", userMessage)
        )

        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", maxTokens)
            .put("system", systemIdentity)
            .put("messages", messagesArray)
            .toString()

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw IOException("Claude API xatosi (${response.code}): $responseBody")
            }

            val json = JSONObject(responseBody)
            val contentArray = json.optJSONArray("content")
                ?: throw IOException("Claude API'dan noto'g'ri javob formati: $responseBody")

            buildString {
                for (i in 0 until contentArray.length()) {
                    val block = contentArray.getJSONObject(i)
                    if (block.optString("type") == "text") {
                        append(block.optString("text"))
                    }
                }
            }.trim().ifEmpty {
                throw IOException("Claude bo'sh javob qaytardi")
            }
        }
    }
}
