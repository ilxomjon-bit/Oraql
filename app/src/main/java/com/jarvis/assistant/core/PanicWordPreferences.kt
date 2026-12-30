package com.jarvis.assistant.core

import android.content.Context

/**
 * "Panika so'zi" — foydalanuvchi oldindan belgilab qo'ygan maxsus ibora
 * aytilsa, Oraql darhol barcha sezgir ma'lumotlarni (API kalitlar, tarix,
 * suhbat xotirasi, rejalar, ovoz profili) o'chirib tashlaydi va AI'ga hech
 * narsa yubormaydi. Qurilma o'g'irlangan yoki majburlangan holatlar uchun
 * mo'ljallangan. Standart holatda O'CHIQ — foydalanuvchi o'zi o'z iborasini
 * kiritib yoqadi (bo'sh/standart "yordam" kabi so'zlarga o'xshamasligi uchun).
 */
object PanicWordPreferences {
    private const val PREFS = "jarvis_panic_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PHRASE = "phrase"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun getPhrase(context: Context): String? = prefs(context).getString(KEY_PHRASE, null)

    /**
     * Minimal uzunlik/so'z talabi — tasodifiy oddiy suhbatda tasodifan
     * chiqib qolishi mumkin bo'lgan qisqa/oddiy so'zni ("ha", "yordam",
     * "salom" kabi) panika iborasi sifatida saqlab qo'yishning oldini olish
     * uchun. Bu yerda tasdiqlash dialogi yo'qligi ataylab shunday (majburlab
     * ishlatilayotganda ovozli tasdiq xavfli bo'lishi mumkin) — shuning
     * uchun o'rniga iborani ANIQROQ bo'lishga majburlaymiz: kamida 2 so'z
     * VA kamida 8 belgi.
     */
    private const val MIN_LENGTH = 8
    private const val MIN_WORDS = 2

    /**
     * Iborani saqlaydi va u yetarlicha aniq (tasodifan chiqib qolmaydigan)
     * bo'lsa true, aks holda hech narsa o'zgartirmay false qaytaradi.
     */
    fun setPhrase(context: Context, phrase: String): Boolean {
        val trimmed = phrase.trim()
        val wordCount = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        if (trimmed.length < MIN_LENGTH || wordCount < MIN_WORDS) {
            return false
        }
        prefs(context).edit()
            .putString(KEY_PHRASE, trimmed)
            .putBoolean(KEY_ENABLED, true)
            .apply()
        return true
    }

    fun disable(context: Context) {
        prefs(context).edit().putBoolean(KEY_ENABLED, false).apply()
    }

    /** Aytilgan matn panika iborasiga to'g'ri keladimi (katta-kichik harf farqisiz). */
    fun matches(context: Context, spokenText: String): Boolean {
        if (!isEnabled(context)) return false
        val phrase = getPhrase(context)?.trim().orEmpty()
        if (phrase.isEmpty()) return false
        return spokenText.trim().equals(phrase, ignoreCase = true)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
