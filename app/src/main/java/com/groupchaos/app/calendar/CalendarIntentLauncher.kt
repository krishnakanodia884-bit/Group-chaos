package com.groupchaos.app.calendar

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.CalendarContract
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.time.ZoneId

sealed interface CalendarLaunchResult {
    data object Launched : CalendarLaunchResult
    data object InvalidDateTime : CalendarLaunchResult
    data object NoCalendarApp : CalendarLaunchResult
}

/**
 * Launches the system calendar editor via [Intent.ACTION_INSERT] and [CalendarContract.Events.CONTENT_URI]
 * without requesting any calendar permissions.
 */
object CalendarIntentLauncher {

    private const val EVENTS_MIME_TYPE = "vnd.android.cursor.dir/event"

    fun buildInsertIntent(
        card: ScheduleCardEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Intent? {
        val payload = CardCalendarLogic.buildEventPayload(card, zoneId) ?: return null
        return Intent(Intent.ACTION_INSERT).apply {
            setDataAndType(CalendarContract.Events.CONTENT_URI, EVENTS_MIME_TYPE)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, payload.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, payload.endMillis)
            putExtra(CalendarContract.Events.TITLE, payload.title)
            payload.location?.let { putExtra(CalendarContract.Events.EVENT_LOCATION, it) }
            putExtra(CalendarContract.Events.DESCRIPTION, payload.description)
        }
    }

    fun openInsertEvent(
        context: Context,
        card: ScheduleCardEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CalendarLaunchResult {
        val intent = buildInsertIntent(card, zoneId)
            ?: return CalendarLaunchResult.InvalidDateTime

        if (!context.hasActivityContext()) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            CalendarLaunchResult.Launched
        } catch (_: ActivityNotFoundException) {
            CalendarLaunchResult.NoCalendarApp
        } catch (_: SecurityException) {
            CalendarLaunchResult.NoCalendarApp
        } catch (_: RuntimeException) {
            CalendarLaunchResult.NoCalendarApp
        }
    }

    private fun Context.hasActivityContext(): Boolean {
        var current: Context? = this
        var depth = 0
        while (current is ContextWrapper && depth < 16) {
            if (current is Activity) return true
            val base = current.baseContext
            if (base == null || base === current) break
            current = base
            depth++
        }
        return current is Activity
    }
}
