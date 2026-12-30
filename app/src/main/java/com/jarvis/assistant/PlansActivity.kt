package com.jarvis.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jarvis.assistant.locale.LocaleManager
import com.jarvis.assistant.plans.PlanEntity
import com.jarvis.assistant.plans.PlanManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Oraqlning rejalarini (ovoz orqali yaratilgan) ko'rish, bajarildi deb
 * belgilash yoki o'chirish uchun ekran. Taqvim voqealari bu yerda
 * ko'rsatilmaydi (ular Oraqlning "show_plans" ovozli javobida ko'rinadi) —
 * bu ekran faqat Oraqlning O'ZI saqlagan rejalarni boshqarish uchun.
 */
class PlansActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var calendarPermissionRow: LinearLayout

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { renderCalendarPermissionRow() }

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
            text = getString(R.string.plans_title)
            textSize = 18f
        })

        calendarPermissionRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(calendarPermissionRow)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(listContainer)

        setContentView(ScrollView(this).apply { addView(container) })

        renderCalendarPermissionRow()
        loadAndRenderPlans()
    }

    override fun onResume() {
        super.onResume()
        renderCalendarPermissionRow()
        loadAndRenderPlans()
    }

    private fun renderCalendarPermissionRow() {
        calendarPermissionRow.removeAllViews()
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        calendarPermissionRow.addView(TextView(this).apply {
            text = getString(R.string.plans_calendar_permission_explanation)
            textSize = 12f
        })
        calendarPermissionRow.addView(Button(this).apply {
            text = getString(R.string.plans_grant_calendar_permission)
            setOnClickListener {
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
        })
    }

    private fun loadAndRenderPlans() {
        listContainer.removeAllViews()
        lifecycleScope.launch {
            val plans = PlanManager.getAll(this@PlansActivity)
            if (plans.isEmpty()) {
                listContainer.addView(TextView(this@PlansActivity).apply {
                    text = getString(R.string.plans_empty)
                })
                return@launch
            }
            val fmt = SimpleDateFormat("dd-MMM-yyyy, HH:mm", Locale.getDefault())
            plans.forEach { plan -> listContainer.addView(buildPlanRow(plan, fmt)) }
        }
    }

    private fun buildPlanRow(plan: PlanEntity, fmt: SimpleDateFormat): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 16)

            addView(TextView(this@PlansActivity).apply {
                val doneMark = if (plan.completed) "✅ " else ""
                val recurrenceMark = if (plan.recurrence.name != "NONE") " 🔁 ${plan.recurrence.name}" else ""
                text = "$doneMark${fmt.format(plan.triggerMillis)}$recurrenceMark\n${plan.title}"
                textSize = 14f
            })

            val actionsRow = LinearLayout(this@PlansActivity).apply { orientation = LinearLayout.HORIZONTAL }
            if (!plan.completed) {
                actionsRow.addView(Button(this@PlansActivity).apply {
                    text = getString(R.string.plans_mark_done)
                    setOnClickListener {
                        lifecycleScope.launch {
                            PlanManager.markCompleted(this@PlansActivity, plan)
                            loadAndRenderPlans()
                        }
                    }
                })
            }
            actionsRow.addView(Button(this@PlansActivity).apply {
                text = getString(R.string.plans_delete)
                setOnClickListener {
                    lifecycleScope.launch {
                        PlanManager.delete(this@PlansActivity, plan.id)
                        loadAndRenderPlans()
                    }
                }
            })
            addView(actionsRow)
        }
    }
}
