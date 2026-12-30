package com.jarvis.assistant.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONException

/**
 * Oraqlning suhbat xotirasi (AI'ga yuboriladigan "Foydalanuvchi: .../Oraql: ..."
 * qatorlari). Avval bu shunchaki JarvisOrchestrator ichidagi vaqtinchalik
 * ro'yxat edi — xizmat qayta ishga tushganda butunlay yo'qolar, va hech
 * qanday chegaraga ega bo'lmagani uchun vaqt o'tgani sayin cheksiz o'sib,
 * har bir so'rovda AI'ga tobora ko'proq token yuborilishiga olib kelardi.
 *
 * Endi: (1) qurilmada doimiy saqlanadi (SharedPreferences, shifrlanmagan —
 * bu faqat suhbat matni, maxfiy kalit emas), xizmat qayta ishga tushsa ham
 * yo'qolmaydi; (2) faqat so'nggi [MAX_MESSAGES] qator saqlanadi, eskilari
 * avtomatik tashlanadi — token sarfi va xotira hajmi nazoratda qoladi.
 */
object ConversationMemory {

    // So'nggi ~20 ta savol-javob jufti (har bir juft 2 qator: foydalanuvchi
    // + Oraql). Oshirish kerak bo'lsa — faqat shu sonni o'zgartirish kifoya.
    const val MAX_MESSAGES = 40

    private const val PREFS = "jarvis_conversation_prefs"
    private const val KEY_HISTORY = "history"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): MutableList<String> {
        val json = prefs(context).getString(KEY_HISTORY, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(json)
            MutableList(arr.length()) { i -> arr.getString(i) }
        } catch (e: JSONException) {
            mutableListOf()
        }
    }

    /** Ro'yxatni [MAX_MESSAGES]gacha qisqartirib saqlaydi. */
    fun save(context: Context, history: List<String>) {
        val trimmed = if (history.size > MAX_MESSAGES) history.takeLast(MAX_MESSAGES) else history
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_HISTORY).apply()
    }
}
