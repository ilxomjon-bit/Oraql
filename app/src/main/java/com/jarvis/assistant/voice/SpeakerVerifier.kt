package com.jarvis.assistant.voice

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Qurilma egasining ovoz "izi"ni (embedding) shifrlangan holda saqlaydi va
 * keyinroq gapirgan odam o'sha egami yoki yo'qmi — tekshiradi.
 *
 * XAVFSIZLIK MAQSADI: Jarvis ovozli buyruqlar orqali ishlaydi, shu bois
 * RECORD_AUDIO orqali kelgan NOANIQ manbadagi gap (boshqa odam, fon
 * tovushi, radio/televizor) yuqori xavfli amallarni (SMS yuborish, tizim
 * sozlamasini o'zgartirish) ishga tushirib qo'ymasligi kerak. Shuning uchun
 * bu tekshiruv faqat RiskLevel.HIGH amallardan OLDIN, ConsentManager
 * dialogidan TASHQARI, qo'shimcha qatlam sifatida ishlaydi (ko'ring:
 * JarvisOrchestrator.handleUserMessage).
 *
 * Saqlanadigan narsa — faqat sonli vektor (embedding), xom audio EMAS:
 * ovozning o'zi hech qachon diskka yozilmaydi va hech qayerga yuborilmaydi.
 *
 * ENDI IKKI XIL "ovoz izi" usuli bor (SpeakerModelManager orqali
 * tanlanadi):
 *  - Foydalanuvchi haqiqiy `.tflite` speaker-embedding modelini import
 *    qilgan bo'lsa — TFLiteSpeakerEmbeddingExtractor (aniqroq).
 *  - Aks holda — VoiceEmbedding (soddalashtirilgan spektral usul,
 *    standart, har doim ishlaydi).
 */
object SpeakerVerifier {

    private const val FILE_NAME = "jarvis_voice_profile"
    private const val KEY_EMBEDDING = "owner_embedding_csv"
    // Qaysi extractor bilan yozilganini belgilaydi — model almashtirilsa,
    // eski embedding bilan solishtirish noto'g'ri bo'ladi (butunlay boshqa
    // vektor fazosi), shuning uchun mos kelmasa xavfsiz tomondan rad etamiz.
    private const val KEY_EMBEDDING_SOURCE = "owner_embedding_source"

    private const val SOURCE_TFLITE = "tflite"
    private const val SOURCE_SPECTRAL = "spectral"

    /** Necha soniyalik namuna bilan ro'yxatdan o'tkazamiz. */
    private const val ENROLL_DURATION_MS = 3000
    private const val VERIFY_DURATION_MS = 2000

    /**
     * Cosine similarity bo'sag'alari — extractor turiga qarab farqlanadi:
     * TFLite (haqiqiy o'qitilgan model) uchun standart D-vector/embedding
     * tizimlaridagidek yuqoriroq va ishonchliroq bo'sag'a qo'yish mumkin;
     * spektral (soddalashtirilgan) usul uchun past, chunki u taxminiy —
     * yolg'on rad etishni (egasining o'zini bloklab qo'yish) kamaytirish
     * uchun.
     */
    private const val SIMILARITY_THRESHOLD_TFLITE = 0.90f
    private const val SIMILARITY_THRESHOLD_SPECTRAL = 0.80f

    private fun prefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun isEnrolled(context: Context): Boolean =
        !prefs(context).getString(KEY_EMBEDDING, null).isNullOrBlank()

    /** Foydalanuvchi haqiqiy model import qilganmi, yo'qmi — UI'da ko'rsatish uchun. */
    fun isUsingNeuralModel(context: Context): Boolean = SpeakerModelManager.isInstalled(context)

    /**
     * Joriy sharoitga mos extractor'ni yaratadi. TFLite modeli buzilgan
     * yoki noto'g'ri formatda bo'lsa (masalan foydalanuvchi mos kelmaydigan
     * fayl tanlagan bo'lsa), xavfsiz tomondan spektral usulga tushadi —
     * ilova hech qachon shu sabab bilan qulamaydi.
     */
    private fun currentExtractor(context: Context): Pair<SpeakerEmbeddingExtractor, String> {
        if (SpeakerModelManager.isInstalled(context)) {
            try {
                return TFLiteSpeakerEmbeddingExtractor(SpeakerModelManager.modelFile(context)) to SOURCE_TFLITE
            } catch (e: Exception) {
                // Model fayli buzilgan/mos kelmaydi — spektral usulga o'tamiz.
            }
        }
        return VoiceEmbedding to SOURCE_SPECTRAL
    }

    /**
     * Foydalanuvchini ovozdan ro'yxatdan o'tkazadi: bir necha soniya yozib
     * oladi, embedding chiqaradi va shifrlangan holda saqlaydi (qaysi
     * extractor bilan yozilgani ham saqlanadi).
     * Qaytaradi: muvaffaqiyatli bo'lsa true (masalan ruxsat yo'q yoki
     * mikrofon band bo'lsa false).
     */
    suspend fun enroll(context: Context): Boolean {
        val samples = AudioRecorder.record(context, ENROLL_DURATION_MS) ?: return false
        if (samples.isEmpty()) return false

        val (extractor, source) = currentExtractor(context)
        val embedding = extractor.extract(samples)
        val csv = embedding.joinToString(",")
        prefs(context).edit()
            .putString(KEY_EMBEDDING, csv)
            .putString(KEY_EMBEDDING_SOURCE, source)
            .apply()
        return true
    }

    fun reset(context: Context) {
        prefs(context).edit().remove(KEY_EMBEDDING).remove(KEY_EMBEDDING_SOURCE).apply()
    }

    /**
     * Qisqa namuna yozib oladi va saqlangan profil bilan solishtiradi.
     * Profil umuman yo'q bo'lsa (hali ro'yxatdan o'tilmagan) — true qaytaradi,
     * chunki bu holatda tekshiruv "yo'q" hisoblanadi (JarvisOrchestrator
     * bu holatni isEnrolled() bilan oldindan tekshiradi, shuning uchun bu
     * funksiya faqat profil BOR bo'lgandagina chaqiriladi; baribir xavfsiz
     * default sifatida saqlab qo'yamiz).
     */
    suspend fun verify(context: Context): Boolean {
        val storedCsv = prefs(context).getString(KEY_EMBEDDING, null) ?: return true
        val storedEmbedding = storedCsv.split(",").mapNotNull { it.toFloatOrNull() }.toFloatArray()
        if (storedEmbedding.isEmpty()) return true

        val storedSource = prefs(context).getString(KEY_EMBEDDING_SOURCE, SOURCE_SPECTRAL)
        val (extractor, currentSource) = currentExtractor(context)

        // Profil boshqa extractor bilan yozilgan bo'lsa (masalan keyinroq
        // TFLite modeli o'rnatilgan/olib tashlangan), eski embedding bilan
        // solishtirish noto'g'ri — xavfsiz tomondan rad etamiz va
        // foydalanuvchi qayta ro'yxatdan o'tishi kerakligini bildiramiz.
        if (storedSource != currentSource) return false

        val samples = AudioRecorder.record(context, VERIFY_DURATION_MS) ?: return false
        if (samples.isEmpty()) return false

        val candidateEmbedding = extractor.extract(samples)
        val similarity = EmbeddingMath.cosineSimilarity(storedEmbedding, candidateEmbedding)
        val threshold = if (currentSource == SOURCE_TFLITE) {
            SIMILARITY_THRESHOLD_TFLITE
        } else {
            SIMILARITY_THRESHOLD_SPECTRAL
        }
        return similarity >= threshold
    }
}
