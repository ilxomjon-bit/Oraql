package com.jarvis.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Offline (internetsiz) nutq tanish uchun Vosk modelini yuklab olish va
 * saqlashni boshqaradi. Model ilova APK'siga QO'SHILMAGAN (har biri
 * ~40-50MB, bir nechta til uchun APK hajmini keskin oshirar edi) — buning
 * o'rniga foydalanuvchi birinchi marta "Offline rejimni yoqish" tugmasini
 * bosganda, shu yerdan bitta marta yuklab olinadi va qurilmada saqlanadi.
 *
 * HALOL CHEKLOV: Vosk loyihasi hozircha o'zbek tili uchun rasmiy model
 * chiqarmagan (faqat ingliz, rus va boshqa bir nechta yirik tillar bor).
 * Shuning uchun offline rejim faqat "en" va "ru" uchun ishlaydi — "uz"
 * tanlanganda foydalanuvchiga shu holat aniq tushuntiriladi, aks holda
 * "ishlamayapti" deb chalkashib qolmasligi uchun.
 */
object OfflineModelManager {

    private val modelUrls = mapOf(
        "en" to "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
        "ru" to "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"
        // "uz" ataylab yo'q — Vosk'da hozircha o'zbekcha model mavjud emas.
    )

    fun isSupported(languageCode: String): Boolean = modelUrls.containsKey(languageCode)

    fun modelDir(context: Context, languageCode: String): File =
        File(context.filesDir, "vosk-model-$languageCode")

    fun isDownloaded(context: Context, languageCode: String): Boolean {
        val dir = modelDir(context, languageCode)
        // Vosk modeli ichida "conf" papkasi bo'lishi shart — shunchaki papka
        // mavjudligini emas, to'liq yuklab bo'linganini tekshiramiz.
        return File(dir, "conf").exists()
    }

    /**
     * Modelni yuklab, zip'dan chiqaradi. `onProgress` 0..100 oralig'ida
     * chaqiriladi (faqat yuklab olish bosqichi uchun — arxivdan chiqarish
     * alohida ko'rsatilmaydi, chunki tezroq kechadi).
     *
     * Qaytaradi: muvaffaqiyatli bo'lsa true.
     */
    suspend fun download(
        context: Context,
        languageCode: String,
        onProgress: (percent: Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val url = modelUrls[languageCode] ?: return@withContext false
        val targetDir = modelDir(context, languageCode)
        val zipFile = File(context.filesDir, "vosk-model-$languageCode.zip")

        try {
            val client = OkHttpClient()
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                val body = response.body ?: return@withContext false
                val totalBytes = body.contentLength().coerceAtLeast(1)
                var downloaded = 0L

                FileOutputStream(zipFile).use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            onProgress(((downloaded * 100) / totalBytes).toInt())
                        }
                    }
                }
            }

            unzip(zipFile, targetDir)
            zipFile.delete()
            isDownloaded(context, languageCode)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Vosk model arxivlari ichida bitta ildiz papka bo'ladi
     * (masalan "vosk-model-small-en-us-0.15/"). Biz uning ICHIDAGI
     * fayllarni to'g'ridan-to'g'ri `targetDir`ga chiqaramiz — shunda
     * `Model(targetDir.path)` versiyadan qat'iy nazar ishlaydi.
     */
    private fun unzip(zipFile: File, targetDir: File) {
        targetDir.mkdirs()
        ZipInputStream(zipFile.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // Ildiz papka nomini olib tashlab, qolgan yo'lni olamiz.
                val relativePath = entry.name.substringAfter('/', missingDelimiterValue = "")
                if (relativePath.isNotEmpty()) {
                    val outFile = File(targetDir, relativePath)
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out ->
                            zip.copyTo(out)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    fun deleteModel(context: Context, languageCode: String) {
        modelDir(context, languageCode).deleteRecursively()
    }
}
