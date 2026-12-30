package com.jarvis.assistant

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.jarvis.assistant.locale.LocaleManager
import com.jarvis.assistant.privacy.AuditLog
import kotlinx.coroutines.launch

/**
 * Foydalanuvchi Jarvis vaqt davomida nima so'ralgani, nimaga ruxsat
 * berilgani/berilmaganini ko'rishi uchun — Room'dagi AuditLog'ni o'qib
 * ko'rsatadi. Shuningdek, foydalanuvchi butun tarixni (lokal, qurilmadagi)
 * o'chirishi mumkin — bu hech qanday tashqi serverga ta'sir qilmaydi,
 * chunki tarix hech qachon tashqariga yuborilmagan.
 */
class HistoryActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var clearButton: Button

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.history_title)
            textSize = 18f
        })

        clearButton = Button(this).apply {
            text = getString(R.string.history_clear)
            setOnClickListener { confirmClear() }
        }
        container.addView(clearButton)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        container.addView(listContainer)

        setContentView(ScrollView(this).apply { addView(container) })

        loadAndRenderEntries()
    }

    /** Foydalanuvchidan aniq tasdiq so'raydi — bu qaytarib bo'lmaydigan amal. */
    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.history_clear))
            .setMessage(getString(R.string.history_clear_confirm))
            .setPositiveButton(getString(R.string.action_approve)) { _, _ ->
                lifecycleScope.launch {
                    AuditLog.clear(this@HistoryActivity)
                    // Amallar tarixi bilan birga Oraqlning AI'ga yuboradigan
                    // suhbat xotirasini ham tozalaymiz — aks holda foydalanuvchi
                    // "tarix tozalandi" deb o'ylasa-da, Oraql avvalgi suhbatni
                    // eslab qolaveradi.
                    com.jarvis.assistant.core.ConversationMemory.clear(this@HistoryActivity)
                    loadAndRenderEntries()
                }
            }
            .setNegativeButton(getString(R.string.action_deny), null)
            .show()
    }

    private fun loadAndRenderEntries() {
        listContainer.removeAllViews()
        lifecycleScope.launch {
            val entries = AuditLog.all(this@HistoryActivity)
            clearButton.isEnabled = entries.isNotEmpty()

            if (entries.isEmpty()) {
                listContainer.addView(TextView(this@HistoryActivity).apply {
                    text = getString(R.string.history_empty)
                })
                return@launch
            }
            entries.forEach { entry ->
                listContainer.addView(TextView(this@HistoryActivity).apply {
                    val status = if (entry.approved) "✅" else "❌"
                    val leftDeviceMark = if (entry.leftDevice) " 🌐" else ""
                    text = "${entry.timestamp}  $status$leftDeviceMark [${entry.riskLevel}]\n${entry.action}\n"
                    textSize = 13f
                })
            }
        }
    }
}
