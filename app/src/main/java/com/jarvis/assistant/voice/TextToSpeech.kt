package com.jarvis.assistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech as AndroidTts
import java.util.Locale

/**
 * Jarvisning ovozi. Hozircha Android tizim TTS'i ishlatiladi (o'zbekcha to'liq
 * qo'llab-quvvatlanmasa, rus/turkiy yaqin talaffuzga tushadi) — keyinchalik
 * tabiiyroq ovoz uchun ElevenLabs kabi xizmatga almashtirish mumkin,
 * chunki bu klass orqaga interfeys sifatida ishlatiladi.
 */
class TextToSpeech(context: Context) {

    private val appContext = context.applicationContext
    private var ready = false

    // Tanlangan til uchun ovoz ma'lumoti (voice data) qurilmada hali
    // o'rnatilmagan bo'lsa (ayniqsa xitoycha/yaponcha/koreyscha/arabcha
    // kabi lotin bo'lmagan tillarda tez-tez uchraydi) buni jim yutib
    // yubormaymiz — MainActivity shuni so'rab, foydalanuvchiga tizim
    // TTS sozlamalariga o'tishni taklif qilishi uchun ochiq holatda saqlaymiz.
    @Volatile var languageAvailable: Boolean = true
        private set

    private val engine = AndroidTts(appContext) { status ->
        // Tilni ENDIGINA, motor to'liq ishga tushgandan keyin o'rnatamiz —
        // avval konstruktor ichida sinxron o'rnatish motor hali tayyor
        // bo'lmay turib chaqirilgani uchun jim e'tiborsiz qolishi mumkin edi.
        ready = status == AndroidTts.SUCCESS
        if (ready) applyLanguage()
    }

    private fun applyLanguage() {
        val langCode = com.jarvis.assistant.locale.LocaleManager.getSelectedLanguage(appContext)
        val bcp47 = com.jarvis.assistant.locale.LocaleManager.toBcp47(langCode)
        val result = engine.setLanguage(Locale.forLanguageTag(bcp47))
        languageAvailable = result != AndroidTts.LANG_MISSING_DATA &&
            result != AndroidTts.LANG_NOT_SUPPORTED
    }

    fun speak(text: String) {
        if (!ready) return
        engine.speak(text, AndroidTts.QUEUE_FLUSH, null, null)
    }

    fun shutdown() {
        engine.stop()
        engine.shutdown()
    }
}
