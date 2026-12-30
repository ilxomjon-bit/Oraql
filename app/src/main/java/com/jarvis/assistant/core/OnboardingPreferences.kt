package com.jarvis.assistant.core

import android.content.Context

/** Foydalanuvchi bosqichma-bosqich sozlashni (OnboardingActivity) bir marta o'tganini saqlaydi. */
object OnboardingPreferences {
    private const val PREFS = "jarvis_onboarding_prefs"
    private const val KEY_COMPLETED = "completed"

    fun isCompleted(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_COMPLETED, false)

    fun setCompleted(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_COMPLETED, true).apply()
    }
}
