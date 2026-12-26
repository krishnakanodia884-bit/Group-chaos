package com.groupchaos.app.cards

import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ContextEvaluationScorerTest {

    private val base = ContextFixtureClock.ist(2026, 9, 1, 10, 0, 0)

    private fun msg(index: Int, sender: String, text: String, offsetMs: Long) = ContextThreadMessage(
        index = index,
        id = "scorer-$index",
        groupName = "Scorer Test Group",
        sender = sender,
        text = text,
        sentAtMillis = base + offsetMs
    )

    private fun hash(m: ContextThreadMessage): String = MessageHasher.computeHash(
        packageName = "com.whatsapp",
        groupName = m.groupName,
        sender = m.sender,
        text = m.text,
        messageTime = m.sentAtMillis
    )

    private fun dummyCard(id: Long, sourceHash: String, candidateIds: String = "", excerpt: String = "") =
        ScheduleCardEntity(
            id = id,
            type = CardType.SCHEDULE.name,
            title = "Class",
            status = CardStatus.NEEDS_REVIEW.name,
            groupId = 1L,
            groupName = "Scorer Test Group",
            confidence = CardConfidence.LOW.name,
            sourceSender = "B",
            sourceTime = base + 20_000L,
            sourceExcerpt = excerpt,
            sourceMessageHash = sourceHash,
            candidateCardIds = candidateIds,
            createdAt = base + 20_000L,
            updatedAt = base + 20_000L
        )

    private fun dummyLink(id: Long, cardId: Long?, sourceHash: String, rootHash: String, rejected: String? = null) =
        ContextLinkEntity(
            id = id,
            groupId = 1L,
            sourceMessageHash = sourceHash,
            rootMessageHash = rootHash,
            cardId = cardId,
            relationshipType = ContextRelationshipType.LOCATION_REPLY.name,
            confidence = CardConfidence.LOW.name,
            processingState = ContextLinkEntity.STATE_SUGGESTED,
            rejectedValue = rejected,
            proposedValue = "Admin",
            evidenceSummary = "Class / Admin",
            createdAt = base + 20_000L,
            expiresAt = base + 86_400_000L
        )

    @Test
    fun deliberatelyWrongSameGroupLinkIsScoredAsFalsePositiveAndFalseNegativeNotTruePositive() {
        val m0 = msg(0, "A", "There is a class.", 0)
        val m1 = msg(1, "B", "Anyone bringing notes?", 10_000) // distractor
        val m2 = msg(2, "C", "In Admin.", 20_000)

        val h0 = hash(m0)
        val h1 = hash(m1)
        val h2 = hash(m2)
        val supportingMap = mapOf(h0 to m0, h2 to m2)

        val card = dummyCard(id = 10L, sourceHash = h2)
        // Deliberately wrong link: links m2 -> distractor m1 instead of m0!
        val wrongLink = dummyLink(id = 1L, cardId = 10L, sourceHash = h2, rootHash = h1)

        val result = ContextEvaluationScorer.scoreThreadLinks(
            threadId = "scorer-wrong-root",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            expectsContextLink = true,
            expectedSupportingHashes = setOf(h0, h2),
            supportingMessagesByHash = supportingMap,
            expectedCandidateCount = 0,
            targetCard = card,
            candidateCards = emptyList(),
            allThreadLinks = listOf(wrongLink),
            hasConflictReviewViaReconciler = false,
            spuriousQuestionCard = false,
            spuriousConfirmedUnknownCard = false,
            spuriousNewCardsOrSecondaryCards = false,
            hasNewReviewCardAfterBaseline = true
        )

        assertEquals("Deliberately wrong link must NOT get TP", 0, result.tp)
        assertEquals("Deliberately wrong link must be FP", 1, result.fp)
        assertEquals("Missed expected root must be FN", 1, result.fn)
        assertNotNull(result.wrongLinkReason)
        assertNotNull(result.missedReason)
    }

    @Test
    fun strayExtraLinkInSameGroupIsScoredAsFalsePositive() {
        val m0 = msg(0, "A", "There is a class.", 0)
        val m1 = msg(1, "B", "In Admin.", 10_000)
        val m2 = msg(2, "C", "I lost my pen in LT-2.", 20_000)

        val h0 = hash(m0)
        val h1 = hash(m1)
        val h2 = hash(m2)
        val card = dummyCard(id = 10L, sourceHash = h1)
        val expectedLink = dummyLink(id = 1L, cardId = 10L, sourceHash = h1, rootHash = h0)
        val strayLink = dummyLink(id = 2L, cardId = 99L, sourceHash = h2, rootHash = h0)

        val result = ContextEvaluationScorer.scoreThreadLinks(
            threadId = "scorer-stray-link",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            expectsContextLink = true,
            expectedSupportingHashes = setOf(h0, h1),
            supportingMessagesByHash = mapOf(h0 to m0, h1 to m1),
            expectedCandidateCount = 0,
            targetCard = card,
            candidateCards = emptyList(),
            allThreadLinks = listOf(expectedLink, strayLink),
            hasConflictReviewViaReconciler = false,
            spuriousQuestionCard = false,
            spuriousConfirmedUnknownCard = false,
            spuriousNewCardsOrSecondaryCards = false,
            hasNewReviewCardAfterBaseline = true
        )

        assertEquals(0, result.tp)
        assertEquals(1, result.fp)
        assertNotNull(result.wrongLinkReason)
    }

    @Test
    fun exactSupportingHashesAndCandidateCardsScoreTruePositive() {
        val m0 = msg(0, "A", "There is a class.", 0)
        val m1 = msg(1, "B", "In Academic.", 10_000)
        val m2 = msg(2, "A", "No, in Admin.", 20_000)

        val h0 = hash(m0)
        val h1 = hash(m1)
        val h2 = hash(m2)
        val card = dummyCard(id = 10L, sourceHash = h2)
        val link1 = dummyLink(id = 1L, cardId = 10L, sourceHash = h1, rootHash = h0)
        val link2 = dummyLink(id = 2L, cardId = 10L, sourceHash = h2, rootHash = h0, rejected = "Academic")

        val result = ContextEvaluationScorer.scoreThreadLinks(
            threadId = "scorer-exact",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            expectsContextLink = true,
            expectedSupportingHashes = setOf(h0, h1, h2),
            supportingMessagesByHash = mapOf(h0 to m0, h1 to m1, h2 to m2),
            expectedCandidateCount = 0,
            targetCard = card,
            candidateCards = emptyList(),
            allThreadLinks = listOf(link1, link2),
            hasConflictReviewViaReconciler = false,
            spuriousQuestionCard = false,
            spuriousConfirmedUnknownCard = false,
            spuriousNewCardsOrSecondaryCards = false,
            hasNewReviewCardAfterBaseline = true
        )

        assertEquals(1, result.tp)
        assertEquals(0, result.fp)
        assertEquals(0, result.fn)
    }
}
