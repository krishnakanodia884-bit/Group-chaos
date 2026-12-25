package com.groupchaos.app.cards

import java.time.ZoneId
import java.time.ZonedDateTime

enum class DatasetSplit {
    DEV,
    HOLDOUT
}

enum class ThreadCategory {
    SCHEDULE_CREATE,
    DEADLINE_CREATE,
    SCHEDULE_CHANGE,
    VENUE_CHANGE,
    DEADLINE_EXTEND,
    CANCELLATION,
    NO_CARD_JOKE,
    NO_CARD_QUESTION,
    NO_CARD_NOISE,
    UNCLEAR_AMBIGUOUS,
    MULTI_CARD_AMBIGUITY
}

enum class ExpectedCardType {
    SCHEDULE,
    DEADLINE
}

enum class ExpectedCardStatus {
    CONFIRMED,
    UNCONFIRMED,
    CANCELLED,
    NEEDS_REVIEW
}

enum class ExpectedReconcileAction {
    NONE,
    CREATE,
    UPDATE,
    CANCEL,
    ASK_USER_REVIEW
}

data class ExpectedCardOutcome(
    val stableCardKey: String,
    val action: ExpectedReconcileAction,
    val type: ExpectedCardType,
    val titleKeyword: String,
    val dateIso: String?,
    val time24hOrDisplay: String?,
    val venue: String?,
    val status: ExpectedCardStatus,
    val expectedPreviousDateIso: String? = null,
    val expectedPreviousTime: String? = null,
    val expectedPreviousVenue: String? = null,
    val requiresAmbiguousTimeFlag: Boolean = false,
    val asksUserCandidateCount: Int = 0
)

data class ThreadMessageFixture(
    val id: String,
    val threadId: String,
    val groupName: String,
    val subject: String,
    val sender: String,
    val text: String,
    val sentAtMillis: Long,
    val category: ThreadCategory,
    val expectedOutcome: ExpectedCardOutcome?
)

data class ThreadFixture(
    val threadId: String,
    val split: DatasetSplit,
    val groupName: String,
    val subject: String,
    val messages: List<ThreadMessageFixture>
)

object Phase3FixtureClock {
    val IST: ZoneId = ZoneId.of("Asia/Kolkata")

    fun ist(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, IST)
            .toInstant()
            .toEpochMilli()
}
