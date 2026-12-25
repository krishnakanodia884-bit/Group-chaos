package com.groupchaos.app.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorageKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

/**
 * Stores non-sensitive UI appearance preference locally without touching Room schemas or cloud backup.
 */
object ThemePreferences {
    private const val PREFS_NAME = "group_chaos_ui_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    private val _modeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    @Volatile
    private var loadedFromPrefs = false

    fun observeMode(context: Context): StateFlow<ThemeMode> {
        if (!loadedFromPrefs) {
            getMode(context)
        }
        return _modeFlow.asStateFlow()
    }

    fun getMode(context: Context): ThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val resolved = ThemeMode.fromStorageKey(prefs.getString(KEY_THEME_MODE, null))
        loadedFromPrefs = true
        _modeFlow.value = resolved
        return resolved
    }

    fun setMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.storageKey)
            .apply()
        loadedFromPrefs = true
        _modeFlow.value = mode
    }

    fun resolveDarkTheme(mode: ThemeMode, systemIsDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemIsDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
