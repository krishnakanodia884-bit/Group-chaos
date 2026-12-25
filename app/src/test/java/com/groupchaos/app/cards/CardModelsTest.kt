package com.groupchaos.app.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardModelsTest {

    @Test
    fun excerptFormatterCollapsesWhitespaceAndCapsAt120Chars() {
        val short = CardExcerptFormatter.format("  Quiz\n\tshifted to   LT-2\u200E  ")
        assertEquals("Quiz shifted to LT-2", short)

        val exact = "a".repeat(120)
        assertEquals(exact, CardExcerptFormatter.format(exact))

        val tooLong = "Tomorrow morning DBMS practical examination shifted from Lecture Theatre 2 to Computer Science Block Room 304 because of maintenance work."
        val truncated = CardExcerptFormatter.format(tooLong)
        assertTrue(truncated.length <= 120)
        assertTrue(truncated.endsWith("…"))
    }

    @Test
    fun editedFieldsAndCandidateIdsRoundTripCleanly() {
        val fields = setOf(CardField.DATE, CardField.VENUE, CardField.TIME)
        val encodedFields = CardExcerptFormatter.serializeEditedFields(fields)
        assertEquals(fields, CardExcerptFormatter.parseEditedFields(encodedFields))
        assertEquals(emptySet<CardField>(), CardExcerptFormatter.parseEditedFields(""))

        val ids = listOf(12L, 5L, 12L, 9L)
        assertEquals(listOf(12L, 5L, 9L), CardExcerptFormatter.parseCandidateIds(CardExcerptFormatter.serializeCandidateIds(ids)))
        assertEquals(emptyList<Long>(), CardExcerptFormatter.parseCandidateIds(" "))
    }
}
