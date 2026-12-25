package com.groupchaos.app.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3TestSetValidationTest {

    @Test
    fun phase3DatasetHasAtLeast100MadeUpThreadMessagesAndClean30PercentHoldout() {
        val devThreads = Phase3DevTestSet.threads
        val holdoutThreads = Phase3HoldoutTestSet.threads
        val allThreads = devThreads + holdoutThreads

        val devMessages = devThreads.flatMap { it.messages }
        val holdoutMessages = holdoutThreads.flatMap { it.messages }
        val allMessages = devMessages + holdoutMessages

        assertTrue("Expected >= 100 total messages, found ${allMessages.size}", allMessages.size >= 100)
        assertEquals(84, devMessages.size)
        assertEquals(36, holdoutMessages.size)

        val holdoutRatio = holdoutMessages.size.toDouble() / allMessages.size.toDouble()
        assertEquals(0.30, holdoutRatio, 0.001)

        // Zero ID or thread overlap between dev and holdout
        assertEquals(allThreads.size, allThreads.map { it.threadId }.toSet().size)
        assertEquals(allMessages.size, allMessages.map { it.id }.toSet().size)
        assertTrue(devThreads.all { it.split == DatasetSplit.DEV })
        assertTrue(holdoutThreads.all { it.split == DatasetSplit.HOLDOUT })
        assertTrue(allThreads.all { it.messages.size >= 4 })

        // Chronological order within every thread and non-blank metadata
        for (thread in allThreads) {
            val times = thread.messages.map { it.sentAtMillis }
            assertEquals("Thread ${thread.threadId} must be chronological", times.sorted(), times)
            assertTrue(thread.messages.all { it.text.isNotBlank() && it.sender.isNotBlank() })
        }
    }

    @Test
    fun bothDevAndHoldoutCoverSchedulesDeadlinesChangesCancelsJokesQuestionsAndUnclearMessages() {
        for ((name, threads) in listOf(
            "DEV" to Phase3DevTestSet.threads,
            "HOLDOUT" to Phase3HoldoutTestSet.threads
        )) {
            val messages = threads.flatMap { it.messages }
            val categories = messages.map { it.category }.toSet()

            assertTrue("$name missing SCHEDULE_CREATE", ThreadCategory.SCHEDULE_CREATE in categories)
            assertTrue("$name missing DEADLINE_CREATE", ThreadCategory.DEADLINE_CREATE in categories)
            assertTrue("$name missing SCHEDULE_CHANGE or VENUE_CHANGE",
                ThreadCategory.SCHEDULE_CHANGE in categories || ThreadCategory.VENUE_CHANGE in categories)
            assertTrue("$name missing DEADLINE_EXTEND", ThreadCategory.DEADLINE_EXTEND in categories)
            assertTrue("$name missing CANCELLATION", ThreadCategory.CANCELLATION in categories)
            assertTrue("$name missing NO_CARD_JOKE", ThreadCategory.NO_CARD_JOKE in categories)
            assertTrue("$name missing NO_CARD_QUESTION", ThreadCategory.NO_CARD_QUESTION in categories)
            assertTrue("$name missing UNCLEAR_AMBIGUOUS or MULTI_CARD_AMBIGUITY",
                ThreadCategory.UNCLEAR_AMBIGUOUS in categories ||
                    ThreadCategory.MULTI_CARD_AMBIGUITY in categories)

            // Every card creation/update/cancel produces a valid outcome; jokes/questions/noise produce null
            for (msg in messages) {
                when (msg.category) {
                    ThreadCategory.NO_CARD_JOKE,
                    ThreadCategory.NO_CARD_QUESTION,
                    ThreadCategory.NO_CARD_NOISE -> {
                        assertEquals("Noise/joke/question ${msg.id} must not expect a card", null, msg.expectedOutcome)
                    }
                    else -> {
                        assertNotNull("Actionable/unclear message ${msg.id} must define expectedOutcome", msg.expectedOutcome)
                    }
                }
            }

            // Every UPDATE or CANCEL references an earlier CREATE/UPDATE in the same thread
            for (thread in threads) {
                val createdKeys = mutableSetOf<String>()
                for (msg in thread.messages) {
                    val outcome = msg.expectedOutcome ?: continue
                    when (outcome.action) {
                        ExpectedReconcileAction.CREATE -> createdKeys.add(outcome.stableCardKey)
                        ExpectedReconcileAction.UPDATE,
                        ExpectedReconcileAction.CANCEL -> {
                            assertTrue(
                                "${msg.id} updates/cancels unknown key ${outcome.stableCardKey}",
                                outcome.stableCardKey in createdKeys
                            )
                        }
                        ExpectedReconcileAction.ASK_USER_REVIEW,
                        ExpectedReconcileAction.NONE -> Unit
                    }
                }
            }

            // Verify English + Hinglish coverage and explicit unconfirmed/missing-value test cases
            assertTrue("$name must include Hinglish tokens",
                messages.any {
                    val lower = it.text.lowercase()
                    listOf("kal", "parso", "baje", "hogi", "hain", "hai").any(lower::contains)
                }
            )
            assertTrue("$name must include unconfirmed ambiguous time case",
                messages.any { it.expectedOutcome?.requiresAmbiguousTimeFlag == true }
            )
            assertTrue("$name must include missing-venue case where venue stays null",
                messages.any {
                    it.expectedOutcome?.type == ExpectedCardType.SCHEDULE &&
                        it.expectedOutcome.venue == null
                }
            )
        }
    }
}
