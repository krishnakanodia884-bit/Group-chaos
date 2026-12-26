package com.groupchaos.app.cards

import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.util.Locale

data class LinkScoringResult(
    val tp: Int,
    val fp: Int,
    val fn: Int,
    val actualLinkedHashes: Set<String>,
    val missedReason: String? = null,
    val wrongLinkReason: String? = null,
    val isUnnecessaryReview: Boolean = false
)

/**
 * Evaluates whether produced [ContextLinkEntity] rows and conflict/candidate cards link the
 * exact expected supporting messages for a thread, rather than merely checking non-empty links.
 */
object ContextEvaluationScorer {

    fun scoreThreadLinks(
        threadId: String,
        pattern: ContextScenarioPattern,
        expectsContextLink: Boolean,
        expectedSupportingHashes: Set<String>,
        supportingMessagesByHash: Map<String, ContextThreadMessage>,
        expectedCandidateCount: Int,
        targetCard: ScheduleCardEntity?,
        candidateCards: List<ScheduleCardEntity>,
        candidateHistoryActionHashes: Set<String> = emptySet(),
        allThreadLinks: List<ContextLinkEntity>,
        hasConflictReviewViaReconciler: Boolean,
        spuriousQuestionCard: Boolean,
        spuriousConfirmedUnknownCard: Boolean,
        spuriousNewCardsOrSecondaryCards: Boolean,
        hasNewReviewCardAfterBaseline: Boolean
    ): LinkScoringResult {
        if (!expectsContextLink) {
            val spuriousContextArtifacts = allThreadLinks.isNotEmpty() ||
                spuriousQuestionCard ||
                spuriousConfirmedUnknownCard ||
                spuriousNewCardsOrSecondaryCards
            return if (spuriousContextArtifacts) {
                LinkScoringResult(
                    tp = 0,
                    fp = 1,
                    fn = 0,
                    actualLinkedHashes = allThreadLinks.flatMap {
                        listOf(it.sourceMessageHash, it.rootMessageHash)
                    }.filter { it.isNotEmpty() }.toSet(),
                    wrongLinkReason = "[$threadId] Expected NO link ($pattern), got links=${allThreadLinks.size}",
                    isUnnecessaryReview = hasNewReviewCardAfterBaseline
                )
            } else {
                LinkScoringResult(tp = 0, fp = 0, fn = 0, actualLinkedHashes = emptySet())
            }
        }

        val candidateCardIds = candidateCards.map { it.id }.toSet()
        val targetLinks = if (targetCard != null) {
            allThreadLinks.filter {
                it.cardId == targetCard.id ||
                    (it.cardId == null && it.sourceMessageHash == targetCard.sourceMessageHash)
            }
        } else {
            emptyList()
        }
        val candidateLinks = if (candidateCardIds.isNotEmpty()) {
            allThreadLinks.filter { it.cardId != null && it.cardId in candidateCardIds }
        } else {
            emptyList()
        }

        val linkedIds = buildSet {
            targetCard?.id?.let(::add)
            addAll(candidateCardIds)
        }
        val strayLinks = allThreadLinks.filter { link ->
            link.cardId !in linkedIds &&
                !(targetCard != null && link.cardId == null && link.sourceMessageHash == targetCard.sourceMessageHash)
        }

        val actualHashes = buildSet {
            targetLinks.forEach { link ->
                if (link.sourceMessageHash.isNotEmpty()) add(link.sourceMessageHash)
                if (link.rootMessageHash.isNotEmpty()) add(link.rootMessageHash)
            }
            candidateLinks.forEach { link ->
                if (link.sourceMessageHash.isNotEmpty()) add(link.sourceMessageHash)
                if (link.rootMessageHash.isNotEmpty()) add(link.rootMessageHash)
            }
            candidateCards.forEach { cand ->
                if (cand.sourceMessageHash.isNotEmpty()) add(cand.sourceMessageHash)
            }
            addAll(candidateHistoryActionHashes.filter { it.isNotEmpty() })
            if (hasConflictReviewViaReconciler && targetCard != null && targetCard.sourceMessageHash.isNotEmpty()) {
                add(targetCard.sourceMessageHash)
            }
        }

        val candCountOk = expectedCandidateCount <= 0 || candidateCards.size >= expectedCandidateCount

        if (actualHashes.isEmpty()) {
            return LinkScoringResult(
                tp = 0,
                fp = if (strayLinks.isNotEmpty()) 1 else 0,
                fn = 1,
                actualLinkedHashes = emptySet(),
                missedReason = "[$threadId] Expected link/review ($pattern), got links=${allThreadLinks.size}",
                wrongLinkReason = if (strayLinks.isNotEmpty()) {
                    "[$threadId] Stray wrong link(s) produced instead of target link ($pattern)"
                } else {
                    null
                }
            )
        }

        val unexpectedHashes = actualHashes - expectedSupportingHashes
        val missingHashes = expectedSupportingHashes.filter { expectedHash ->
            if (expectedHash in actualHashes) {
                false
            } else {
                !isIntermediateQuestionAccountedFor(
                    questionHash = expectedHash,
                    supportingMessagesByHash = supportingMessagesByHash,
                    actualHashes = actualHashes,
                    targetCard = targetCard,
                    targetLinks = targetLinks
                )
            }
        }

        val hasWrongLink = unexpectedHashes.isNotEmpty() || strayLinks.isNotEmpty()
        val hasMissedLink = missingHashes.isNotEmpty() || !candCountOk

        return when {
            !hasWrongLink && !hasMissedLink -> LinkScoringResult(
                tp = 1,
                fp = 0,
                fn = 0,
                actualLinkedHashes = actualHashes
            )
            else -> LinkScoringResult(
                tp = 0,
                fp = if (hasWrongLink) 1 else 0,
                fn = if (hasMissedLink || hasWrongLink) 1 else 0,
                actualLinkedHashes = actualHashes,
                missedReason = if (hasMissedLink) {
                    "[$threadId] Missing expected link message(s) or candidates ($pattern): missing=${missingHashes.size}, candCount=${candidateCards.size}/$expectedCandidateCount"
                } else {
                    null
                },
                wrongLinkReason = if (hasWrongLink) {
                    "[$threadId] Linked wrong/unexpected message(s) ($pattern): unexpected=${unexpectedHashes.size}, strayLinks=${strayLinks.size}"
                } else {
                    null
                }
            )
        }
    }

    /**
     * An intermediate question (e.g., "At 10?" or "Academic mein?") does not emit its own
     * ContextLinkEntity row, so it counts as accounted for when both an earlier and later
     * supporting message are linked and the card/link preserves the questioned value or excerpt.
     */
    private fun isIntermediateQuestionAccountedFor(
        questionHash: String,
        supportingMessagesByHash: Map<String, ContextThreadMessage>,
        actualHashes: Set<String>,
        targetCard: ScheduleCardEntity?,
        targetLinks: List<ContextLinkEntity>
    ): Boolean {
        val questionMsg = supportingMessagesByHash[questionHash] ?: return false
        val trimmed = questionMsg.text.trim()
        if (!trimmed.endsWith("?")) return false

        val linkedMessages = actualHashes.mapNotNull { supportingMessagesByHash[it] }
        val hasEarlierLinked = linkedMessages.any { it.index < questionMsg.index }
        val hasLaterLinked = linkedMessages.any { it.index > questionMsg.index }
        if (!hasEarlierLinked || !hasLaterLinked) return false

        val rejectedMatches = targetLinks.any { link ->
            val rej = link.rejectedValue?.trim()?.lowercase(Locale.US)
            !rej.isNullOrEmpty() && trimmed.lowercase(Locale.US).contains(rej)
        }
        val excerptSnippet = trimmed.removeSuffix("?").trim().take(12).lowercase(Locale.US)
        val excerptMatches = targetCard != null &&
            excerptSnippet.isNotEmpty() &&
            targetCard.sourceExcerpt.lowercase(Locale.US).contains(excerptSnippet)
        return rejectedMatches || excerptMatches
    }
}
