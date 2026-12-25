package com.groupchaos.app.privacy

import android.content.Context

/**
 * Stores non-sensitive local onboarding state without touching Room schemas or cloud backup.
 */
object OnboardingPreferences {
    private const val PREFS_NAME = "group_chaos_onboarding_prefs"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasCompletedOnboarding(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    fun markOnboardingCompleted(context: Context) {
        prefs(context)
            .edit()
            .putBoolean(KEY_ONBOARDING_COMPLETED, true)
            .apply()
    }

    fun resetOnboarding(context: Context) {
        prefs(context)
            .edit()
            .putBoolean(KEY_ONBOARDING_COMPLETED, false)
            .apply()
    }
}
