package com.groupchaos.app.cards

import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.util.UUID

sealed interface ReconcilePlan {
    data object NoOp : ReconcilePlan

    data class CreateCard(
        val card: ScheduleCardEntity,
        val initialHistory: List<CardHistoryEntity>
    ) : ReconcilePlan

    data class UpdateCard(
        val updatedCard: ScheduleCardEntity,
        val newHistory: List<CardHistoryEntity>,
        val conflictReviewCard: ScheduleCardEntity? = null,
        val conflictReviewHistory: List<CardHistoryEntity> = emptyList()
    ) : ReconcilePlan
}

/**
 * Pure Kotlin intra-group card reconciler.
 * Matches incoming extracted logistics against existing cards in the SAME group,
 * creates/updates/cancels unambiguously, protects user-edited fields from silent overwrites,
 * and asks the user via a [CardStatus.NEEDS_REVIEW] card when multiple cards tie or input is unclear.
 */
object CardReconciler {

    const val REASON_USER_EDIT_CONFLICT = "USER_EDIT_CONFLICT"
    const val REASON_CONFIRMED_CARD_CONFLICT = "CONFIRMED_CARD_CONFLICT"
    const val REASON_CONFIRMED_CANCEL_CONFLICT = "CONFIRMED_CANCEL_CONFLICT"

    private val GENERIC_EVENT_TOKENS = setOf(
        "lab", "labs", "class", "classes", "lecture", "lectures", "lec", "tutorial", "tutorials",
        "tut", "quiz", "quizzes", "exam", "exams", "mid", "sem", "midsem", "endsem", "test",
        "viva", "seminar", "workshop", "session", "talk", "ppt", "remedial", "extra", "trials",
        "assignment", "project", "proposal", "submission", "record", "roster", "registration", "form"
    )

    fun reconcile(
        groupId: Long,
        groupName: String,
        subject: String,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String,
        rawText: String,
        extracted: ExtractedCardCandidate?,
        existingGroupCards: List<ScheduleCardEntity>
    ): ReconcilePlan {
        if (extracted == null || extracted.actionIntent == ExtractedActionIntent.NONE) {
            return ReconcilePlan.NoOp
        }

        if (sourceMessageHash.isNotEmpty() &&
            existingGroupCards.any { it.sourceMessageHash == sourceMessageHash }
        ) {
            return ReconcilePlan.NoOp
        }

        val excerpt = CardExcerptFormatter.format(rawText)
        val matchable = existingGroupCards.filter { card ->
            card.mergedIntoCardId == null &&
                card.status != CardStatus.DISMISSED.name &&
                card.status != CardStatus.NEEDS_REVIEW.name
        }

        val scored = matchable
            .map { card -> card to scoreCandidate(extracted, card) }
            .filter { (_, score) -> score > 0 }
            .sortedByDescending { (_, score) -> score }

        // An ambiguous shift needs a decision even when only one existing card matches.
        if (extracted.actionIntent == ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW ||
            (extracted.status == CardStatus.UNCONFIRMED && scored.isNotEmpty())
        ) {
            val candidateIds = scored.take(3).map { it.first.id }
            return createReviewPlan(
                groupId = groupId,
                groupName = groupName,
                subject = subject,
                sender = sender,
                sentAtMillis = sentAtMillis,
                sourceMessageHash = sourceMessageHash,
                excerpt = excerpt,
                extracted = extracted,
                reason = extracted.reviewReason ?: "UNCLEAR_UPDATE",
                candidateIds = candidateIds
            )
        }

        // Multiple plausible candidates tied or very close without a clear winner -> ask user
        if (scored.size >= 2) {
            val (topCard, topScore) = scored[0]
            val (secondCard, secondScore) = scored[1]
            val topSpecific = specificTokens(OfflineCardExtractor.extractTopicTokensForCard(topCard.title))
            val incomingSpecific = specificTokens(extracted.topicTokens)
            val topHasExclusiveSpecific = incomingSpecific.any { it in topSpecific }
            val secondSpecific = specificTokens(OfflineCardExtractor.extractTopicTokensForCard(secondCard.title))
            val secondHasExclusiveSpecific = incomingSpecific.any { it in secondSpecific }

            val isAmbiguousTie =
                (topScore - secondScore <= 1) &&
                    !(topHasExclusiveSpecific && !secondHasExclusiveSpecific)
            if (isAmbiguousTie) {
                val tiedIds = scored.filter { topScore - it.second <= 1 }.map { it.first.id }
                return createReviewPlan(
                    groupId = groupId,
                    groupName = groupName,
                    subject = subject,
                    sender = sender,
                    sentAtMillis = sentAtMillis,
                    sourceMessageHash = sourceMessageHash,
                    excerpt = excerpt,
                    extracted = extracted,
                    reason = "MULTIPLE_CARDS_MATCH",
                    candidateIds = tiedIds
                )
            }
        }

        val bestMatch = scored.firstOrNull()?.first
        if (bestMatch == null) {
            return createNewCardPlan(
                groupId = groupId,
                groupName = groupName,
                subject = subject,
                sender = sender,
                sentAtMillis = sentAtMillis,
                sourceMessageHash = sourceMessageHash,
                excerpt = excerpt,
                extracted = extracted
            )
        }

        return applyUpdateToExistingCard(
            target = bestMatch,
            sender = sender,
            sentAtMillis = sentAtMillis,
            sourceMessageHash = sourceMessageHash,
            excerpt = excerpt,
            extracted = extracted
        )
    }

    private fun scoreCandidate(
        extracted: ExtractedCardCandidate,
        existing: ScheduleCardEntity
    ): Int {
        val existingTokens = OfflineCardExtractor.extractTopicTokensForCard(existing.title)
        val incomingTokens = extracted.topicTokens

        val sharedTokens = incomingTokens.intersect(existingTokens)
        if (sharedTokens.isEmpty()) return 0

        val isCancel = extracted.actionIntent == ExtractedActionIntent.CANCEL
        if (!isCancel && extracted.type.name != existing.type) {
            return 0
        }

        val incomingSpecific = specificTokens(incomingTokens)
        val existingSpecific = specificTokens(existingTokens)
        if (incomingSpecific.isNotEmpty() &&
            existingSpecific.isNotEmpty() &&
            incomingSpecific.intersect(existingSpecific).isEmpty()
        ) {
            return 0
        }

        var score = sharedTokens.size * 3
        if (extracted.type.name == existing.type) score += 2
        if (extracted.eventDateIso != null && existing.eventDate == extracted.eventDateIso) score += 3
        if (extracted.previousTimeHint != null && existing.eventTime == extracted.previousTimeHint) score += 5
        if (extracted.previousVenueHint != null &&
            existing.venue != null &&
            existing.venue.equals(extracted.previousVenueHint, ignoreCase = true)
        ) {
            score += 5
        }
        if (incomingSpecific.intersect(existingSpecific).isNotEmpty()) score += 4
        if (existing.status != CardStatus.CANCELLED.name) score += 1
        return score
    }

    private fun specificTokens(tokens: Set<String>): Set<String> =
        tokens.filter { it !in GENERIC_EVENT_TOKENS }.toSet()

    private fun createNewCardPlan(
        groupId: Long,
        groupName: String,
        subject: String,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String,
        excerpt: String,
        extracted: ExtractedCardCandidate
    ): ReconcilePlan.CreateCard {
        val card = ScheduleCardEntity(
            type = extracted.type.name,
            title = extracted.title,
            eventDate = extracted.eventDateIso,
            eventTime = extracted.eventTime24h,
            venue = extracted.venue,
            status = extracted.status.name,
            subject = subject.trim(),
            groupId = groupId,
            groupName = groupName,
            confidence = extracted.confidence.name,
            sourceSender = sender,
            sourceTime = sentAtMillis,
            sourceExcerpt = excerpt,
            sourceMessageHash = sourceMessageHash,
            reviewReason = extracted.reviewReason,
            createdAt = sentAtMillis,
            updatedAt = sentAtMillis
        )
        val groupKey = sourceMessageHash.ifEmpty { UUID.randomUUID().toString() }
        val history = mutableListOf(
            CardHistoryEntity(
                cardId = 0,
                fieldChanged = CardField.CREATED.name,
                oldValue = null,
                newValue = formatSummaryValue(card.eventDate, card.eventTime, card.venue, card.status),
                sourceSender = sender,
                sourceTime = sentAtMillis,
                sourceExcerpt = excerpt,
                changedByUser = false,
                actionGroupId = groupKey,
                createdAt = sentAtMillis
            )
        )
        extracted.previousDateHint?.takeIf { extracted.eventDateIso != null && it != extracted.eventDateIso }?.let { prev ->
            history.add(
                historyEntry(CardField.DATE, prev, extracted.eventDateIso, sender, sentAtMillis, excerpt, groupKey)
            )
        }
        extracted.previousTimeHint?.takeIf { extracted.eventTime24h != null && it != extracted.eventTime24h }?.let { prev ->
            history.add(
                historyEntry(CardField.TIME, prev, extracted.eventTime24h, sender, sentAtMillis, excerpt, groupKey)
            )
        }
        extracted.previousVenueHint?.takeIf { extracted.venue != null && !it.equals(extracted.venue, ignoreCase = true) }?.let { prev ->
            history.add(
                historyEntry(CardField.VENUE, prev, extracted.venue, sender, sentAtMillis, excerpt, groupKey)
            )
        }
        return ReconcilePlan.CreateCard(card = card, initialHistory = history)
    }

    private fun createReviewPlan(
        groupId: Long,
        groupName: String,
        subject: String,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String,
        excerpt: String,
        extracted: ExtractedCardCandidate,
        reason: String,
        candidateIds: List<Long>
    ): ReconcilePlan.CreateCard {
        val reviewCard = ScheduleCardEntity(
            type = extracted.type.name,
            title = extracted.title,
            eventDate = extracted.eventDateIso,
            eventTime = extracted.eventTime24h,
            venue = extracted.venue,
            status = CardStatus.NEEDS_REVIEW.name,
            subject = subject.trim(),
            groupId = groupId,
            groupName = groupName,
            confidence = CardConfidence.LOW.name,
            sourceSender = sender,
            sourceTime = sentAtMillis,
            sourceExcerpt = excerpt,
            sourceMessageHash = sourceMessageHash,
            reviewReason = reason,
            candidateCardIds = CardExcerptFormatter.serializeCandidateIds(candidateIds),
            createdAt = sentAtMillis,
            updatedAt = sentAtMillis
        )
        val groupKey = sourceMessageHash.ifEmpty { UUID.randomUUID().toString() }
        val history = buildList {
            add(
                CardHistoryEntity(
                    cardId = 0,
                    fieldChanged = CardField.CREATED.name,
                    oldValue = null,
                    newValue = reason,
                    sourceSender = sender,
                    sourceTime = sentAtMillis,
                    sourceExcerpt = excerpt,
                    changedByUser = false,
                    actionGroupId = groupKey,
                    createdAt = sentAtMillis
                )
            )
            if (extracted.actionIntent == ExtractedActionIntent.CANCEL) {
                add(
                    historyEntry(
                        CardField.STATUS,
                        null,
                        CardStatus.CANCELLED.name,
                        sender,
                        sentAtMillis,
                        excerpt,
                        groupKey
                    )
                )
            }
        }
        return ReconcilePlan.CreateCard(card = reviewCard, initialHistory = history)
    }

    private fun applyUpdateToExistingCard(
        target: ScheduleCardEntity,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String,
        excerpt: String,
        extracted: ExtractedCardCandidate
    ): ReconcilePlan {
        // Delayed/out-of-order messages older than the card's latest applied source must not regress newer state.
        if (sentAtMillis < target.sourceTime) {
            return ReconcilePlan.NoOp
        }

        val editedFields = CardExcerptFormatter.parseEditedFields(target.editedFields)
        val isUserConfirmedCard = target.userConfirmed && target.status == CardStatus.CONFIRMED.name
        val actionGroupId = sourceMessageHash.ifEmpty { UUID.randomUUID().toString() }
        val pendingHistory = mutableListOf<CardHistoryEntity>()
        val conflictDiffHistory = mutableListOf<CardHistoryEntity>()

        var nextDate = target.eventDate
        var nextTime = target.eventTime
        var nextVenue = target.venue
        var nextStatus = target.status
        var editedFieldConflict = false
        var confirmedCardConflict = false
        var cancelConflict = false

        if (extracted.actionIntent == ExtractedActionIntent.CANCEL) {
            if (target.status != CardStatus.CANCELLED.name) {
                if (CardField.STATUS in editedFields || isUserConfirmedCard) {
                    if (CardField.STATUS in editedFields) editedFieldConflict = true
                    if (isUserConfirmedCard) confirmedCardConflict = true
                    cancelConflict = true
                    conflictDiffHistory.add(
                        historyEntry(
                            CardField.STATUS,
                            target.status,
                            CardStatus.CANCELLED.name,
                            sender,
                            sentAtMillis,
                            excerpt,
                            "${actionGroupId}_conflict"
                        )
                    )
                } else {
                    pendingHistory.add(
                        historyEntry(
                            CardField.STATUS,
                            target.status,
                            CardStatus.CANCELLED.name,
                            sender,
                            sentAtMillis,
                            excerpt,
                            actionGroupId
                        )
                    )
                    nextStatus = CardStatus.CANCELLED.name
                }
            }
        } else {
            val incDate = extracted.eventDateIso
            if (incDate != null && incDate != target.eventDate) {
                val protectsDate = CardField.DATE in editedFields || (isUserConfirmedCard && target.eventDate != null)
                if (protectsDate) {
                    if (CardField.DATE in editedFields) editedFieldConflict = true
                    if (isUserConfirmedCard && target.eventDate != null) confirmedCardConflict = true
                    conflictDiffHistory.add(
                        historyEntry(
                            CardField.DATE,
                            target.eventDate,
                            incDate,
                            sender,
                            sentAtMillis,
                            excerpt,
                            "${actionGroupId}_conflict"
                        )
                    )
                } else {
                    pendingHistory.add(
                        historyEntry(
                            CardField.DATE,
                            target.eventDate,
                            incDate,
                            sender,
                            sentAtMillis,
                            excerpt,
                            actionGroupId
                        )
                    )
                    nextDate = incDate
                }
            }

            val incTime = extracted.eventTime24h
            if (incTime != null && incTime != target.eventTime) {
                val protectsTime = CardField.TIME in editedFields || (isUserConfirmedCard && target.eventTime != null)
                if (protectsTime) {
                    if (CardField.TIME in editedFields) editedFieldConflict = true
                    if (isUserConfirmedCard && target.eventTime != null) confirmedCardConflict = true
                    conflictDiffHistory.add(
                        historyEntry(
                            CardField.TIME,
                            target.eventTime,
                            incTime,
                            sender,
                            sentAtMillis,
                            excerpt,
                            "${actionGroupId}_conflict"
                        )
                    )
                } else {
                    pendingHistory.add(
                        historyEntry(
                            CardField.TIME,
                            target.eventTime,
                            incTime,
                            sender,
                            sentAtMillis,
                            excerpt,
                            actionGroupId
                        )
                    )
                    nextTime = incTime
                }
            }

            val incVenue = extracted.venue
            if (incVenue != null && !incVenue.equals(target.venue, ignoreCase = true)) {
                val protectsVenue = CardField.VENUE in editedFields ||
                    (isUserConfirmedCard && !target.venue.isNullOrBlank())
                if (protectsVenue) {
                    if (CardField.VENUE in editedFields) editedFieldConflict = true
                    if (isUserConfirmedCard && !target.venue.isNullOrBlank()) confirmedCardConflict = true
                    conflictDiffHistory.add(
                        historyEntry(
                            CardField.VENUE,
                            target.venue,
                            incVenue,
                            sender,
                            sentAtMillis,
                            excerpt,
                            "${actionGroupId}_conflict"
                        )
                    )
                } else {
                    pendingHistory.add(
                        historyEntry(
                            CardField.VENUE,
                            target.venue,
                            incVenue,
                            sender,
                            sentAtMillis,
                            excerpt,
                            actionGroupId
                        )
                    )
                    nextVenue = incVenue
                }
            }

            if (extracted.status == CardStatus.CONFIRMED && target.status == CardStatus.UNCONFIRMED.name) {
                if (CardField.STATUS in editedFields) {
                    editedFieldConflict = true
                } else {
                    pendingHistory.add(
                        historyEntry(
                            CardField.STATUS,
                            target.status,
                            CardStatus.CONFIRMED.name,
                            sender,
                            sentAtMillis,
                            excerpt,
                            actionGroupId
                        )
                    )
                    nextStatus = CardStatus.CONFIRMED.name
                }
            }
        }

        val conflictDetected = editedFieldConflict || confirmedCardConflict
        // Do not partially mutate a user-confirmed card from a message that also conflicts with it.
        val history = if (isUserConfirmedCard && conflictDetected) {
            emptyList()
        } else {
            pendingHistory
        }

        val updatedCard = if (history.isNotEmpty()) {
            target.copy(
                eventDate = nextDate,
                eventTime = nextTime,
                venue = nextVenue,
                status = nextStatus,
                confidence = if (nextStatus == CardStatus.CONFIRMED.name) {
                    CardConfidence.HIGH.name
                } else {
                    target.confidence
                },
                sourceSender = sender,
                sourceTime = sentAtMillis,
                sourceExcerpt = excerpt,
                sourceMessageHash = sourceMessageHash.ifEmpty { target.sourceMessageHash },
                reviewReason = if (nextStatus == CardStatus.CONFIRMED.name) null else target.reviewReason,
                updatedAt = maxOf(target.updatedAt, sentAtMillis)
            )
        } else {
            target
        }

        val conflictCard: ScheduleCardEntity?
        val conflictHistory: List<CardHistoryEntity>
        if (conflictDetected) {
            val conflictReason = when {
                editedFieldConflict -> REASON_USER_EDIT_CONFLICT
                cancelConflict -> REASON_CONFIRMED_CANCEL_CONFLICT
                else -> REASON_CONFIRMED_CARD_CONFLICT
            }
            val conflictTitle = if (cancelConflict) {
                "${target.title} (cancellation?)"
            } else {
                "${target.title} (incoming change)"
            }
            conflictCard = ScheduleCardEntity(
                type = extracted.type.name,
                title = conflictTitle,
                eventDate = extracted.eventDateIso ?: if (history.isNotEmpty()) nextDate else target.eventDate,
                eventTime = extracted.eventTime24h ?: if (history.isNotEmpty()) nextTime else target.eventTime,
                venue = extracted.venue ?: if (history.isNotEmpty()) nextVenue else target.venue,
                status = CardStatus.NEEDS_REVIEW.name,
                subject = target.subject,
                groupId = target.groupId,
                groupName = target.groupName,
                confidence = extracted.confidence.name,
                sourceSender = sender,
                sourceTime = sentAtMillis,
                sourceExcerpt = excerpt,
                sourceMessageHash = sourceMessageHash,
                reviewReason = conflictReason,
                candidateCardIds = target.id.toString(),
                createdAt = sentAtMillis,
                updatedAt = sentAtMillis
            )
            conflictHistory = listOf(
                CardHistoryEntity(
                    cardId = 0,
                    fieldChanged = CardField.CREATED.name,
                    oldValue = null,
                    newValue = conflictReason,
                    sourceSender = sender,
                    sourceTime = sentAtMillis,
                    sourceExcerpt = excerpt,
                    changedByUser = false,
                    actionGroupId = "${actionGroupId}_conflict",
                    createdAt = sentAtMillis
                )
            ) + conflictDiffHistory
        } else {
            conflictCard = null
            conflictHistory = emptyList()
        }

        if (history.isEmpty() && conflictCard == null) {
            return ReconcilePlan.NoOp
        }

        return ReconcilePlan.UpdateCard(
            updatedCard = updatedCard,
            newHistory = history.map { it.copy(cardId = target.id) },
            conflictReviewCard = conflictCard,
            conflictReviewHistory = conflictHistory
        )
    }

    private fun historyEntry(
        field: CardField,
        oldValue: String?,
        newValue: String?,
        sender: String,
        sentAtMillis: Long,
        excerpt: String,
        actionGroupId: String
    ) = CardHistoryEntity(
        cardId = 0,
        fieldChanged = field.name,
        oldValue = oldValue,
        newValue = newValue,
        sourceSender = sender,
        sourceTime = sentAtMillis,
        sourceExcerpt = excerpt,
        changedByUser = false,
        actionGroupId = actionGroupId,
        createdAt = sentAtMillis
    )

    private fun formatSummaryValue(
        date: String?,
        time: String?,
        venue: String?,
        status: String
    ): String = listOfNotNull(date, time, venue, status).joinToString(" · ")
}
