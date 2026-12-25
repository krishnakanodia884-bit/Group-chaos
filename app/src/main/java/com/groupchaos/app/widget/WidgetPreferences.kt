package com.groupchaos.app.widget

import android.content.Context

/**
 * Stores non-sensitive home screen widget display preferences and refresh metadata locally.
 */
object WidgetPreferences {
    private const val PREFS_NAME = "group_chaos_widget_prefs"
    private const val KEY_HIDE_DETAILS = "hide_details"
    private const val KEY_LAST_UPDATED_MILLIS = "last_updated_millis"

    fun isHideDetails(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HIDE_DETAILS, false)
    }

    fun setHideDetails(context: Context, hide: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIDE_DETAILS, hide)
            .apply()
    }

    fun getLastUpdatedMillis(context: Context): Long? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LAST_UPDATED_MILLIS)) return null
        return prefs.getLong(KEY_LAST_UPDATED_MILLIS, 0L)
    }

    fun setLastUpdatedMillis(context: Context, timestampMillis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_UPDATED_MILLIS, timestampMillis)
            .apply()
    }
}
