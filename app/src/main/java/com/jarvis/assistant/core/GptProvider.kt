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
 * AiBridge uchun OpenAI (GPT, Chat Completions API) orqali ishlaydigan
 * AiProvider. Arxitektura ClaudeProvider bilan bir xil — bu "mustaqil
 * agent" printsipini ta'minlaydi: Claude ishlamay qolsa (masalan kalit
 * yo'q yoki server xato bersa), AiBridge avtomatik shu provayderga
 * o'tadi, Jarvisning o'zi (Persona, qaror qabul qilish) o'zgarmaydi.
 *
 * MUHIM: bu ham faqat "maslahatchi" — ConsentManager allaqachon
 * foydalanuvchidan ruxsat olgan bo'ladi (JarvisOrchestrator ichida,
 * Action.SendTextToAi uchun), shu klassning o'zi qo'shimcha so'rov
 * so'ramaydi.
 */
class GptProvider(
    private val context: Context,
    private val model: String = "gpt-4o-mini",
    private val maxTokens: Int = 1024
) : AiProvider {

    override val id: String = "gpt"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyStore.getOpenAiApiKey(this@GptProvider.context)
            ?: throw IllegalStateException(
                "OpenAI API kaliti topilmadi. Avval ApiKeyStore.setOpenAiApiKey() orqali kiriting."
            )

        val messagesArray = JSONArray()
        messagesArray.put(
            JSONObject()
                .put("role", "system")
                .put("content", systemIdentity)
        )

        // JarvisOrchestrator tarixni "Foydalanuvchi: ..." / "Jarvis: ..." satrlari
        // sifatida saqlaydi — ClaudeProvider'dagi kabi OpenAI'ning
        // user/assistant formatiga o'giramiz.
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
            .put("messages", messagesArray)
            .toString()

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw IOException("OpenAI API xatosi (${response.code}): $responseBody")
            }

            val json = JSONObject(responseBody)
            val choices = json.optJSONArray("choices")
                ?: throw IOException("OpenAI API'dan noto'g'ri javob formati: $responseBody")

            if (choices.length() == 0) {
                throw IOException("OpenAI bo'sh javob qaytardi")
            }

            choices.getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "")
                .trim()
                .ifEmpty { throw IOException("OpenAI bo'sh javob qaytardi") }
        }
    }
}
