package com.jarvis.assistant.voice

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Foydalanuvchi o'zi tayyorlagan/konvertatsiya qilgan speaker-embedding
 * `.tflite` modelini qurilmaga import qilish va boshqarishni ta'minlaydi.
 *
 * Ataylab hech qanday yuklab olish manzili TAKLIF QILINMAYDI — faqat
 * foydalanuvchi tanlagan faylni ilova ichki xotirasiga nusxalaydi
 * (SAF — Storage Access Framework orqali, `MainActivity`dagi
 * `ActivityResultContracts.OpenDocument()`).
 */
object SpeakerModelManager {

    private const val MODEL_FILE_NAME = "speaker_embedding.tflite"

    fun modelFile(context: Context): File = File(context.filesDir, MODEL_FILE_NAME)

    fun isInstalled(context: Context): Boolean = modelFile(context).exists()

    /** Foydalanuvchi SAF orqali tanlagan faylni ilova xotirasiga nusxalaydi. */
    fun importFrom(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                modelFile(context).outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            isInstalled(context)
        } catch (e: Exception) {
            false
        }
    }

    fun deleteModel(context: Context) {
        modelFile(context).delete()
    }
}
