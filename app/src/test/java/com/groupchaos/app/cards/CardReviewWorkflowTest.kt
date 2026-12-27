package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.cards.Phase3FixtureClock.ist
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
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
class CardReviewWorkflowTest {

    @Test
    fun confirmEditMergeDismissAndUndoWorkAtomicallyAndProtectUserEdits() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)
            val t0 = ist(2026, 3, 10, 10, 0)

            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "CS-B Official", "Init", "init", t0 - 10_000L)),
                capturedAt = t0 - 10_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)
            repo.updateGroupSubject(group.id, "CS-B")

            // 1. Ambiguous Hinglish time creates UNCONFIRMED card
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "CS-B Official", "CR", "Extra Math tutorial kal 2 baje hoga.", t0)),
                capturedAt = t0,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val mathUnconfirmed = repo.observeCardsWithHistory().first().single()
            assertEquals(CardStatus.UNCONFIRMED.name, mathUnconfirmed.card.status)

            // Edit to set time = 14:00, venue = LH-2, status = CONFIRMED
            val editUndo = repo.editCard(
                cardId = mathUnconfirmed.card.id,
                newType = CardType.SCHEDULE,
                newTitle = "Math Tutorial",
                newDate = "2026-03-11",
                newTime = "14:00",
                newVenue = "LH-2",
                newStatus = CardStatus.CONFIRMED,
                nowMillis = t0 + 1_000L
            )
            assertNotNull(editUndo)

            val afterEdit = repo.observeCardsWithHistory().first().single()
            assertEquals("14:00", afterEdit.card.eventTime)
            assertEquals("LH-2", afterEdit.card.venue)
            assertEquals(CardStatus.CONFIRMED.name, afterEdit.card.status)
            val lockFields = CardExcerptFormatter.parseEditedFields(afterEdit.card.editedFields)
            assertTrue(CardField.TIME in lockFields && CardField.VENUE in lockFields && CardField.STATUS in lockFields)

            // Subsequent chat message trying to change venue/time must NOT overwrite user edits
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage(
                        "com.whatsapp",
                        "CS-B Official",
                        "Student",
                        "Math Tutorial shifted to 16:00 in CR-101.",
                        t0 + 5_000L
                    )
                ),
                capturedAt = t0 + 5_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val stillProtected = db.scheduleCardDao().findById(afterEdit.card.id)!!
            assertEquals("14:00", stillProtected.eventTime)
            assertEquals("LH-2", stillProtected.venue)

            // Conflict review card created -> test Dismiss + Undo
            val conflictCard = repo.observeCardsWithHistory().first()
                .first { it.card.status == CardStatus.NEEDS_REVIEW.name }
            val dismissUndo = repo.dismissCard(conflictCard.card.id, t0 + 6_000L)
            assertNotNull(dismissUndo)
            assertEquals(CardStatus.DISMISSED.name, db.scheduleCardDao().findById(conflictCard.card.id)!!.status)

            // Undo dismiss -> returns to NEEDS_REVIEW
            assertTrue(repo.undoCardAction(dismissUndo!!))
            assertEquals(CardStatus.NEEDS_REVIEW.name, db.scheduleCardDao().findById(conflictCard.card.id)!!.status)

            // Test Merge conflict review card into target + Undo merge
            val mergeUndo = repo.mergeCards(
                sourceCardId = conflictCard.card.id,
                targetCardId = afterEdit.card.id,
                nowMillis = t0 + 7_000L
            )
            assertNotNull(mergeUndo)
            val mergedTarget = db.scheduleCardDao().findById(afterEdit.card.id)!!
            assertEquals("16:00", mergedTarget.eventTime)
            assertEquals("CR-101", mergedTarget.venue)
            // Merged source card hidden from active observeCardsWithHistory (mergedIntoCardId != null)
            val activeIds = repo.observeCardsWithHistory().first().map { it.card.id }
            assertFalse(conflictCard.card.id in activeIds)

            // Undo merge restores BOTH cards cleanly
            assertTrue(repo.undoCardAction(mergeUndo!!))
            val restoredTarget = db.scheduleCardDao().findById(afterEdit.card.id)!!
            assertEquals("14:00", restoredTarget.eventTime)
            assertEquals("LH-2", restoredTarget.venue)
            assertNull(db.scheduleCardDao().findById(conflictCard.card.id)!!.mergedIntoCardId)

            // Undo edit restores UNCONFIRMED initial card cleanly
            assertTrue(repo.undoCardAction(editUndo!!))
            val reverted = db.scheduleCardDao().findById(afterEdit.card.id)!!
            assertEquals(CardStatus.UNCONFIRMED.name, reverted.status)
            assertNull(reverted.eventTime)

            // Confirm unconfirmed card + Undo confirm
            val confirmUndo = repo.confirmCard(reverted.id, t0 + 8_000L)
            assertNotNull(confirmUndo)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(reverted.id)!!.status)
            assertTrue(repo.undoCardAction(confirmUndo!!))
            assertEquals(CardStatus.UNCONFIRMED.name, db.scheduleCardDao().findById(reverted.id)!!.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun contradictionMergeAndUndoAndDelayedOutOfOrderProtectionWorkEndToEnd() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)
            val t0 = ist(2026, 3, 12, 10, 0)

            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Robotics Batch", "Init", "init", t0 - 10_000L)),
                capturedAt = t0 - 10_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)
            repo.updateGroupSubject(group.id, "ME318")

            // Newer shift arrives before a delayed older message -> delayed message must NOT regress state
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage("com.whatsapp", "Robotics Batch", "Lead", "Robotics workshop tomorrow at 11:00 AM.", t0),
                    ParsedChatMessage("com.whatsapp", "Robotics Batch", "Lead", "Robotics workshop shifted to 2:00 PM in LH-1.", t0 + 120_000L)
                ),
                capturedAt = t0 + 120_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Robotics Batch", "TA", "Robotics workshop at 11:00 AM in LT-3.", t0 + 30_000L)),
                capturedAt = t0 + 180_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )

            val workshopCard = repo.observeCardsWithHistory().first().single().card
            assertEquals("14:00", workshopCard.eventTime)
            assertEquals("LH-1", workshopCard.venue)
            assertEquals(CardStatus.CONFIRMED.name, workshopCard.status)

            // Contradiction message creates NEEDS_REVIEW card without auto-cancelling confirmed card
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Robotics Batch", "Student", "No workshop tomorrow.", t0 + 150_000L)),
                capturedAt = t0 + 180_000L,
                isLiveNotification = true,
                extractionZoneId = Phase3FixtureClock.IST
            )
            val cardsAfterContra = repo.observeCardsWithHistory().first()
            assertEquals(2, cardsAfterContra.size)
            val contraReview = cardsAfterContra.first { it.card.id != workshopCard.id }.card
            assertEquals(LocalContextEngine.REASON_CONTEXT_CONTRADICTION, contraReview.reviewReason)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(workshopCard.id)!!.status)

            // Apply contradiction to target -> cancels target and confirms context link; Undo restores both
            val applyUndo = repo.mergeCards(contraReview.id, workshopCard.id, t0 + 200_000L)
            assertNotNull(applyUndo)
            assertEquals(CardStatus.CANCELLED.name, db.scheduleCardDao().findById(workshopCard.id)!!.status)
            assertEquals(
                "CONFIRMED",
                db.contextLinkDao().findByCardId(contraReview.id).single().processingState
            )

            assertTrue(repo.undoCardAction(applyUndo!!))
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(workshopCard.id)!!.status)
            assertEquals(
                "SUGGESTED",
                db.contextLinkDao().findByCardId(contraReview.id).single().processingState
            )
        } finally {
            db.close()
        }
    }
}
