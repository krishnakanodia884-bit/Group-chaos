package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocalFollowUpTest {
    private val base = 1_800_000_000_000L
    private fun msg(group: String, sender: String, text: String, offset: Long) =
        ParsedChatMessage("com.whatsapp", group, sender, text, base + offset)

    private suspend fun setup(repo: MessageRepository, group: String) {
        repo.processNotificationBatch(listOf(msg(group, "Setup", "hello", -1000)), capturedAt = base - 1000)
        val id = repo.observeAllGroups().first().first { it.groupName == group }.id
        repo.setGroupWatched(id, true)
    }

    @Test
    fun nearbyLocationCreatesReviewCardInUpdatesAndDeduplicates() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            setup(repo, "Group A")
            val first = msg("Group A", "Student", "There is a class", 0)
            val follow = msg("Group A", "Student", "In admin", 30_000)
            repo.processNotificationBatch(listOf(first, follow), capturedAt = base + 30_000, extractionZoneId = ZoneId.of("Asia/Kolkata"))
            val cards = repo.observeCardsWithHistory().first()
            assertEquals(1, cards.size)
            val card = cards.single().card
            assertEquals("admin", card.venue?.lowercase())
            assertEquals(CardStatus.NEEDS_REVIEW.name, card.status)
            assertEquals("FOLLOW_UP_LOCATION", card.reviewReason)
            assertTrue(card.sourceExcerpt.contains("There is a class"))
            assertTrue(card.sourceExcerpt.contains("In admin"))
            assertEquals(1, CardPresentationLogic.sortTodayCards(cards).size)
            repo.processNotificationBatch(listOf(first, follow), capturedAt = base + 31_000)
            assertEquals(1, repo.observeCardsWithHistory().first().size)
        } finally { db.close() }
    }

    @Test
    fun multiPersonAndWithinFiveMinuteContextCreateNeedsReviewWhileInvalidAntecedentsDoNot() = runBlocking {
        val validContextCases = listOf(
            listOf(msg("A", "Student", "There is a class", 0), msg("A", "Other", "In admin", 1_000)),
            listOf(msg("B", "Student", "There is a class", 0), msg("B", "Student", "In admin", 181_000)),
            listOf(msg("E", "Student", "There is a class", 0), msg("E", "Other", "hello", 500), msg("E", "Student", "In admin", 1_000))
        )
        val invalidCases = listOf(
            listOf(msg("C", "Student", "Is there a class?", 0), msg("C", "Student", "In admin", 1_000)),
            listOf(msg("D", "Student", "There is no class", 0), msg("D", "Student", "In admin", 1_000)),
            listOf(msg("F", "Student", "There is a class", 0), msg("F", "Student", "I lost my pen in admin", 1_000)),
            listOf(msg("G", "Student", "There is a class", 0), msg("G", "Student", "In admin", 301_000)),
            listOf(
                msg("H", "Student", "There is a class", 0),
                msg("H", "Other1", "anyone awake?", 500),
                msg("H", "Other2", "send notes", 1_000),
                msg("H", "Other3", "good morning", 1_500),
                msg("H", "Student", "In admin", 2_000)
            )
        )
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            validContextCases.forEach { batch ->
                setup(repo, batch.first().groupName)
                repo.processNotificationBatch(batch, capturedAt = base + 200_000, extractionZoneId = ZoneId.of("Asia/Kolkata"))
            }
            invalidCases.forEach { batch ->
                setup(repo, batch.first().groupName)
                repo.processNotificationBatch(batch, capturedAt = base + 310_000, extractionZoneId = ZoneId.of("Asia/Kolkata"))
            }
            val cardsByGroup = repo.observeCardsWithHistory().first().groupBy { it.card.groupName }
            for (group in listOf("A", "B", "E")) {
                val card = cardsByGroup[group]?.singleOrNull()?.card
                assertTrue("Expected review card for group $group", card != null && card.status == CardStatus.NEEDS_REVIEW.name)
                assertEquals("admin", card!!.venue?.lowercase())
            }
            for (group in listOf("C", "D", "F", "G", "H")) {
                assertTrue("Expected no location card for invalid group $group", cardsByGroup[group].isNullOrEmpty())
            }
        } finally { db.close() }
    }

    @Test
    fun multiPersonCorrectionUpdatesSingleInFlightReviewCardWithHistory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            setup(repo, "MultiGroup")
            val m1 = msg("MultiGroup", "Person A", "There is a class.", 0)
            val m2 = msg("MultiGroup", "Person B", "In academic.", 20_000)
            val m3 = msg("MultiGroup", "Person A", "No, in admin.", 45_000)
            repo.processNotificationBatch(listOf(m1, m2, m3), capturedAt = base + 45_000, extractionZoneId = ZoneId.of("Asia/Kolkata"))
            val items = repo.observeCardsWithHistory().first()
            assertEquals(1, items.size)
            val item = items.single()
            assertEquals("Admin", item.card.venue)
            assertEquals(CardStatus.NEEDS_REVIEW.name, item.card.status)
            assertEquals(LocalContextEngine.REASON_CONTEXT_CORRECTION, item.card.reviewReason)
            assertTrue(item.history.any {
                it.fieldChanged == CardField.VENUE.name &&
                    it.oldValue.equals("Academic", ignoreCase = true) &&
                    it.newValue.equals("Admin", ignoreCase = true)
            })
        } finally { db.close() }
    }

    @Test
    fun locationFollowUpNeverSilentlyChangesAnExistingCard() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            setup(repo, "Class group")
            repo.processNotificationBatch(listOf(msg("Class group", "Student", "Class tomorrow at 10 am", 0)), capturedAt = base)
            val before = repo.observeCardsWithHistory().first().single().card
            repo.processNotificationBatch(listOf(msg("Class group", "Student", "In admin", 1000)), capturedAt = base + 1000)
            val cards = repo.observeCardsWithHistory().first().map { it.card }
            val original = cards.single { it.id == before.id }
            val review = cards.single { it.id != before.id && it.status == CardStatus.NEEDS_REVIEW.name }
            assertEquals(before.venue, original.venue)
            assertEquals(before.status, original.status)
            assertTrue(CardExcerptFormatter.parseCandidateIds(review.candidateCardIds).contains(before.id))
            assertEquals("admin", review.venue?.lowercase())
        } finally { db.close() }
    }

    @Test
    fun messagesFromDifferentGroupsAreNeverJoined() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            setup(repo, "First group")
            setup(repo, "Second group")
            repo.processNotificationBatch(listOf(msg("First group", "Student", "There is a class", 0)), capturedAt = base)
            repo.processNotificationBatch(listOf(msg("Second group", "Student", "In admin", 1000)), capturedAt = base + 1000)
            assertTrue(repo.observeCardsWithHistory().first().isEmpty())
        } finally { db.close() }
    }
}
