package com.jarvis.assistant.core

import com.jarvis.assistant.permission.Action
import org.json.JSONObject

/**
 * AI javobi ichidan bajarilishi kerak bo'lgan buyruqni (Action) ajratib oladi.
 *
 * Shartnoma (Persona.systemIdentity orqali AI'ga o'rgatiladi): agar foydalanuvchi
 * biror amal bajarilishini so'rasa, AI javobining oxiriga quyidagi formatda
 * bitta JSON blok qo'shadi:
 *
 *   ```action
 *   {"type": "open_app", "package_name": "com.whatsapp", "app_label": "WhatsApp"}
 *   ```
 *
 * Bu blok foydalanuvchiga ovoz orqali O'QILMAYDI — faqat ichki protokol.
 * ActionParser uni matndan ajratib oladi va qolgan (odam o'qiydigan) qismini
 * "spokenText" sifatida qaytaradi.
 *
 * MUHIM: bu yerda Action faqat ANIQLANADI, hech narsa bajarilmaydi. Bajarish
 * baribir ConsentManager.requestConsent() orqali, foydalanuvchi tasdiqlagandan
 * keyingina amalga oshadi (JarvisOrchestrator ichida).
 */
object ActionParser {

    private val actionBlockRegex = Regex(
        "```action\\s*\\n(.*?)\\n?```",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    data class ParsedReply(
        val spokenText: String,
        val action: Action?,
        /** Action turiga qarab kerak bo'ladigan qo'shimcha parametrlar (masalan packageName). */
        val extra: Map<String, String>
    )

    fun parse(aiReply: String): ParsedReply {
        val match = actionBlockRegex.find(aiReply)
            ?: return ParsedReply(spokenText = aiReply.trim(), action = null, extra = emptyMap())

        val spokenText = aiReply.replace(actionBlockRegex, "").trim()
        val jsonText = match.groupValues[1].trim()

        val (action, extra) = try {
            parseActionJson(jsonText)
        } catch (e: Exception) {
            // Noto'g'ri formatlangan blok — xavfsiz tomondan xato: amalni e'tiborsiz
            // qoldiramiz, lekin gapirish qismini baribir foydalanuvchiga beramiz.
            null to emptyMap()
        }

        return ParsedReply(spokenText = spokenText, action = action, extra = extra)
    }

    private fun parseActionJson(jsonText: String): Pair<Action?, Map<String, String>> {
        val json = JSONObject(jsonText)
        return when (json.optString("type")) {
            "open_app" -> {
                val packageName = json.getString("package_name")
                val appLabel = json.optString("app_label", packageName)
                Action.OpenApp(packageName, appLabel) to mapOf("packageName" to packageName)
            }

            "open_url" -> {
                val url = json.getString("url")
                Action.OpenUrl(url) to mapOf("url" to url)
            }

            "send_sms" -> {
                val number = json.getString("number")
                val text = json.getString("text")
                Action.SendSms(number, text) to mapOf("number" to number, "text" to text)
            }

            "read_contacts" -> Action.ReadContacts() to emptyMap()

            "tap_on_screen" -> {
                val targetText = json.getString("target")
                Action.TapOnScreen(targetText) to mapOf("target" to targetText)
            }

            "change_system_setting" -> {
                val setting = json.getString("setting")
                Action.ChangeSystemSetting(setting) to mapOf("setting" to setting)
            }

            // Reja qo'shish — "datetime" "yyyy-MM-dd'T'HH:mm:ss" formatida
            // (qurilmaning joriy vaqt zonasida, AI'ga Persona ichida joriy
            // sana/vaqt berib qo'yilgan, shunga nisbatan hisoblaydi).
            "create_plan" -> {
                val title = json.getString("title")
                val datetime = json.getString("datetime")
                val recurrence = json.optString("recurrence", "none")
                // Standart 0 — aks holda "10 daqiqadan keyin eslat" kabi
                // qisqa muddatli eslatmalar "necha daqiqa OLDIN ogohlantir"
                // mantig'i bilan to'qnashib, darhol (0-chi daqiqada) ishga
                // tushib ketardi. AI faqat kelajakdagi aniq voqea (masalan
                // "ertaga soat 9da uchrashuv") uchun oldindan ogohlantirish
                // kerak bo'lsa, buni aniq songa o'rnatadi (Persona.kt'ga qarang).
                val reminderMinutes = json.optInt("reminder_minutes_before", 0)
                Action.CreatePlan(title, datetime) to mapOf(
                    "title" to title,
                    "datetime" to datetime,
                    "recurrence" to recurrence,
                    "reminder_minutes_before" to reminderMinutes.toString()
                )
            }

            // Internetdan qidirish — "query": qidiriladigan so'z/ibora.
            "web_search" -> {
                val query = json.getString("query")
                Action.WebSearch(query) to mapOf("query" to query)
            }

            // Rejalarni ko'rsatish/tahlil qilish — "period": minute/hour/day/week/month/year
            "show_plans" -> {
                val period = json.optString("period", "day")
                Action.ShowPlans(period) to mapOf("period" to period)
            }

            // Noma'lum tur — hech qanday amal bajarilmaydi (xavfsiz default).
            else -> null to emptyMap()
        }
    }
}
