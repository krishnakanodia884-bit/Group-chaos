package com.groupchaos.app.privacy

import android.content.Context
import java.time.Instant

/**
 * Keeps one diagnostic report containing only an occurrence time and app version.
 * Exception messages, stack traces and thread names can contain personal information.
 */
object LocalCrashReport {
    private const val PREFERENCES = "local_crash_report"
    private const val TIME = "time"
    private const val VERSION = "version"

    fun install(context: Context, version: String) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                    .putLong(TIME, System.currentTimeMillis())
                    .putString(VERSION, version)
                    .commit()
            } catch (_: Exception) {
                // Preserve Android's normal crash handling if saving a report fails.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val timestamp = preferences.getLong(TIME, 0L)
        if (timestamp <= 0L) return null
        val version = preferences.getString(VERSION, null) ?: "unknown"
        return "Group Chaos stopped unexpectedly\nApp version: $version\nTime (UTC): ${Instant.ofEpochMilli(timestamp)}"
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
