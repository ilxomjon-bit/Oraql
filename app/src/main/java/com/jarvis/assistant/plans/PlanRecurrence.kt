package com.jarvis.assistant.plans

/** Rejaning takrorlanish turi. */
enum class PlanRecurrence { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }

/**
 * Oraqlga qaysi vaqt oralig'ida reja/xulosa so'ralgani — foydalanuvchi
 * "daqiqalik, soatlik, kunlik, haftalik, oylik, yillik" deb so'ragan
 * granulyatsiyalarning har biriga mos keladi.
 */
enum class PlanPeriod { MINUTE, HOUR, DAY, WEEK, MONTH, YEAR }
