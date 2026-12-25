package com.groupchaos.app.notifications

import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.parser.ParsedChatMessage

/**
 * Bounded, thread-safe deduplication guard preventing redundant DB and coroutine
 * wakeups during Android notification redelivery storms (e.g., onListenerConnected
 * re-delivering active notifications or repeated onNotificationPosted snapshots).
 *
 * Keys are built from sbn.key + notification.when + batch size + latest message
 * timestamp and SHA-256 digest, so genuine new messages always pass while holding
 * zero raw message text in memory.
 */
class NotificationBurstGuard(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES
) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val seen = object : LinkedHashMap<String, Boolean>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
            return size > maxEntries
        }
    }

    /**
     * Returns true if this notification snapshot has not been seen recently and should
     * be processed, or false if it is an identical re-delivery that can be skipped.
     */
    fun shouldProcess(
        sbnKey: String,
        notificationWhen: Long,
        parsedMessages: List<ParsedChatMessage>
    ): Boolean {
        if (parsedMessages.isEmpty()) return false
        val signature = buildSignature(sbnKey, notificationWhen, parsedMessages)
        synchronized(seen) {
            if (seen[signature] != null) {
                return false
            }
            seen[signature] = true
            return true
        }
    }

    internal fun size(): Int = synchronized(seen) { seen.size }

    internal fun clear() {
        synchronized(seen) { seen.clear() }
    }

    internal fun buildSignature(
        sbnKey: String,
        notificationWhen: Long,
        parsedMessages: List<ParsedChatMessage>
    ): String {
        val latest = parsedMessages.maxByOrNull { it.messageTime } ?: parsedMessages.last()
        val latestDigest = MessageHasher.computeHash(
            packageName = latest.packageName,
            groupName = latest.groupName,
            sender = latest.sender,
            text = latest.text,
            messageTime = latest.messageTime
        )
        return buildString {
            append(sbnKey.length)
            append(':')
            append(sbnKey)
            append('|')
            append(notificationWhen)
            append('|')
            append(parsedMessages.size)
            append('|')
            append(latest.messageTime)
            append('|')
            append(latestDigest)
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 128
    }
}
