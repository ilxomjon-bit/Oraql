package com.jarvis.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.jarvis.assistant.accessibility.JarvisAccessibilityService
import com.jarvis.assistant.core.ApiKeyStore
import com.jarvis.assistant.core.OnboardingPreferences
import com.jarvis.assistant.locale.LocaleManager

/**
 * Birinchi marta ochilganda foydalanuvchini bosqichma-bosqich (1-2-3-4)
 * sozlashdan o'tkazadi: til -> Accessibility -> mikrofon -> API kalit.
 *
 * MainActivity hozirgi kabi "hammasi bitta ekranda" to'liq boshqaruv
 * paneli bo'lib qolaveradi — Onboarding faqat BIRINCHI taassurotni
 * yengillashtiradi, uni almashtirmaydi. Har bir qadam o'tkazib
 * yuborilishi (skip) mumkin, chunki hech biri majburiy emas.
 */
class OnboardingActivity : AppCompatActivity() {

    private var step = 0
    private val totalSteps = 5 // 0=til, 1=accessibility, 2=mikrofon, 3=API kalit, 4=rejalar/taqvim

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { renderStep() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderStep()
    }

    override fun onResume() {
        super.onResume()
        // Foydalanuvchi tizim Sozlamalaridan (Accessibility) qaytib
        // kelganda holatni yangilash uchun.
        renderStep()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun finishOnboarding() {
        OnboardingPreferences.setCompleted(this)
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private fun renderStep() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "${step + 1}/$totalSteps"
            textSize = 13f
        })

        when (step) {
            0 -> renderLanguageStep(root)
            1 -> renderAccessibilityStep(root)
            2 -> renderMicrophoneStep(root)
            3 -> renderApiKeyStep(root)
            4 -> renderPlansStep(root)
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun renderLanguageStep(root: LinearLayout) {
        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.onboarding_language_title)}"
            textSize = 18f
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.onboarding_language_explanation)
            textSize = 13f
        })

        LocaleManager.SUPPORTED.forEach { lang ->
            root.addView(Button(this).apply {
                text = lang.displayName
                setOnClickListener {
                    LocaleManager.setSelectedLanguage(this@OnboardingActivity, lang.code)
                    recreate() // yangi tilni darhol qo'llash uchun
                }
            })
        }

        root.addView(nextButton())
    }

    private fun renderAccessibilityStep(root: LinearLayout) {
        val enabled = JarvisAccessibilityService.isEnabledInSystemSettings(this)

        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.onboarding_accessibility_title)}"
            textSize = 18f
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.onboarding_accessibility_explanation)
            textSize = 13f
        })
        root.addView(TextView(this).apply {
            text = if (enabled) "✅" else "⚪"
            textSize = 20f
        })

        if (!enabled) {
            root.addView(Button(this).apply {
                text = getString(R.string.open_accessibility_settings)
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            })
        }

        root.addView(skipAndNextRow())
    }

    private fun renderMicrophoneStep(root: LinearLayout) {
        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.onboarding_microphone_title)}"
            textSize = 18f
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.onboarding_microphone_explanation)
            textSize = 13f
        })

        if (hasMicPermission()) {
            root.addView(TextView(this).apply {
                text = "✅"
                textSize = 20f
            })
            root.addView(nextButton())
        } else {
            root.addView(Button(this).apply {
                text = getString(R.string.onboarding_microphone_grant)
                setOnClickListener {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            })
            root.addView(skipAndNextRow())
        }
    }

    private fun renderApiKeyStep(root: LinearLayout) {
        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.onboarding_api_key_title)}"
            textSize = 18f
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.onboarding_api_key_explanation)
            textSize = 13f
        })

        val input = EditText(this).apply {
            hint = "sk-ant-..."
            setText(ApiKeyStore.getClaudeApiKey(this@OnboardingActivity) ?: "")
        }
        root.addView(input)

        root.addView(Button(this).apply {
            text = getString(R.string.onboarding_next)
            setOnClickListener {
                val key = input.text.toString().trim()
                if (key.isNotEmpty()) {
                    ApiKeyStore.setClaudeApiKey(this@OnboardingActivity, key)
                    Toast.makeText(this@OnboardingActivity, "Kalit saqlandi", Toast.LENGTH_SHORT).show()
                }
                step++
                renderStep()
            }
        })
        root.addView(Button(this).apply {
            text = getString(R.string.onboarding_skip)
            setOnClickListener { step++; renderStep() }
        })
    }

    // Yangi: "Rejalar" funksiyasi va ixtiyoriy taqvim ruxsati haqida qisqa
    // tanishtirish — oxirgi bosqich, shu yerda "Tayyor" bosiladi.
    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* natija PlansActivity'da yana ko'rsatiladi, bu yerda shunchaki davom etamiz */ }

    private fun renderPlansStep(root: LinearLayout) {
        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.plans_title)}"
            textSize = 18f
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.plans_empty)
            textSize = 13f
        })
        root.addView(TextView(this).apply {
            text = "\n${getString(R.string.plans_calendar_permission_explanation)}"
            textSize = 12f
        })
        root.addView(Button(this).apply {
            text = getString(R.string.plans_grant_calendar_permission)
            setOnClickListener {
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
        })
        root.addView(Button(this).apply {
            text = getString(R.string.onboarding_finish)
            setOnClickListener { finishOnboarding() }
        })
    }

    private fun nextButton(): Button = Button(this).apply {
        text = getString(R.string.onboarding_next)
        setOnClickListener {
            step++
            renderStep()
        }
    }

    private fun skipAndNextRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(Button(this@OnboardingActivity).apply {
            text = getString(R.string.onboarding_skip)
            setOnClickListener {
                step++
                renderStep()
            }
        })
        addView(Button(this@OnboardingActivity).apply {
            text = getString(R.string.onboarding_next)
            setOnClickListener {
                step++
                renderStep()
            }
        })
    }
}
