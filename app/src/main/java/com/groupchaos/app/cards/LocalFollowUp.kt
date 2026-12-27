package com.groupchaos.app.cards

import com.groupchaos.app.data.db.MessageEntity
import java.time.ZoneId

/**
 * Compatibility facade delegating pairwise follow-up evaluation to [LocalContextEngine].
 * Multi-person context, bounded lookback, and in-flight corrections are handled by [LocalContextEngine].
 */
object LocalFollowUp {
    fun propose(
        previous: MessageEntity,
        current: MessageEntity,
        subject: String,
        zoneId: ZoneId
    ): ExtractedCardCandidate? {
        val proposal = LocalContextEngine.evaluate(
            currentMessage = current,
            recentGroupMessages = listOf(previous),
            existingGroupCards = emptyList(),
            subject = subject,
            zoneId = zoneId
        )
        return (proposal as? ContextProposal.CreateReviewCard)?.extracted
    }
}
