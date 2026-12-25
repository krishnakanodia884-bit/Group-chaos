package com.groupchaos.app.search

import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.search.OfflineSearchEngine.SearchResultItem
import com.groupchaos.app.vault.VaultItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class OfflineSearchEngineTest {

    private val zoneId = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 3, 12) // Thursday

    @Test
    fun blankAndFillerOnlyQueriesReturnEmptyList() {
        val cards = listOf(scheduleCard(id = 1L, title = "DBMS Lab", eventDate = "2026-03-13"))
        val vault = listOf(vaultItem(id = 1L, type = VaultItemType.FILE, value = "Notes.pdf"))

        assertTrue(OfflineSearchEngine.search("", cards, vault, today, zoneId).isEmpty())
        assertTrue(OfflineSearchEngine.search("   ", cards, vault, today, zoneId).isEmpty())
        assertTrue(OfflineSearchEngine.search("ki ka ke me for the", cards, vault, today, zoneId).isEmpty())
    }

    @Test
    fun resolvesHinglishRelativeDatesAndStripsFillers() {
        val tomorrowLab = scheduleCard(
            id = 1L,
            title = "DBMS Lab",
            subject = "DBMS",
            eventDate = "2026-03-13",
            eventTime = "14:00",
            venue = "Lab 3",
            sourceSender = "Prof Nair",
            groupName = "DBMS Lab"
        )
        val todayClass = scheduleCard(
            id = 2L,
            title = "OS Lecture",
            subject = "OS",
            eventDate = "2026-03-12",
            eventTime = "10:00",
            venue = "LH-2",
            sourceSender = "CR Rohan",
            groupName = "CS301"
        )
        val parsoQuiz = scheduleCard(
            id = 3L,
            title = "CN Quiz 2",
            subject = "CN",
            eventDate = "2026-03-14",
            eventTime = "09:30",
            venue = "Room 204",
            sourceSender = "Prof Mehta",
            groupName = "CN Section A"
        )
        val allCards = listOf(tomorrowLab, todayClass, parsoQuiz)

        val kalLabHits = OfflineSearchEngine.search("kal ki lab", allCards, emptyList(), today, zoneId)
        assertEquals(1, kalLabHits.size)
        val labHit = kalLabHits.first() as SearchResultItem.CardHit
        assertEquals(1L, labHit.cardWithHistory.card.id)
        assertEquals("Tomorrow · 2:00 PM · Lab 3", labHit.answerText)
        assertEquals("From Prof Nair in DBMS Lab", labHit.sourceText)

        val aajClassHits = OfflineSearchEngine.search("aaj ki class", allCards, emptyList(), today, zoneId)
        assertEquals(1, aajClassHits.size)
        val classHit = aajClassHits.first() as SearchResultItem.CardHit
        assertEquals(2L, classHit.cardWithHistory.card.id)
        assertEquals("Today · 10:00 AM · LH-2", classHit.answerText)

        val parsoQuizHits = OfflineSearchEngine.search("parso quiz", allCards, emptyList(), today, zoneId)
        assertEquals(1, parsoQuizHits.size)
        val quizHit = parsoQuizHits.first() as SearchResultItem.CardHit
        assertEquals(3L, quizHit.cardWithHistory.card.id)
        assertTrue(quizHit.answerText.contains("Sat, 14 Mar"))
        assertTrue(quizHit.answerText.contains("9:30 AM"))
    }

    @Test
    fun resolvesDeadlinesWeekdaysExplicitDatesAndVenues() {
        val dbmsDeadline = deadlineCard(
            id = 10L,
            title = "DBMS Lab Record",
            subject = "DBMS",
            eventDate = "2026-03-13",
            eventTime = "23:59",
            sourceSender = "Prof Nair",
            groupName = "DBMS Lab"
        )
        val cs301Class = scheduleCard(
            id = 11L,
            title = "CS301 Lecture",
            subject = "CS301",
            eventDate = "2026-03-13", // Friday
            eventTime = "11:00",
            venue = "LT-1",
            sourceSender = "Prof Rao",
            groupName = "CS301"
        )
        val fridayLab = scheduleCard(
            id = 12L,
            title = "Embedded Lab",
            subject = "ES",
            eventDate = "2026-03-13", // Friday
            eventTime = "15:00",
            venue = "Hardware Lab 2",
            sourceSender = "TA Priya",
            groupName = "Embedded Systems"
        )
        val monthDateCard = deadlineCard(
            id = 13L,
            title = "Project Proposal",
            subject = "SE",
            eventDate = "2026-03-20",
            eventTime = "17:00",
            sourceSender = "Dr Sen",
            groupName = "SE Batch"
        )
        val cards = listOf(dbmsDeadline, cs301Class, fridayLab, monthDateCard)

        val deadlineHits = OfflineSearchEngine.search("DBMS deadline", cards, emptyList(), today, zoneId)
        assertEquals(1, deadlineHits.size)
        val dHit = deadlineHits.first() as SearchResultItem.CardHit
        assertEquals(10L, dHit.cardWithHistory.card.id)
        assertEquals("Due Tomorrow · 11:59 PM", dHit.answerText)

        val venueHits = OfflineSearchEngine.search("CS301 venue", cards, emptyList(), today, zoneId)
        assertEquals(1, venueHits.size)
        val vHit = venueHits.first() as SearchResultItem.CardHit
        assertEquals(11L, vHit.cardWithHistory.card.id)
        assertTrue(vHit.answerText.contains("LT-1"))

        val fridayLabHits = OfflineSearchEngine.search("Friday lab", cards, emptyList(), today, zoneId)
        assertEquals(1, fridayLabHits.size)
        assertEquals(12L, (fridayLabHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)

        val dmyHits = OfflineSearchEngine.search("20/03", cards, emptyList(), today, zoneId)
        assertEquals(1, dmyHits.size)
        assertEquals(13L, (dmyHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)

        val monthHits = OfflineSearchEngine.search("20 March", cards, emptyList(), today, zoneId)
        assertEquals(1, monthHits.size)
        assertEquals(13L, (monthHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)
    }

    @Test
    fun excludesMergedAndDismissedCardsAndSurfacesCancelledCards() {
        val mergedCard = scheduleCard(
            id = 20L,
            title = "DBMS Lab Duplicate",
            subject = "DBMS",
            eventDate = "2026-03-13",
            mergedIntoCardId = 22L
        )
        val dismissedCard = scheduleCard(
            id = 21L,
            title = "DBMS Lab Noise",
            subject = "DBMS",
            eventDate = "2026-03-13",
            status = CardStatus.DISMISSED
        )
        val cancelledCard = scheduleCard(
            id = 22L,
            title = "DBMS Lab",
            subject = "DBMS",
            eventDate = "2026-03-13",
            eventTime = "14:00",
            status = CardStatus.CANCELLED
        )
        val cards = listOf(mergedCard, dismissedCard, cancelledCard)

        val dbmsHits = OfflineSearchEngine.search("DBMS", cards, emptyList(), today, zoneId)
        assertEquals(1, dbmsHits.size)
        val hit = dbmsHits.first() as SearchResultItem.CardHit
        assertEquals(22L, hit.cardWithHistory.card.id)
        assertTrue(hit.answerText.startsWith("Cancelled"))

        val cancelledHits = OfflineSearchEngine.search("cancelled", cards, emptyList(), today, zoneId)
        assertEquals(1, cancelledHits.size)
        assertEquals(22L, (cancelledHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)
    }

    @Test
    fun searchesVaultItemsAcrossUrlFilenameGroupSenderDisplayNameAndOcrFlags() {
        val pdfFile = vaultItem(
            id = 100L,
            type = VaultItemType.FILE,
            value = "DBMS_Assignment_3.pdf",
            groupName = "DBMS Lab",
            sender = "Prof Nair",
            timestamp = 1_700_000_200_000L
        )
        val formLink = vaultItem(
            id = 101L,
            type = VaultItemType.LINK,
            value = "https://forms.gle/labSlotChoice",
            groupName = "CS301",
            sender = "CR Rohan",
            timestamp = 1_700_000_300_000L
        )
        val photoTimetable = vaultItem(
            id = 102L,
            type = VaultItemType.PHOTO,
            value = "Photo",
            groupName = "Batch 2026",
            sender = "Admin",
            matchedUri = "content://media/external/images/media/42",
            matchedDisplayName = "IMG_Sem6_Timetable.jpg",
            ocrFlags = "Timetable,Exam",
            timestamp = 1_700_000_400_000L
        )
        val vault = listOf(pdfFile, formLink, photoTimetable)

        val pdfHits = OfflineSearchEngine.search("assignment pdf", emptyList(), vault, today, zoneId)
        assertEquals(1, pdfHits.size)
        val hit1 = pdfHits.first() as SearchResultItem.VaultHit
        assertEquals(100L, hit1.item.id)
        assertEquals("DBMS_Assignment_3.pdf", hit1.answerText)
        assertEquals("From Prof Nair in DBMS Lab", hit1.sourceText)

        val ocrHits = OfflineSearchEngine.search("timetable", emptyList(), vault, today, zoneId)
        assertEquals(1, ocrHits.size)
        val hit2 = ocrHits.first() as SearchResultItem.VaultHit
        assertEquals(102L, hit2.item.id)
        assertTrue(hit2.answerText.contains("IMG_Sem6_Timetable.jpg"))
        assertTrue(hit2.answerText.contains("Timetable"))

        val linkHits = OfflineSearchEngine.search("Rohan link", emptyList(), vault, today, zoneId)
        assertEquals(1, linkHits.size)
        assertEquals(101L, (linkHits.first() as SearchResultItem.VaultHit).item.id)
    }

    @Test
    fun avoidsFalseSubstringsForShortTokensAndMatchesHistoryExcerpts() {
        val postponedCn = scheduleCard(
            id = 30L,
            title = "Postponed CN Lab",
            subject = "CN",
            eventDate = "2026-03-14",
            sourceExcerpt = "Postponed CN Lab"
        )
        val osWithHistory = ScheduleCardWithHistory(
            card = scheduleCard(
                id = 31L,
                title = "OS Lecture",
                subject = "OS",
                eventDate = "2026-03-13",
                eventTime = "11:00",
                venue = "CS-304"
            ).card,
            history = listOf(
                CardHistoryEntity(
                    id = 500L,
                    cardId = 31L,
                    fieldChanged = CardField.VENUE.name,
                    oldValue = "LT-2",
                    newValue = "CS-304",
                    sourceSender = "Prof Verma",
                    sourceTime = 1_700_000_000_000L,
                    sourceExcerpt = "LT-2 ki jagah CS-304",
                    createdAt = 1_700_000_000_000L
                )
            )
        )

        val osHits = OfflineSearchEngine.search("OS", listOf(postponedCn, osWithHistory), emptyList(), today, zoneId)
        assertEquals(1, osHits.size)
        assertEquals(31L, (osHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)

        val oldVenueHits = OfflineSearchEngine.search("LT-2", listOf(postponedCn, osWithHistory), emptyList(), today, zoneId)
        assertEquals(1, oldVenueHits.size)
        assertEquals(31L, (oldVenueHits.first() as SearchResultItem.CardHit).cardWithHistory.card.id)

        val noHits = OfflineSearchEngine.search("quantum biology", listOf(postponedCn, osWithHistory), emptyList(), today, zoneId)
        assertTrue(noHits.isEmpty())
    }

    private fun scheduleCard(
        id: Long,
        title: String,
        subject: String = "",
        eventDate: String? = null,
        eventTime: String? = null,
        venue: String? = null,
        status: CardStatus = CardStatus.CONFIRMED,
        sourceSender: String = "CR",
        groupName: String = "General",
        sourceExcerpt: String = title,
        mergedIntoCardId: Long? = null
    ) = ScheduleCardWithHistory(
        card = ScheduleCardEntity(
            id = id,
            type = CardType.SCHEDULE.name,
            title = title,
            eventDate = eventDate,
            eventTime = eventTime,
            venue = venue,
            status = status.name,
            subject = subject,
            groupId = 1L,
            groupName = groupName,
            confidence = CardConfidence.HIGH.name,
            sourceSender = sourceSender,
            sourceTime = 1_700_000_100_000L + id,
            sourceExcerpt = sourceExcerpt,
            mergedIntoCardId = mergedIntoCardId,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_100_000L + id
        ),
        history = emptyList()
    )

    private fun deadlineCard(
        id: Long,
        title: String,
        subject: String = "",
        eventDate: String? = null,
        eventTime: String? = null,
        isCompleted: Boolean = false,
        sourceSender: String = "Prof",
        groupName: String = "Course"
    ) = ScheduleCardWithHistory(
        card = ScheduleCardEntity(
            id = id,
            type = CardType.DEADLINE.name,
            title = title,
            eventDate = eventDate,
            eventTime = eventTime,
            venue = null,
            status = CardStatus.CONFIRMED.name,
            subject = subject,
            groupId = 2L,
            groupName = groupName,
            confidence = CardConfidence.HIGH.name,
            isCompleted = isCompleted,
            sourceSender = sourceSender,
            sourceTime = 1_700_000_200_000L + id,
            sourceExcerpt = title,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_200_000L + id
        ),
        history = emptyList()
    )

    private fun vaultItem(
        id: Long,
        type: VaultItemType,
        value: String,
        groupName: String = "Class Group",
        sender: String = "Student",
        timestamp: Long = 1_700_000_000_000L,
        matchedUri: String? = null,
        matchedDisplayName: String? = null,
        ocrFlags: String? = null
    ) = VaultItemEntity(
        id = id,
        type = type.name,
        value = value,
        groupId = 3L,
        groupName = groupName,
        sender = sender,
        timestamp = timestamp,
        dedupeKey = "key_$id",
        matchedUri = matchedUri,
        matchedDisplayName = matchedDisplayName,
        matchStatus = null,
        ocrFlags = ocrFlags
    )
}
