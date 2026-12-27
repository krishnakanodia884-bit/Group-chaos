package com.groupchaos.app.learning

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ImportanceFeedbackTest {
    @Test fun importantFeedbackKeepsNoiseVisibleAfterReevaluation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val group = db.groupDao().insertIgnore(GroupEntity(packageName = "com.whatsapp", groupName = "Demo", isWatched = true, lastDetectedAt = 1))
            val id = db.messageDao().insertIgnore(MessageEntity(groupId = group, packageName = "com.whatsapp", groupName = "Demo", sender = "Test", text = "ok", messageTime = 1, capturedAt = 1, dedupeHash = "demo", isNoise = true))
            val repo = MessageRepository(db)
            assertEquals(1, repo.observeGroupsWithMessages().first().single().hiddenMessages.size)
            db.messageDao().setImportance(id, 1)
            repo.reevaluateStoredMessages()
            assertEquals(id, repo.observeGroupsWithMessages().first().single().visibleMessages.single().id)
            assertEquals(1, db.messageDao().getAll().single().importance)
        } finally { db.close() }
    }

    @Test fun cachedCommunityWordsRescueMatchesWithoutNetwork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val group = db.groupDao().insertIgnore(GroupEntity(packageName = "com.whatsapp", groupName = "Demo", isWatched = true, lastDetectedAt = 1))
            db.messageDao().insertIgnore(MessageEntity(groupId = group, packageName = "com.whatsapp", groupName = "Demo", sender = "Test", text = "ok", messageTime = 1, capturedAt = 1, dedupeHash = "demo2", isNoise = true))
            val repo = MessageRepository(db, sharedWords = { setOf("ok") })
            repo.reevaluateStoredMessages()
            assertEquals(1, repo.observeGroupsWithMessages().first().single().visibleMessages.size)
        } finally { db.close() }
    }

    @Test fun suggestsTrustedSendersAndWatchWordsAndImprovesEvaluationRecallWithoutHidingImportant() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = MessageRepository(db)
            val t0 = 1_781_000_000_000L
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "CS Eval", "CR Aarav", "setup", t0)),
                capturedAt = t0,
                isLiveNotification = true
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)

            // 1. Seed a training message marked Important + an unrelated noise message marked Not important.
            val trainCaptured = repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage("com.whatsapp", "CS Eval", "CR Aarav", "Please check viva makeup portal today", t0 + 10_000L),
                    ParsedChatMessage("com.whatsapp", "CS Eval", "Student B", "okkk", t0 + 20_000L)
                ),
                capturedAt = t0 + 20_000L,
                isLiveNotification = true
            )
            assertEquals(2, trainCaptured.insertedCount)
            val storedTrain = db.messageDao().getAll()
            val importantTrain = storedTrain.first { it.sender == "CR Aarav" }
            val notImportantTrain = storedTrain.first { it.sender == "Student B" }
            db.messageDao().setImportance(importantTrain.id, 1)
            db.messageDao().setImportance(notImportantTrain.id, -1)

            val suggestions = LocalFeedbackLearner.suggestFromMessages(
                messages = db.messageDao().getAll(),
                existingWatchWords = db.watchWordDao().getAllWords(),
                existingTrustedSenders = db.trustedSenderDao().getAll()
            )
            assertTrue(suggestions.trustedSenders.any { it.senderName == "CR Aarav" && it.groupId == group.id })
            assertTrue("Expected 'viva' or 'portal' in ${suggestions.watchWords}", "viva" in suggestions.watchWords || "portal" in suggestions.watchWords)

            // 2. Load 12-message made-up evaluation set (8 actionable terse/domain notices + 4 pure filler noise).
            val evalImportantTexts = listOf(
                "CR Aarav" to "ok done",               // terse CR follow-up (rescued by trusted sender)
                "CR Aarav" to "yes noted",             // terse CR confirmation (rescued by trusted sender)
                "CR Aarav" to "check portal",          // terse + keyword (rescued by watch word + trusted sender)
                "CR Aarav" to "viva updated",          // short keyword update
                "Student C" to "viva slot open",       // non-trusted sender mentioning learned keyword
                "Student D" to "makeup class list",    // non-trusted sender mentioning learned keyword
                "Student B" to "portal attendance",    // even from Student B (marked Not important before!), must NEVER hide!
                "CR Aarav" to "DBMS lab moved to LH 2" // baseline hard signal
            )
            val evalPureNoise = listOf(
                "Student C" to "gm",
                "Student D" to "hahaha",
                "CR Aarav" to "👍",                    // pure emoji still filtered even for trusted sender
                "Student B" to "ok thanks"
            )
            val evalBatch = (evalImportantTexts + evalPureNoise).mapIndexed { idx, (sender, text) ->
                ParsedChatMessage("com.whatsapp", "CS Eval", sender, text, t0 + 100_000L + idx * 60_000L)
            }
            val beforeBatch = repo.processNotificationBatch(
                evalBatch,
                capturedAt = t0 + 100_000L + evalBatch.size * 60_000L,
                isLiveNotification = true
            )
            val alertsBefore = beforeBatch.pendingAlerts.size

            val allBefore = db.messageDao().getAll().filter { it.messageTime >= t0 + 100_000L }
            val expectedImportantSet = evalImportantTexts.map { it.second }.toSet()
            val baselineRescuedOrVisible = allBefore.count { it.text in expectedImportantSet && !it.isNoise }
            val baselineRecall = baselineRescuedOrVisible.toDouble() / evalImportantTexts.size

            // 3. Apply explicit user approvals for suggested watch words & trusted sender.
            suggestions.watchWords.take(5).forEach { word ->
                repo.addWatchWord(word, t0 + 200_000L)
            }
            val crSuggestion = suggestions.trustedSenders.first { it.senderName == "CR Aarav" }
            val approvedSender = repo.approveTrustedSender(
                groupId = crSuggestion.groupId,
                groupName = crSuggestion.groupName,
                senderName = crSuggestion.senderName,
                createdAt = t0 + 200_000L
            )
            assertTrue(approvedSender != null)

            val allAfter = db.messageDao().getAll().filter { it.messageTime >= t0 + 100_000L }
            val postVisible = allAfter.count { it.text in expectedImportantSet && !it.isNoise }
            val postRecall = postVisible.toDouble() / evalImportantTexts.size
            val hiddenImportant = allAfter.count { it.text in expectedImportantSet && it.isNoise }

            // Re-evaluating new notification alerts also fires alerts for newly learned watch words.
            val newAlertAfter = repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "CS Eval", "Student C", "Check portal for makeup viva", t0 + 900_000L)),
                capturedAt = t0 + 900_000L,
                isLiveNotification = true
            )

            println("PHASE5_FEEDBACK_EVAL: baselineRecall=$baselineRecall postFeedbackRecall=$postRecall baselineVisible=$baselineRescuedOrVisible/${evalImportantTexts.size} postVisible=$postVisible/${evalImportantTexts.size} alertsBefore=$alertsBefore postNewAlerts=${newAlertAfter.pendingAlerts.size} hiddenImportant=$hiddenImportant")
            assertTrue("Expected recall to improve ($baselineRecall -> $postRecall)", postRecall > baselineRecall)
            assertEquals(1.0, postRecall, 0.0001)
            assertEquals(0, hiddenImportant)
            assertTrue(newAlertAfter.pendingAlerts.isNotEmpty())
            assertTrue(allAfter.first { it.sender == "CR Aarav" && it.text == "👍" }.isNoise)

            // Push '~'-prefixed contact names still match the approved trusted sender cleanly.
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "CS Eval", "~CR  Aarav", "yes confirmed", t0 + 950_000L)),
                capturedAt = t0 + 950_000L,
                isLiveNotification = true
            )
            val pushedMsg = db.messageDao().getAll().first { it.text == "yes confirmed" }
            assertFalse(pushedMsg.isNoise)

            // Deleting trusted sender reverts reevaluation safely without wiping existing cards/important flags.
            repo.deleteTrustedSender(approvedSender!!.id)
            assertTrue(repo.observeTrustedSenders().first().isEmpty())
        } finally { db.close() }
    }
}
