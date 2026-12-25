package com.groupchaos.app.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class KeywordAlertPolicyTest {

    private val now = 1_700_000_000_000L

    @Test
    fun emitsSingleAlertEvenWhenMultipleWatchWordsMatch() {
        val alert = KeywordAlertPolicy.evaluate(
            messageId = 42L,
            groupId = 7L,
            groupName = "CS301 DBMS Class",
            text = "CS301 quiz postponed to tomorrow",
            messageTime = now - 60_000L,
            capturedAt = now,
            isLiveNotification = true,
            isWatchedGroup = true,
            wasNewlyInserted = true,
            activeWatchWords = listOf("CS301", "quiz", "postponed")
        )

        assertNotNull(alert)
        assertEquals(42L, alert!!.messageId)
        assertEquals(7L, alert.groupId)
        assertEquals("CS301 DBMS Class", alert.groupName)
        assertEquals(listOf("CS301", "quiz", "postponed"), alert.matchedKeywords)
    }

    @Test
    fun suppressesAlertsForUnwatchedDuplicateOldHistoryAndImports() {
        val baseWords = listOf("cancelled", "exam")

        // Unwatched group -> 0 alerts
        assertNull(
            KeywordAlertPolicy.evaluate(
                messageId = 1L,
                groupId = 2L,
                groupName = "Off Group",
                text = "Exam cancelled",
                messageTime = now - 5_000L,
                capturedAt = now,
                isLiveNotification = true,
                isWatchedGroup = false,
                wasNewlyInserted = true,
                activeWatchWords = baseWords
            )
        )

        // Duplicate notification update (not newly inserted) -> 0 alerts
        assertNull(
            KeywordAlertPolicy.evaluate(
                messageId = -1L,
                groupId = 2L,
                groupName = "Watched Group",
                text = "Exam cancelled",
                messageTime = now - 5_000L,
                capturedAt = now,
                isLiveNotification = true,
                isWatchedGroup = true,
                wasNewlyInserted = false,
                activeWatchWords = baseWords
            )
        )

        // Old MessagingStyle history line (>10 minutes older than capturedAt) -> 0 alerts
        assertNull(
            KeywordAlertPolicy.evaluate(
                messageId = 10L,
                groupId = 2L,
                groupName = "Watched Group",
                text = "Exam cancelled",
                messageTime = now - 11 * 60_000L,
                capturedAt = now,
                isLiveNotification = true,
                isWatchedGroup = true,
                wasNewlyInserted = true,
                activeWatchWords = baseWords
            )
        )

        // Manual chat import -> 0 alerts
        assertNull(
            KeywordAlertPolicy.evaluate(
                messageId = 11L,
                groupId = 2L,
                groupName = "Watched Group",
                text = "Exam cancelled",
                messageTime = now - 5_000L,
                capturedAt = now,
                isLiveNotification = false,
                isWatchedGroup = true,
                wasNewlyInserted = true,
                activeWatchWords = baseWords
            )
        )
    }
}
