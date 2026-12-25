package com.groupchaos.app.alerts

data class PendingKeywordAlert(
    val messageId: Long,
    val groupId: Long,
    val groupName: String,
    val matchedKeywords: List<String>
)

/**
 * Pure Kotlin anti-spam eligibility gate for keyword alerts.
 * Fires at most once per newly inserted live notification message within the recent window
 * from an actively watched group; never fires on imports, duplicates, or stale history lines.
 */
object KeywordAlertPolicy {

    const val MAX_LIVE_ALERT_AGE_MS = 10 * 60_000L

    fun evaluate(
        messageId: Long,
        groupId: Long,
        groupName: String,
        text: String,
        messageTime: Long,
        capturedAt: Long,
        isLiveNotification: Boolean,
        isWatchedGroup: Boolean,
        wasNewlyInserted: Boolean,
        activeWatchWords: Collection<String>
    ): PendingKeywordAlert? {
        if (!isLiveNotification) return null
        if (!isWatchedGroup) return null
        if (!wasNewlyInserted || messageId <= 0L) return null
        if (activeWatchWords.isEmpty()) return null

        val ageMs = capturedAt - messageTime
        if (ageMs > MAX_LIVE_ALERT_AGE_MS) return null

        val matched = KeywordMatcher.findMatches(text, activeWatchWords)
        if (matched.isEmpty()) return null

        return PendingKeywordAlert(
            messageId = messageId,
            groupId = groupId,
            groupName = groupName,
            matchedKeywords = matched
        )
    }
}
