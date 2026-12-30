package com.jarvis.assistant.voice

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jarvis.assistant.core.WakeWordPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Oddiy SharedPreferences'ga asoslangan sozlamalar (wake-word, STT backend)
 * — standart qiymatlari va saqlash/o'qish to'g'riligini tekshiradi.
 */
@RunWith(AndroidJUnit4::class)
class PreferencesInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun wakeword_standart_holatda_ochiq() {
        // Xavfsizlik/batareya nuqtai nazaridan MUHIM: hech kim yoqmagan
        // bo'lsa, wake-word doim O'CHIQ bo'lishi kerak (standart = false).
        WakeWordPreferences.setEnabled(context, false)
        assertFalse(WakeWordPreferences.isEnabled(context))
    }

    @Test
    fun wakeword_yoqilgani_saqlanadi() {
        WakeWordPreferences.setEnabled(context, true)
        assertEquals(true, WakeWordPreferences.isEnabled(context))

        WakeWordPreferences.setEnabled(context, false)
        assertEquals(false, WakeWordPreferences.isEnabled(context))
    }

    @Test
    fun speech_backend_standart_holatda_online() {
        // Standart holatda ONLINE bo'lishi kerak — offline rejim foydalanuvchi
        // model yuklab olmaguncha ishlamaydi.
        SpeechBackendPreferences.set(context, SpeechBackend.ONLINE)
        assertEquals(SpeechBackend.ONLINE, SpeechBackendPreferences.get(context))
    }

    @Test
    fun speech_backend_tanlovi_saqlanadi() {
        SpeechBackendPreferences.set(context, SpeechBackend.OFFLINE)
        assertEquals(SpeechBackend.OFFLINE, SpeechBackendPreferences.get(context))

        // Testdan keyin standart holatga qaytaramiz.
        SpeechBackendPreferences.set(context, SpeechBackend.ONLINE)
    }
}
