package com.jarvis.assistant.privacy

/**
 * Markazlashgan qoida: "nima tashqariga chiqishi mumkin, nima mumkin emas".
 * Boshqa hech bir modul bu yerni chetlab o'tib, to'g'ridan-to'g'ri tarmoqqa
 * ma'lumot yubormasligi kerak — hammasi shu orqali tekshiriladi.
 */
object PrivacyPolicy {

    /** Hech qachon, hech qanday tasdiq bilan ham tashqariga yuborilmaydigan ma'lumot turlari. */
    private val neverSend = setOf(
        DataCategory.PASSWORD,
        DataCategory.PAYMENT_CARD,
        DataCategory.GOVERNMENT_ID
    )

    enum class DataCategory {
        PASSWORD, PAYMENT_CARD, GOVERNMENT_ID,
        SMS_CONTENT, CONTACT_LIST, SCREEN_TEXT, VOICE_TRANSCRIPT
    }

    /**
     * @return true — agar shu turdagi ma'lumotni (foydalanuvchi alohida tasdiqlagandan
     * keyin) tashqariga yuborish printsipial jihatdan ruxsat etilgan bo'lsa.
     * false bo'lsa — ConsentManager hech qachon chaqirilmaydi, amal avtomatik bekor qilinadi.
     */
    fun canEverLeaveDevice(category: DataCategory): Boolean = category !in neverSend
}
