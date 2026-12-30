package com.jarvis.assistant.plans

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Birlashtirilgan "nima bor" ko'rinishi: foydalanuvchining o'z rejalari
 * (ovoz orqali yozilgan, PlanEntity) + qurilma taqvimidagi voqealar
 * (faqat o'qiladi, CalendarReader). Ikkisi vaqt bo'yicha qo'shilib,
 * daqiqalik/soatlik/kunlik/haftalik/oylik/yillik xulosa beriladi.
 */
object PlanManager {

    private fun dao(context: Context) = PlanDatabase.getInstance(context).planDao()

    suspend fun create(
        context: Context,
        title: String,
        triggerMillis: Long,
        recurrence: PlanRecurrence = PlanRecurrence.NONE,
        reminderMinutesBefore: Int = 10
    ): PlanEntity {
        val entity = PlanEntity(
            title = title,
            triggerMillis = triggerMillis,
            recurrence = recurrence,
            reminderMinutesBefore = reminderMinutesBefore
        )
        val id = dao(context).insert(entity)
        val saved = entity.copy(id = id)
        PlanScheduler.schedule(context, saved)
        return saved
    }

    suspend fun delete(context: Context, planId: Long) {
        PlanScheduler.cancel(context, planId)
        dao(context).delete(planId)
    }

    suspend fun markCompleted(context: Context, plan: PlanEntity) {
        dao(context).update(plan.copy(completed = true))
        PlanScheduler.cancel(context, plan.id)
    }

    suspend fun clearAll(context: Context) {
        dao(context).getAll().forEach { PlanScheduler.cancel(context, it.id) }
        dao(context).clearAll()
    }

    suspend fun getAll(context: Context): List<PlanEntity> = dao(context).getAll()

    fun observeAll(context: Context) = dao(context).observeAll()

    /**
     * [period] uchun vaqt oynasini aniqlab, shu oraliqdagi barcha
     * rejalar (o'ziniki + taqvim)ni odam o'qiydigan matn qilib qaytaradi.
     * Hech narsa bo'lmasa ham buni ochiq aytadi (jim qolmaydi).
     */
    suspend fun summarize(context: Context, period: PlanPeriod, languageCode: String): String {
        val now = System.currentTimeMillis()
        val (from, to, periodLabel) = windowFor(period, now, languageCode)

        val ownPlans = dao(context).getInRange(from, to)
        val calendarEvents = CalendarReader.getEvents(context, from, to)

        if (ownPlans.isEmpty() && calendarEvents.isEmpty()) {
            return noPlansMessage(periodLabel, languageCode)
        }

        val fmt = SimpleDateFormat("dd-MMM, HH:mm", Locale.getDefault())
        val lines = mutableListOf<String>()
        ownPlans.forEach { lines.add("${fmt.format(it.triggerMillis)} — ${it.title}") }
        calendarEvents.forEach { lines.add("${fmt.format(it.startMillis)} — ${it.title} (taqvim)") }
        lines.sortBy { it } // vaqt bo'yicha matn tartibida ham taxminan to'g'ri chiqadi, chunki format dd-MMM boshlanadi

        val header = planCountMessage(periodLabel, ownPlans.size + calendarEvents.size, languageCode)
        return header + "\n" + lines.joinToString("\n")
    }

    /** Oddiy "band/bo'sh" tahlili: oynadagi umumiy band daqiqalar va eng zich kun. */
    suspend fun analyzeLoad(context: Context, period: PlanPeriod, languageCode: String): String {
        val now = System.currentTimeMillis()
        val (from, to, periodLabel) = windowFor(period, now, languageCode)
        val events = CalendarReader.getEvents(context, from, to)
        val plans = dao(context).getInRange(from, to)

        if (events.isEmpty() && plans.isEmpty()) {
            return noPlansMessage(periodLabel, languageCode)
        }

        val busyMillis = events.sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0) }
        val busyHours = busyMillis / 3_600_000.0
        val totalCount = events.size + plans.size

        return when (languageCode) {
            "en" -> "In the $periodLabel you have $totalCount item(s), about ${"%.1f".format(busyHours)} busy hours from calendar events."
            "ru" -> "На $periodLabel у вас $totalCount пункт(ов), примерно ${"%.1f".format(busyHours)} занятых часов по событиям календаря."
            else -> "$periodLabel uchun $totalCount ta band bor, taqvim voqealaridan taxminan ${"%.1f".format(busyHours)} soat band."
        }
    }

    private data class Window(val fromMillis: Long, val toMillis: Long, val label: String)

    private fun windowFor(period: PlanPeriod, now: Long, languageCode: String): Window {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val from = now
        val to: Long = when (period) {
            PlanPeriod.MINUTE -> { cal.add(Calendar.MINUTE, 1); cal.timeInMillis }
            PlanPeriod.HOUR -> { cal.add(Calendar.HOUR_OF_DAY, 1); cal.timeInMillis }
            PlanPeriod.DAY -> { cal.add(Calendar.DAY_OF_YEAR, 1); cal.timeInMillis }
            PlanPeriod.WEEK -> { cal.add(Calendar.WEEK_OF_YEAR, 1); cal.timeInMillis }
            PlanPeriod.MONTH -> { cal.add(Calendar.MONTH, 1); cal.timeInMillis }
            PlanPeriod.YEAR -> { cal.add(Calendar.YEAR, 1); cal.timeInMillis }
        }
        val label = periodLabel(period, languageCode)
        return Window(from, to, label)
    }

    private fun periodLabel(period: PlanPeriod, languageCode: String): String {
        val uz = mapOf(
            PlanPeriod.MINUTE to "keyingi daqiqa",
            PlanPeriod.HOUR to "keyingi soat",
            PlanPeriod.DAY to "bugun",
            PlanPeriod.WEEK to "bu hafta",
            PlanPeriod.MONTH to "bu oy",
            PlanPeriod.YEAR to "bu yil"
        )
        val en = mapOf(
            PlanPeriod.MINUTE to "next minute",
            PlanPeriod.HOUR to "next hour",
            PlanPeriod.DAY to "today",
            PlanPeriod.WEEK to "this week",
            PlanPeriod.MONTH to "this month",
            PlanPeriod.YEAR to "this year"
        )
        val ru = mapOf(
            PlanPeriod.MINUTE to "ближайшую минуту",
            PlanPeriod.HOUR to "ближайший час",
            PlanPeriod.DAY to "сегодня",
            PlanPeriod.WEEK to "эту неделю",
            PlanPeriod.MONTH to "этот месяц",
            PlanPeriod.YEAR to "этот год"
        )
        return when (languageCode) {
            "en" -> en[period]!!
            "ru" -> ru[period]!!
            else -> uz[period]!!
        }
    }

    private fun noPlansMessage(periodLabel: String, languageCode: String): String = when (languageCode) {
        "en" -> "You have no plans for $periodLabel."
        "ru" -> "На $periodLabel у вас нет никаких планов."
        else -> "$periodLabel uchun hech qanday rejangiz yo'q."
    }

    private fun planCountMessage(periodLabel: String, count: Int, languageCode: String): String = when (languageCode) {
        "en" -> "You have $count item(s) for $periodLabel:"
        "ru" -> "На $periodLabel у вас $count пункт(ов):"
        else -> "$periodLabel uchun $count ta rejangiz bor:"
    }
}
