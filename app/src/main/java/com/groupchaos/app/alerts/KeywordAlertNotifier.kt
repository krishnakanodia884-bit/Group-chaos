package com.groupchaos.app.alerts

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.groupchaos.app.BuildConfig
import com.groupchaos.app.MainActivity
import com.groupchaos.app.R

/**
 * Posts high-importance local keyword alerts with strict lock-screen privacy.
 * publicVersion never includes raw message text, sender names, keywords, or group titles.
 */
object KeywordAlertNotifier {

    const val CHANNEL_ID = "keyword_alerts_v1"
    const val EXTRA_TARGET_GROUP_ID = "extra_target_group_id"
    private const val TAG = "KeywordAlertNotifier"

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Keyword alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Offline alerts when watched WhatsApp groups match your keywords."
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyAlerts(context: Context, alerts: List<PendingKeywordAlert>) {
        if (alerts.isEmpty()) return
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)

        for (alert in alerts) {
            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_TARGET_GROUP_ID, alert.groupId)
            }
            val requestCode = notificationIdFor(alert.messageId)
            val contentIntent = PendingIntent.getActivity(
                context,
                requestCode,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav_alerts)
                .setContentTitle("Group Chaos")
                .setContentText("Important update in a watched group")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .build()

            val keywordsSummary = alert.matchedKeywords.joinToString(", ")
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav_alerts)
                .setContentTitle("Keyword match in ${alert.groupName}")
                .setContentText("Matched: $keywordsSummary")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicNotification)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            try {
                manager.notify(requestCode, notification)
            } catch (_: SecurityException) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Missing POST_NOTIFICATIONS permission when posting alert")
                }
            }
        }
    }

    internal fun notificationIdFor(messageId: Long): Int {
        val positive = (messageId and 0x7FFF_FFFFL).toInt()
        return if (positive < 10_000) positive + 10_000 else positive
    }
}
