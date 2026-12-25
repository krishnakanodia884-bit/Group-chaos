package com.groupchaos.app.cards

import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DeadlineUrgencyGroup(val label: String) {
    OVERDUE("Overdue"),
    TODAY("Due today"),
    THIS_WEEK("This week"),
    LATER("Later"),
    COMPLETED("Done")
}

data class FieldChangeDiff(
    val field: CardField,
    val fieldLabel: String,
    val oldValue: String,
    val newValue: String,
    val sender: String,
    val timestamp: Long,
    val excerpt: String,
    val changedByUser: Boolean
)

/**
 * Pure Kotlin presentation formatting and urgency bucketing for Today, Deadlines, Review, and Side Panel.
 */
object CardPresentationLogic {

    private val DISPLAY_DATE_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)
    private val DISPLAY_TIME_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun parseLocalDate(dateIso: String?): LocalDate? {
        if (dateIso.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
    }

    fun formatDateLabel(
        dateIso: String?,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): String {
        val parsed = parseLocalDate(dateIso) ?: return "Date unconfirmed"
        return when (parsed) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            today.minusDays(1) -> "Yesterday"
            else -> parsed.format(DISPLAY_DATE_FMT)
        }
    }

    fun formatTimeLabel(time24h: String?): String {
        if (time24h.isNullOrBlank()) return "Time unconfirmed"
        val parsed = runCatching { LocalTime.parse(time24h.trim()) }.getOrNull()
            ?: return time24h.trim()
        return parsed.format(DISPLAY_TIME_FMT)
    }

    fun classifyDeadlineUrgency(
        card: ScheduleCardEntity,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): DeadlineUrgencyGroup {
        if (card.isCompleted || card.status == CardStatus.DISMISSED.name) {
            return DeadlineUrgencyGroup.COMPLETED
        }
        val date = parseLocalDate(card.eventDate) ?: return DeadlineUrgencyGroup.LATER
        return when {
            date.isBefore(today) -> DeadlineUrgencyGroup.OVERDUE
            date == today -> DeadlineUrgencyGroup.TODAY
            !date.isAfter(today.plusDays(7)) -> DeadlineUrgencyGroup.THIS_WEEK
            else -> DeadlineUrgencyGroup.LATER
        }
    }

    fun latestFieldDiffs(
        cardWithHistory: ScheduleCardWithHistory,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): List<FieldChangeDiff> {
        val diffs = mutableListOf<FieldChangeDiff>()
        val seenFields = mutableSetOf<CardField>()
        val sortedHistory = cardWithHistory.history.sortedWith(
            compareByDescending<CardHistoryEntity> { it.createdAt }
                .thenByDescending { it.id }
        )

        for (entry in sortedHistory) {
            val field = CardField.entries.firstOrNull { it.name == entry.fieldChanged } ?: continue
            if (field !in setOf(CardField.DATE, CardField.TIME, CardField.VENUE, CardField.STATUS)) continue
            if (!seenFields.add(field)) continue
            val oldRaw = entry.oldValue
            val newRaw = entry.newValue
            if (oldRaw.isNullOrBlank() || newRaw.isNullOrBlank() || oldRaw == newRaw) continue
            // Hide internal transition UNCONFIRMED -> CONFIRMED if time/venue already carries the value change
            if (field == CardField.STATUS && oldRaw == CardStatus.UNCONFIRMED.name && newRaw == CardStatus.CONFIRMED.name) {
                continue
            }

            diffs.add(
                FieldChangeDiff(
                    field = field,
                    fieldLabel = when (field) {
                        CardField.DATE -> "Date"
                        CardField.TIME -> "Time"
                        CardField.VENUE -> "Venue"
                        CardField.STATUS -> "Status"
                        else -> field.name
                    },
                    oldValue = formatFieldValue(field, oldRaw, today),
                    newValue = formatFieldValue(field, newRaw, today),
                    sender = entry.sourceSender,
                    timestamp = entry.sourceTime,
                    excerpt = entry.sourceExcerpt,
                    changedByUser = entry.changedByUser
                )
            )
        }
        return diffs
    }

    fun sortTodayCards(
        cards: List<ScheduleCardWithHistory>,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): List<ScheduleCardWithHistory> {
        return cards
            .filter {
                it.card.mergedIntoCardId == null &&
                    it.card.status != CardStatus.DISMISSED.name &&
                    it.card.type == CardType.SCHEDULE.name
            }
            .sortedWith(
                compareBy<ScheduleCardWithHistory> { item ->
                    when (item.card.status) {
                        CardStatus.NEEDS_REVIEW.name -> 0
                        CardStatus.UNCONFIRMED.name -> 1
                        CardStatus.CANCELLED.name -> 2
                        else -> 3
                    }
                }.thenBy { item ->
                    val d = parseLocalDate(item.card.eventDate)
                    when {
                        d == null -> 2
                        d == today -> 0
                        d.isAfter(today) -> 1
                        else -> 3
                    }
                }.thenBy { item ->
                    item.card.eventDate ?: "9999-99-99"
                }.thenBy { item ->
                    item.card.eventTime ?: "99:99"
                }.thenByDescending { it.card.updatedAt }
            )
    }

    fun sortDeadlines(
        cards: List<ScheduleCardWithHistory>,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): List<Pair<DeadlineUrgencyGroup, List<ScheduleCardWithHistory>>> {
        val deadlines = cards.filter {
            it.card.mergedIntoCardId == null &&
                it.card.status != CardStatus.DISMISSED.name &&
                it.card.type == CardType.DEADLINE.name
        }
        val grouped = deadlines.groupBy { classifyDeadlineUrgency(it.card, today) }
        return DeadlineUrgencyGroup.entries.mapNotNull { bucket ->
            val list = grouped[bucket].orEmpty()
            if (list.isEmpty()) {
                null
            } else {
                bucket to list.sortedWith(
                    compareBy<ScheduleCardWithHistory> { it.card.eventDate ?: "9999-99-99" }
                        .thenBy { it.card.eventTime ?: "99:99" }
                        .thenByDescending { it.card.updatedAt }
                )
            }
        }
    }

    fun formatFieldValue(field: CardField, raw: String, today: LocalDate): String =
        when (field) {
            CardField.DATE -> formatDateLabel(raw, today)
            CardField.TIME -> formatTimeLabel(raw)
            CardField.STATUS -> raw.lowercase(Locale.US).replace('_', ' ')
                .replaceFirstChar { it.titlecase(Locale.US) }
            else -> raw
        }

    fun todayLocalDate(nowMillis: Long = System.currentTimeMillis()): LocalDate =
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
}
