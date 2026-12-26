package com.groupchaos.app.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ContextDatasetValidationTest {

    @Test
    fun datasetMeetsScaleHoldoutRatioZeroOverlapAndPrivacySanitationGates() {
        val devThreads = ContextThreadDevTestSet.threads
        val holdoutThreads = ContextThreadHoldoutTestSet.threads
        val frozenV2Threads = ContextThreadFrozenHoldoutV2TestSet.threads
        val allThreads = devThreads + holdoutThreads + frozenV2Threads

        assertTrue("Expected >= 70 dev threads, found ${devThreads.size}", devThreads.size >= 70)
        assertTrue("Expected >= 35 holdout threads, found ${holdoutThreads.size}", holdoutThreads.size >= 35)
        assertTrue("Expected >= 35 frozen v2 holdout threads, found ${frozenV2Threads.size}", frozenV2Threads.size >= 35)
        assertTrue("Expected >= 105 total threads, found ${allThreads.size}", allThreads.size >= 105)
        assertTrue("Expected >= 100 total threads, found ${allThreads.size}", allThreads.size >= 100)

        val holdoutRatio = holdoutThreads.size.toDouble() / (devThreads.size + holdoutThreads.size).toDouble()
        assertTrue("Expected holdout ratio >= 0.30, found $holdoutRatio", holdoutRatio >= 0.30)
        assertTrue("Expected holdout ratio >= 0.33, found $holdoutRatio", holdoutRatio >= 0.33)
        val v2Ratio = frozenV2Threads.size.toDouble() / (devThreads.size + frozenV2Threads.size).toDouble()
        assertTrue("Expected frozen v2 holdout ratio >= 0.30, found $v2Ratio", v2Ratio >= 0.30)

        // Strict split integrity
        assertTrue(devThreads.all { it.split == ContextDatasetSplit.DEV })
        assertTrue(holdoutThreads.all { it.split == ContextDatasetSplit.HOLDOUT })
        assertTrue(frozenV2Threads.all { it.split == ContextDatasetSplit.HOLDOUT })
        assertTrue(devThreads.any { it.subset == ContextDevSubset.TUNING })
        assertTrue(devThreads.any { it.subset == ContextDevSubset.VALIDATION })
        assertTrue(holdoutThreads.all { it.subset == ContextDevSubset.HOLDOUT })
        assertTrue(frozenV2Threads.all { it.subset == ContextDevSubset.HOLDOUT })

        // Zero threadId or message id overlap across entire corpus
        assertEquals(allThreads.size, allThreads.map { it.threadId }.toSet().size)
        val allMessages = allThreads.flatMap { it.messages }
        assertEquals(allMessages.size, allMessages.map { it.id }.toSet().size)

        // Zero group-name overlap (including secondaryGroupName) across DEV, legacy HOLDOUT, and frozen V2 HOLDOUT
        val devGroups = devThreads.flatMap { listOfNotNull(it.groupName, it.secondaryGroupName) }.toSet()
        val holdoutGroups = holdoutThreads.flatMap { listOfNotNull(it.groupName, it.secondaryGroupName) }.toSet()
        val v2Groups = frozenV2Threads.flatMap { listOfNotNull(it.groupName, it.secondaryGroupName) }.toSet()
        assertEquals(
            "Group overlap between DEV and HOLDOUT: ${devGroups.intersect(holdoutGroups)}",
            emptySet<String>(),
            devGroups.intersect(holdoutGroups)
        )
        assertEquals(
            "Group overlap between DEV and FROZEN_V2: ${devGroups.intersect(v2Groups)}",
            emptySet<String>(),
            devGroups.intersect(v2Groups)
        )
        assertEquals(
            "Group overlap between HOLDOUT and FROZEN_V2: ${holdoutGroups.intersect(v2Groups)}",
            emptySet<String>(),
            holdoutGroups.intersect(v2Groups)
        )

        // Zero normalized message text overlap between DEV and HOLDOUT / FROZEN_V2
        val devNormalizedTexts = devThreads.flatMap { it.messages }
            .map { normalizeTextForOverlapCheck(it.text) }.toSet()
        val holdoutNormalizedTexts = holdoutThreads.flatMap { it.messages }
            .map { normalizeTextForOverlapCheck(it.text) }.toSet()
        val v2NormalizedTexts = frozenV2Threads.flatMap { it.messages }
            .map { normalizeTextForOverlapCheck(it.text) }.toSet()
        assertEquals(
            "Overlapping normalized texts between DEV and HOLDOUT: ${devNormalizedTexts.intersect(holdoutNormalizedTexts)}",
            emptySet<String>(),
            devNormalizedTexts.intersect(holdoutNormalizedTexts)
        )
        assertEquals(
            "Overlapping normalized texts between DEV and FROZEN_V2: ${devNormalizedTexts.intersect(v2NormalizedTexts)}",
            emptySet<String>(),
            devNormalizedTexts.intersect(v2NormalizedTexts)
        )

        // Privacy sanitation: zero real phone numbers or WhatsApp export timestamp headers
        val phonePattern = Regex("""(?:\+\d{1,3}[-\s]?)?\b\d{10,13}\b""")
        val waExportHeader = Regex("""^\d{1,2}/\d{1,2}/\d{2,4},\s*\d{1,2}:\d{2}\s*(?:am|pm)?\s*-""", RegexOption.IGNORE_CASE)
        for (msg in allMessages) {
            assertFalse("Phone number leaked in ${msg.id}: ${msg.text}", phonePattern.containsMatchIn(msg.text))
            assertFalse("Phone number leaked in sender ${msg.id}: ${msg.sender}", phonePattern.containsMatchIn(msg.sender))
            assertFalse("WhatsApp export header leaked in ${msg.id}: ${msg.text}", waExportHeader.containsMatchIn(msg.text))
        }
    }

    @Test
    fun everyThreadHasMultiMessageChronologyValidIndicesAndRequiredPatternDiversity() {
        val devThreads = ContextThreadDevTestSet.threads
        val holdoutThreads = ContextThreadHoldoutTestSet.threads
        val frozenV2Threads = ContextThreadFrozenHoldoutV2TestSet.threads
        val allThreads = devThreads + holdoutThreads + frozenV2Threads

        for (thread in allThreads) {
            assertTrue("Thread ${thread.threadId} must have >= 2 messages", thread.messages.size >= 2)
            assertEquals(
                "Thread ${thread.threadId} message indices must be sequential",
                thread.messages.indices.toList(),
                thread.messages.map { it.index }
            )
            val times = thread.messages.map { it.sentAtMillis }
            assertEquals("Thread ${thread.threadId} timestamps must be chronological", times.sorted(), times)

            assertTrue(
                "Thread ${thread.threadId} has out-of-bounds supportingMessageIndices",
                thread.expectation.supportingMessageIndices.all { it in thread.messages.indices }
            )
            if (thread.expectation.expectedBehavior in setOf(
                    ContextExpectedBehavior.LINK_AND_SUGGEST,
                    ContextExpectedBehavior.ASK_FOR_REVIEW
                )
            ) {
                assertTrue(
                    "Thread ${thread.threadId} expecting suggestion/review must list supporting indices",
                    thread.expectation.supportingMessageIndices.isNotEmpty()
                )
            }
            thread.arrivalOrder?.let { order ->
                assertEquals(
                    "Thread ${thread.threadId} arrivalOrder must permute message indices",
                    thread.messages.indices.toSet(),
                    order.toSet()
                )
                assertEquals(thread.messages.size, order.size)
            }
        }

        // Both DEV and HOLDOUT must cover every expected behavior and core scenario diversity
        for ((splitName, threads) in listOf(
            "DEV" to devThreads,
            "HOLDOUT" to holdoutThreads,
            "FROZEN_HOLDOUT_V2" to frozenV2Threads
        )) {
            val behaviors = threads.map { it.expectation.expectedBehavior }.toSet()
            for (expectedBehavior in ContextExpectedBehavior.entries) {
                assertTrue("$splitName missing behavior $expectedBehavior", expectedBehavior in behaviors)
            }

            val patterns = threads.map { it.pattern }.toSet()
            val requiredPatterns = listOf(
                ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
                ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
                ContextScenarioPattern.MULTI_PERSON_CORRECTION,
                ContextScenarioPattern.SELF_CORRECTION,
                ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
                ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
                ContextScenarioPattern.HINGLISH_CORRECTION,
                ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
                ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
                ContextScenarioPattern.QUESTION_ANTECEDENT,
                ContextScenarioPattern.CROSS_GROUP_ISOLATION,
                ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
                ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
                ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
                ContextScenarioPattern.EDITED_CARD_CONFLICT,
                ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT
            )
            for (pattern in requiredPatterns) {
                assertTrue("$splitName missing pattern $pattern", pattern in patterns)
            }

            val texts = threads.flatMap { it.messages }.map { it.text }
            val joinedLower = texts.joinToString(" ").lowercase(Locale.ROOT)
            for (token in listOf("lt-", "lh-", "cr-", "admin", "bldg", "kal", "nahi", "mein")) {
                assertTrue("$splitName missing vocabulary diversity token '$token'", token in joinedLower)
            }
        }
    }

    private fun normalizeTextForOverlapCheck(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""\s+"""), " ")
            .trim()
}
