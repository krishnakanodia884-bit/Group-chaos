package com.groupchaos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageHasherTest {

    @Test
    fun producesDeterministicLowercaseSha256Hex() {
        val first = MessageHasher.computeHash(
            packageName = "com.whatsapp",
            groupName = "Demo OS Group",
            sender = "Asha",
            text = "Class moved to Hall B",
            messageTime = 1_700_000_123_000L
        )
        val second = MessageHasher.computeHash(
            packageName = "com.whatsapp",
            groupName = "Demo OS Group",
            sender = "Asha",
            text = "Class moved to Hall B",
            messageTime = 1_700_000_123_000L
        )

        assertEquals(first, second)
        assertEquals(64, first.length)
        assertTrue(first.matches(Regex("^[0-9a-f]{64}$")))
    }

    @Test
    fun changesWhenAnyIdentityFieldChanges() {
        val base = MessageHasher.computeHash(
            packageName = "com.whatsapp",
            groupName = "Demo OS Group",
            sender = "Asha",
            text = "Submit report by 5pm",
            messageTime = 1_700_000_123_000L
        )

        assertNotEquals(
            base,
            MessageHasher.computeHash("com.example.other", "Demo OS Group", "Asha", "Submit report by 5pm", 1_700_000_123_000L)
        )
        assertNotEquals(
            base,
            MessageHasher.computeHash("com.whatsapp", "Demo Math Group", "Asha", "Submit report by 5pm", 1_700_000_123_000L)
        )
        assertNotEquals(
            base,
            MessageHasher.computeHash("com.whatsapp", "Demo OS Group", "Rohan", "Submit report by 5pm", 1_700_000_123_000L)
        )
        assertNotEquals(
            base,
            MessageHasher.computeHash("com.whatsapp", "Demo OS Group", "Asha", "Submit report by 6pm", 1_700_000_123_000L)
        )
        assertNotEquals(
            base,
            MessageHasher.computeHash("com.whatsapp", "Demo OS Group", "Asha", "Submit report by 5pm", 1_700_000_124_000L)
        )
    }

    @Test
    fun preventsDelimiterCollisionAcrossFields() {
        val first = MessageHasher.computeHash(
            packageName = "com.whatsapp",
            groupName = "Demo|Group",
            sender = "Asha",
            text = "Hello",
            messageTime = 1_700_000_123_000L
        )
        val second = MessageHasher.computeHash(
            packageName = "com.whatsapp",
            groupName = "Demo",
            sender = "Group|Asha",
            text = "Hello",
            messageTime = 1_700_000_123_000L
        )

        assertNotEquals(first, second)
    }
}
