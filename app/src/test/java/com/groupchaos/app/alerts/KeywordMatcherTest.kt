package com.groupchaos.app.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordMatcherTest {

    @Test
    fun wordBoundaryPreventsMidWordFalsePositivesForShortKeywords() {
        val watchWords = listOf("ai")

        assertFalse(KeywordMatcher.matches("Aarav said ok", watchWords))
        assertFalse(KeywordMatcher.matches("Wait please", watchWords))
        assertFalse(KeywordMatcher.matches("Theek hai bhai", watchWords))
        assertFalse(KeywordMatcher.matches("Check email id", watchWords))

        assertTrue(KeywordMatcher.matches("AI lab is at 2pm", watchWords))
        assertTrue(KeywordMatcher.matches("(ai) assignment posted", watchWords))
        assertTrue(KeywordMatcher.matches("Topics: ai/ml notes", watchWords))
    }

    @Test
    fun matchesSubjectCodesAndPunctuationCaseInsensitivelyWithoutPartialNumberCollision() {
        val watchWords = listOf("CS301", "cancelled")

        assertTrue(KeywordMatcher.matches("cs301: lecture moved!", watchWords))
        assertTrue(KeywordMatcher.matches("Class CANCELLED?", watchWords))
        assertFalse(KeywordMatcher.matches("Check CS3010 syllabus", watchWords))
    }

    @Test
    fun supportsMultiWordPhrasesWithWhitespaceOrPunctuationBetweenWords() {
        val watchWords = listOf("lab cancelled", "room changed")

        assertTrue(KeywordMatcher.matches("Today's DBMS lab cancelled.", watchWords))
        assertTrue(KeywordMatcher.matches("OS Lab, cancelled for batch B", watchWords))
        assertTrue(KeywordMatcher.matches("Alert:\nroom\nchanged to LT-2", watchWords))

        assertFalse(KeywordMatcher.matches("Lab not cancelled today", watchWords))
        assertFalse(KeywordMatcher.matches("Colab cancelled?", watchWords))
    }

    @Test
    fun returnsDistinctMatchedKeywordsForSingleMessage() {
        val watchWords = listOf("CS301", "quiz", "cancelled", "CS301", "  ")
        val matched = KeywordMatcher.findMatches("CS301 Quiz is cancelled today!", watchWords)

        assertEquals(listOf("CS301", "quiz", "cancelled"), matched)
    }
}
