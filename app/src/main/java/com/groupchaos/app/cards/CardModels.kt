package com.groupchaos.app.cards

import com.groupchaos.app.data.db.ScheduleCardEntity

enum class CardType {
    SCHEDULE,
    DEADLINE
}

enum class CardStatus {
    CONFIRMED,
    UNCONFIRMED,
    CANCELLED,
    NEEDS_REVIEW,
    DISMISSED
}

enum class CardConfidence {
    HIGH,
    MEDIUM,
    LOW
}

enum class CardField {
    CREATED,
    TYPE,
    TITLE,
    DATE,
    TIME,
    VENUE,
    STATUS,
    COMPLETED,
    MERGED
}

/**
 * Normalizes and truncates stored card source excerpts to at most [MAX_EXCERPT_LENGTH]
 * characters so full message text is never retained beyond the 72-hour raw message window.
 */
object CardExcerptFormatter {
    const val MAX_EXCERPT_LENGTH = 120

    fun format(rawText: String): String {
        val collapsed = rawText
            .replace('\u200E', ' ')
            .replace('\u200F', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (collapsed.length <= MAX_EXCERPT_LENGTH) return collapsed
        return collapsed.take(MAX_EXCERPT_LENGTH - 1).trimEnd() + "…"
    }

    fun parseEditedFields(raw: String): Set<CardField> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { token ->
                val trimmed = token.trim()
                CardField.entries.firstOrNull { it.name == trimmed }
            }
            .toSet()
    }

    fun serializeEditedFields(fields: Set<CardField>): String =
        fields.map { it.name }.sorted().joinToString(",")

    fun parseCandidateIds(raw: String): List<Long> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .distinct()
    }

    fun serializeCandidateIds(ids: List<Long>): String =
        ids.distinct().joinToString(",")
}

data class CardActionUndoSnapshot(
    val actionLabel: String,
    val previousCards: List<ScheduleCardEntity>,
    val insertedHistoryIds: List<Long>
)
