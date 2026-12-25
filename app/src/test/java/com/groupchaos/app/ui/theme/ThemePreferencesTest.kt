package com.groupchaos.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferencesTest {

    @Test
    fun parsesStorageKeysAndFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("unknown"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("dark"))
    }

    @Test
    fun resolvesDarkThemeAcrossModes() {
        assertFalse(ThemePreferences.resolveDarkTheme(ThemeMode.SYSTEM, systemIsDark = false))
        assertTrue(ThemePreferences.resolveDarkTheme(ThemeMode.SYSTEM, systemIsDark = true))

        assertFalse(ThemePreferences.resolveDarkTheme(ThemeMode.LIGHT, systemIsDark = false))
        assertFalse(ThemePreferences.resolveDarkTheme(ThemeMode.LIGHT, systemIsDark = true))

        assertTrue(ThemePreferences.resolveDarkTheme(ThemeMode.DARK, systemIsDark = false))
        assertTrue(ThemePreferences.resolveDarkTheme(ThemeMode.DARK, systemIsDark = true))
    }
}
