package com.jarvis.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jarvis.assistant.core.ApiKeyStore
import com.jarvis.assistant.locale.LocaleManager
import com.jarvis.assistant.service.JarvisForegroundService
import com.jarvis.assistant.voice.OfflineModelManager
import com.jarvis.assistant.voice.SpeakerModelManager
import com.jarvis.assistant.voice.SpeakerVerifier
import com.jarvis.assistant.voice.SpeechBackend
import com.jarvis.assistant.voice.SpeechBackendPreferences
import kotlinx.coroutines.launch

/**
 * Birinchi ekran: tizim talab qiladigan ruxsatni (Accessibility) foydalanuvchi
 * o'zi, ochiq tushuntirish bilan yoqishi uchun yo'naltiradi. Ilova buni
 * foydalanuvchi ko'rmasdan/bilmasdan yoqa olmaydi — bu Android'ning o'zi
 * qo'ygan himoya, va loyihaning "faqat ruxsat bilan" printsipiga mos.
 *
 * Shuningdek Jarvis bilan qaysi tilda gaplashish kerakligini tanlash joyi:
 * tanlov LocaleManager orqali saqlanadi va butun ilova (UI + STT/TTS +
 * Persona javoblari) shu tilga o'tadi.
 */
class MainActivity : AppCompatActivity() {

    // Activity yaratilishidan oldin kontekstni tanlangan tilga o'raydi —
    // shu sababli setContentView ichidagi barcha getString() chaqiruvlari
    // to'g'ri values-&lt;til> resursidan o'qiydi.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    // Bir nechta ruxsatni bitta so'rovda so'raymiz (mikrofon — ovozli
    // boshqaruv uchun shart; bildirishnoma — Android 13+ da ixtiyoriy, lekin
    // kerak bo'lsa foreground xizmat haqida xabar berish uchun).
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Natijadan qat'iy nazar ekranni qayta chizamiz — status matni
        // haqiqiy ruxsat holatini aks ettirishi uchun.
        renderUi()
    }

    // Foydalanuvchi tizim fayl tanlagichidan (SAF) .tflite faylini tanlaydi —
    // hech qanday yuklab olish yo'q, faqat qurilmadagi mavjud faylni import qilish.
    private val speakerModelPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val success = SpeakerModelManager.importFrom(this, uri)
        val messageRes = if (success) {
            R.string.speaker_model_import_success
        } else {
            R.string.speaker_model_import_failed
        }
        Toast.makeText(this, getString(messageRes), Toast.LENGTH_LONG).show()
        if (success && SpeakerVerifier.isEnrolled(this)) {
            // Eski embedding endi boshqa model bilan mos kelmaydi.
            Toast.makeText(this, getString(R.string.speaker_model_reenroll_notice), Toast.LENGTH_LONG).show()
        }
        renderUi()
    }

    // Tizim TTS motorining ovoz ma'lumotlari (voice data) tanlangan til uchun
    // qurilmada o'rnatilganmi — ayniqsa lotin bo'lmagan tillarda (xitoycha,
    // yaponcha, koreyscha, arabcha) ko'pincha hali yuklab olinmagan bo'ladi.
    // ACTION_CHECK_TTS_DATA natijasi EXTRA_AVAILABLE_VOICES/EXTRA_UNAVAILABLE_VOICES
    // ro'yxatlarini qaytaradi (ISO3 til kodlari bilan, masalan "zho", "jpn", "kor", "ara").
    private var ttsVoiceStatus: String? = null
    private val ttsDataChecker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val available = data?.getStringArrayListExtra(
            android.speech.tts.TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES
        ).orEmpty()
        val langCode = LocaleManager.getSelectedLanguage(this)
        val iso3 = try {
            java.util.Locale.forLanguageTag(LocaleManager.toBcp47(langCode)).isO3Language
        } catch (e: java.util.MissingResourceException) {
            null
        }
        val hasVoice = iso3 != null && available.any { it.startsWith(iso3) }
        ttsVoiceStatus = if (hasVoice) {
            "✅ \"${LocaleManager.SUPPORTED.find { it.code == langCode }?.displayName}\" uchun ovoz o'rnatilgan."
        } else {
            "⚠️ Bu til uchun tizim ovozi hali o'rnatilmagan — Oraql boshqa (odatda ingliz) ovozda gapirishi mumkin."
        }
        renderUi()
    }

    // Ilova jarayoni yashagan davrda bir marta — biometrik qulf har resume'da
    // emas, faqat ilova yangidan ishga tushganda (yoki fonga chiqib qaytganda,
    // onStop() orqali) so'raladi. Bu standart "ilova qulfi" xatti-harakati.
    private var biometricUnlocked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Birinchi marta ochilganda bosqichma-bosqich sozlashga yo'naltiramiz.
        // Onboarding tugagach, u shu Activity'ni qayta ochadi — o'sha safar
        // OnboardingPreferences.isCompleted() true bo'lgani uchun to'g'ridan-to'g'ri
        // odatdagi boshqaruv paneli ko'rsatiladi.
        if (!com.jarvis.assistant.core.OnboardingPreferences.isCompleted(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        checkForPreviousCrash()
        // Biometrik tekshiruvning o'zi onResume()da amalga oshadi (u
        // onCreate()dan keyin Android tomonidan har doim chaqiriladi).
        // Qulflangan bo'lsa, bu yerda renderUi() CHAQIRMAYMIZ — aks holda
        // sezgir ma'lumot (API kalitlar holati, tarix) tasdiqdan OLDIN bir
        // lahzaga bo'lsa ham ekranga chiqib qolishi mumkin edi.
        if (!(com.jarvis.assistant.core.BiometricLockPreferences.isEnabled(this) && !biometricUnlocked)) {
            renderUi()
        }
    }

    override fun onStop() {
        super.onStop()
        // Ilova fonga chiqqach qulflanadi — qayta ochilganda yana tasdiq so'raladi.
        biometricUnlocked = false
    }

    /**
     * Oldingi ishga tushishda ilova yiqilib tushgan bo'lsa (crash),
     * foydalanuvchiga xabar beradi va xohlasa email orqali ulashish
     * imkonini taklif qiladi. Hech qachon avtomatik/yashirincha hech
     * kimga yubormaydi — faqat foydalanuvchining o'zi tanlasa.
     */
    private fun checkForPreviousCrash() {
        val crashFile = JarvisApplication.latestCrashLog(application) ?: return
        android.app.AlertDialog.Builder(this)
            .setTitle("Oldingi xato haqida xabar")
            .setMessage("Oraql oxirgi marta kutilmaganda yopilgan edi. Xato tafsilotlarini ko'rib, xohlasangiz menga (dasturchiga) email orqali yuborishingiz mumkin. Bu avtomatik yuborilmaydi.")
            .setPositiveButton("Ko'rish/yuborish") { _, _ ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf("ilxomjonusmanjonovichyusupov@gmail.com"))
                    putExtra(Intent.EXTRA_SUBJECT, "Oraql xato hisoboti")
                    putExtra(Intent.EXTRA_TEXT, crashFile.readText())
                }
                try {
                    startActivity(Intent.createChooser(shareIntent, "Xato hisobotini yuborish"))
                } catch (e: android.content.ActivityNotFoundException) {
                    Toast.makeText(this, "Email ilovasi topilmadi.", Toast.LENGTH_SHORT).show()
                }
                JarvisApplication.deleteCrashLog(crashFile)
            }
            .setNegativeButton("Bekor qilish") { _, _ -> JarvisApplication.deleteCrashLog(crashFile) }
            .show()
    }

    private fun showBiometricPrompt() {
        val executor = androidx.core.content.ContextCompat.getMainExecutor(this)
        val prompt = androidx.biometric.BiometricPrompt(
            this, executor,
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: androidx.biometric.BiometricPrompt.AuthenticationResult
                ) {
                    biometricUnlocked = true
                    renderUi()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Bekor qilingan yoki xato bo'lsa — maxfiy ma'lumotlarni
                    // (API kalitlar, tarix) ko'rsatmay, ilovani yopamiz.
                    finish()
                }
            }
        )
        val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_name))
            .setSubtitle(getString(R.string.biometric_lock_prompt_subtitle))
            .setNegativeButtonText(getString(R.string.action_deny))
            .build()
        prompt.authenticate(promptInfo)
    }

    override fun onResume() {
        super.onResume()
        // Foydalanuvchi tizim Sozlamalaridan qaytib kelganda ham status
        // yangilanishi uchun (masalan ruxsatni qo'lda berib qaytgandan keyin).
        // Biometrik qulf yoqilgan bo'lsa va hali tasdiqlanmagan bo'lsa (masalan
        // ilova fonga chiqib qaytgan), avval tasdiqni so'raymiz — sezgir
        // ma'lumotni (API kalitlar, tarix) ko'rsatmasdan.
        if (com.jarvis.assistant.core.BiometricLockPreferences.isEnabled(this) && !biometricUnlocked) {
            showBiometricPrompt()
        } else {
            renderUi()
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun requiredRuntimePermissions(): List<String> {
        val permissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return permissions
    }

    /**
     * API kalit kiritish/saqlash qatorini chizadi — xavfsizlik uchun
     * saqlangan kalitning o'zini HECH QACHON ekranga qaytarib
     * chiqarmaydi, faqat holatini ("saqlangan"/"saqlanmagan") ko'rsatadi.
     * Kiritish maydoni parol kabi yashirin (•••), "Ko'rsatish" tugmasi
     * bilan vaqtincha ochiladi; saqlagandan so'ng maydon tozalanadi.
     */
    private fun renderApiKeySection(
        layout: LinearLayout,
        title: String,
        hint: String,
        hasExisting: () -> Boolean,
        save: (String) -> Unit
    ) {
        layout.addView(TextView(this).apply {
            text = title
            textSize = 14f
        })

        val statusView = TextView(this).apply {
            text = if (hasExisting()) "✅ Kalit saqlangan (yashirin)" else "➖ Kalit kiritilmagan"
        }
        layout.addView(statusView)

        val keyInput = EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(keyInput)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        var isRevealed = false
        row.addView(Button(this).apply {
            text = "Ko'rsatish"
            setOnClickListener {
                isRevealed = !isRevealed
                keyInput.inputType = if (isRevealed) {
                    InputType.TYPE_CLASS_TEXT
                } else {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                keyInput.setSelection(keyInput.text.length)
                text = if (isRevealed) "Yashirish" else "Ko'rsatish"
            }
        })
        row.addView(Button(this).apply {
            text = "Saqlash"
            setOnClickListener {
                val key = keyInput.text.toString().trim()
                if (key.isNotEmpty()) {
                    save(key)
                    keyInput.setText("")
                    statusView.text = "✅ Kalit saqlangan (yashirin)"
                    Toast.makeText(this@MainActivity, "Kalit saqlandi", Toast.LENGTH_SHORT).show()
                }
            }
        })
        layout.addView(row)
    }

    /**
     * Mavzu bo'yicha bo'lim (karta) yaratadi — oldin bitta uzun ro'yxat
     * bo'lgan ekranni mazmunan guruhlarga ajratish uchun. `root`ga karta
     * qo'shiladi va ichki konteyner qaytariladi — shunga addView qilinadi.
     */
    private fun card(root: LinearLayout, title: String): LinearLayout {
        val cardView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, R.color.oraql_surface))
                cornerRadius = 28f
            }
            setPadding(32, 28, 32, 28)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 28 }
        }
        cardView.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.oraql_accent))
        })
        // Karta paydo bo'lganda yengil fade-in — ekranning birdaniga emas,
        // qismlar ketma-ket "jonlanib" chiqishi tuyg'usi uchun.
        cardView.alpha = 0f
        cardView.animate().alpha(1f).setDuration(220).setStartDelay(30).start()
        root.addView(cardView)
        return cardView
    }

    /**
     * Activity ochilganda/yopilganda yengil fade o'tish — ekranlar orasida
     * tizimning standart "sakrash" effekti o'rniga silliqroq tuyg'u uchun.
     * Har ikki Activity ham shu metoddan foydalansa simmetrik ko'rinadi.
     */
    private fun startActivityWithFade(intent: Intent) {
        startActivity(intent)
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    /**
     * Kamroq diqqat tortadigan (ikkinchi darajali) tugma — gradient emas,
     * yassi fon. Tezkor amallar qatori (Tarix/Rejalar/Maxfiylik) uchun,
     * ular asosiy ovozli boshqaruv oqimidan ko'ra yordamchi ekranlar bo'lgani
     * uchun vizual ravishda pastroq ierarxiyada turishi kerak.
     */
    private fun secondaryButton(text: String, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_button_secondary)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.oraql_accent))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { animateTap(this); onClick() }
        }

    /** Tugma bosilganda yengil "bosilib-qaytish" effekti (scale). */
    private fun animateTap(view: android.view.View) {
        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }.start()
    }

    private fun renderUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 72, 32, 48)
        }

        // --- Sarlavha (hero) bo'limi — gradient fon, ilova nomi va qisqa
        // tavsif. Ekranga kirishning birinchi taassuroti sifatida alohida
        // ajralib turadi, oddiy matn qatori emas. ---
        layout.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    ContextCompat.getColor(this@MainActivity, R.color.oraql_accent_gradient_start),
                    ContextCompat.getColor(this@MainActivity, R.color.oraql_accent_gradient_end)
                )
            ).apply { cornerRadius = 32f }
            setPadding(36, 36, 36, 36)
            addView(TextView(this@MainActivity).apply {
                text = getString(R.string.app_name)
                textSize = 22f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.oraql_on_accent))
            })
            addView(TextView(this@MainActivity).apply {
                text = getString(R.string.main_intro)
                textSize = 14f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.oraql_on_accent))
                alpha = 0.92f
                setPadding(0, 8, 0, 0)
            })
        })

        // --- Tezkor amallar — Tarix / Rejalar / Maxfiylik siyosati, bitta
        // qatorda, kichikroq ikkinchi darajali tugmalar sifatida (oldin
        // uchtasi ham to'liq kenglikdagi alohida tugmalar edi). ---
        layout.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 }
            val gap = 12
            addView(secondaryButton(getString(R.string.view_history)) {
                startActivityWithFade(Intent(this@MainActivity, HistoryActivity::class.java))
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = gap })
            addView(secondaryButton(getString(R.string.view_plans)) {
                startActivityWithFade(Intent(this@MainActivity, PlansActivity::class.java))
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = gap })
            // Play Store talabiga ko'ra ham, foydalanuvchining o'zi ko'rishi
            // uchun ham — maxfiylik siyosatining ommaviy (jonli) sahifasi
            // bosh ekrandan bir tugma bilan ochiladi. Bu hech qanday maxsus
            // tasdiq talab qilmaydi — shunchaki ilovaning o'z ommaviy
            // hujjatini ochish.
            addView(secondaryButton(getString(R.string.privacy_policy)) {
                try {
                    startActivity(
                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_POLICY_URL))
                    )
                } catch (e: android.content.ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, PRIVACY_POLICY_URL, Toast.LENGTH_LONG).show()
                }
            })
        })

        // --- Mavzu (kun/tun/avtomatik) ---
        // Avval ilova faqat tizim sozlamasiga ("Avtomatik jadval" ham shu
        // yerda ishlaydi) qarab kun/tun o'rtasida o'tardi; endi foydalanuvchi
        // ilovaning o'zidan ham tanlashi mumkin. Uchta tugma — bittasi doim
        // "tanlangan" holatda (qalin chegara + aksent rang) ko'rinadi.
        val themeCard = card(layout, "Mavzu")
        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        themeCard.addView(themeRow)

        fun refreshThemeButtons(row: LinearLayout, current: com.jarvis.assistant.core.ThemePreferences.Mode) {
            for (i in 0 until row.childCount) {
                val btn = row.getChildAt(i) as Button
                val mode = btn.tag as com.jarvis.assistant.core.ThemePreferences.Mode
                val selected = mode == current
                btn.background = ContextCompat.getDrawable(
                    this,
                    if (selected) R.drawable.bg_button_primary else R.drawable.bg_button_secondary
                )
                btn.setTextColor(
                    ContextCompat.getColor(
                        this,
                        if (selected) R.color.oraql_on_accent else R.color.oraql_accent
                    )
                )
            }
        }

        val themeOptions = listOf(
            com.jarvis.assistant.core.ThemePreferences.Mode.LIGHT to "☀️ Kunduzgi",
            com.jarvis.assistant.core.ThemePreferences.Mode.DARK to "🌙 Tungi",
            com.jarvis.assistant.core.ThemePreferences.Mode.SYSTEM to "⚙️ Avtomatik"
        )
        themeOptions.forEach { (mode, label) ->
            themeRow.addView(Button(this).apply {
                text = label
                tag = mode
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginEnd = 10 }
                setOnClickListener {
                    animateTap(this)
                    com.jarvis.assistant.core.ThemePreferences.setMode(this@MainActivity, mode)
                    refreshThemeButtons(themeRow, mode)
                    // AppCompatDelegate.setDefaultNightMode o'zi recreate()ni
                    // chaqiradi (agar rejim haqiqatan o'zgargan bo'lsa), shuning
                    // uchun bu yerda qo'shimcha chaqiruv shart emas.
                }
            })
        }
        refreshThemeButtons(themeRow, com.jarvis.assistant.core.ThemePreferences.getMode(this))

        // --- Holat va ruxsatlar ---
        val permCard = card(layout, "Holat va ruxsatlar")

        permCard.addView(Button(this).apply {
            text = getString(R.string.open_accessibility_settings)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        // Mikrofon ruxsati: tizim Accessibility'dan farqli ravishda, bu
        // runtime ruxsat bo'lib, ilova to'g'ridan-to'g'ri so'rashi mumkin —
        // lekin faqat shu ko'rinadigan tugma orqali, foydalanuvchi nima
        // uchun kerakligini bilib turib bosadi.
        val missingPermissions = requiredRuntimePermissions().filterNot { hasPermission(it) }
        permCard.addView(TextView(this).apply {
            text = if (missingPermissions.isEmpty()) {
                "\n✅ Barcha kerakli runtime ruxsatlar berilgan."
            } else {
                "\n⚠️ Ba'zi amallar (ovoz, SMS, kontaktlar) uchun ruxsat kerak."
            }
            textSize = 14f
        })
        if (missingPermissions.isNotEmpty()) {
            permCard.addView(Button(this).apply {
                text = "Kerakli ruxsatlarni berish"
                setOnClickListener {
                    permissionLauncher.launch(missingPermissions.toTypedArray())
                }
            })
        }

        // WRITE_SETTINGS — "maxsus" ruxsat, oddiy runtime so'rov bilan emas,
        // alohida tizim ekrani orqali beriladi (ChangeSystemSetting amali uchun).
        permCard.addView(TextView(this).apply {
            text = if (Settings.System.canWrite(this@MainActivity)) {
                "✅ Tizim sozlamasi ruxsati berilgan."
            } else {
                "⚠️ Tizim sozlamasini o'zgartirish (masalan, ekran yorqinligi) uchun maxsus ruxsat kerak."
            }
            textSize = 13f
        })
        if (!Settings.System.canWrite(this)) {
            permCard.addView(Button(this).apply {
                text = "Tizim sozlamasi ruxsatini berish"
                setOnClickListener {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = android.net.Uri.parse("package:$packageName")
                        }
                    )
                }
            })
        }

        // Biometrik qulf — ilovani ochish uchun barmoq izi/yuz talab qilish
        // (API kalitlar, tarix, rejalarni begonalardan himoyalash). Faqat
        // qurilmada biometrik sensor sozlangan bo'lsagina taklif qilinadi.
        val biometricManager = androidx.biometric.BiometricManager.from(this)
        val biometricAvailable = biometricManager.canAuthenticate(
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
        if (biometricAvailable) {
            val biometricEnabled = com.jarvis.assistant.core.BiometricLockPreferences.isEnabled(this)
            permCard.addView(TextView(this).apply {
                text = if (biometricEnabled) {
                    "\n✅ Biometrik qulf yoqilgan."
                } else {
                    "\n⚪ Biometrik qulf o'chirilgan."
                }
                textSize = 13f
            })
            permCard.addView(Button(this).apply {
                text = if (biometricEnabled) "Biometrik qulfni o'chirish" else "Biometrik qulfni yoqish"
                setOnClickListener {
                    com.jarvis.assistant.core.BiometricLockPreferences.setEnabled(
                        this@MainActivity, !biometricEnabled
                    )
                    renderUi()
                }
            })
        }

        // Panika so'zi — foydalanuvchi o'z maxfiy iborasini kiritadi; shu
        // ibora aytilsa, Oraql barcha sezgir ma'lumotni jim va darhol
        // o'chiradi (qurilma o'g'irlangan yoki majburlangan holat uchun).
        val panicEnabled = com.jarvis.assistant.core.PanicWordPreferences.isEnabled(this)
        permCard.addView(TextView(this).apply {
            text = "\n" + if (panicEnabled) {
                "✅ Panika so'zi o'rnatilgan (yashirin)."
            } else {
                "⚪ Panika so'zi o'rnatilmagan."
            }
            textSize = 13f
        })
        permCard.addView(TextView(this).apply {
            text = "Bu ibora aytilsa, Oraql barcha API kalitlar, tarix, rejalar va ovoz profilini jim va darhol o'chiradi."
            textSize = 11f
        })
        permCard.addView(TextView(this).apply {
            text = "Kamida 2 so'z va 8 belgidan iborat, kundalik suhbatda tasodifan chiqib qolmaydigan ibora tanlang."
            textSize = 11f
        })
        val panicInput = EditText(this).apply {
            hint = "Yangi maxfiy ibora kiriting (kamida 2 so'z)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        permCard.addView(panicInput)
        permCard.addView(Button(this).apply {
            text = "Panika so'zini saqlash"
            setOnClickListener {
                val phrase = panicInput.text.toString().trim()
                if (phrase.isEmpty()) {
                    return@setOnClickListener
                }
                val accepted = com.jarvis.assistant.core.PanicWordPreferences.setPhrase(this@MainActivity, phrase)
                if (accepted) {
                    panicInput.setText("")
                    Toast.makeText(this@MainActivity, "Saqlandi", Toast.LENGTH_SHORT).show()
                    renderUi()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Juda qisqa/oddiy ibora — kamida 2 so'z va 8 belgi kiriting",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        })
        if (panicEnabled) {
            permCard.addView(Button(this).apply {
                text = "Panika so'zini o'chirish"
                setOnClickListener {
                    com.jarvis.assistant.core.PanicWordPreferences.disable(this@MainActivity)
                    renderUi()
                }
            })
        }

        // --- Til ---
        // Tillar soni ko'payib ketgani uchun (15 ta) har birini alohida tugma
        // qilib ko'rsatish o'rniga, "Tilni tanlang" bitta tugma — bosilganda
        // ro'yxat dialogi ochiladi, joriy til belgisi bilan.
        val langCard = card(layout, getString(R.string.choose_language))
        val currentLangCode = LocaleManager.getSelectedLanguage(this)
        val currentLang = LocaleManager.SUPPORTED.find { it.code == currentLangCode }
        langCard.addView(TextView(this).apply {
            text = currentLang?.displayName ?: currentLangCode
            textSize = 14f
        })
        langCard.addView(Button(this).apply {
            text = getString(R.string.choose_language)
            setOnClickListener {
                val names = LocaleManager.SUPPORTED.map { it.displayName }.toTypedArray()
                val checkedIndex = LocaleManager.SUPPORTED.indexOfFirst { it.code == currentLangCode }
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle(getString(R.string.choose_language))
                    .setSingleChoiceItems(names, checkedIndex) { dialog, which ->
                        LocaleManager.setSelectedLanguage(
                            this@MainActivity,
                            LocaleManager.SUPPORTED[which].code
                        )
                        dialog.dismiss()
                        recreate() // yangi tilni darhol qo'llash uchun ekranni qayta chizadi
                    }
                    .setNegativeButton(getString(R.string.action_deny), null)
                    .show()
            }
        })
        // Tizim TTS ovozi tanlangan til uchun o'rnatilganmi — ayniqsa lotin
        // bo'lmagan yozuvlarda (xitoycha, yaponcha va h.k.) buni oldindan
        // bilish foydali, chunki aks holda Oraql boshqa til ovozida gapiradi.
        ttsVoiceStatus?.let { status ->
            langCard.addView(TextView(this).apply {
                text = "\n$status"
                textSize = 12f
            })
        }
        langCard.addView(Button(this).apply {
            text = "Ovoz sifatini tekshirish"
            setOnClickListener {
                ttsDataChecker.launch(
                    Intent(android.speech.tts.TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
                )
            }
        })
        langCard.addView(Button(this).apply {
            text = "Yangi til ovozlarini o'rnatish"
            setOnClickListener {
                try {
                    startActivity(Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                } catch (e: android.content.ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, "Tizim TTS sozlamalari topilmadi.", Toast.LENGTH_SHORT).show()
                }
            }
        })

        // --- AI kalitlari ---
        // Xavfsizlik: avval saqlangan kalitning o'zi ekranga HECH QACHON
        // ochiq matn holida qayta chiqarilmaydi (ekranni ko'rgan yoki
        // skrinshot olgan har kim uni o'qib ololmasligi uchun) — faqat
        // "saqlangan/saqlanmagan" holati ko'rsatiladi. Maydon parol kabi
        // (•••) yashirin kiritiladi, "Ko'rsatish" tugmasi bilan vaqtincha
        // ochish mumkin.
        val keysCard = card(layout, "AI kalitlari")
        // Qatorlar soni ko'paygani (Claude, GPT, Gemini, kelajakda yana
        // boshqalar) sabab ekran cho'zilib ketmasligi uchun, bu bo'lim
        // standart holatda YIG'ILGAN: faqat "API kalitni ulang" tugmasi
        // ko'rinadi, bosilganda kalit qatorlari ochiladi/yopiladi.
        val keyRowsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = android.view.View.GONE
        }
        var keysExpanded = false
        val toggleKeysButton = Button(this).apply {
            text = "API kalitni ulang"
            setOnClickListener {
                animateTap(this)
                keysExpanded = !keysExpanded
                keyRowsContainer.visibility = if (keysExpanded) android.view.View.VISIBLE else android.view.View.GONE
                text = if (keysExpanded) "Yopish" else "API kalitni ulang"
            }
        }
        keysCard.addView(toggleKeysButton)
        keysCard.addView(keyRowsContainer)

        renderApiKeySection(
            layout = keyRowsContainer,
            title = "Claude API kaliti:",
            hint = "Yangi kalit: sk-ant-...",
            hasExisting = { ApiKeyStore.hasClaudeApiKey(this) },
            save = { ApiKeyStore.setClaudeApiKey(this, it) }
        )
        // GPT (OpenAI) va Gemini (Google) kalitlari — Claude ishlamay qolsa
        // (kalit yo'q yoki server xato bersa), AiBridge navbat bilan shu
        // provayderlarga o'tadi (GptProvider.kt / GeminiProvider.kt).
        // Uchalasi ham ixtiyoriy — faqat birortasi kerak.
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nGPT (OpenAI) API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: sk-...",
            hasExisting = { ApiKeyStore.hasOpenAiApiKey(this) },
            save = { ApiKeyStore.setOpenAiApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nGemini (Google) API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: AIza...",
            hasExisting = { ApiKeyStore.hasGeminiApiKey(this) },
            save = { ApiKeyStore.setGeminiApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nGrok (xAI) API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: xai-...",
            hasExisting = { ApiKeyStore.hasGrokApiKey(this) },
            save = { ApiKeyStore.setGrokApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nDeepSeek API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: sk-...",
            hasExisting = { ApiKeyStore.hasDeepSeekApiKey(this) },
            save = { ApiKeyStore.setDeepSeekApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nMistral AI API kaliti — zaxira (fallback):",
            hint = "Yangi kalit...",
            hasExisting = { ApiKeyStore.hasMistralApiKey(this) },
            save = { ApiKeyStore.setMistralApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nQwen (Alibaba) API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: sk-...",
            hasExisting = { ApiKeyStore.hasQwenApiKey(this) },
            save = { ApiKeyStore.setQwenApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nGroq (Llama) API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: gsk_...",
            hasExisting = { ApiKeyStore.hasGroqApiKey(this) },
            save = { ApiKeyStore.setGroqApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nPerplexity API kaliti — zaxira (fallback):",
            hint = "Yangi kalit: pplx-...",
            hasExisting = { ApiKeyStore.hasPerplexityApiKey(this) },
            save = { ApiKeyStore.setPerplexityApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nCohere API kaliti — zaxira (fallback):",
            hint = "Yangi kalit...",
            hasExisting = { ApiKeyStore.hasCohereApiKey(this) },
            save = { ApiKeyStore.setCohereApiKey(this, it) }
        )
        renderApiKeySection(
            layout = keyRowsContainer,
            title = "\nYandex GPT API kaliti — zaxira (fallback, \"KALIT:FOLDER_ID\" shaklida):",
            hint = "Yangi kalit: AQVN...:b1g...",
            hasExisting = { ApiKeyStore.hasYandexGptApiKey(this) },
            save = { ApiKeyStore.setYandexGptApiKey(this, it) }
        )

        // --- Ovoz profili ---
        // Yuqori xavfli amallarni faqat qurilma egasining ovozi bilan
        // tasdiqlash uchun (xavfsizlik qatlami — JarvisOrchestrator +
        // SpeakerVerifier). Mikrofon ruxsati yo'q bo'lsa, yuqoridagi "Holat
        // va ruxsatlar" kartasidan avval shuni berish kerak.
        val voiceCard = card(layout, getString(R.string.voice_enroll_title))
        voiceCard.addView(TextView(this).apply {
            text = if (SpeakerVerifier.isEnrolled(this@MainActivity)) {
                getString(R.string.voice_enrolled_status)
            } else {
                getString(R.string.voice_not_enrolled_status)
            }
            textSize = 13f
        })
        voiceCard.addView(TextView(this).apply {
            text = getString(R.string.voice_enroll_instruction)
            textSize = 12f
        })

        // Haqiqiy neyron model: standart holatda soddalashtirilgan (spektral)
        // usul ishlatiladi; foydalanuvchi o'z .tflite faylini import qilsa,
        // SpeakerVerifier avtomatik shunga o'tadi (qarang: SpeakerVerifier.kt).
        voiceCard.addView(TextView(this).apply {
            text = "\n${getString(R.string.speaker_model_title)}"
            textSize = 13f
        })
        voiceCard.addView(TextView(this).apply {
            text = if (SpeakerModelManager.isInstalled(this@MainActivity)) {
                getString(R.string.speaker_model_installed_status)
            } else {
                getString(R.string.speaker_model_not_installed_status)
            }
            textSize = 12f
        })
        voiceCard.addView(TextView(this).apply {
            text = getString(R.string.speaker_model_explanation)
            textSize = 11f
        })
        voiceCard.addView(Button(this).apply {
            text = getString(R.string.speaker_model_import)
            setOnClickListener {
                // Android'da ".tflite" uchun rasmiy MIME turi yo'q, shuning
                // uchun barcha fayllarni ko'rsatamiz (foydalanuvchi o'zi
                // to'g'ri faylni tanlaydi).
                speakerModelPicker.launch(arrayOf("*/*"))
            }
        })
        if (SpeakerModelManager.isInstalled(this)) {
            voiceCard.addView(Button(this).apply {
                text = getString(R.string.speaker_model_delete)
                setOnClickListener {
                    SpeakerModelManager.deleteModel(this@MainActivity)
                    Toast.makeText(this@MainActivity, getString(R.string.speaker_model_reenroll_notice), Toast.LENGTH_LONG).show()
                    renderUi()
                }
            })
        }

        voiceCard.addView(Button(this).apply {
            text = getString(R.string.voice_enroll_start)
            setOnClickListener {
                if (missingPermissions.contains(Manifest.permission.RECORD_AUDIO)) {
                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    return@setOnClickListener
                }
                val progressText = getString(R.string.voice_enroll_in_progress, 3)
                Toast.makeText(this@MainActivity, progressText, Toast.LENGTH_SHORT).show()
                lifecycleScope.launch {
                    val success = SpeakerVerifier.enroll(this@MainActivity)
                    val messageRes = if (success) R.string.voice_enroll_success else R.string.voice_enroll_failed
                    Toast.makeText(this@MainActivity, getString(messageRes), Toast.LENGTH_LONG).show()
                    if (success) renderUi() // status matnini yangilash uchun ekranni qayta chizamiz
                }
            }
        })

        if (SpeakerVerifier.isEnrolled(this)) {
            voiceCard.addView(Button(this).apply {
                text = getString(R.string.voice_enroll_reset)
                setOnClickListener {
                    SpeakerVerifier.reset(this@MainActivity)
                    renderUi()
                }
            })
        }

        // --- Fon rejimi (+ Wake-word) ---
        // Foreground Service: Oraqlni ekran o'chirilgan/ilova fonga o'tgan
        // holatda ham tirik ushlab turadi. "Gapirish" tugmasi xizmatga
        // ACTION_PUSH_TO_TALK intentini yuboradi — xizmat o'zi allaqachon
        // ishlab tursa, bu shunchaki onStartCommand'ni qayta chaqiradi.
        val serviceCard = card(
            layout,
            if (JarvisForegroundService.isRunning) {
                getString(R.string.service_running_status)
            } else {
                getString(R.string.service_not_running_status)
            }
        )

        if (JarvisForegroundService.isRunning) {
            serviceCard.addView(Button(this).apply {
                text = getString(R.string.service_push_to_talk)
                setOnClickListener {
                    if (missingPermissions.contains(Manifest.permission.RECORD_AUDIO)) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, JarvisForegroundService::class.java)
                        .setAction(JarvisForegroundService.ACTION_PUSH_TO_TALK)
                    ContextCompat.startForegroundService(this@MainActivity, intent)
                }
            })
            serviceCard.addView(Button(this).apply {
                text = getString(R.string.service_stop)
                setOnClickListener {
                    val intent = Intent(this@MainActivity, JarvisForegroundService::class.java)
                        .setAction(JarvisForegroundService.ACTION_STOP)
                    ContextCompat.startForegroundService(this@MainActivity, intent)
                    renderUi()
                }
            })
        } else {
            serviceCard.addView(Button(this).apply {
                text = getString(R.string.service_start)
                setOnClickListener {
                    if (missingPermissions.contains(Manifest.permission.RECORD_AUDIO)) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, JarvisForegroundService::class.java)
                    ContextCompat.startForegroundService(this@MainActivity, intent)
                    renderUi()
                }
            })
        }

        // Wake-word: faqat xizmat ishlab turganda mazmunli (orchestrator shu
        // yerda yashaydi). Yoqishdan oldin HAR DOIM aniq ogohlantirish
        // ko'rsatiladi — batareya va maxfiylikka ta'siri haqida.
        if (JarvisForegroundService.isRunning) {
            val wakeWordEnabled = com.jarvis.assistant.core.WakeWordPreferences.isEnabled(this)

            serviceCard.addView(TextView(this).apply {
                text = "\n${getString(R.string.wake_word_title)}"
                textSize = 14f
            })
            serviceCard.addView(TextView(this).apply {
                text = if (wakeWordEnabled) {
                    getString(R.string.wake_word_enabled_status)
                } else {
                    getString(R.string.wake_word_disabled_status)
                }
                textSize = 13f
            })

            if (wakeWordEnabled) {
                serviceCard.addView(Button(this).apply {
                    text = getString(R.string.wake_word_disable)
                    setOnClickListener {
                        val intent = Intent(this@MainActivity, JarvisForegroundService::class.java)
                            .setAction(JarvisForegroundService.ACTION_DISABLE_WAKE_WORD)
                        ContextCompat.startForegroundService(this@MainActivity, intent)
                        renderUi()
                    }
                })
            } else {
                serviceCard.addView(Button(this).apply {
                    text = getString(R.string.wake_word_enable)
                    setOnClickListener {
                        if (missingPermissions.contains(Manifest.permission.RECORD_AUDIO)) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            return@setOnClickListener
                        }
                        android.app.AlertDialog.Builder(this@MainActivity)
                            .setTitle(getString(R.string.wake_word_title))
                            .setMessage(getString(R.string.wake_word_warning))
                            .setPositiveButton(getString(R.string.wake_word_enable)) { _, _ ->
                                val intent = Intent(this@MainActivity, JarvisForegroundService::class.java)
                                    .setAction(JarvisForegroundService.ACTION_ENABLE_WAKE_WORD)
                                ContextCompat.startForegroundService(this@MainActivity, intent)
                                renderUi()
                            }
                            .setNegativeButton(getString(R.string.action_deny), null)
                            .show()
                    }
                })
            }
        }

        // --- Offline nutq tanish ---
        // Standart holatda ONLINE (Google xizmati). Foydalanuvchi o'zi
        // modelni yuklab olib, OFFLINE'ga o'tishi mumkin — faqat
        // ingliz/rus tillari uchun (Vosk'da o'zbekcha model yo'q,
        // OfflineModelManager'dagi izohga qarang).
        run {
            val langCode = LocaleManager.getSelectedLanguage(this)
            val backend = SpeechBackendPreferences.get(this)
            val offlineCard = card(layout, getString(R.string.offline_stt_title))

            if (!OfflineModelManager.isSupported(langCode)) {
                offlineCard.addView(TextView(this).apply {
                    text = getString(R.string.offline_stt_not_supported, langCode)
                    textSize = 13f
                })
            } else {
                val downloaded = OfflineModelManager.isDownloaded(this, langCode)
                offlineCard.addView(TextView(this).apply {
                    text = when {
                        !downloaded -> getString(R.string.offline_stt_not_downloaded)
                        backend == SpeechBackend.OFFLINE -> getString(R.string.offline_stt_downloaded_on)
                        else -> getString(R.string.offline_stt_downloaded_off)
                    }
                    textSize = 13f
                })

                if (!downloaded) {
                    offlineCard.addView(Button(this).apply {
                        text = getString(R.string.offline_stt_download_button)
                        setOnClickListener {
                            lifecycleScope.launch {
                                val success = OfflineModelManager.download(this@MainActivity, langCode) { percent ->
                                    // Progress UI murakkablashtirmaslik uchun oddiy Toast bilan
                                    // vaqti-vaqti bilan ko'rsatiladi (har 20%).
                                    if (percent % 20 == 0) {
                                        runOnUiThread {
                                            Toast.makeText(
                                                this@MainActivity,
                                                getString(R.string.offline_stt_downloading, percent),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                val messageRes = if (success) {
                                    R.string.offline_stt_download_success
                                } else {
                                    R.string.offline_stt_download_failed
                                }
                                Toast.makeText(this@MainActivity, getString(messageRes), Toast.LENGTH_LONG).show()
                                renderUi()
                            }
                        }
                    })
                } else {
                    offlineCard.addView(Button(this).apply {
                        text = if (backend == SpeechBackend.OFFLINE) {
                            getString(R.string.offline_stt_disable)
                        } else {
                            getString(R.string.offline_stt_enable)
                        }
                        setOnClickListener {
                            val newBackend = if (backend == SpeechBackend.OFFLINE) {
                                SpeechBackend.ONLINE
                            } else {
                                SpeechBackend.OFFLINE
                            }
                            SpeechBackendPreferences.set(this@MainActivity, newBackend)
                            renderUi()
                        }
                    })
                    offlineCard.addView(Button(this).apply {
                        text = getString(R.string.offline_stt_delete_model)
                        setOnClickListener {
                            OfflineModelManager.deleteModel(this@MainActivity, langCode)
                            if (backend == SpeechBackend.OFFLINE) {
                                SpeechBackendPreferences.set(this@MainActivity, SpeechBackend.ONLINE)
                            }
                            renderUi()
                        }
                    })
                }
            }
        }

        setContentView(ScrollView(this).apply { addView(layout) })
    }

    companion object {
        // Ommaviy, jonli maxfiylik siyosati sahifasi (GitHub Pages orqali
        // joylashtirilgan — docs/play-store/PRIVACY_POLICY.md'ning HTML
        // nusxasi). Play Console'ning "Privacy policy" maydoniga ham shu
        // manzil qo'yilgan.
        private const val PRIVACY_POLICY_URL = "https://ilxomjon-bit.github.io/Oraql/"
    }
}
