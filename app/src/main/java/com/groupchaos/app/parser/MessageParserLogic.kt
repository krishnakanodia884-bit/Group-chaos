package com.groupchaos.app.parser

data class NotificationMessageInput(
    val senderName: String?,
    val text: String?,
    val timestamp: Long
)

data class NotificationStyleInput(
    val packageName: String,
    val isGroupSummary: Boolean,
    val isGroupConversation: Boolean,
    val conversationTitle: String?,
    val userName: String?,
    val notificationWhen: Long,
    val messages: List<NotificationMessageInput>
)

data class ParsedChatMessage(
    val packageName: String,
    val groupName: String,
    val sender: String,
    val text: String,
    val messageTime: Long
)

/**
 * Pure Kotlin parser rules kept separate from Android Notification classes
 * so they can be verified directly in fast JVM unit tests.
 */
object MessageParserLogic {
    const val WHATSAPP_PACKAGE = "com.whatsapp"

    private val UNREAD_COUNT_SUFFIX = Regex("""\s+\(\d+\s+messages?\)$""", RegexOption.IGNORE_CASE)
    private val BIDI_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069]""")

    fun parse(input: NotificationStyleInput): List<ParsedChatMessage> {
        if (input.packageName != WHATSAPP_PACKAGE) return emptyList()
        if (input.isGroupSummary) return emptyList()
        if (!input.isGroupConversation) return emptyList()

        val groupName = normalizeGroupTitle(input.conversationTitle) ?: return emptyList()
        val fallbackSender = cleanText(input.userName) ?: "Unknown"

        return input.messages.mapNotNull { message ->
            val text = cleanText(message.text) ?: return@mapNotNull null
            val sender = cleanText(message.senderName) ?: fallbackSender
            val messageTime = if (message.timestamp > 0L) message.timestamp else input.notificationWhen
            if (messageTime <= 0L) return@mapNotNull null

            ParsedChatMessage(
                packageName = input.packageName,
                groupName = groupName,
                sender = sender,
                text = text,
                messageTime = messageTime
            )
        }
    }

    internal fun normalizeGroupTitle(rawTitle: String?): String? {
        val cleaned = cleanText(rawTitle) ?: return null
        val withoutCount = UNREAD_COUNT_SUFFIX.replace(cleaned, "").trim()
        return withoutCount.takeIf { it.isNotEmpty() }
    }

    internal fun cleanText(raw: String?): String? {
        if (raw == null) return null
        val stripped = BIDI_MARKS.replace(raw, "").trim()
        return stripped.takeIf { it.isNotEmpty() }
    }
}
