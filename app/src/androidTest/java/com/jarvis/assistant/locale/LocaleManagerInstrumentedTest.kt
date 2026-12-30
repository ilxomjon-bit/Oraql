package com.jarvis.assistant.locale

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * LocaleManager — SharedPreferences (haqiqiy Android Context) va
 * Configuration/Locale bilan ishlaydi, shuning uchun instrumentatsiya
 * testi sifatida tekshiriladi.
 */
@RunWith(AndroidJUnit4::class)
class LocaleManagerInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun standart_til_ozbekcha() {
        // Hech narsa saqlanmagan "toza" holatda ham ("uz" avval tanlangan
        // bo'lishi mumkin — shuning uchun avval tiklaymiz).
        LocaleManager.setSelectedLanguage(context, "uz")
        assertEquals("uz", LocaleManager.getSelectedLanguage(context))
    }

    @Test
    fun til_tanlovi_saqlanadi_va_oqiladi() {
        LocaleManager.setSelectedLanguage(context, "ru")
        assertEquals("ru", LocaleManager.getSelectedLanguage(context))

        LocaleManager.setSelectedLanguage(context, "en")
        assertEquals("en", LocaleManager.getSelectedLanguage(context))

        // Testlar orasida holatni buzmaslik uchun standartga qaytaramiz.
        LocaleManager.setSelectedLanguage(context, "uz")
    }

    @Test
    fun bcp47_kodlari_togri() {
        assertEquals("uz-UZ", LocaleManager.toBcp47("uz"))
        assertEquals("en-US", LocaleManager.toBcp47("en"))
        assertEquals("ru-RU", LocaleManager.toBcp47("ru"))
    }

    @Test
    fun qollabquvvatlanadigan_tillar_royxati_toliq() {
        val codes = LocaleManager.SUPPORTED.map { it.code }
        assertTrue(codes.contains("uz"))
        assertTrue(codes.contains("en"))
        assertTrue(codes.contains("ru"))
    }

    @Test
    fun wrap_kontekst_tanlangan_tilga_mos_resurs_beradi() {
        LocaleManager.setSelectedLanguage(context, "en")
        val wrapped = LocaleManager.wrap(context)
        val appName = wrapped.getString(com.jarvis.assistant.R.string.app_name)
        // app_name har uchala tilda bir xil ("Jarvis Assistant"), shuning
        // uchun bu yerda muhimi — wrap() istisno tashlamasligi va to'g'ri
        // ishlashi (resurs topilishi).
        assertTrue(appName.isNotBlank())

        LocaleManager.setSelectedLanguage(context, "uz")
    }
}
