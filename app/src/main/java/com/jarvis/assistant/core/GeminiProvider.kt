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
 * AiBridge uchun Google Gemini (Generative Language API) orqali ishlaydigan
 * AiProvider. Arxitektura ClaudeProvider/GptProvider bilan bir xil — bu
 * "mustaqil agent" printsipini ta'minlaydi: boshqa ikkala provayder ham
 * ishlamay qolsa (kalit yo'q yoki server xato bersa), AiBridge avtomatik
 * shu provayderga o'tadi, Jarvisning o'zi (Persona, qaror qabul qilish)
 * o'zgarmaydi.
 *
 * MUHIM: bu ham faqat "maslahatchi" — ConsentManager allaqachon
 * foydalanuvchidan ruxsat olgan bo'ladi, shu klassning o'zi qo'shimcha
 * so'rov so'ramaydi.
 */
class GeminiProvider(
    private val context: Context,
    private val model: String = "gemini-2.0-flash"
) : AiProvider {

    override val id: String = "gemini"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(
        systemIdentity: String,
        userMessage: String,
        context: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyStore.getGeminiApiKey(this@GeminiProvider.context)
            ?: throw IllegalStateException(
                "Gemini API kaliti topilmadi. Avval ApiKeyStore.setGeminiApiKey() orqali kiriting."
            )

        // Gemini'ning tizim ko'rsatmasi (systemInstruction) va suhbat tarixi
        // (contents, role: user/model) alohida maydonlar orqali beriladi.
        val contentsArray = JSONArray()
        context.forEach { line ->
            when {
                line.startsWith("Foydalanuvchi:") -> contentsArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", line.removePrefix("Foydalanuvchi:").trim())))
                )
                line.startsWith("Jarvis:") || line.startsWith("Oraql:") -> contentsArray.put(
                    JSONObject()
                        .put("role", "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", line.substringAfter(":").trim())))
                )
            }
        }
        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
        )

        val body = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemIdentity)))
            )
            .put("contents", contentsArray)
            .toString()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            .addHeader("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw IOException("Gemini API xatosi (${response.code}): $responseBody")
            }

            val json = JSONObject(responseBody)
            val candidates = json.optJSONArray("candidates")
                ?: throw IOException("Gemini API'dan noto'g'ri javob formati: $responseBody")

            if (candidates.length() == 0) {
                throw IOException("Gemini bo'sh javob qaytardi")
            }

            candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .optString("text", "")
                .trim()
                .ifEmpty { throw IOException("Gemini bo'sh javob qaytardi") }
        }
    }
}
