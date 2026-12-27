package com.groupchaos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.groupchaos.app.BuildConfig
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.MainActivity
import com.groupchaos.app.R
import com.groupchaos.app.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Event-driven AppWidgetProvider for Group Chaos.
 * Performs zero polling and exits immediately when no widget instances are pinned.
 */
class GroupChaosWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(ASYNC_TIMEOUT_MS) {
                    renderWidgets(appContext, appWidgetManager, appWidgetIds)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_HIDE_DETAILS -> {
                val appContext = context.applicationContext
                val newHide = !WidgetPreferences.isHideDetails(appContext)
                WidgetPreferences.setHideDetails(appContext, newHide)
                refreshIfPinnedAsync(appContext)
            }

            ACTION_REFRESH_WIDGET, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                refreshIfPinnedAsync(context.applicationContext)
            }

            else -> super.onReceive(context, intent)
        }
    }

    private fun refreshIfPinnedAsync(appContext: Context) {
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = getPinnedIds(appContext, manager)
        if (ids.isEmpty()) return

        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(ASYNC_TIMEOUT_MS) {
                    renderWidgets(appContext, manager, ids)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_HIDE_DETAILS = "com.groupchaos.app.widget.ACTION_TOGGLE_HIDE_DETAILS"
        const val ACTION_REFRESH_WIDGET = "com.groupchaos.app.widget.ACTION_REFRESH_WIDGET"
        const val EXTRA_TARGET_CARD_ID = "extra_target_card_id"

        private const val TAG = "GroupChaosWidget"
        private const val ASYNC_TIMEOUT_MS = 8_000L
        private const val REQUEST_CODE_OPEN_APP = 1000
        private const val REQUEST_CODE_TOGGLE_HIDE = 1001
        private const val REQUEST_CODE_REFRESH = 1002
        private const val REQUEST_CODE_ROW_BASE = 2000

        private const val COLOR_BADGE_NORMAL = 0xFF1D4ED8.toInt()
        private const val COLOR_BADGE_URGENT = 0xFFB91C1C.toInt()

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val ROW_CONTAINER_IDS = intArrayOf(
            R.id.widget_row_0,
            R.id.widget_row_1,
            R.id.widget_row_2,
            R.id.widget_row_3
        )
        private val ROW_TITLE_IDS = intArrayOf(
            R.id.widget_row_0_title,
            R.id.widget_row_1_title,
            R.id.widget_row_2_title,
            R.id.widget_row_3_title
        )
        private val ROW_BADGE_IDS = intArrayOf(
            R.id.widget_row_0_badge,
            R.id.widget_row_1_badge,
            R.id.widget_row_2_badge,
            R.id.widget_row_3_badge
        )
        private val ROW_META_IDS = intArrayOf(
            R.id.widget_row_0_meta,
            R.id.widget_row_1_meta,
            R.id.widget_row_2_meta,
            R.id.widget_row_3_meta
        )

        /**
         * Event-driven widget refresh entrypoint.
         * Checks AppWidgetManager.getAppWidgetIds first and returns immediately with zero DB work
         * when no widgets are pinned.
         */
        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = getPinnedIds(appContext, manager)
            if (ids.isEmpty()) return

            widgetScope.launch {
                withTimeoutOrNull(ASYNC_TIMEOUT_MS) {
                    renderWidgets(appContext, manager, ids)
                }
            }
        }

        private fun getPinnedIds(context: Context, manager: AppWidgetManager): IntArray {
            val component = ComponentName(context, GroupChaosWidgetProvider::class.java)
            return manager.getAppWidgetIds(component) ?: IntArray(0)
        }

        private suspend fun renderWidgets(
            appContext: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            try {
                val database = (appContext as? GroupChaosApp)?.database
                    ?: AppDatabase.getInstance(appContext)
                val cards = database.scheduleCardDao().observeAllWithHistory().first()
                val nowMillis = System.currentTimeMillis()
                WidgetPreferences.setLastUpdatedMillis(appContext, nowMillis)
                val hideDetails = WidgetPreferences.isHideDetails(appContext)
                val snapshot = WidgetSnapshotBuilder.build(
                    cards = cards,
                    hideDetails = hideDetails,
                    lastUpdatedMillis = nowMillis
                )

                val views = buildRemoteViews(appContext, snapshot)
                for (widgetId in appWidgetIds) {
                    manager.updateAppWidget(widgetId, views)
                }
            } catch (t: Throwable) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Widget update failed: ${t.javaClass.simpleName}")
                }
            }
        }

        internal fun buildRemoteViews(
            context: Context,
            snapshot: WidgetSnapshot
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_group_chaos)
            views.setTextViewText(R.id.widget_last_updated, snapshot.lastUpdatedText)
            views.setTextViewText(
                R.id.widget_toggle_hide_btn,
                if (snapshot.hideDetails) "Show" else "Hide"
            )
            views.setContentDescription(
                R.id.widget_toggle_hide_btn,
                if (snapshot.hideDetails) "Show details" else "Hide details"
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_header, openAppPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_empty_text, openAppPendingIntent)

            val toggleIntent = Intent(context, GroupChaosWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_HIDE_DETAILS
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_TOGGLE_HIDE,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_toggle_hide_btn, togglePendingIntent)

            val refreshIntent = Intent(context, GroupChaosWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_REFRESH,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPendingIntent)

            if (snapshot.rows.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_empty_text, snapshot.emptySummary)
                for (rowId in ROW_CONTAINER_IDS) {
                    views.setViewVisibility(rowId, View.GONE)
                }
            } else {
                views.setViewVisibility(R.id.widget_empty_text, View.GONE)
                for (index in ROW_CONTAINER_IDS.indices) {
                    val containerId = ROW_CONTAINER_IDS[index]
                    if (index < snapshot.rows.size) {
                        val row = snapshot.rows[index]
                        views.setViewVisibility(containerId, View.VISIBLE)
                        views.setTextViewText(ROW_TITLE_IDS[index], row.titleText)
                        views.setTextViewText(ROW_BADGE_IDS[index], row.badgeText)
                        views.setTextColor(
                            ROW_BADGE_IDS[index],
                            if (row.isUrgent) COLOR_BADGE_URGENT else COLOR_BADGE_NORMAL
                        )
                        views.setTextViewText(ROW_META_IDS[index], row.metaText)

                        val rowIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_TARGET_TAB, row.targetTab)
                            putExtra(EXTRA_TARGET_CARD_ID, row.cardId)
                        }
                        val rowPendingIntent = PendingIntent.getActivity(
                            context,
                            REQUEST_CODE_ROW_BASE + index,
                            rowIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(containerId, rowPendingIntent)
                    } else {
                        views.setViewVisibility(containerId, View.GONE)
                    }
                }
            }

            return views
        }
    }
}
