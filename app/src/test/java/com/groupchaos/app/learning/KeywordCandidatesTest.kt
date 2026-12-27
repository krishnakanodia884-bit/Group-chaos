package com.groupchaos.app.learning

import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordCandidatesTest {
    @Test
    fun excludesKnownWordsLinksAndDuplicates() {
        assertEquals(listOf("submission", "kal"), KeywordCandidates.extract(
            "Please submission SUBMISSION kal https://example.com/private", listOf("please")
        ))
    }

    @Test
    fun namesRemainVisibleForExplicitReview() {
        assertEquals(listOf("anita", "seminar"), KeywordCandidates.extract("Anita seminar"))
    }
}
