package com.jarvis.assistant.permission

import android.content.Context
import com.jarvis.assistant.R

/**
 * Har qanday bajariladigan amal shu sinfdan meros oladi.
 *
 * MUHIM: `description` endi YO'Q — avval bu maydon qattiq o'zbekcha matn
 * edi, shuning uchun foydalanuvchi boshqa til tanlasa ham (18 til mavjud),
 * tasdiqlash dialogining asosiy matni baribir o'zbekcha chiqib qolardi.
 * Endi har bir Action o'zining xom ma'lumotlarini (masalan ilova nomi,
 * SMS matni) saqlaydi, [localizedDescription] esa shu ma'lumotlarni
 * joriy tilga mos string-resursga qo'yib, chiqish paytida tarjima qilingan
 * matnni quradi (ConsentManager shuni chaqiradi).
 */
sealed class Action(
    val riskLevel: RiskLevel,
    /** Bu amal bajarilishi uchun ma'lumot tashqariga (internet/AI API) ketadimi */
    val leavesDevice: Boolean = false
) {
    abstract fun localizedDescription(context: Context): String

    class OpenApp(val packageName: String, val appLabel: String) : Action(RiskLevel.LOW) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_open_app, appLabel)
    }

    class SendSms(val number: String, val text: String) : Action(RiskLevel.HIGH) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_send_sms, text, number)
    }

    class TapOnScreen(val target: String) : Action(RiskLevel.LOW) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_tap_on_screen, target)
    }

    class OpenUrl(val url: String) : Action(RiskLevel.MEDIUM) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_open_url, url)
    }

    class SendTextToAi(val summary: String) : Action(RiskLevel.MEDIUM, leavesDevice = true) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_send_text_to_ai, summary)
    }

    class ReadContacts : Action(RiskLevel.HIGH) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_read_contacts)
    }

    class ChangeSystemSetting(val setting: String) : Action(RiskLevel.HIGH) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_change_setting, setting)
    }

    // Reja/eslatma yaratish va ko'rsatish — faqat qurilmada (Room), hech
    // qayerga yuborilmaydi, shuning uchun past xavfli. Lekin baribir
    // ConsentManager orqali o'tadi: foydalanuvchi har doim nima
    // saqlanayotganini ko'rib, tasdiqlaydi (com.jarvis.assistant.plans/*.kt).
    class CreatePlan(val title: String, val whenText: String) : Action(RiskLevel.LOW) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_create_plan, title, whenText)
    }

    class ShowPlans(val periodDescription: String) : Action(RiskLevel.LOW) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_show_plans, periodDescription)
    }

    // Internetdan qidirish — natija foydalanuvchiga brauzerda ko'rsatiladi,
    // o'zi hech narsa o'qimaydi/yig'maydi, shuning uchun past xavfli, lekin
    // baribir tasdiqdan o'tadi (qidiruv so'zlari ekranga chiqishini bilish uchun).
    class WebSearch(val query: String) : Action(RiskLevel.LOW, leavesDevice = true) {
        override fun localizedDescription(context: Context) =
            context.getString(R.string.action_desc_web_search, query)
    }
}

enum class RiskLevel { LOW, MEDIUM, HIGH }
