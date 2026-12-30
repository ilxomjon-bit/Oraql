package com.jarvis.assistant.core

/**
 * Jarvis bir nechta AI "miya"larga ulana oladi (Claude, GPT, mahalliy model va h.k.)
 * va ularning javoblarini o'z Persona'si orqali filtrlab, yagona xarakterda chiqaradi.
 *
 * Bu — "mustaqil agent" printsipi: tashqi AI faqat MASLAHATCHI, qaror va
 * xarakter doim Jarvisning o'zida qoladi. Bitta provayderga qattiq bog'lanib
 * qolmaslik uchun interfeys orqali ishlaydi.
 */
interface AiProvider {
    val id: String
    suspend fun ask(systemIdentity: String, userMessage: String, context: List<String>): String
}

/**
 * Bir nechta provayderni boshqaradi: ularning orasida tanlash, zaxira (fallback)
 * va kelajakda — ikki AI javobini solishtirib, qaysi biri yaxshiroq ekanini
 * tanlash mumkin bo'ladi.
 */
class AiBridge(private val providers: List<AiProvider>) {

    suspend fun think(persona: Persona, userMessage: String, context: List<String> = emptyList()): String {
        var lastError: Exception? = null
        for (provider in providers) {
            try {
                return provider.ask(persona.systemIdentity, userMessage, context)
            } catch (e: Exception) {
                lastError = e
                // keyingi provayderga o'tiladi — bitta AI o'chib qolsa ham agent ishlayveradi
            }
        }
        throw IllegalStateException("Hech bir AI provayder javob bera olmadi", lastError)
    }
}
