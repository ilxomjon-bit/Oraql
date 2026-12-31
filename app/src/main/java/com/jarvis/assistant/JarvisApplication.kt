package com.jarvis.assistant

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ilova yiqilib tushsa (crash), xatoni qurilmada (fayl sifatida) saqlab
 * qoladi — hech qayerga avtomatik yubormaydi (uchinchi tomon crash-xizmati
 * YO'Q, ilovaning "hech narsani yashirincha yubormaydi" tamoyiliga mos).
 * Keyingi ochilishda MainActivity shu faylni ko'rib, foydalanuvchiga
 * ko'rish/ulashish (email orqali, o'zi tanlagan holda) imkonini beradi.
 */
class JarvisApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Foydalanuvchi tanlagan mavzu (kunduzgi/tungi/tizimga mos) har
        // ishga tushishda, har qanday ekran ochilishidan OLDIN qo'llaniladi
        // — shunda eski mavzuda bir lahza ko'rinib, keyin almashib ketish
        // (yarqillash) bo'lmaydi.
        com.jarvis.assistant.core.ThemePreferences.applySavedMode(this)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveCrashLog(throwable)
            } catch (e: java.io.IOException) {
                // Log yozib bo'lmasa ham, ilova baribir yopilishi kerak —
                // standart handler'ga o'tkazamiz.
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun saveCrashLog(throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        File(crashLogDir(this), "crash_$timestamp.txt").writeText(sw.toString())
    }

    companion object {
        fun crashLogDir(app: Application): File =
            File(app.filesDir, "crash_logs").apply { mkdirs() }

        /** Eng so'nggi (hali ko'rilmagan) crash logini qaytaradi, bo'lmasa null. */
        fun latestCrashLog(app: Application): File? =
            crashLogDir(app).listFiles()?.maxByOrNull { it.lastModified() }

        fun deleteCrashLog(file: File) {
            file.delete()
        }
    }
}
