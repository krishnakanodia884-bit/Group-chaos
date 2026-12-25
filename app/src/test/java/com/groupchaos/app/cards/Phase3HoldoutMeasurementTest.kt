package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Phase3HoldoutMeasurementTest {

    @Test
    fun holdoutPrecisionAndRecallMeet85PercentTargetWithFullDiagnostics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)

            var tp = 0
            var fp = 0
            var fn = 0
            val misses = mutableListOf<String>()
            val wrongUpdates = mutableListOf<String>()

            for (thread in Phase3HoldoutTestSet.threads) {
                val base = thread.messages.first().sentAtMillis
                repo.processNotificationBatch(
                    listOf(ParsedChatMessage("com.whatsapp", thread.groupName, "Init", "Setup", base - 10_000L)),
                    capturedAt = base - 10_000L,
                    isLiveNotification = true,
                    extractionZoneId = Phase3FixtureClock.IST
                )
                val group = repo.observeAllGroups().first().first { it.groupName == thread.groupName }
                repo.setGroupWatched(group.id, true)
                repo.updateGroupSubject(group.id, thread.subject)

                val keyToCardId = mutableMapOf<String, Long>()

                for (msg in thread.messages) {
                    val hash = MessageHasher.computeHash(
                        packageName = "com.whatsapp",
                        groupName = thread.groupName,
                        sender = msg.sender,
                        text = msg.text,
                        messageTime = msg.sentAtMillis
                    )
                    val extracted = OfflineCardExtractor.extract(
                        text = msg.text,
                        subject = thread.subject,
                        sentAtMillis = msg.sentAtMillis,
                        zoneId = Phase3FixtureClock.IST
                    )
                    val existingBefore = db.scheduleCardDao().findActiveByGroupId(group.id)
                    val plan = CardReconciler.reconcile(
                        groupId = group.id,
                        groupName = thread.groupName,
                        subject = thread.subject,
                        sender = msg.sender,
                        sentAtMillis = msg.sentAtMillis,
                        sourceMessageHash = hash,
                        rawText = msg.text,
                        extracted = extracted,
                        existingGroupCards = existingBefore
                    )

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

                    val expected = msg.expectedOutcome
                    if (expected == null) {
                        if (plan !is ReconcilePlan.NoOp) {
                            fp++
                            wrongUpdates.add("[FP ${msg.id}] '${msg.text}' produced $plan instead of NoOp")
                        }
                    } else {
                        when (expected.action) {
                            ExpectedReconcileAction.CREATE -> {
                                if (plan !is ReconcilePlan.CreateCard) {
                                    fn++
                                    if (plan !is ReconcilePlan.NoOp) fp++
                                    misses.add("[MISS/WRONG ${msg.id}] Expected CREATE for '${msg.text}', got $plan")
                                } else {
                                    val inserted = db.scheduleCardDao().findActiveByGroupId(group.id)
                                        .firstOrNull { it.sourceMessageHash == hash }
                                    if (inserted == null) {
                                        fn++
                                        misses.add("[MISS ${msg.id}] Created card not found in DB")
                                    } else {
                                        keyToCardId[expected.stableCardKey] = inserted.id
                                        val mismatch = describeFieldMismatch(
                                            expected = expected,
                                            type = inserted.type,
                                            dateIso = inserted.eventDate,
                                            time24h = inserted.eventTime,
                                            venue = inserted.venue,
                                            status = inserted.status
                                        )
                                        if (mismatch == null) {
                                            tp++
                                        } else {
                                            fp++
                                            fn++
                                            wrongUpdates.add("[WRONG CREATE ${msg.id}] $mismatch | '${msg.text}'")
                                        }
                                    }
                                }
                            }

                            ExpectedReconcileAction.UPDATE,
                            ExpectedReconcileAction.CANCEL -> {
                                val expectedId = keyToCardId[expected.stableCardKey]
                                if (plan !is ReconcilePlan.UpdateCard || plan.updatedCard.id != expectedId) {
                                    fn++
                                    if (plan !is ReconcilePlan.NoOp) fp++
                                    wrongUpdates.add(
                                        "[WRONG ${expected.action} ${msg.id}] Expected update on id=$expectedId, got $plan | '${msg.text}'"
                                    )
                                } else {
                                    val updated = db.scheduleCardDao().findById(expectedId)!!
                                    val mismatch = describeFieldMismatch(
                                        expected = expected,
                                        type = updated.type,
                                        dateIso = updated.eventDate,
                                        time24h = updated.eventTime,
                                        venue = updated.venue,
                                        status = updated.status
                                    )
                                    if (mismatch == null) {
                                        tp++
                                    } else {
                                        fp++
                                        fn++
                                        wrongUpdates.add("[WRONG ${expected.action} ${msg.id}] $mismatch | '${msg.text}'")
                                    }
                                }
                            }

                            ExpectedReconcileAction.ASK_USER_REVIEW -> {
                                val createdReview = (plan as? ReconcilePlan.CreateCard)?.card
                                if (createdReview == null || createdReview.status != CardStatus.NEEDS_REVIEW.name) {
                                    fn++
                                    if (plan !is ReconcilePlan.NoOp) fp++
                                    wrongUpdates.add(
                                        "[WRONG REVIEW ${msg.id}] Expected NEEDS_REVIEW prompt, got $plan | '${msg.text}'"
                                    )
                                } else {
                                    val persisted = db.scheduleCardDao().findActiveByGroupId(group.id)
                                        .firstOrNull { it.sourceMessageHash == hash }
                                    val candCount = persisted?.let {
                                        CardExcerptFormatter.parseCandidateIds(it.candidateCardIds).size
                                    } ?: 0
                                    if (expected.asksUserCandidateCount > 0 && candCount != expected.asksUserCandidateCount) {
                                        fp++
                                        fn++
                                        wrongUpdates.add(
                                            "[WRONG REVIEW CANDIDATES ${msg.id}] Expected ${expected.asksUserCandidateCount} candidates, got $candCount"
                                        )
                                    } else {
                                        tp++
                                    }
                                }
                            }

                            ExpectedReconcileAction.NONE -> Unit
                        }
                    }
                }
            }

            val precision = if (tp + fp == 0) 0.0 else tp.toDouble() / (tp + fp).toDouble()
            val recall = if (tp + fn == 0) 0.0 else tp.toDouble() / (tp + fn).toDouble()

            println("HOLDOUT_METRICS: total=36 TP=$tp FP=$fp FN=$fn Precision=$precision Recall=$recall")
            misses.forEach { println("HOLDOUT_MISS: $it") }
            wrongUpdates.forEach { println("HOLDOUT_WRONG: $it") }

            assertTrue("Expected holdout precision >= 0.85, was $precision (TP=$tp FP=$fp FN=$fn)", precision >= 0.85)
            assertTrue("Expected holdout recall >= 0.85, was $recall (TP=$tp FP=$fp FN=$fn)", recall >= 0.85)
        } finally {
            db.close()
        }
    }

    private fun describeFieldMismatch(
        expected: ExpectedCardOutcome,
        type: String,
        dateIso: String?,
        time24h: String?,
        venue: String?,
        status: String
    ): String? {
        val errs = mutableListOf<String>()
        if (type != expected.type.name) errs.add("type=$type expected=${expected.type.name}")
        if (dateIso != expected.dateIso) errs.add("date=$dateIso expected=${expected.dateIso}")
        if (time24h != expected.time24hOrDisplay) errs.add("time=$time24h expected=${expected.time24hOrDisplay}")
        if (venue != expected.venue) errs.add("venue=$venue expected=${expected.venue}")
        if (status != expected.status.name) errs.add("status=$status expected=${expected.status.name}")
        return if (errs.isEmpty()) null else errs.joinToString(", ")
    }
}
