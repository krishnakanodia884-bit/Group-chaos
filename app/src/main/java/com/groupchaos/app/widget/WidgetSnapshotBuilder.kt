package com.groupchaos.app.widget

import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.cards.DeadlineUrgencyGroup
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WidgetRowItem(
    val cardId: Long,
    val targetTab: String,
    val badgeText: String,
    val titleText: String,
    val metaText: String,
    val isUrgent: Boolean
)

data class WidgetSnapshot(
    val hideDetails: Boolean,
    val lastUpdatedText: String,
    val todayChangesCount: Int,
    val upcomingDeadlinesCount: Int,
    val rows: List<WidgetRowItem>,
    val emptySummary: String
)

/**
 * Pure Kotlin snapshot builder for the Group Chaos home screen widget.
 */
object WidgetSnapshotBuilder {

    const val MAX_ROWS = 4
    private const val TAB_TODAY = "TODAY"
    private const val TAB_DEADLINES = "DEADLINES"

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val DATE_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.US)

    private data class RankedWidgetCandidate(
        val urgencyRank: Int,
        val sortDate: String,
        val sortTime: String,
        val updatedAt: Long,
        val row: WidgetRowItem
    )

    fun build(
        cards: List<ScheduleCardWithHistory>,
        hideDetails: Boolean,
        lastUpdatedMillis: Long,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WidgetSnapshot {
        val lastUpdatedText = formatLastUpdated(lastUpdatedMillis, today, zoneId)
        val activeCards = cards.filter {
            it.card.mergedIntoCardId == null && it.card.status != CardStatus.DISMISSED.name
        }

        val candidates = mutableListOf<RankedWidgetCandidate>()
        var todayChangesCount = 0
        var upcomingDeadlinesCount = 0

        for (item in activeCards) {
            val card = item.card
            val eventDate = CardPresentationLogic.parseLocalDate(card.eventDate)
            val diffs = CardPresentationLogic.latestFieldDiffs(item, today)
            val updatedDate = Instant.ofEpochMilli(card.updatedAt).atZone(zoneId).toLocalDate()

            when (card.type) {
                CardType.SCHEDULE.name -> {
                    if (card.isCompleted) continue
                    val isCancelled = card.status == CardStatus.CANCELLED.name
                    val isNeedsReview = card.status == CardStatus.NEEDS_REVIEW.name
                    val hasShift = diffs.isNotEmpty()
                    val isTodayEvent = eventDate == today
                    val isActiveWindow = eventDate == null || !eventDate.isBefore(today) || updatedDate == today

                    val qualifies = isTodayEvent || ((isCancelled || hasShift || isNeedsReview) && isActiveWindow)
                    if (!qualifies) continue

                    todayChangesCount++

                    val isUrgent = isCancelled || isNeedsReview || hasShift
                    val urgencyRank = when {
                        isUrgent && (isTodayEvent || updatedDate == today || eventDate == null) -> 0
                        isUrgent -> 1
                        else -> 2 // normal today schedule
                    }

                    val badgeText = when {
                        isCancelled -> "Cancelled"
                        isNeedsReview -> "Review"
                        hasShift -> "Shifted"
                        card.status == CardStatus.UNCONFIRMED.name -> "Tentative"
                        isTodayEvent -> "Today"
                        else -> CardPresentationLogic.formatDateLabel(card.eventDate, today)
                    }

                    val titleText = card.title.trim().ifBlank { card.groupName }
                    val metaText = buildScheduleMeta(item, diffs, today)

                    candidates.add(
                        RankedWidgetCandidate(
                            urgencyRank = urgencyRank,
                            sortDate = card.eventDate ?: "9999-99-99",
                            sortTime = card.eventTime ?: "99:99",
                            updatedAt = card.updatedAt,
                            row = WidgetRowItem(
                                cardId = card.id,
                                targetTab = TAB_TODAY,
                                badgeText = badgeText,
                                titleText = titleText,
                                metaText = metaText,
                                isUrgent = isUrgent
                            )
                        )
                    )
                }

                CardType.DEADLINE.name -> {
                    if (card.isCompleted || card.status == CardStatus.CANCELLED.name) continue
                    upcomingDeadlinesCount++

                    val urgencyGroup = CardPresentationLogic.classifyDeadlineUrgency(card, today)
                    val isNeedsReview = card.status == CardStatus.NEEDS_REVIEW.name
                    val hasShift = diffs.isNotEmpty()
                    val isUrgent = urgencyGroup == DeadlineUrgencyGroup.OVERDUE ||
                        urgencyGroup == DeadlineUrgencyGroup.TODAY ||
                        isNeedsReview ||
                        hasShift

                    val urgencyRank = when {
                        urgencyGroup == DeadlineUrgencyGroup.OVERDUE -> 0
                        urgencyGroup == DeadlineUrgencyGroup.TODAY -> 0
                        hasShift || isNeedsReview -> 1
                        urgencyGroup == DeadlineUrgencyGroup.THIS_WEEK -> 3
                        else -> 4
                    }

                    val badgeText = when {
                        urgencyGroup == DeadlineUrgencyGroup.OVERDUE -> "Overdue"
                        urgencyGroup == DeadlineUrgencyGroup.TODAY -> "Due today"
                        isNeedsReview -> "Review"
                        hasShift -> "Shifted"
                        else -> "Deadline"
                    }

                    val titleText = card.title.trim().ifBlank { card.groupName }
                    val metaText = buildDeadlineMeta(item, today)

                    candidates.add(
                        RankedWidgetCandidate(
                            urgencyRank = urgencyRank,
                            sortDate = card.eventDate ?: "9999-99-99",
                            sortTime = card.eventTime ?: "99:99",
                            updatedAt = card.updatedAt,
                            row = WidgetRowItem(
                                cardId = card.id,
                                targetTab = TAB_DEADLINES,
                                badgeText = badgeText,
                                titleText = titleText,
                                metaText = metaText,
                                isUrgent = isUrgent
                            )
                        )
                    )
                }
            }
        }

        if (hideDetails) {
            val summary = if (todayChangesCount == 0 && upcomingDeadlinesCount == 0) {
                "Details hidden · No updates today or upcoming deadlines"
            } else {
                val updatesPart = pluralize(todayChangesCount, "update")
                val deadlinesPart = pluralize(upcomingDeadlinesCount, "upcoming deadline")
                "Details hidden · $updatesPart today, $deadlinesPart"
            }
            return WidgetSnapshot(
                hideDetails = true,
                lastUpdatedText = lastUpdatedText,
                todayChangesCount = todayChangesCount,
                upcomingDeadlinesCount = upcomingDeadlinesCount,
                rows = emptyList(),
                emptySummary = summary
            )
        }

        val sortedRows = candidates
            .sortedWith(
                compareBy<RankedWidgetCandidate> { it.urgencyRank }
                    .thenBy { it.sortDate }
                    .thenBy { it.sortTime }
                    .thenByDescending { it.updatedAt }
                    .thenBy { it.row.cardId }
            )
            .take(MAX_ROWS)
            .map { it.row }

        val emptySummary = if (sortedRows.isEmpty()) {
            "No schedule changes today or upcoming deadlines"
        } else {
            ""
        }

        return WidgetSnapshot(
            hideDetails = false,
            lastUpdatedText = lastUpdatedText,
            todayChangesCount = todayChangesCount,
            upcomingDeadlinesCount = upcomingDeadlinesCount,
            rows = sortedRows,
            emptySummary = emptySummary
        )
    }

    private fun buildScheduleMeta(
        item: ScheduleCardWithHistory,
        diffs: List<com.groupchaos.app.cards.FieldChangeDiff>,
        today: LocalDate
    ): String {
        val card = item.card
        val parts = mutableListOf<String>()
        if (!card.eventDate.isNullOrBlank()) {
            parts.add(CardPresentationLogic.formatDateLabel(card.eventDate, today))
        }
        val timeDiff = diffs.firstOrNull { it.field == CardField.TIME }
        if (timeDiff != null) {
            parts.add("${timeDiff.oldValue} → ${timeDiff.newValue}")
        } else if (!card.eventTime.isNullOrBlank()) {
            parts.add(CardPresentationLogic.formatTimeLabel(card.eventTime))
        }
        val venueDiff = diffs.firstOrNull { it.field == CardField.VENUE }
        if (venueDiff != null) {
            parts.add("${venueDiff.oldValue} → ${venueDiff.newValue}")
        } else if (!card.venue.isNullOrBlank()) {
            parts.add(card.venue.trim())
        }
        if (card.status == CardStatus.CANCELLED.name) {
            parts.add("Cancelled")
        }
        if (parts.isEmpty()) {
            parts.add(card.subject.trim().ifBlank { card.groupName })
        }
        return parts.joinToString(" · ")
    }

    private fun buildDeadlineMeta(
        item: ScheduleCardWithHistory,
        today: LocalDate
    ): String {
        val card = item.card
        val parts = mutableListOf<String>()
        if (!card.eventDate.isNullOrBlank()) {
            parts.add(CardPresentationLogic.formatDateLabel(card.eventDate, today))
        }
        if (!card.eventTime.isNullOrBlank()) {
            parts.add(CardPresentationLogic.formatTimeLabel(card.eventTime))
        }
        if (!card.venue.isNullOrBlank()) {
            parts.add(card.venue.trim())
        }
        if (parts.isEmpty()) {
            parts.add(card.subject.trim().ifBlank { card.groupName })
        }
        return parts.joinToString(" · ")
    }

    private fun formatLastUpdated(
        lastUpdatedMillis: Long,
        today: LocalDate,
        zoneId: ZoneId
    ): String {
        if (lastUpdatedMillis <= 0L) return "Not updated yet"
        val zoned = Instant.ofEpochMilli(lastUpdatedMillis).atZone(zoneId)
        val date = zoned.toLocalDate()
        return when (date) {
            today -> "Updated ${zoned.format(TIME_FMT)}"
            today.minusDays(1) -> "Updated Yesterday, ${zoned.format(TIME_FMT)}"
            else -> "Updated ${zoned.format(DATE_TIME_FMT)}"
        }
    }

    private fun pluralize(count: Int, singular: String): String {
        return if (count == 1) "1 $singular" else "$count ${singular}s"
    }
}
