package com.jarvis.assistant.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

/**
 * "Oraql" so'zini doim tinglab turish uchun interfeys. Wake-word kerak
 * bo'lmasa (standart), PushToTalk ishlatiladi: foydalanuvchi tugma bosadi,
 * ovoz hech qachon doimiy yozilmaydi. Wake-word kerak bo'lsa, shu
 * interfeysni amalga oshiruvchi klass qo'shiladi, qolgan kod (JarvisOrchestrator)
 * o'zgarmaydi.
 */
interface WakeWordDetector {
    fun start(onWakeWordDetected: () -> Unit)
    fun stop()
}

/** Standart: wake-word yo'q, foydalanuvchi mikrofon tugmasini bosadi. */
class PushToTalk : WakeWordDetector {
    override fun start(onWakeWordDetected: () -> Unit) {
        // Tugma bosilganda JarvisOrchestrator.onPushToTalk() chaqiriladi — bu yerda ish yo'q.
    }

    override fun stop() {}
}

/**
 * HALOL OGOHLANTIRISH (kodni o'qiydigan/qo'llaydigan har bir kishi uchun):
 *
 * Bu — Porcupine/Vosk kabi haqiqiy, past quvvat sarflovchi offline
 * wake-word dvigateli EMAS. Android'ning tizim nutq tanish xizmati (xuddi
 * SpeechToText.kt'dagi kabi) qisqa, bitta gapni tinglash uchun mo'ljallangan,
 * shuning uchun "doimiy tinglash" shu xizmatni tugagach darhol qayta
 * ishga tushirish orqali simulyatsiya qilinadi:
 *
 *   tingla -> natija kelsa "oraql" so'zini qidir -> tugadi -> darhol qayta tingla
 *
 * Bu degani:
 *   - Internetga bog'liq (Google'ning nutq tanish xizmati online ishlaydi,
 *     offline emas) — xuddi SpeechToText kabi;
 *   - Batareyani sezilarli sarflaydi va doim mikrofonni band qiladi;
 *   - Maxfiylik: har bir tinglash sikli Google'ning xizmatiga yuboriladi —
 *     shuning uchun bu FAQAT foydalanuvchi ANIQ o'zi yoqqanda ishlaydi
 *     (standart holat — PushToTalk), MainActivity'da aniq ogohlantirish
 *     bilan.
 *
 * Kuchliroq, chindan ham past quvvatli va offline yechim kerak bo'lsa, bu
 * klass Porcupine (litsenziya talab qiladi) yoki Vosk (ochiq, lekin katta
 * model fayli) bilan almashtiriladi — WakeWordDetector interfeysi
 * o'zgarishsiz qoladi.
 */
class ContinuousWakeWordListener(
    private val context: Context,
    private val wakeWord: String = "oraql"
) : WakeWordDetector {

    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun start(onWakeWordDetected: () -> Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission || !SpeechRecognizer.isRecognitionAvailable(context)) {
            return
        }

        listening = true
        listenOnce(onWakeWordDetected)
    }

    override fun stop() {
        listening = false
        recognizer?.destroy()
        recognizer = null
    }

    private fun listenOnce(onWakeWordDetected: () -> Unit) {
        if (!listening) return

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val heard = results
                        .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.joinToString(" ") ?: ""
                    if (heard.contains(wakeWord, ignoreCase = true)) {
                        onWakeWordDetected()
                    }
                    // Wake-word topilgan-topilmaganidan qat'iy nazar, "doimiy
                    // tinglash" davom etishi uchun yangi siklni boshlaymiz.
                    restartAfterDelay(onWakeWordDetected)
                }

                override fun onError(error: Int) {
                    // Jim xato (masalan ERROR_NO_MATCH, ERROR_SPEECH_TIMEOUT) —
                    // oddiy holat, shunchaki qayta tinglashni boshlaymiz.
                    restartAfterDelay(onWakeWordDetected)
                }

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
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                LocaleManagerCompatBcp47(context)
            )
        }
        recognizer?.startListening(intent)
    }

    private fun restartAfterDelay(onWakeWordDetected: () -> Unit) {
        if (!listening) return
        // Android'ning nutq tanish xizmatiga bir zumda qayta murojaat qilish
        // ba'zan xato berishi mumkin — kichik kechikish bilan barqarorroq ishlaydi.
        mainHandler.postDelayed({ listenOnce(onWakeWordDetected) }, 300)
    }
}

/** LocaleManager'ga bog'liqlikni shu yerda izolyatsiya qilish uchun kichik yordamchi. */
private fun LocaleManagerCompatBcp47(context: Context): String =
    com.jarvis.assistant.locale.LocaleManager.toBcp47(
        com.jarvis.assistant.locale.LocaleManager.getSelectedLanguage(context)
    )
