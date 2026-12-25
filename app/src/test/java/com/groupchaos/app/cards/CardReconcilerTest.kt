package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.cards.Phase3FixtureClock.ist
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CardReconcilerTest {

    @Test
    fun reconcilesAll14DevThreadsIncludingUpdatesCancelsHistoryAndMultiCardAmbiguity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)

            // Process every DEV thread in an isolated watched group via MessageRepository
            for (thread in Phase3DevTestSet.threads) {
                val base = thread.messages.first().sentAtMillis
                repo.processNotificationBatch(
                    listOf(ParsedChatMessage("com.whatsapp", thread.groupName, "Init", "Setup", base - 10_000L)),
                    capturedAt = base - 10_000L,
                    isLiveNotification = true
                )
                val group = repo.observeAllGroups().first().first { it.groupName == thread.groupName }
                repo.setGroupWatched(group.id, true)
                repo.updateGroupSubject(group.id, thread.subject)

                for (msg in thread.messages) {
                    repo.processNotificationBatch(
                        listOf(
                            ParsedChatMessage(
                                packageName = "com.whatsapp",
                                groupName = thread.groupName,
                                sender = msg.sender,
                                text = msg.text,
                                messageTime = msg.sentAtMillis
                            )
                        ),
                        capturedAt = msg.sentAtMillis,
                        isLiveNotification = true,
                        extractionZoneId = Phase3FixtureClock.IST
                    )
                }
            }

            val allCards = repo.observeCardsWithHistory().first()
            val byGroup = allCards.groupBy { it.card.groupName }

            // 1. DBMS Lab shifted 10:00 LT-2 -> 11:15 CS-304 with history
            val dbmsCard = byGroup["DBMS Lab Section 2"]!!.single()
            assertEquals("2026-03-10", dbmsCard.card.eventDate)
            assertEquals("11:15", dbmsCard.card.eventTime)
            assertEquals("CS-304", dbmsCard.card.venue)
            assertEquals(CardStatus.CONFIRMED.name, dbmsCard.card.status)
            assertTrue(dbmsCard.history.any { it.fieldChanged == CardField.TIME.name && it.oldValue == "10:00" && it.newValue == "11:15" })
            assertTrue(dbmsCard.history.any { it.fieldChanged == CardField.VENUE.name && it.oldValue == "LT-2" && it.newValue == "CS-304" })

            // 2. OS Quiz cancelled
            val osCard = byGroup["OS & Systems 2026"]!!.single()
            assertEquals(CardStatus.CANCELLED.name, osCard.card.status)
            assertTrue(osCard.history.any { it.fieldChanged == CardField.STATUS.name && it.newValue == CardStatus.CANCELLED.name })

            // 3. CN Assignment extended
            val cnCard = byGroup["CN Section A"]!!.single()
            assertEquals(CardType.DEADLINE.name, cnCard.card.type)
            assertEquals("2026-03-13", cnCard.card.eventDate)
            assertEquals("18:00", cnCard.card.eventTime)
            assertTrue(cnCard.history.any { it.fieldChanged == CardField.DATE.name && it.oldValue == "2026-03-11" && it.newValue == "2026-03-13" })

            // 4. Math Tutorial started UNCONFIRMED ("2 baje") then confirmed at 14:00 Seminar Hall 1
            val mathCard = byGroup["Applied Math III"]!!.single()
            assertEquals("2026-03-11", mathCard.card.eventDate)
            assertEquals("14:00", mathCard.card.eventTime)
            assertEquals("Seminar Hall 1", mathCard.card.venue)
            assertEquals(CardStatus.CONFIRMED.name, mathCard.card.status)

            // 5. CS-B Multi-card ambiguity ("Thursday ki extra class room changed to Audi-1"):
            // Neither DBMS nor DSA was overwritten, and an ASK_USER review card referencing both IDs exists
            val csbCards = byGroup["CS-B Official Notices"]!!
            val dbmsExtra = csbCards.first { it.card.title.contains("DBMS", ignoreCase = true) }
            val dsaExtra = csbCards.first { it.card.title.contains("DSA", ignoreCase = true) }
            val csbReview = csbCards.first { it.card.status == CardStatus.NEEDS_REVIEW.name }
            assertEquals("LH-1", dbmsExtra.card.venue)
            assertEquals("LH-2", dsaExtra.card.venue)
            assertEquals(listOf(dbmsExtra.card.id, dsaExtra.card.id).sorted(),
                CardExcerptFormatter.parseCandidateIds(csbReview.card.candidateCardIds).sorted())

            // 6. AI & ML confirmed proposal deadline untouched by speculative rumor (separate NEEDS_REVIEW created)
            val aimlCards = byGroup["AI & ML Elective"]!!
            val aimlConfirmed = aimlCards.first { it.card.status == CardStatus.CONFIRMED.name }
            assertEquals("2026-03-14", aimlConfirmed.card.eventDate)
            assertEquals("17:00", aimlConfirmed.card.eventTime)
            assertTrue(aimlCards.any { it.card.status == CardStatus.NEEDS_REVIEW.name })

            // 7. SE guest lecture updated + separate roster deadline created
            assertEquals(2, byGroup["Software Engineering"]!!.size)

            // 8. Coding Club banter-only produced 0 cards
            assertTrue(byGroup["Coding Club"].isNullOrEmpty())

            // 9. Microprocessors Record Deadline vs Viva stayed separate and each updated cleanly
            val mpmcCards = byGroup["Microprocessors"]!!
            assertEquals(2, mpmcCards.size)
            val mpmcDeadline = mpmcCards.first { it.card.type == CardType.DEADLINE.name }
            val mpmcViva = mpmcCards.first { it.card.type == CardType.SCHEDULE.name }
            assertEquals("2026-03-21", mpmcDeadline.card.eventDate)
            assertEquals("12:00", mpmcDeadline.card.eventTime)
            assertEquals("Hardware Lab 2", mpmcViva.card.venue)
        } finally {
            db.close()
        }
    }

    @Test
    fun reconcilerIsolatesGroupsAndNeverOverwritesUserEditedFieldsSilently() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)
            val t0 = ist(2026, 3, 10, 9, 0)

            // Setup 2 groups with similar lab names
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage("com.whatsapp", "Batch A", "CR", "init", t0 - 10_000L),
                    ParsedChatMessage("com.whatsapp", "Batch B", "CR", "init", t0 - 10_000L)
                ),
                capturedAt = t0 - 10_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val groups = repo.observeAllGroups().first()
            groups.forEach { repo.setGroupWatched(it.id, true) }
            val batchA = groups.first { it.groupName == "Batch A" }

            // Import chronologically into Batch A
            repo.importChatLines(
                groupId = batchA.id,
                lines = listOf(
                    ImportedChatLine("Prof", "DBMS lab tomorrow at 10:00 AM in LT-2.", t0)
                ),
                importedAt = t0 + 1_000L,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val cardA = repo.observeCardsWithHistory().first().single().card

            // Protect VENUE as user-edited directly (Task 5 exposes UI edit)
            db.scheduleCardDao().updateCard(
                cardA.copy(
                    venue = "CS-305",
                    editedFields = CardExcerptFormatter.serializeEditedFields(setOf(CardField.VENUE))
                )
            )

            // Incoming update in Batch B must NOT touch Batch A
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Batch B", "Prof", "DBMS lab shifted to LT-1 at 11:00 AM", t0 + 2_000L)),
                capturedAt = t0 + 2_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            assertEquals("CS-305", db.scheduleCardDao().findById(cardA.id)!!.venue)

            // Incoming conflicting update in Batch A must NOT overwrite user-edited VENUE ("CS-305")
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Batch A", "Prof", "DBMS lab shifted to LT-1 at 11:30 AM", t0 + 5_000L)),
                capturedAt = t0 + 5_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val updatedCardA = db.scheduleCardDao().findById(cardA.id)!!
            assertEquals("CS-305", updatedCardA.venue) // User edit preserved!
            assertEquals("11:30", updatedCardA.eventTime) // Unedited field updated cleanly!

            val reviewConflicts = repo.observeCardsWithHistory().first()
                .filter { it.card.groupId == batchA.id && it.card.status == CardStatus.NEEDS_REVIEW.name }
            assertEquals(1, reviewConflicts.size)
            assertEquals("LT-1", reviewConflicts.single().card.venue)
            assertTrue(CardExcerptFormatter.parseCandidateIds(reviewConflicts.single().card.candidateCardIds).contains(cardA.id))

            val ambiguousShift = "DBMS lab kal 2 baje shift ho gayi hai."
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Batch A", "Prof", ambiguousShift, t0 + 6_000L)),
                capturedAt = t0 + 6_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val review = db.scheduleCardDao().findActiveByGroupId(batchA.id)
                .single { it.sourceExcerpt == ambiguousShift }
            assertEquals(CardStatus.NEEDS_REVIEW.name, review.status)
            assertEquals("AMBIGUOUS_TIME", review.reviewReason)
            assertNull(review.eventTime)
            assertEquals(listOf(cardA.id), CardExcerptFormatter.parseCandidateIds(review.candidateCardIds))
            assertEquals(updatedCardA, db.scheduleCardDao().findById(cardA.id))
        } finally {
            db.close()
        }
    }
}
