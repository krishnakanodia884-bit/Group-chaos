package com.groupchaos.app.calendar

import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class CalendarEligibility(
    val canAddToCalendar: Boolean,
    val disabledReason: String?
)

data class CalendarEventPayload(
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val location: String?,
    val description: String
)

data class CalendarStalenessState(
    val isOutdated: Boolean,
    val changedLabels: List<String>,
    val wasCancelled: Boolean,
    val summaryText: String?
)

/**
 * Pure Kotlin calendar eligibility, payload building, and snapshot staleness evaluation
 * for schedule and deadline cards. Keeps all domain logic framework-free.
 */
object CardCalendarLogic {

    const val SCHEDULE_DURATION_MINUTES = 60L
    const val DEADLINE_DURATION_MINUTES = 30L

    private val FLEX_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)
    private val DISPLAY_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun evaluateEligibility(card: ScheduleCardEntity): CalendarEligibility {
        if (card.status == CardStatus.CANCELLED.name) {
            return CalendarEligibility(canAddToCalendar = false, disabledReason = "Cancelled")
        }
        if (card.status == CardStatus.DISMISSED.name) {
            return CalendarEligibility(canAddToCalendar = false, disabledReason = "Dismissed")
        }
        if (card.mergedIntoCardId != null) {
            return CalendarEligibility(canAddToCalendar = false, disabledReason = "Merged")
        }
        if (card.status == CardStatus.NEEDS_REVIEW.name) {
            return CalendarEligibility(canAddToCalendar = false, disabledReason = "Confirm card first")
        }

        val parsedDate = CardPresentationLogic.parseLocalDate(card.eventDate)
        val parsedTime = parseLocalTime(card.eventTime)
        if (card.status == CardStatus.UNCONFIRMED.name || parsedDate == null || parsedTime == null) {
            return CalendarEligibility(
                canAddToCalendar = false,
                disabledReason = "Confirm date & time first"
            )
        }
        if (card.status != CardStatus.CONFIRMED.name) {
            return CalendarEligibility(canAddToCalendar = false, disabledReason = "Confirm card first")
        }

        return CalendarEligibility(canAddToCalendar = true, disabledReason = null)
    }

    fun buildEventPayload(
        card: ScheduleCardEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CalendarEventPayload? {
        if (!evaluateEligibility(card).canAddToCalendar) return null
        val date = CardPresentationLogic.parseLocalDate(card.eventDate) ?: return null
        val time = parseLocalTime(card.eventTime) ?: return null

        val startZoned = ZonedDateTime.of(date, time, zoneId)
        val durationMinutes = if (card.type == CardType.DEADLINE.name) {
            DEADLINE_DURATION_MINUTES
        } else {
            SCHEDULE_DURATION_MINUTES
        }
        val endZoned = startZoned.plusMinutes(durationMinutes)

        return CalendarEventPayload(
            title = formatEventTitle(
                title = card.title,
                subject = card.subject,
                groupName = card.groupName
            ),
            beginMillis = startZoned.toInstant().toEpochMilli(),
            endMillis = endZoned.toInstant().toEpochMilli(),
            location = normalizeNullable(card.venue),
            description = buildEventDescription(card)
        )
    }

    fun evaluateStaleness(
        card: ScheduleCardEntity,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): CalendarStalenessState {
        if (card.calendarAddedAt == null) {
            return CalendarStalenessState(
                isOutdated = false,
                changedLabels = emptyList(),
                wasCancelled = false,
                summaryText = null
            )
        }

        val currentStatus = card.status.trim().uppercase(Locale.US)
        val snapshotStatus = card.calendarSnapshotStatus?.trim()?.uppercase(Locale.US).orEmpty()
        val wasCancelled = currentStatus == CardStatus.CANCELLED.name &&
            snapshotStatus != CardStatus.CANCELLED.name

        val changedLabels = mutableListOf<String>()

        if (wasCancelled) {
            changedLabels.add("Cancelled")
        } else if (currentStatus != snapshotStatus) {
            val statusLabel = CardPresentationLogic.formatFieldValue(CardField.STATUS, currentStatus, today)
            changedLabels.add("Status -> $statusLabel")
        }

        if (!sameDate(card.eventDate, card.calendarSnapshotDate)) {
            val currentDate = normalizeNullable(card.eventDate)
            val label = if (currentDate != null) {
                "Date -> ${CardPresentationLogic.formatDateLabel(currentDate, today)}"
            } else {
                "Date -> Unconfirmed"
            }
            changedLabels.add(label)
        }

        if (!sameTime(card.eventTime, card.calendarSnapshotTime)) {
            val currentTime = normalizeNullable(card.eventTime)
            val label = if (currentTime != null) {
                "Time -> ${formatDisplayTime(currentTime)}"
            } else {
                "Time -> Unconfirmed"
            }
            changedLabels.add(label)
        }

        val currentVenue = normalizeNullable(card.venue)
        val snapshotVenue = normalizeNullable(card.calendarSnapshotVenue)
        if (currentVenue != snapshotVenue) {
            val label = if (currentVenue != null) {
                "Venue -> $currentVenue"
            } else {
                "Venue removed"
            }
            changedLabels.add(label)
        }

        val currentTitle = card.title.trim()
        val snapshotTitle = card.calendarSnapshotTitle?.trim().orEmpty()
        if (currentTitle != snapshotTitle) {
            changedLabels.add("Title")
        }

        if (changedLabels.isEmpty()) {
            return CalendarStalenessState(
                isOutdated = false,
                changedLabels = emptyList(),
                wasCancelled = false,
                summaryText = null
            )
        }

        val summaryText = if (wasCancelled) {
            val extraChanges = changedLabels.drop(1)
            if (extraChanges.isEmpty()) {
                "Event was cancelled"
            } else {
                "Event was cancelled (${extraChanges.joinToString(", ")})"
            }
        } else {
            "Updated: ${changedLabels.joinToString(" · ")}"
        }

        return CalendarStalenessState(
            isOutdated = true,
            changedLabels = changedLabels,
            wasCancelled = wasCancelled,
            summaryText = summaryText
        )
    }

    internal fun parseLocalTime(time24h: String?): LocalTime? {
        if (time24h.isNullOrBlank()) return null
        val trimmed = time24h.trim()
        return runCatching { LocalTime.parse(trimmed) }.getOrNull()
            ?: runCatching { LocalTime.parse(trimmed, FLEX_TIME_FMT) }.getOrNull()
    }

    private fun formatEventTitle(title: String, subject: String, groupName: String): String {
        val cleanTitle = title.trim().ifEmpty { groupName.trim().ifEmpty { "Class update" } }
        val cleanSubject = subject.trim()
        if (cleanSubject.isEmpty()) return cleanTitle

        if (cleanTitle.startsWith("[$cleanSubject]", ignoreCase = true)) {
            return cleanTitle
        }
        if (cleanTitle.equals(cleanSubject, ignoreCase = true)) {
            return cleanTitle
        }
        val lowerTitle = cleanTitle.lowercase(Locale.US)
        val lowerSubject = cleanSubject.lowercase(Locale.US)
        if (lowerTitle.startsWith("$lowerSubject ") ||
            lowerTitle.startsWith("$lowerSubject:") ||
            lowerTitle.startsWith("$lowerSubject-")
        ) {
            return cleanTitle
        }
        return "[$cleanSubject] $cleanTitle"
    }

    private fun buildEventDescription(card: ScheduleCardEntity): String {
        val lines = buildList {
            val group = card.groupName.trim()
            val subject = card.subject.trim()
            val sender = card.sourceSender.trim()
            val excerpt = card.sourceExcerpt.trim()

            if (group.isNotEmpty()) add("Group: $group")
            if (subject.isNotEmpty()) add("Subject: $subject")
            if (sender.isNotEmpty()) add("From: $sender")
            if (excerpt.isNotEmpty()) add("Note: $excerpt")
        }
        return lines.joinToString(separator = "\n").ifEmpty { "Offline schedule card from Group Chaos" }
    }

    private fun normalizeNullable(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }

    private fun sameDate(a: String?, b: String?): Boolean {
        val normA = normalizeNullable(a)
        val normB = normalizeNullable(b)
        if (normA == normB) return true
        val parsedA = CardPresentationLogic.parseLocalDate(normA)
        val parsedB = CardPresentationLogic.parseLocalDate(normB)
        return parsedA != null && parsedA == parsedB
    }

    private fun sameTime(a: String?, b: String?): Boolean {
        val normA = normalizeNullable(a)
        val normB = normalizeNullable(b)
        if (normA == normB) return true
        val parsedA = parseLocalTime(normA)
        val parsedB = parseLocalTime(normB)
        return parsedA != null && parsedA == parsedB
    }

    private fun formatDisplayTime(time24h: String): String {
        val parsed = parseLocalTime(time24h) ?: return time24h.trim()
        return parsed.format(DISPLAY_TIME_FMT)
    }
}
