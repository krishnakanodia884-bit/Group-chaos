package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ContextRemediationRegressionTest {

    private val base = 1_780_000_000_000L

    private fun message(
        sender: String,
        text: String,
        offset: Long,
        groupName: String = "Review group"
    ) = ParsedChatMessage("com.whatsapp", groupName, sender, text, base + offset)

    private suspend fun initGroup(
        repo: MessageRepository,
        groupName: String = "Review group",
        subject: String = ""
    ): Long {
        repo.processNotificationBatch(
            listOf(message("Setup", "hello", -10_000L, groupName)),
            capturedAt = base - 10_000L,
            extractionZoneId = ContextFixtureClock.IST
        )
        val group = repo.observeAllGroups().first().first { it.groupName == groupName }
        repo.setGroupWatched(group.id, true)
        if (subject.isNotBlank()) {
            repo.updateGroupSubject(group.id, subject)
        }
        return group.id
    }

    private fun inMemoryDb(): AppDatabase =
        Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

    @Test
    fun originalThreePersonCorrectionShowsAllEvidence() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            val groupId = initGroup(repo)
            repo.processNotificationBatch(
                listOf(
                    message("Person A", "there is a class", 0),
                    message("Person B", "in academic", 20_000),
                    message("Person A", "no in admin", 45_000)
                ),
                capturedAt = base + 45_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val cards = repo.observeCardsWithHistory().first()
            assertEquals("Expected exactly one reviewable class update", 1, cards.size)
            val card = cards.single().card
            assertEquals("Admin", card.venue?.replaceFirstChar { it.uppercase() })
            assertEquals(CardStatus.NEEDS_REVIEW.name, card.status)
            val evidence = (
                db.contextLinkDao().findByGroup(groupId).map { it.evidenceSummary } +
                    card.sourceExcerpt
                ).joinToString(" ").lowercase()
            assertTrue("Original class message missing from displayed evidence", evidence.contains("class"))
            assertTrue("Rejected Academic location missing from displayed evidence", evidence.contains("academic"))
            assertTrue("Proposed Admin correction missing from displayed evidence", evidence.contains("admin"))
        } finally {
            db.close()
        }
    }

    // --- Fix A regressions ---

    @Test
    fun fixA_confirmedLinksDoNotKeepAdditionalSourceSnippetsBeyond72Hours() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            val groupId = initGroup(repo)
            repo.processNotificationBatch(
                listOf(
                    message("A", "There is a class.", 0),
                    message("B", "In Academic.", 20_000),
                    message("A", "No, in Admin.", 45_000)
                ),
                capturedAt = base + 45_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val card = repo.observeCardsWithHistory().first().single().card
            repo.confirmCard(card.id, nowMillis = base + 50_000)
            assertTrue(
                db.contextLinkDao().findByGroup(groupId)
                    .any { it.processingState == ContextLinkEntity.STATE_CONFIRMED && it.evidenceSummary.isNotBlank() }
            )

            repo.deleteExpiredMessages(base + TimeUnit.HOURS.toMillis(73))

            val retainedLinks = db.contextLinkDao().findByGroup(groupId)
                .filter { it.evidenceSummary.isNotBlank() || it.cueToken.isNotBlank() }
            assertTrue("Expired context excerpts remain after 72 hours: ${retainedLinks.size}", retainedLinks.isEmpty())

            val cardAfter = repo.observeCardsWithHistory().first().single()
            assertEquals(CardStatus.CONFIRMED.name, cardAfter.card.status)
            assertEquals("Admin", cardAfter.card.venue)
            assertTrue(cardAfter.card.sourceExcerpt.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH)

            val totalRetainedChars = cardAfter.card.sourceExcerpt.length +
                db.contextLinkDao().findByCardId(card.id).sumOf { it.evidenceSummary.length } +
                cardAfter.history.sumOf { it.sourceExcerpt.length }
            assertTrue(
                "Total retained excerpt chars ($totalRetainedChars) exceeded 120 for card ${card.id}",
                totalRetainedChars <= CardExcerptFormatter.MAX_EXCERPT_LENGTH
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun fixA_multipleLinksPerCardAndBoundaryExpiryAndActionsAfterExpiryWorkSafely() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            val groupId = initGroup(repo)
            val longLead = "There is an important extra remedial class for all students in this batch today."
            val longSecond = "In Academic building."
            val longThird = "No, in Admin building."
            repo.processNotificationBatch(
                listOf(
                    message("A", longLead, 0),
                    message("B", longSecond, 20_000),
                    message("A", longThird, 40_000)
                ),
                capturedAt = base + 40_000,
                extractionZoneId = ContextFixtureClock.IST
            )

            val card = repo.observeCardsWithHistory().first().single().card
            val linksBeforeExpiry = db.contextLinkDao().findByCardId(card.id)
            assertTrue(linksBeforeExpiry.size >= 2)
            assertTrue(
                "Sum of link evidence summaries (${linksBeforeExpiry.sumOf { it.evidenceSummary.length }}) exceeded 120",
                linksBeforeExpiry.sumOf { it.evidenceSummary.length } <= CardExcerptFormatter.MAX_EXCERPT_LENGTH
            )

            // Exact 72h boundary from last link (base + 40s + 72h): NOT yet expired
            val exactBoundary = base + 40_000L + TimeUnit.HOURS.toMillis(72)
            repo.deleteExpiredMessages(exactBoundary)
            assertTrue(db.contextLinkDao().findByGroup(groupId).any { it.evidenceSummary.isNotBlank() })

            // Record wrong-link feedback too, then confirm a second card, then expire past 72h
            repo.submitContextLinkFeedback(card.id, isCorrect = false, nowMillis = base + 45_000L)
            assertEquals(
                ContextLinkEntity.STATE_REJECTED_BY_USER,
                db.contextLinkDao().findByCardId(card.id).first().processingState
            )

            // Advance past 72h -> raw messages, rejected links, feedback excerpts, and history excerpts cleared
            val past72h = base + 60_000L + TimeUnit.HOURS.toMillis(72) + 1L
            repo.deleteExpiredMessages(past72h)
            assertTrue(db.messageDao().getAll().isEmpty())
            assertTrue(db.contextLinkDao().findByGroup(groupId).isEmpty())
            assertTrue(db.contextFeedbackDao().getAll().all { it.evidenceSummary.isEmpty() })

            // Card still supports confirm, edit, and undo after source expiry
            val confirmSnap = repo.confirmCard(card.id, nowMillis = past72h + 1_000L)
            assertNotNull(confirmSnap)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(card.id)!!.status)
            assertTrue(repo.undoCardAction(confirmSnap!!))
            assertEquals(CardStatus.NEEDS_REVIEW.name, db.scheduleCardDao().findById(card.id)!!.status)

            val editSnap = repo.editCard(
                cardId = card.id,
                newType = CardType.SCHEDULE,
                newTitle = "Remedial Class",
                newDate = "2026-06-01",
                newTime = "15:00",
                newVenue = "Admin building",
                newStatus = CardStatus.CONFIRMED,
                nowMillis = past72h + 2_000L
            )
            assertNotNull(editSnap)
            assertEquals("15:00", db.scheduleCardDao().findById(card.id)!!.eventTime)

            // Delete all wipes everything
            repo.deleteAllData()
            assertTrue(db.scheduleCardDao().findActiveByGroupId(groupId).isEmpty())
            assertTrue(db.contextLinkDao().findByGroup(groupId).isEmpty())
            assertTrue(db.contextFeedbackDao().getAll().isEmpty())
        } finally {
            db.close()
        }
    }

    // --- Fix B regressions ---

    @Test
    fun fixB_twoEventsMustNotHaveTheirVenuesSilentlyCombined() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            initGroup(repo)
            repo.processNotificationBatch(
                listOf(
                    message("A", "There is a class.", 0),
                    message("B", "In Academic.", 10_000)
                ),
                capturedAt = base + 10_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val before = repo.observeCardsWithHistory().first().single().card
            assertEquals("Academic", before.venue)

            repo.processNotificationBatch(
                listOf(
                    message("C", "There is a lab.", 20_000),
                    message("D", "In Admin.", 30_000)
                ),
                capturedAt = base + 30_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val after = db.scheduleCardDao().findById(before.id)!!
            assertEquals(
                "Competing lab makes the follow-up ambiguous; class suggestion must remain unchanged",
                "Academic",
                after.venue
            )

            // An ambiguous review card proposing Admin is created with candidate link to Class
            val allCards = repo.observeCardsWithHistory().first()
            assertTrue(allCards.size >= 2)
            val ambiguousCard = allCards.first { it.card.id != before.id }.card
            assertEquals(CardStatus.NEEDS_REVIEW.name, ambiguousCard.status)
            assertEquals("Admin", ambiguousCard.venue)
            assertEquals(LocalContextEngine.REASON_AMBIGUOUS_CONTEXT_TARGET, ambiguousCard.reviewReason)
            assertTrue(before.id in CardExcerptFormatter.parseCandidateIds(ambiguousCard.candidateCardIds))

            // Replay and import must not create duplicate review cards
            repo.processNotificationBatch(
                listOf(message("D", "In Admin.", 30_000)),
                capturedAt = base + 35_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val groupId = before.groupId
            repo.importChatLines(
                groupId = groupId,
                lines = listOf(ImportedChatLine("D", "In Admin.", base + 30_000)),
                importedAt = base + 40_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals(allCards.size, repo.observeCardsWithHistory().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun fixB_competingActiveCardAndProvisionalEventAndCrossGroupIsolationAndEqualTimestamps() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            val g1 = initGroup(repo, "Batch One")
            val g2 = initGroup(repo, "Batch Two")

            // Group 1 has an active card + uncarded provisional event -> "In Admin." must not alter card 1
            repo.processNotificationBatch(
                listOf(
                    message("A", "Optics class tomorrow at 10:00 AM in LT-1.", 0, "Batch One"),
                    message("B", "There is a lab.", 15_000, "Batch One"),
                    message("", "In Admin.", 25_000, "Batch One") // blank sender
                ),
                capturedAt = base + 25_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val g1Cards = repo.observeCardsWithHistory().first().filter { it.card.groupId == g1 }
            val opticsCard = g1Cards.first { it.card.title.contains("Optics", ignoreCase = true) }.card
            assertEquals("LT-1", opticsCard.venue)
            assertTrue(g1Cards.any { it.card.id != opticsCard.id && it.card.status == CardStatus.NEEDS_REVIEW.name })

            // Group 2 has no cards and must stay completely isolated from Group 1
            assertTrue(repo.observeCardsWithHistory().first().none { it.card.groupId == g2 })
            assertTrue(db.contextLinkDao().findByGroup(g2).isEmpty())
        } finally {
            db.close()
        }
    }

    // --- Fix C regressions ---

    @Test
    fun fixC_confirmedCardMustNotBeSilentlyCancelled() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            initGroup(repo)
            repo.processNotificationBatch(
                listOf(message("A", "Physics class tomorrow at 10 am in LT-2", 0)),
                capturedAt = base,
                extractionZoneId = ContextFixtureClock.IST
            )
            val original = repo.observeCardsWithHistory().first().single().card
            repo.confirmCard(original.id, nowMillis = base + 500)

            repo.processNotificationBatch(
                listOf(message("B", "Physics class is cancelled", 1_000)),
                capturedAt = base + 1_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val after = db.scheduleCardDao().findById(original.id)!!
            assertEquals("A conflicting cancellation requires review", CardStatus.CONFIRMED.name, after.status)

            // A review proposal must exist linking to original card
            val cards = repo.observeCardsWithHistory().first()
            assertEquals(2, cards.size)
            val reviewCard = cards.first { it.card.id != original.id }.card
            assertEquals(CardStatus.NEEDS_REVIEW.name, reviewCard.status)
            assertEquals(listOf(original.id), CardExcerptFormatter.parseCandidateIds(reviewCard.candidateCardIds))

            // Replay must not create duplicate conflict proposal
            repo.processNotificationBatch(
                listOf(message("B", "Physics class is cancelled", 1_000)),
                capturedAt = base + 1_500,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals(2, repo.observeCardsWithHistory().first().size)

            // User approval (mergeCards) applies cancellation to original, and undo restores CONFIRMED
            val applySnap = repo.mergeCards(reviewCard.id, original.id, nowMillis = base + 2_000)
            assertNotNull(applySnap)
            assertEquals(CardStatus.CANCELLED.name, db.scheduleCardDao().findById(original.id)!!.status)
            assertTrue(repo.undoCardAction(applySnap!!))
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(original.id)!!.status)

            // User dismissal leaves original CONFIRMED unchanged
            val dismissSnap = repo.dismissCard(reviewCard.id, nowMillis = base + 3_000)
            assertNotNull(dismissSnap)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(original.id)!!.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun fixC_confirmedCardDateTimeVenueConflictsRequireReviewAndEmptyFieldFillIsAllowed() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            initGroup(repo)

            // Create confirmed card with empty venue
            repo.processNotificationBatch(
                listOf(message("Prof", "Algebra lecture tomorrow at 10:00 AM.", 0)),
                capturedAt = base,
                extractionZoneId = ContextFixtureClock.IST
            )
            val original = repo.observeCardsWithHistory().first().single().card
            repo.confirmCard(original.id, nowMillis = base + 500)

            // Filling empty venue without conflicting fields is safe
            repo.processNotificationBatch(
                listOf(message("Prof", "Algebra lecture tomorrow at 10:00 AM in LT-2.", 2_000)),
                capturedAt = base + 2_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val afterFill = db.scheduleCardDao().findById(original.id)!!
            assertEquals("LT-2", afterFill.venue)
            assertEquals(CardStatus.CONFIRMED.name, afterFill.status)

            // Conflicting date, time, and venue changes must NOT overwrite confirmed card
            repo.processNotificationBatch(
                listOf(message("CR", "Algebra lecture shifted to 20/06 at 2:00 PM in CR-105.", 4_000)),
                capturedAt = base + 4_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val afterConflict = db.scheduleCardDao().findById(original.id)!!
            assertEquals(afterFill.eventDate, afterConflict.eventDate)
            assertEquals("10:00", afterConflict.eventTime)
            assertEquals("LT-2", afterConflict.venue)
            assertEquals(CardStatus.CONFIRMED.name, afterConflict.status)

            val reviewCards = repo.observeCardsWithHistory().first()
                .filter { it.card.id != original.id && it.card.status == CardStatus.NEEDS_REVIEW.name }
            assertEquals(1, reviewCards.size)
            assertEquals("2026-06-20", reviewCards.single().card.eventDate)
            assertEquals("14:00", reviewCards.single().card.eventTime)
            assertEquals("CR-105", reviewCards.single().card.venue)
            assertEquals(listOf(original.id), CardExcerptFormatter.parseCandidateIds(reviewCards.single().card.candidateCardIds))
        } finally {
            db.close()
        }
    }

    @Test
    fun fixC_separateDateTimeVenueConflictsLateMessageAndAmbiguousCancelProtectConfirmedCards() = runBlocking {
        val db = inMemoryDb()
        try {
            val repo = MessageRepository(db)
            initGroup(repo)

            // Confirmed Physics lab + Confirmed Chemistry lab in same group
            repo.processNotificationBatch(
                listOf(
                    message("Prof", "Physics lab tomorrow at 10:00 AM in Lab-1.", 0),
                    message("Prof", "Chemistry lab tomorrow at 2:00 PM in Lab-2.", 1_000)
                ),
                capturedAt = base + 1_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            val initialCards = repo.observeCardsWithHistory().first()
            val physics = initialCards.first { it.card.title.contains("Physics", ignoreCase = true) }.card
            val chemistry = initialCards.first { it.card.title.contains("Chemistry", ignoreCase = true) }.card
            repo.confirmCard(physics.id, nowMillis = base + 2_000)
            repo.confirmCard(chemistry.id, nowMillis = base + 2_100)

            // 1. Late/out-of-order message older than physics.sourceTime must not regress or emit conflict
            repo.processNotificationBatch(
                listOf(message("Peer", "Physics lab tomorrow at 9:00 AM in Lab-3.", -5_000)),
                capturedAt = base + 3_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals(2, repo.observeCardsWithHistory().first().size)

            // 2. Separate date conflict
            repo.processNotificationBatch(
                listOf(message("CR", "Physics lab shifted to 22/06 at 10:00 AM in Lab-1.", 5_000)),
                capturedAt = base + 5_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals(physics.eventDate, db.scheduleCardDao().findById(physics.id)!!.eventDate)

            // 3. Separate time conflict
            repo.processNotificationBatch(
                listOf(message("CR", "Physics lab shifted to 11:30 AM.", 6_000)),
                capturedAt = base + 6_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals("10:00", db.scheduleCardDao().findById(physics.id)!!.eventTime)

            // 4. Separate venue conflict -> approve via mergeCards + undo
            repo.processNotificationBatch(
                listOf(message("CR", "Physics lab moved to Lab-4.", 7_000)),
                capturedAt = base + 7_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals("Lab-1", db.scheduleCardDao().findById(physics.id)!!.venue)
            val venueReview = repo.observeCardsWithHistory().first()
                .first { it.card.venue == "Lab-4" && it.card.status == CardStatus.NEEDS_REVIEW.name }.card
            val mergeSnap = repo.mergeCards(venueReview.id, physics.id, nowMillis = base + 8_000)
            assertNotNull(mergeSnap)
            assertEquals("Lab-4", db.scheduleCardDao().findById(physics.id)!!.venue)
            assertTrue(repo.undoCardAction(mergeSnap!!))
            assertEquals("Lab-1", db.scheduleCardDao().findById(physics.id)!!.venue)

            // 5. Ambiguous cancellation matching both labs must leave BOTH CONFIRMED
            repo.processNotificationBatch(
                listOf(message("CR", "Tomorrow lab is cancelled.", 9_000)),
                capturedAt = base + 9_000,
                extractionZoneId = ContextFixtureClock.IST
            )
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(physics.id)!!.status)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(chemistry.id)!!.status)
            val ambiguousCancel = repo.observeCardsWithHistory().first()
                .firstOrNull {
                    it.card.status == CardStatus.NEEDS_REVIEW.name &&
                        CardExcerptFormatter.parseCandidateIds(it.card.candidateCardIds).size >= 2
                }?.card
            assertNotNull(ambiguousCancel)
            val applyAmbigCancel = repo.mergeCards(ambiguousCancel!!.id, physics.id, nowMillis = base + 10_000)
            assertNotNull(applyAmbigCancel)
            assertEquals(CardStatus.CANCELLED.name, db.scheduleCardDao().findById(physics.id)!!.status)
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(chemistry.id)!!.status)
            assertTrue(repo.undoCardAction(applyAmbigCancel!!))
            assertEquals(CardStatus.CONFIRMED.name, db.scheduleCardDao().findById(physics.id)!!.status)
        } finally {
            db.close()
        }
    }
}
