package com.groupchaos.app.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageParserLogicTest {

    @Test
    fun parsesValidGroupNotificationMessages() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "Demo Algorithms Batch",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(
                NotificationMessageInput("Asha", "Lab shifted to Room 204", 1_700_000_001_000L),
                NotificationMessageInput("Rohan", "Quiz postponed to Friday", 1_700_000_002_000L)
            )
        )

        val result = MessageParserLogic.parse(input)

        assertEquals(2, result.size)
        assertEquals(
            ParsedChatMessage(
                packageName = "com.whatsapp",
                groupName = "Demo Algorithms Batch",
                sender = "Asha",
                text = "Lab shifted to Room 204",
                messageTime = 1_700_000_001_000L
            ),
            result[0]
        )
        assertEquals("Rohan", result[1].sender)
        assertEquals(1_700_000_002_000L, result[1].messageTime)
    }

    @Test
    fun skipsNonWhatsAppPackage() {
        val input = NotificationStyleInput(
            packageName = "com.example.otherchat",
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "Demo Group",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(NotificationMessageInput("Asha", "Sample text", 1_700_000_001_000L))
        )

        assertTrue(MessageParserLogic.parse(input).isEmpty())
    }

    @Test
    fun skipsGroupSummaryNotification() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = true,
            isGroupConversation = true,
            conversationTitle = "Demo Group",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(NotificationMessageInput("Asha", "2 new messages", 1_700_000_001_000L))
        )

        assertTrue(MessageParserLogic.parse(input).isEmpty())
    }

    @Test
    fun skipsNonGroupChat() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = false,
            conversationTitle = "Asha",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(NotificationMessageInput("Asha", "Direct chat ping", 1_700_000_001_000L))
        )

        assertTrue(MessageParserLogic.parse(input).isEmpty())
    }

    @Test
    fun skipsBlankConversationTitle() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "   \u200E ",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(NotificationMessageInput("Asha", "Sample text", 1_700_000_001_000L))
        )

        assertTrue(MessageParserLogic.parse(input).isEmpty())
    }

    @Test
    fun skipsBlankMessageTextAndKeepsValidOnes() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "Demo Physics Group",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(
                NotificationMessageInput("Asha", "   ", 1_700_000_001_000L),
                NotificationMessageInput("Asha", null, 1_700_000_002_000L),
                NotificationMessageInput("Rohan", "Slides uploaded", 1_700_000_003_000L)
            )
        )

        val result = MessageParserLogic.parse(input)

        assertEquals(1, result.size)
        assertEquals("Slides uploaded", result[0].text)
    }

    @Test
    fun stripsUnreadCountSuffixAndBidiMarks() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "\u200EDemo DBMS Section A (3 messages)\u200F",
            userName = "Me",
            notificationWhen = 1_700_000_000_000L,
            messages = listOf(
                NotificationMessageInput("\u200EAsha\u202C", "  Assignment due Monday  ", 1_700_000_001_000L)
            )
        )

        val result = MessageParserLogic.parse(input)

        assertEquals(1, result.size)
        assertEquals("Demo DBMS Section A", result[0].groupName)
        assertEquals("Asha", result[0].sender)
        assertEquals("Assignment due Monday", result[0].text)
    }

    @Test
    fun fallsBackToUserNameThenUnknownAndNotificationTime() {
        val withUserName = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "Demo Study Group (1 message)",
            userName = "Student",
            notificationWhen = 1_700_000_500_000L,
            messages = listOf(NotificationMessageInput(null, "Sample note", 0L))
        )
        val withoutUserName = withUserName.copy(userName = null)

        val first = MessageParserLogic.parse(withUserName)
        val second = MessageParserLogic.parse(withoutUserName)

        assertEquals("Demo Study Group", first[0].groupName)
        assertEquals("Student", first[0].sender)
        assertEquals(1_700_000_500_000L, first[0].messageTime)
        assertEquals("Unknown", second[0].sender)
    }

    @Test
    fun skipsMessageWhenNoValidTimestampExists() {
        val input = NotificationStyleInput(
            packageName = MessageParserLogic.WHATSAPP_PACKAGE,
            isGroupSummary = false,
            isGroupConversation = true,
            conversationTitle = "Demo Group",
            userName = "Me",
            notificationWhen = 0L,
            messages = listOf(NotificationMessageInput("Asha", "No timestamp here", 0L))
        )

        assertTrue(MessageParserLogic.parse(input).isEmpty())
    }
}
