package com.jarvis.assistant.voice

/**
 * Ovoz namunalaridan (PCM) sobit uzunlikdagi "ovoz izi" (embedding)
 * chiqaradigan har qanday usul shu interfeys orqali ishlatiladi.
 *
 * Ikki implementatsiya mavjud:
 *  - SpectralSpeakerEmbeddingExtractor — soddalashtirilgan, modelsiz
 *    (standart, har doim ishlaydi, lekin taxminiy).
 *  - TFLiteSpeakerEmbeddingExtractor — haqiqiy neyron model orqali
 *    (foydalanuvchi .tflite faylini import qilsa ishga tushadi).
 *
 * SpeakerVerifier ikkisidan qaysi biri mavjudligiga qarab avtomatik
 * tanlaydi — qolgan kod (enroll/verify oqimi) o'zgarmaydi.
 */
interface SpeakerEmbeddingExtractor {
    fun extract(samples: ShortArray): FloatArray

    /** Embedding vektorining o'lchami — turli extractor'lar turlicha uzunlik qaytarishi mumkin. */
    val embeddingSize: Int
}
