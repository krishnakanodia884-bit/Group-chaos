package com.groupchaos.app.cards

import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CardPresentationLogicTest {

    @Test
    fun classifiesDeadlinesIntoUrgencyGroupsAndFormatsDatesAndTimes() {
        val today = LocalDate.of(2026, 3, 12)

        assertEquals("Today", CardPresentationLogic.formatDateLabel("2026-03-12", today))
        assertEquals("Tomorrow", CardPresentationLogic.formatDateLabel("2026-03-13", today))
        assertEquals("Sat, 14 Mar", CardPresentationLogic.formatDateLabel("2026-03-14", today))
        assertEquals("Date unconfirmed", CardPresentationLogic.formatDateLabel(null, today))
        assertEquals("2:15 PM", CardPresentationLogic.formatTimeLabel("14:15"))
        assertEquals("Time unconfirmed", CardPresentationLogic.formatTimeLabel(null))

        val overdue = deadlineCard(1L, "2026-03-11", isCompleted = false)
        val dueToday = deadlineCard(2L, "2026-03-12", isCompleted = false)
        val dueWeek = deadlineCard(3L, "2026-03-18", isCompleted = false)
        val later = deadlineCard(4L, "2026-03-25", isCompleted = false)
        val done = deadlineCard(5L, "2026-03-11", isCompleted = true)

        assertEquals(DeadlineUrgencyGroup.OVERDUE, CardPresentationLogic.classifyDeadlineUrgency(overdue, today))
        assertEquals(DeadlineUrgencyGroup.TODAY, CardPresentationLogic.classifyDeadlineUrgency(dueToday, today))
        assertEquals(DeadlineUrgencyGroup.THIS_WEEK, CardPresentationLogic.classifyDeadlineUrgency(dueWeek, today))
        assertEquals(DeadlineUrgencyGroup.LATER, CardPresentationLogic.classifyDeadlineUrgency(later, today))
        assertEquals(DeadlineUrgencyGroup.COMPLETED, CardPresentationLogic.classifyDeadlineUrgency(done, today))
    }

    @Test
    fun extractsLatestOldToNewDiffsForRevisionTicket() {
        val today = LocalDate.of(2026, 3, 9)
        val card = ScheduleCardEntity(
            id = 1L,
            type = CardType.SCHEDULE.name,
            title = "DBMS lab",
            eventDate = "2026-03-10",
            eventTime = "11:15",
            venue = "CS-304",
            status = CardStatus.CONFIRMED.name,
            subject = "DBMS",
            groupId = 1L,
            groupName = "DBMS Lab",
            confidence = CardConfidence.HIGH.name,
            sourceSender = "Prof Nair",
            sourceTime = 1_700_000_500_000L,
            sourceExcerpt = "Shifted to 11:15 AM CS-304",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_500_000L
        )
        val withHistory = ScheduleCardWithHistory(
            card = card,
            history = listOf(
                CardHistoryEntity(
                    id = 10L,
                    cardId = 1L,
                    fieldChanged = CardField.TIME.name,
                    oldValue = "10:00",
                    newValue = "11:15",
                    sourceSender = "Prof Nair",
                    sourceTime = 1_700_000_500_000L,
                    sourceExcerpt = "Shifted to 11:15 AM",
                    createdAt = 1_700_000_500_000L
                ),
                CardHistoryEntity(
                    id = 11L,
                    cardId = 1L,
                    fieldChanged = CardField.VENUE.name,
                    oldValue = "LT-2",
                    newValue = "CS-304",
                    sourceSender = "Prof Nair",
                    sourceTime = 1_700_000_500_000L,
                    sourceExcerpt = "LT-2 ki jagah CS-304",
                    createdAt = 1_700_000_500_000L
                )
            )
        )

        val diffs = CardPresentationLogic.latestFieldDiffs(withHistory, today)
        assertEquals(2, diffs.size)
        assertEquals("LT-2", diffs.first { it.field == CardField.VENUE }.oldValue)
        assertEquals("CS-304", diffs.first { it.field == CardField.VENUE }.newValue)
        assertEquals("10:00 AM", diffs.first { it.field == CardField.TIME }.oldValue)
        assertEquals("11:15 AM", diffs.first { it.field == CardField.TIME }.newValue)
    }

    private fun deadlineCard(id: Long, dateIso: String, isCompleted: Boolean) = ScheduleCardEntity(
        id = id,
        type = CardType.DEADLINE.name,
        title = "Assg $id",
        eventDate = dateIso,
        eventTime = "23:59",
        venue = null,
        status = CardStatus.CONFIRMED.name,
        subject = "CN",
        groupId = 1L,
        groupName = "CN",
        confidence = CardConfidence.HIGH.name,
        isCompleted = isCompleted,
        sourceSender = "Prof",
        sourceTime = 1L,
        sourceExcerpt = "Submit",
        createdAt = 1L,
        updatedAt = 1L
    )
}
