package com.groupchaos.app.notifications

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.groupchaos.app.BuildConfig
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.alerts.KeywordAlertNotifier
import com.groupchaos.app.parser.MessageParserLogic
import com.groupchaos.app.parser.NotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Listens for WhatsApp group notifications only (package: com.whatsapp).
 * Never logs message text, sender names, or group titles.
 */
class WhatsAppNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val burstGuard = NotificationBurstGuard()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val repository = (application as GroupChaosApp).repository
        val connectedAt = System.currentTimeMillis()
        serviceScope.launch {
            try {
                repository.recordListenerConnected(connectedAt)
            } catch (_: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Failed to record listener connected")
                }
            }
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Listener connected")
        }

        val current = activeNotifications ?: return
        for (sbn in current) {
            handleNotification(sbn)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        val repository = (application as GroupChaosApp).repository
        val disconnectedAt = System.currentTimeMillis()
        serviceScope.launch {
            try {
                repository.recordListenerDisconnected(disconnectedAt)
            } catch (_: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Failed to record listener disconnected")
                }
            }
        }
        val rebindResult = runCatching {
            requestRebind(ComponentName(this, WhatsAppNotificationListener::class.java))
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Listener disconnected; autoRebindRequested=${rebindResult.isSuccess}")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        handleNotification(sbn)
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        if (sbn.packageName != MessageParserLogic.WHATSAPP_PACKAGE) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val parsed = NotificationParser.parse(
            packageName = sbn.packageName,
            notification = notification,
            fallbackPostTime = sbn.postTime
        )
        if (parsed.isEmpty()) return

        val notificationWhen = if (notification.`when` > 0L) notification.`when` else sbn.postTime
        val sbnKey = sbn.key ?: "${sbn.packageName}:${sbn.id}:${sbn.tag.orEmpty()}"
        if (!burstGuard.shouldProcess(sbnKey, notificationWhen, parsed)) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Skipped duplicate notification delivery")
            }
            return
        }

        val repository = (application as GroupChaosApp).repository
        val capturedAt = System.currentTimeMillis()
        serviceScope.launch {
            runCatching {
                val result = repository.processNotificationBatch(
                    parsedMessages = parsed,
                    capturedAt = capturedAt,
                    isLiveNotification = true
                )
                if (result.pendingAlerts.isNotEmpty()) {
                    KeywordAlertNotifier.notifyAlerts(applicationContext, result.pendingAlerts)
                }
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "Processed notification batch; inserted=${result.insertedCount}, alerts=${result.pendingAlerts.size}"
                    )
                }
            }.onFailure {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Failed to store notification batch")
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "WaListener"
    }
}
