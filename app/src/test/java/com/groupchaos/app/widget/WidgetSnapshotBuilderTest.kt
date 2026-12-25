package com.groupchaos.app.widget

import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetSnapshotBuilderTest {

    private val zoneId: ZoneId = ZoneId.of("UTC")
    private val today: LocalDate = LocalDate.of(2026, 4, 15)
    private val updatedAt645Pm: Long =
        LocalDateTime.of(2026, 4, 15, 18, 45).atZone(zoneId).toInstant().toEpochMilli()

    @Test
    fun buildsTodayChangesAndUpcomingDeadlinesSortedByUrgencyAndCappedAtFour() {
        val shiftedLab = ScheduleCardWithHistory(
            card = makeCard(
                id = 10L,
                type = CardType.SCHEDULE,
                title = "DBMS Lab",
                eventDate = "2026-04-15",
                eventTime = "11:15",
                venue = "CS-304",
                status = CardStatus.CONFIRMED,
                updatedAt = updatedAt645Pm
            ),
            history = listOf(
                CardHistoryEntity(
                    id = 1L,
                    cardId = 10L,
                    fieldChanged = CardField.TIME.name,
                    oldValue = "10:00",
                    newValue = "11:15",
                    sourceSender = "Prof Nair",
                    sourceTime = updatedAt645Pm,
                    sourceExcerpt = "Lab shifted to 11:15",
                    createdAt = updatedAt645Pm
                )
            )
        )
        val cancelledClass = ScheduleCardWithHistory(
            card = makeCard(
                id = 11L,
                type = CardType.SCHEDULE,
                title = "OS Lecture",
                eventDate = "2026-04-15",
                eventTime = "09:00",
                venue = "LT-2",
                status = CardStatus.CANCELLED,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val dueTodayDeadline = ScheduleCardWithHistory(
            card = makeCard(
                id = 12L,
                type = CardType.DEADLINE,
                title = "CN Lab Report",
                eventDate = "2026-04-15",
                eventTime = "23:59",
                status = CardStatus.CONFIRMED,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val normalTodayClass = ScheduleCardWithHistory(
            card = makeCard(
                id = 13L,
                type = CardType.SCHEDULE,
                title = "Maths Tutorial",
                eventDate = "2026-04-15",
                eventTime = "14:00",
                venue = "AB-102",
                status = CardStatus.CONFIRMED,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val nextWeekDeadline = ScheduleCardWithHistory(
            card = makeCard(
                id = 14L,
                type = CardType.DEADLINE,
                title = "AI Proposal",
                eventDate = "2026-04-19",
                eventTime = "18:00",
                status = CardStatus.CONFIRMED,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val completedDeadline = ScheduleCardWithHistory(
            card = makeCard(
                id = 15L,
                type = CardType.DEADLINE,
                title = "Done Assignment",
                eventDate = "2026-04-15",
                isCompleted = true,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val dismissedCard = ScheduleCardWithHistory(
            card = makeCard(
                id = 16L,
                type = CardType.SCHEDULE,
                title = "Dismissed Class",
                eventDate = "2026-04-15",
                status = CardStatus.DISMISSED,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )

        val snapshot = WidgetSnapshotBuilder.build(
            cards = listOf(
                nextWeekDeadline,
                normalTodayClass,
                completedDeadline,
                dismissedCard,
                shiftedLab,
                dueTodayDeadline,
                cancelledClass
            ),
            hideDetails = false,
            lastUpdatedMillis = updatedAt645Pm,
            today = today,
            zoneId = zoneId
        )

        assertFalse(snapshot.hideDetails)
        assertEquals("Updated 6:45 PM", snapshot.lastUpdatedText)
        assertEquals(3, snapshot.todayChangesCount)
        assertEquals(2, snapshot.upcomingDeadlinesCount)
        assertEquals(4, snapshot.rows.size)

        assertEquals(listOf(11L, 10L, 12L, 13L), snapshot.rows.map { it.cardId })
        assertEquals("TODAY", snapshot.rows[0].targetTab)
        assertEquals("Cancelled", snapshot.rows[0].badgeText)
        assertTrue(snapshot.rows[0].isUrgent)

        assertEquals("Shifted", snapshot.rows[1].badgeText)
        assertTrue(snapshot.rows[1].metaText.contains("10:00 AM → 11:15 AM"))
        assertTrue(snapshot.rows[1].isUrgent)

        assertEquals("DEADLINES", snapshot.rows[2].targetTab)
        assertEquals("Due today", snapshot.rows[2].badgeText)
        assertTrue(snapshot.rows[2].isUrgent)

        assertEquals("Today", snapshot.rows[3].badgeText)
        assertFalse(snapshot.rows[3].isUrgent)
    }

    @Test
    fun hideDetailsHidesAllRowsAndExposesZeroSensitiveStrings() {
        val secretSchedule = ScheduleCardWithHistory(
            card = makeCard(
                id = 20L,
                type = CardType.SCHEDULE,
                title = "Confidential Viva",
                eventDate = "2026-04-15",
                eventTime = "10:30",
                venue = "Secret Room 99",
                groupName = "Private Group Alpha",
                sourceSender = "Prof Secret",
                sourceExcerpt = "Secret excerpt text",
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val secretDeadline = ScheduleCardWithHistory(
            card = makeCard(
                id = 21L,
                type = CardType.DEADLINE,
                title = "Hidden Submission",
                eventDate = "2026-04-17",
                venue = "Portal X",
                groupName = "Private Group Beta",
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )

        val snapshot = WidgetSnapshotBuilder.build(
            cards = listOf(secretSchedule, secretDeadline),
            hideDetails = true,
            lastUpdatedMillis = updatedAt645Pm,
            today = today,
            zoneId = zoneId
        )

        assertTrue(snapshot.hideDetails)
        assertTrue(snapshot.rows.isEmpty())
        assertEquals(1, snapshot.todayChangesCount)
        assertEquals(1, snapshot.upcomingDeadlinesCount)
        assertEquals("Details hidden · 1 update today, 1 upcoming deadline", snapshot.emptySummary)
        assertFalse(snapshot.emptySummary.contains("Confidential"))
        assertFalse(snapshot.emptySummary.contains("Hidden Submission"))
        assertFalse(snapshot.emptySummary.contains("Secret Room"))
        assertFalse(snapshot.emptySummary.contains("Private Group"))
    }

    @Test
    fun formatsYesterdayAndUnsetTimestampsAndEmptyState() {
        val yesterdayMillis =
            LocalDateTime.of(2026, 4, 14, 9, 5).atZone(zoneId).toInstant().toEpochMilli()

        val yesterdaySnapshot = WidgetSnapshotBuilder.build(
            cards = emptyList(),
            hideDetails = false,
            lastUpdatedMillis = yesterdayMillis,
            today = today,
            zoneId = zoneId
        )
        assertEquals("Updated Yesterday, 9:05 AM", yesterdaySnapshot.lastUpdatedText)
        assertTrue(yesterdaySnapshot.rows.isEmpty())
        assertEquals("No schedule changes today or upcoming deadlines", yesterdaySnapshot.emptySummary)

        val unsetSnapshot = WidgetSnapshotBuilder.build(
            cards = emptyList(),
            hideDetails = false,
            lastUpdatedMillis = 0L,
            today = today,
            zoneId = zoneId
        )
        assertEquals("Not updated yet", unsetSnapshot.lastUpdatedText)
    }

    @Test
    fun includesUpcomingTomorrowShiftAndOverdueDeadlines() {
        val tomorrowShift = ScheduleCardWithHistory(
            card = makeCard(
                id = 30L,
                type = CardType.SCHEDULE,
                title = "Physics Seminar",
                eventDate = "2026-04-16",
                eventTime = "16:00",
                venue = "Auditorium",
                updatedAt = updatedAt645Pm
            ),
            history = listOf(
                CardHistoryEntity(
                    id = 5L,
                    cardId = 30L,
                    fieldChanged = CardField.VENUE.name,
                    oldValue = "Hall B",
                    newValue = "Auditorium",
                    sourceSender = "CR",
                    sourceTime = updatedAt645Pm,
                    sourceExcerpt = "Shifted to Auditorium",
                    createdAt = updatedAt645Pm
                )
            )
        )
        val overdueDeadline = ScheduleCardWithHistory(
            card = makeCard(
                id = 31L,
                type = CardType.DEADLINE,
                title = "OS Assignment 2",
                eventDate = "2026-04-14",
                eventTime = "23:59",
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )
        val mergedSchedule = ScheduleCardWithHistory(
            card = makeCard(
                id = 32L,
                type = CardType.SCHEDULE,
                title = "Merged Duplicate",
                eventDate = "2026-04-15",
                mergedIntoCardId = 10L,
                updatedAt = updatedAt645Pm
            ),
            history = emptyList()
        )

        val snapshot = WidgetSnapshotBuilder.build(
            cards = listOf(tomorrowShift, overdueDeadline, mergedSchedule),
            hideDetails = false,
            lastUpdatedMillis = updatedAt645Pm,
            today = today,
            zoneId = zoneId
        )

        assertEquals(1, snapshot.todayChangesCount)
        assertEquals(1, snapshot.upcomingDeadlinesCount)
        assertEquals(listOf(31L, 30L), snapshot.rows.map { it.cardId })
        assertEquals("Overdue", snapshot.rows[0].badgeText)
        assertEquals("Shifted", snapshot.rows[1].badgeText)
        assertTrue(snapshot.rows[1].metaText.contains("Hall B → Auditorium"))
    }

    private fun makeCard(
        id: Long,
        type: CardType,
        title: String,
        eventDate: String? = null,
        eventTime: String? = null,
        venue: String? = null,
        status: CardStatus = CardStatus.CONFIRMED,
        isCompleted: Boolean = false,
        mergedIntoCardId: Long? = null,
        groupName: String = "Test Group",
        sourceSender: String = "Tester",
        sourceExcerpt: String = "Sample excerpt",
        updatedAt: Long
    ) = ScheduleCardEntity(
        id = id,
        type = type.name,
        title = title,
        eventDate = eventDate,
        eventTime = eventTime,
        venue = venue,
        status = status.name,
        subject = "CS",
        groupId = 1L,
        groupName = groupName,
        confidence = CardConfidence.HIGH.name,
        isCompleted = isCompleted,
        sourceSender = sourceSender,
        sourceTime = updatedAt,
        sourceExcerpt = sourceExcerpt,
        mergedIntoCardId = mergedIntoCardId,
        createdAt = updatedAt,
        updatedAt = updatedAt
    )
}
