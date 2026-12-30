package com.jarvis.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

/**
 * Internetsiz (offline) nutq tanish — Vosk orqali, to'liq qurilmaning
 * o'zida ishlaydi, hech qanday audio tashqariga yuborilmaydi. `SpeechToText`
 * bilan bir xil "shakl" (startListening/stop) — JarvisOrchestrator ikkisidan
 * birini tanlab ishlatadi (qarang: SpeechBackendPreferences).
 *
 * Model birinchi marta OfflineModelManager orqali yuklab olinishi shart —
 * bu klass modelni faqat O'QIYDI, yuklab olmaydi.
 */
class VoskOfflineRecognizer(private val context: Context) {

    private var model: Model? = null
    private var speechService: SpeechService? = null

    /**
     * Modelni diskdan yuklaydi (og'ir, bloklovchi amal — shuning uchun
     * suspend va IO dispatcher'da ishlaydi). Har safar qayta yuklamaslik
     * uchun keshlaydi.
     */
    private suspend fun ensureModelLoaded(languageCode: String): Model? = withContext(Dispatchers.IO) {
        model?.let { return@withContext it }
        if (!OfflineModelManager.isDownloaded(context, languageCode)) return@withContext null

        try {
            val loaded = Model(OfflineModelManager.modelDir(context, languageCode).absolutePath)
            model = loaded
            loaded
        } catch (e: Exception) {
            null
        }
    }

    suspend fun startListening(
        languageCode: String,
        onResult: (text: String) -> Unit,
        onError: (message: String) -> Unit
    ) {
        val loadedModel = ensureModelLoaded(languageCode)
        if (loadedModel == null) {
            onError("Offline model yuklanmagan yoki \"$languageCode\" tili qo'llab-quvvatlanmaydi.")
            return
        }

        try {
            val recognizer = Recognizer(loadedModel, 16000.0f)
            speechService?.stop()
            speechService = SpeechService(recognizer, 16000.0f).also { service ->
                service.startListening(object : RecognitionListener {
                    override fun onResult(hypothesis: String?) {
                        val text = extractText(hypothesis)
                        service.stop()
                        if (text.isNotBlank()) onResult(text) else onError("Hech narsa eshitilmadi.")
                    }

                    override fun onFinalResult(hypothesis: String?) {
                        val text = extractText(hypothesis)
                        if (text.isNotBlank()) onResult(text)
                    }

                    override fun onPartialResult(hypothesis: String?) {
                        // Oraliq natijalar e'tiborsiz qoldiriladi — faqat
                        // yakuniy natija kerak (SpeechToText bilan bir xil xulq).
                    }

                    override fun onError(exception: Exception?) {
                        onError(exception?.message ?: "Offline tanishda xato yuz berdi.")
                    }

                    override fun onTimeout() {
                        onError("Vaqt tugadi, hech narsa eshitilmadi.")
                    }
                })
            }
        } catch (e: Exception) {
            onError(e.message ?: "Offline tanishni ishga tushirib bo'lmadi.")
        }
    }

    fun stop() {
        speechService?.stop()
        speechService?.shutdown()
        speechService = null
    }

    private fun extractText(hypothesisJson: String?): String {
        if (hypothesisJson.isNullOrBlank()) return ""
        return try {
            JSONObject(hypothesisJson).optString("text", "")
        } catch (e: Exception) {
            ""
        }
    }
}
