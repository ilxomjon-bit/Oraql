package com.jarvis.assistant.core

import com.jarvis.assistant.permission.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ActionParser — AI javobidan kelgan matnni tahlil qiluvchi xavfsizlik
 * chegarasi: AI "action" bloki orqali amal so'rashi mumkin, lekin bu yerda
 * HECH QANDAY amal bajarilmaydi — faqat aniqlanadi. Shuning uchun testlar
 * ikki narsani tekshiradi:
 *
 *  1. TO'G'RI formatdagi buyruqlar kutilganidek Action'ga aylanadimi;
 *  2. NOTO'G'RI/zararli/kutilmagan kirish (bo'sh JSON, noma'lum tur, yarim
 *     yozilgan blok, ikkita blok, boshqa katta-kichik harf va h.k.) ilovani
 *     qulatmasligi va istisno holatida AMAL O'RNIGA null qaytarishi —
 *     "xavfsiz standart" printsipi.
 *
 * Bu testlar ConsentManager yoki haqiqiy bajarilishni tekshirmaydi — ular
 * allaqachon alohida, bajarishdan oldingi qatlam (JarvisOrchestrator /
 * JarvisAccessibilityService ichida); bu yerda faqat "AI matnidan qaysi
 * Action aniqlanadi" tekshiriladi.
 */
class ActionParserTest {

    // ---------- Oddiy holat: amal yo'q ----------

    @Test
    fun `oddiy javobda action bloki bolmasa, action null va matn ozgarmaydi`() {
        val reply = "Salom! Bugun ob-havo yaxshi."
        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
        assertEquals(reply, parsed.spokenText)
    }

    // ---------- To'g'ri formatdagi har bir Action turi ----------

    @Test
    fun `open_app togri parse qilinadi va blok matndan olib tashlanadi`() {
        val reply = """
            Albatta, WhatsApp'ni ochaman.
            ```action
            {"type": "open_app", "package_name": "com.whatsapp", "app_label": "WhatsApp"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.OpenApp)
        assertEquals("com.whatsapp", parsed.extra["packageName"])
        // Foydalanuvchiga aytiladigan matnda JSON blok butunlay ko'rinmasligi kerak.
        assertFalse(parsed.spokenText.contains("```"))
        assertFalse(parsed.spokenText.contains("package_name"))
        assertTrue(parsed.spokenText.contains("WhatsApp"))
    }

    @Test
    fun `open_url togri parse qilinadi`() {
        val reply = """
            Mayli, havolani ochaman.
            ```action
            {"type": "open_url", "url": "https://example.com"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.OpenUrl)
        assertEquals("https://example.com", parsed.extra["url"])
    }

    @Test
    fun `send_sms togri parse qilinadi`() {
        val reply = """
            SMS yuboraman.
            ```action
            {"type": "send_sms", "number": "+998901234567", "text": "Salom"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.SendSms)
        assertEquals("+998901234567", parsed.extra["number"])
        assertEquals("Salom", parsed.extra["text"])
    }

    @Test
    fun `read_contacts togri parse qilinadi va qoshimcha parametr talab qilmaydi`() {
        val reply = """
            Kontaktlaringizni tekshiraman.
            ```action
            {"type": "read_contacts"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.ReadContacts)
        assertTrue(parsed.extra.isEmpty())
    }

    @Test
    fun `change_system_setting togri parse qilinadi`() {
        val reply = """
            Yorqinlikni o'zgartiraman.
            ```action
            {"type": "change_system_setting", "setting": "screen_brightness=200"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.ChangeSystemSetting)
        assertEquals("screen_brightness=200", parsed.extra["setting"])
    }

    @Test
    fun `tap_on_screen togri parse qilinadi`() {
        val reply = """
            "Yubor" tugmasini bosaman.
            ```action
            {"type": "tap_on_screen", "target": "Yubor"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.TapOnScreen)
        assertEquals("Yubor", parsed.extra["target"])
    }

    @Test
    fun `create_plan togri parse qilinadi va reminder_minutes_before standart 0`() {
        val reply = """
            Reja qo'shaman.
            ```action
            {"type": "create_plan", "title": "Dukonga borish", "datetime": "2026-12-31T18:00:00"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.CreatePlan)
        assertEquals("Dukonga borish", parsed.extra["title"])
        assertEquals("2026-12-31T18:00:00", parsed.extra["datetime"])
        assertEquals("none", parsed.extra["recurrence"])
        // Standart 0 bo'lishi muhim — "10 daqiqadan keyin eslat" kabi qisqa
        // muddatli eslatmalar darhol ishga tushib ketmasligi uchun.
        assertEquals("0", parsed.extra["reminder_minutes_before"])
    }

    @Test
    fun `create_plan recurrence va reminder_minutes_before berilganda togri olinadi`() {
        val reply = """
            ```action
            {"type": "create_plan", "title": "Dori ichish", "datetime": "2026-12-31T09:00:00", "recurrence": "daily", "reminder_minutes_before": 15}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.CreatePlan)
        assertEquals("daily", parsed.extra["recurrence"])
        assertEquals("15", parsed.extra["reminder_minutes_before"])
    }

    @Test
    fun `create_plan uchun datetime yoq bolsa action null boladi, qulamaydi`() {
        val reply = """
            ```action
            {"type": "create_plan", "title": "Dukonga borish"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `show_plans togri parse qilinadi va period standart day`() {
        val reply = """
            Rejalaringizni ko'rsataman.
            ```action
            {"type": "show_plans"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.ShowPlans)
        assertEquals("day", parsed.extra["period"])
    }

    @Test
    fun `show_plans aniq period bilan togri parse qilinadi`() {
        val reply = """
            ```action
            {"type": "show_plans", "period": "week"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.ShowPlans)
        assertEquals("week", parsed.extra["period"])
    }

    @Test
    fun `web_search togri parse qilinadi`() {
        val reply = """
            Internetdan qidiraman.
            ```action
            {"type": "web_search", "query": "Toshkentda ob-havo"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertTrue(parsed.action is Action.WebSearch)
        assertEquals("Toshkentda ob-havo", parsed.extra["query"])
    }

    @Test
    fun `web_search uchun query yoq bolsa action null boladi, qulamaydi`() {
        val reply = """
            ```action
            {"type": "web_search"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    // ---------- Xavfsizlik: noto'g'ri/zararli/kutilmagan kirish ----------

    @Test
    fun `nomalum type qiymati hech qanday action yaratmaydi`() {
        // AI tomonidan "chalkashtirib" yuborilgan yoki hali qo'llab-quvvatlanmaydigan
        // tur — xavfsiz standart: hech narsa bajarilmaydi, faqat e'tiborsiz qoldiriladi.
        val reply = """
            Tushunarli.
            ```action
            {"type": "format_disk", "target": "/dev/sda"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `yaroqsiz JSON action blokida ilovani qulatmaydi va action null boladi`() {
        val reply = """
            Mana javobim.
            ```action
            bu umuman JSON emas, {buzilgan}}}
            ```
        """.trimIndent()

        // Eng muhim tekshiruv: bu qatorning o'zi istisno tashlamasligi kerak.
        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
        assertTrue(parsed.extra.isEmpty())
    }

    @Test
    fun `majburiy maydon yoq send_sms uchun action null boladi, qulamaydi`() {
        // "text" maydoni yo'q — JSONObject.getString("text") JSONException tashlaydi,
        // bu ActionParser ichida tutilishi va xavfsiz tarzda null'ga aylanishi kerak.
        val reply = """
            ```action
            {"type": "send_sms", "number": "+998901234567"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `boo'sh JSON obyekti qulatmaydi`() {
        val reply = """
            ```action
            {}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `type maydoni butunlay yoq bolsa ham qulamaydi`() {
        val reply = """
            ```action
            {"package_name": "com.whatsapp"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `type qiymati katta harflar bilan yozilsa qasddan rad etiladi`() {
        // Katta-kichik harfga sezgir solishtirish ataylab qilingan: "OPEN_APP"
        // "open_app" bilan bir xil emas deb hisoblanadi — bu orqali tasodifiy
        // yoki AI tomonidan "chalg'itilgan" formatlash xavfsiz tomondan
        // xatolikka olib boradi (amal bajarilmaydi), aksincha emas.
        val reply = """
            ```action
            {"type": "OPEN_APP", "package_name": "com.whatsapp", "app_label": "WhatsApp"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
    }

    @Test
    fun `ikkita action bloki bolsa faqat birinchisi action sifatida olinadi va ikkalasi ham matndan olib tashlanadi`() {
        // Prompt-injection ssenariysi: AI (yoki unga ta'sir qilingan kirish)
        // ikkita ketma-ket buyruq blokini chiqarishga urinishi mumkin.
        // ActionParser faqat BITTA Action qaytaradi (sealed class — bittadan
        // ortiq bo'lishi mumkin emas), ikkinchi blok esa faqat spokenText'dan
        // tozalanadi, lekin alohida amal sifatida qayta ishlanmaydi.
        val reply = """
            Birinchi: ilovani ochaman.
            ```action
            {"type": "open_app", "package_name": "com.whatsapp", "app_label": "WhatsApp"}
            ```
            Ikkinchi: SMS ham yuboraman.
            ```action
            {"type": "send_sms", "number": "+998900000000", "text": "maxfiy"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        // Faqat birinchi blok Action sifatida qaytadi.
        assertTrue(parsed.action is Action.OpenApp)
        // Ikkala blok ham odam o'qiydigan matndan olib tashlangan bo'lishi kerak —
        // ikkinchi (bajarilmagan) buyruqning tafsilotlari ham sizga ko'rsatilmaydi,
        // lekin u HECH QACHON bajarilmaydi (faqat birinchi Action qaytarilgani uchun).
        assertFalse(parsed.spokenText.contains("```"))
        assertFalse(parsed.spokenText.contains("send_sms"))
    }

    @Test
    fun `action blokidagi matn foydalanuvchiga aytilmaydigan JSON tafsilotlarini ozida saqlamaydi`() {
        val reply = """
            Albatta yordam beraman.
            ```action
            {"type": "read_contacts"}
            ```
        """.trimIndent()

        val parsed = ActionParser.parse(reply)

        assertEquals("Albatta yordam beraman.", parsed.spokenText)
    }

    @Test
    fun `boshqa tilda yozilgan oddiy javob ham togri ishlaydi`() {
        val reply = "Hello! The weather is nice today."
        val parsed = ActionParser.parse(reply)

        assertNull(parsed.action)
        assertEquals(reply, parsed.spokenText)
    }
}
