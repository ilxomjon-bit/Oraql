package com.jarvis.assistant.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.jarvis.assistant.permission.Action
import com.jarvis.assistant.permission.ConsentManager
import com.jarvis.assistant.web.WebGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.android.asCoroutineDispatcher
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference

/**
 * Tizim darajasidagi amallarni bajaradi (ilova ochish, tugma bosish).
 * MUHIM: hech bir funksiya ConsentManager.requestConsent() dan o'tmasdan
 * amal bajarmaydi. Bu — loyihaning asosiy xavfsizlik qoidasi.
 */
class JarvisAccessibilityService : AccessibilityService() {

    private val job = SupervisorJob()
    private val scope by lazy {
        CoroutineScope(job + Handler(Looper.getMainLooper()).asCoroutineDispatcher())
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Hozircha hodisalarni faqat kuzatadi (masalan, qaysi ilova ochiq ekanini bilish uchun).
        // Shaxsiy ma'lumot (ekran matni) hech qanday holatda bu yerdan tashqariga yuborilmaydi —
        // faqat PrivacyPolicy orqali tasdiqlangan holatlar bundan mustasno.
    }

    override fun onInterrupt() {
        // Xizmat tizim tomonidan to'xtatilganda chaqiriladi.
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
        if (instanceRef?.get() === this) instanceRef = null
    }

    /**
     * Buyruqni tasdiq va bajarishga yuboradi. Har doim avval ConsentManager orqali
     * foydalanuvchidan "Ha/Yo'q" so'raladi, faqat "Ha" bo'lsa bajariladi.
     *
     * `resultMessage` — foydalanuvchiga ovoz orqali aytib berish uchun qisqa
     * qo'shimcha xabar (masalan ruxsat yo'qligi haqida); yo'q bo'lsa null.
     */
    fun requestExecute(
        action: Action,
        extra: Map<String, String> = emptyMap(),
        onResult: (executed: Boolean, resultMessage: String?) -> Unit
    ) {
        scope.launch {
            val approved = ConsentManager.requestConsent(this@JarvisAccessibilityService, action)
            if (!approved) {
                onResult(false, null)
                return@launch
            }
            val resultMessage = when (action) {
                is Action.OpenApp -> {
                    extra["packageName"]?.let { openApp(it) }
                    null
                }
                is Action.OpenUrl -> {
                    extra["url"]?.let { url ->
                        // Alohida tasdiq ikki marta so'ralmasligi uchun WebGateway'ning
                        // ichki ochish funksiyasidan foydalanamiz — rozilik allaqachon
                        // yuqorida (requestConsent) olingan.
                        WebGateway.openUrlDirect(this@JarvisAccessibilityService, url)
                    }
                    null
                }
                is Action.SendSms -> sendSms(extra["number"], extra["text"])
                is Action.ReadContacts -> readContactsSummary()
                is Action.ChangeSystemSetting -> changeSystemSetting(extra["setting"])
                is Action.TapOnScreen -> tapOnScreen(extra["target"])
                // SendTextToAi, CreatePlan, ShowPlans bu yerga kelmaydi — ular
                // JarvisOrchestrator darajasida (AiBridge chaqiruvidan oldin
                // yoki shu zahoti mahalliy bazaga) alohida ishlov olinadi;
                // sealed class `when`ni to'liq yopish uchun shunga qaramay yoziladi.
                is Action.SendTextToAi -> null
                is Action.CreatePlan -> null
                is Action.ShowPlans -> null
                is Action.WebSearch -> null
            }
            onResult(true, resultMessage)
        }
    }

    private fun openApp(packageName: String) {
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    /**
     * SMS — faqat ConsentManager tasdiqlagandan KEYIN chaqiriladi
     * (RiskLevel.HIGH). Avval SmsManager orqali to'g'ridan-to'g'ri, jim
     * holda yuborilardi — bu SEND_SMS runtime ruxsatini talab qilardi.
     * Google Play SEND_SMS ruxsatini deyarli faqat standart SMS ilovasi
     * (default SMS handler) uchun qoldiradi; boshqa har qanday ilova buni
     * so'rasa, ko'rib chiqishdan rad etiladi (docs/play-store/permissions-justification.md).
     * Shuning uchun Oraql hech qachon SMS'ni o'zi yubormaydi: u faqat
     * tizimning SMS ilovasini ACTION_SENDTO orqali, raqam va matn oldindan
     * to'ldirilgan holda ochadi — yuborish tugmasini foydalanuvchining
     * o'zi bosadi. SEND_SMS ruxsati endi kerak emas va manifestdan olib
     * tashlangan.
     */
    private fun sendSms(number: String?, text: String?): String? {
        if (number.isNullOrBlank() || text.isNullOrBlank()) {
            return "SMS yuborilmadi: raqam yoki matn ko'rsatilmagan."
        }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                putExtra("sms_body", text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(packageManager) == null) {
                return "SMS ilovasi topilmadi."
            }
            startActivity(intent)
            "SMS ilovasi ochildi — yuborish tugmasini o'zingiz bosing."
        } catch (e: Exception) {
            "SMS ilovasini ochib bo'lmadi: ${e.message}"
        }
    }

    /**
     * Kontaktlar — FAQAT mahalliy o'qiladi (nechta kontakt borligini bilish
     * uchun), ism-familiyalar yoki raqamlar hech qayerga, jumladan AI'ga ham,
     * yuborilmaydi. PrivacyPolicy.DataCategory.CONTACT_LIST — "hech qachon
     * tashqariga chiqmaydigan" ro'yxatda emas, lekin bu funksiya baribir
     * uni ataylab tashqariga chiqarmaydi — faqat son qaytaradi.
     */
    private fun readContactsSummary(): String? {
        val hasPermission = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            return "Kontaktlarni o'qish uchun ilova sozlamalarida ruxsat bering."
        }
        val count = contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            null, null, null
        )?.use { it.count } ?: 0
        return "Kontaktlar ro'yxatida $count ta yozuv bor."
    }

    /**
     * Tizim sozlamasini o'zgartirish — hozircha faqat ekran yorqinligi
     * (screen_brightness, 0..255) qo'llab-quvvatlanadi, namuna sifatida.
     * WRITE_SETTINGS — "maxsus ruxsat" (runtime emas), foydalanuvchi uni
     * Settings.ACTION_MANAGE_WRITE_SETTINGS orqali o'zi yoqishi kerak.
     */
    private fun changeSystemSetting(setting: String?): String? {
        if (setting.isNullOrBlank()) return "Qaysi sozlama ekanligi aniq emas."

        if (!Settings.System.canWrite(this)) {
            return "Tizim sozlamalarini o'zgartirish uchun maxsus ruxsat kerak — " +
                "buni ilovaning \"Tizim sozlamasi ruxsati\" tugmasi orqali yoqing."
        }

        val parts = setting.split("=").map { it.trim() }
        if (parts.size != 2) {
            return "Sozlama formati noto'g'ri (kutilgan: \"screen_brightness=150\")."
        }
        val (key, rawValue) = parts
        val intValue = rawValue.toIntOrNull()
            ?: return "Sozlama qiymati raqam bo'lishi kerak."

        return when (key) {
            "screen_brightness" -> {
                val clamped = intValue.coerceIn(0, 255)
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, clamped)
                null
            }
            else -> "\"$key\" sozlamasi hozircha qo'llab-quvvatlanmaydi."
        }
    }

    /**
     * Ekrandagi bosiladigan elementni matn yoki contentDescription bo'yicha
     * topib bosadi (masalan "Yubor" tugmasi, "Saqlash" yozuvi). Hozirgi
     * ko'rinadigan ekranning AccessibilityNodeInfo daraxtini tepadan pastga
     * qidiradi — birinchi mos kelgan, bosiladigan (yoki uning bosiladigan
     * ajdodi) tugun bosiladi.
     *
     * Xavfsizlik eslatmasi: bu funksiya chaqirilganda ConsentManager
     * allaqachon foydalanuvchidan "Ha" javobini olgan bo'ladi — lekin AI
     * noto'g'ri yoki umuman boshqa (masalan parol maydoni) elementni
     * ko'rsatishi mumkinligi uchun, `target` matni tasdiq dialogida
     * foydalanuvchiga ko'rsatiladi (Action.TapOnScreen.target).
     */
    private fun tapOnScreen(target: String?): String? {
        if (target.isNullOrBlank()) return "Qaysi elementga bosish kerakligi aniq emas."

        val root = rootInActiveWindow
            ?: return "Hozirgi ekranni o'qib bo'lmadi."

        val node = findClickableNodeByText(root, target)
            ?: return "\"$target\" nomli element hozirgi ekranda topilmadi."

        val performed = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return if (performed) null else "\"$target\" topildi, lekin bosib bo'lmadi."
    }

    /** Matn yoki contentDescription bo'yicha mos keluvchi, bosiladigan tugunni qidiradi (chuqur-birinchi). */
    private fun findClickableNodeByText(node: AccessibilityNodeInfo, target: String): AccessibilityNodeInfo? {
        val text = node.text?.toString()
        val description = node.contentDescription?.toString()
        val matches = text?.contains(target, ignoreCase = true) == true ||
            description?.contains(target, ignoreCase = true) == true

        if (matches) {
            findClickableSelfOrAncestor(node)?.let { return it }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findClickableNodeByText(child, target)?.let { return it }
        }
        return null
    }

    /** Tugunning o'zi bosiladigan bo'lmasa, bosiladigan ota-tugunini qidiradi
     * (masalan matn ichki TextView'da, lekin bosish uning tashqi Button'ida). */
    private fun findClickableSelfOrAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable) return current
            current = current.parent
        }
        return null
    }

    /** Foydalanuvchini WRITE_SETTINGS maxsus ruxsat ekraniga yo'naltirish uchun. */
    fun openWriteSettingsPermissionScreen() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    companion object {
        private var instanceRef: WeakReference<JarvisAccessibilityService>? = null

        /**
         * Foydalanuvchi Accessibility xizmatini yoqqan bo'lsa, shu yerdan
         * joriy nusxani olish mumkin. Yoqilmagan bo'lsa — null (JarvisOrchestrator
         * bu holda foydalanuvchiga xizmatni yoqishni eslatadi).
         */
        fun currentInstance(): JarvisAccessibilityService? = instanceRef?.get()

        /**
         * `currentInstance()`dan farqli, bu funksiya ilova hali ishga
         * tushmagan bo'lsa ham (masalan Onboarding ekranida) xizmat tizim
         * sozlamalarida yoqilgan-yoqilmaganini to'g'ridan-to'g'ri
         * `Settings.Secure`dan o'qiydi.
         */
        fun isEnabledInSystemSettings(context: android.content.Context): Boolean {
            val expected = "${context.packageName}/${JarvisAccessibilityService::class.java.name}"
            val enabledServices = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
