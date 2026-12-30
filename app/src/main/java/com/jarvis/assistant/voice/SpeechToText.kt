package com.jarvis.assistant.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Bundle
import androidx.core.content.ContextCompat

/**
 * Ovozni matnga aylantiradi. Android'ning tizim nutqni tanish xizmatidan
 * foydalanadi — hozircha offline model (Vosk) ulanmagan, lekin interfeys
 * shunga moslashtirib qurilgan (keyin almashtirish oson bo'lishi uchun).
 */
class SpeechToText(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    fun startListening(
        languageTag: String = com.jarvis.assistant.locale.LocaleManager.toBcp47(
            com.jarvis.assistant.locale.LocaleManager.getSelectedLanguage(context)
        ),
        onResult: (text: String) -> Unit,
        onError: (code: Int) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(ERROR_NOT_AVAILABLE)
            return
        }

        // RECORD_AUDIO runtime ruxsati yo'q bo'lsa, SpeechRecognizer ichkarida
        // SecurityException tashlaydi — buning o'rniga oldindan tekshirib,
        // chaqiruvchiga aniq xato kodi bilan qaytaramiz (MainActivity shu
        // ruxsatni so'rash tugmasini ko'rsatadi).
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasAudioPermission) {
            onError(ERROR_NO_PERMISSION)
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val text = results
                        .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (text != null) onResult(text) else onError(ERROR_EMPTY_RESULT)
                }

                override fun onError(error: Int) = onError(error)

                // Boshqa hodisalar hozircha e'tiborsiz qoldiriladi.
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        }
        recognizer?.startListening(intent)
    }

    fun stop() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }

    companion object {
        const val ERROR_NOT_AVAILABLE = -1
        const val ERROR_EMPTY_RESULT = -2
        const val ERROR_NO_PERMISSION = -3
    }
}
