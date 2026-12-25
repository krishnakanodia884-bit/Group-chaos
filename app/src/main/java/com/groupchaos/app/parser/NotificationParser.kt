package com.groupchaos.app.parser

import android.app.Notification
import androidx.core.app.NotificationCompat

/**
 * Extracts MessagingStyle fields from an Android Notification and delegates
 * filtering and normalization to [MessageParserLogic].
 */
object NotificationParser {
    fun parse(
        packageName: String,
        notification: Notification,
        fallbackPostTime: Long
    ): List<ParsedChatMessage> {
        if (packageName != MessageParserLogic.WHATSAPP_PACKAGE) return emptyList()

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (isGroupSummary) return emptyList()

        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
            ?: return emptyList()

        val notificationWhen = if (notification.`when` > 0L) notification.`when` else fallbackPostTime
        val input = NotificationStyleInput(
            packageName = packageName,
            isGroupSummary = false,
            isGroupConversation = style.isGroupConversation,
            conversationTitle = style.conversationTitle?.toString(),
            userName = style.user.name?.toString(),
            notificationWhen = notificationWhen,
            messages = style.messages.map { message ->
                NotificationMessageInput(
                    senderName = message.person?.name?.toString(),
                    text = message.text?.toString(),
                    timestamp = message.timestamp
                )
            }
        )
        return MessageParserLogic.parse(input)
    }
}
