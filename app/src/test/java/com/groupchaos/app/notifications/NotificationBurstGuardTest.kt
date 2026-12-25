package com.groupchaos.app.notifications

import com.groupchaos.app.parser.MessageParserLogic
import com.groupchaos.app.parser.ParsedChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationBurstGuardTest {

    private fun msg(
        group: String = "CS-301",
        sender: String = "Asha",
        text: String = "Lab shifted to 204",
        time: Long = 1_700_000_001_000L
    ) = ParsedChatMessage(
        packageName = MessageParserLogic.WHATSAPP_PACKAGE,
        groupName = group,
        sender = sender,
        text = text,
        messageTime = time
    )

    @Test
    fun skipsIdenticalRedeliveryAndAllowsGenuineNewMessages() {
        val guard = NotificationBurstGuard()
        val sbnKey = "0|com.whatsapp|1|group_1|1000"
        val first = listOf(msg(text = "Quiz tomorrow", time = 1_000L))

        // First delivery runs
        assertTrue(guard.shouldProcess(sbnKey, notificationWhen = 1_000L, parsedMessages = first))
        // Identical redelivery (e.g., onListenerConnected or OEM storm) is skipped
        assertFalse(guard.shouldProcess(sbnKey, notificationWhen = 1_000L, parsedMessages = first))

        // Genuine new message in the same conversation (different latest message & time) runs
        val second = listOf(
            msg(text = "Quiz tomorrow", time = 1_000L),
            msg(text = "Room 204", time = 2_000L)
        )
        assertTrue(guard.shouldProcess(sbnKey, notificationWhen = 2_000L, parsedMessages = second))
        assertFalse(guard.shouldProcess(sbnKey, notificationWhen = 2_000L, parsedMessages = second))
    }

    @Test
    fun allowsSameTextWhenTimestampOrWhenDiffers() {
        val guard = NotificationBurstGuard()
        val sbnKey = "0|com.whatsapp|1|group_1|1000"

        assertTrue(
            guard.shouldProcess(
                sbnKey = sbnKey,
                notificationWhen = 1_000L,
                parsedMessages = listOf(msg(text = "Same text", time = 1_000L))
            )
        )
        assertTrue(
            guard.shouldProcess(
                sbnKey = sbnKey,
                notificationWhen = 61_000L,
                parsedMessages = listOf(msg(text = "Same text", time = 61_000L))
            )
        )
    }

    @Test
    fun distinguishesDifferentSbnKeysForSamePayload() {
        val guard = NotificationBurstGuard()
        val batch = listOf(msg())

        assertTrue(guard.shouldProcess("key_a", notificationWhen = 1_000L, parsedMessages = batch))
        assertTrue(guard.shouldProcess("key_b", notificationWhen = 1_000L, parsedMessages = batch))
        assertFalse(guard.shouldProcess("key_a", notificationWhen = 1_000L, parsedMessages = batch))
        assertFalse(guard.shouldProcess("key_b", notificationWhen = 1_000L, parsedMessages = batch))
    }

    @Test
    fun returnsFalseForEmptyParsedMessages() {
        val guard = NotificationBurstGuard()
        assertFalse(guard.shouldProcess("key_a", notificationWhen = 1_000L, parsedMessages = emptyList()))
        assertEquals(0, guard.size())
    }

    @Test
    fun detectsBatchGrowthEvenWithSameNotificationWhenAndSameLatestTime() {
        val guard = NotificationBurstGuard()
        val sbnKey = "0|com.whatsapp|1|group_1|1000"
        val m1 = msg(sender = "Asha", text = "First", time = 5_000L)
        val m2 = msg(sender = "Rohan", text = "Second", time = 5_000L)

        assertTrue(guard.shouldProcess(sbnKey, notificationWhen = 5_000L, parsedMessages = listOf(m1)))
        assertTrue(guard.shouldProcess(sbnKey, notificationWhen = 5_000L, parsedMessages = listOf(m1, m2)))
    }

    @Test
    fun evictsOldestEntriesAtBoundWithLruOrder() {
        val guard = NotificationBurstGuard(maxEntries = 3)
        val mA = listOf(msg(text = "A", time = 1L))
        val mB = listOf(msg(text = "B", time = 2L))
        val mC = listOf(msg(text = "C", time = 3L))
        val mD = listOf(msg(text = "D", time = 4L))

        assertTrue(guard.shouldProcess("k", 1L, mA))
        assertTrue(guard.shouldProcess("k", 2L, mB))
        assertTrue(guard.shouldProcess("k", 3L, mC))
        assertEquals(3, guard.size())

        // Touch A so B becomes least recently used
        assertFalse(guard.shouldProcess("k", 1L, mA))

        // Insert D -> should evict B, keeping A, C, D
        assertTrue(guard.shouldProcess("k", 4L, mD))
        assertEquals(3, guard.size())

        // A and C are still cached (duplicates skipped)
        assertFalse(guard.shouldProcess("k", 1L, mA))
        assertFalse(guard.shouldProcess("k", 3L, mC))
        // B was evicted so re-delivering B runs again
        assertTrue(guard.shouldProcess("k", 2L, mB))
    }

    @Test
    fun signatureDoesNotContainRawMessageText() {
        val guard = NotificationBurstGuard()
        val secretText = "Confidential room 404 change"
        val sig = guard.buildSignature(
            sbnKey = "0|com.whatsapp|1|g|100",
            notificationWhen = 10_000L,
            parsedMessages = listOf(msg(sender = "Asha", text = secretText, time = 10_000L))
        )
        assertFalse(sig.contains("Confidential"))
        assertFalse(sig.contains("Asha"))
    }
}
