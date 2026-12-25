package com.groupchaos.app.privacy

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class OnboardingPreferencesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        OnboardingPreferences.resetOnboarding(context)
    }

    @Test
    fun onboardingStartsIncompleteByDefault() {
        val prefs = context.getSharedPreferences("group_chaos_onboarding_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        assertFalse(OnboardingPreferences.hasCompletedOnboarding(context))
    }

    @Test
    fun markOnboardingCompletedPersistsAndResetClearsIt() {
        assertFalse(OnboardingPreferences.hasCompletedOnboarding(context))

        OnboardingPreferences.markOnboardingCompleted(context)
        assertTrue(OnboardingPreferences.hasCompletedOnboarding(context))

        // Idempotent when called repeatedly
        OnboardingPreferences.markOnboardingCompleted(context)
        assertTrue(OnboardingPreferences.hasCompletedOnboarding(context))

        OnboardingPreferences.resetOnboarding(context)
        assertFalse(OnboardingPreferences.hasCompletedOnboarding(context))

        // Can be completed again after reset (e.g. after Delete all data)
        OnboardingPreferences.markOnboardingCompleted(context)
        assertTrue(OnboardingPreferences.hasCompletedOnboarding(context))
    }
}
