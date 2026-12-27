package com.groupchaos.app.cards

import java.time.ZoneId
import java.time.ZonedDateTime

enum class ContextDatasetSplit {
    DEV,
    HOLDOUT
}

enum class ContextDevSubset {
    TUNING,
    VALIDATION,
    HOLDOUT
}

enum class ContextExpectedBehavior {
    LINK_AND_SUGGEST,
    ASK_FOR_REVIEW,
    DO_NOT_LINK,
    UNKNOWN
}

enum class ContextScenarioPattern {
    SINGLE_SENDER_FOLLOW_UP,
    MULTI_PERSON_FOLLOW_UP,
    MULTI_PERSON_CORRECTION,
    SELF_CORRECTION,
    TIME_OR_DATE_FOLLOW_UP,
    AMBIGUOUS_TIME_CORRECTION,
    HINGLISH_CORRECTION,
    CONFIRMATION_OR_UNCERTAINTY,
    CONTRADICTION_OR_NEGATION,
    NON_LOGISTICS_DISTRACTION,
    QUESTION_ANTECEDENT,
    CROSS_GROUP_ISOLATION,
    STALE_GAP_OR_INTERVENING,
    COMPETING_CANDIDATE_EVENTS,
    DUPLICATE_EQUAL_TS_OR_DELAYED,
    EDITED_CARD_CONFLICT,
    UNKNOWN_INSUFFICIENT_CONTEXT
}

enum class ContextDeliveryMode {
    LIVE_NOTIFICATION,
    DUPLICATE_NOTIFICATION,
    IMPORT_COPY,
    DELAYED_ARRIVAL
}

enum class ContextExpectedStatus {
    CONFIRMED,
    UNCONFIRMED,
    CANCELLED,
    NEEDS_REVIEW,
    NONE
}

sealed interface ContextUserAction {
    data class ConfirmCardAfter(val afterMessageIndex: Int) : ContextUserAction
    data class EditCardAfter(
        val afterMessageIndex: Int,
        val newType: CardType? = null,
        val newTitle: String? = null,
        val newDateIso: String? = null,
        val newTime24h: String? = null,
        val newVenue: String? = null,
        val newStatus: CardStatus = CardStatus.CONFIRMED
    ) : ContextUserAction
}

data class ContextThreadMessage(
    val index: Int,
    val id: String,
    val groupName: String,
    val sender: String,
    val text: String,
    val sentAtMillis: Long,
    val deliveryMode: ContextDeliveryMode = ContextDeliveryMode.LIVE_NOTIFICATION
)

data class ContextThreadExpectation(
    val expectedBehavior: ContextExpectedBehavior,
    val expectsContextLink: Boolean,
    val expectedCardStatus: ContextExpectedStatus,
    val expectedType: CardType? = CardType.SCHEDULE,
    val expectedVenue: String? = null,
    val expectedDateIso: String? = null,
    val expectedTime24h: String? = null,
    val expectedPreviousVenue: String? = null,
    val expectedPreviousTime24h: String? = null,
    val expectedPreviousDateIso: String? = null,
    val expectedProposedHint: String? = null,
    val supportingMessageIndices: List<Int>,
    val expectedCandidateCount: Int = 0,
    val mustKeepExistingCardUnchanged: Boolean = false,
    val mustKeepFieldsBlank: Set<CardField> = emptySet(),
    val expectsAmbiguousTime: Boolean = false
)

data class ContextThreadFixture(
    val threadId: String,
    val split: ContextDatasetSplit,
    val subset: ContextDevSubset,
    val pattern: ContextScenarioPattern,
    val groupName: String,
    val subject: String,
    val secondaryGroupName: String? = null,
    val messages: List<ContextThreadMessage>,
    val arrivalOrder: List<Int>? = null,
    val userActions: List<ContextUserAction> = emptyList(),
    val expectation: ContextThreadExpectation
)

object ContextFixtureClock {
    val IST: ZoneId = ZoneId.of("Asia/Kolkata")

    fun ist(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0
    ): Long =
        ZonedDateTime.of(year, month, day, hour, minute, second, 0, IST)
            .toInstant()
            .toEpochMilli()
}
