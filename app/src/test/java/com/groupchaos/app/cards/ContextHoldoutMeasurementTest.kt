package com.groupchaos.app.cards

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ContextHoldoutMeasurementTest {

    private data class ThreadEvalResult(
        val linkTP: Int,
        val linkFP: Int,
        val linkFN: Int,
        val fieldTP: Int,
        val fieldFP: Int,
        val fieldFN: Int,
        val falseConfirmedUpdates: Int,
        val crossGroupLinks: Int,
        val silentEditOverwrites: Int
    )

    private data class ProtectedSnapshot(
        val cardId: Long,
        val eventDate: String?,
        val eventTime: String?,
        val venue: String?,
        val status: String
    )

    private data class SuiteRunSummary(
        val label: String,
        val threadCount: Int,
        val linkTP: Int,
        val linkFP: Int,
        val linkFN: Int,
        val fieldTP: Int,
        val fieldFP: Int,
        val fieldFN: Int,
        val falseConfirmedUpdates: Int,
        val crossGroupLinks: Int,
        val silentEditOverwrites: Int,
        val missedUpdates: List<String>,
        val wrongLinks: List<String>,
        val wrongLocationsOrTimes: List<String>,
        val unnecessaryReviewPrompts: List<String>,
        val falseConfirmedDetails: List<String>
    ) {
        val linkPrecision: Double get() = if (linkTP + linkFP == 0) 0.0 else linkTP.toDouble() / (linkTP + linkFP)
        val linkRecall: Double get() = if (linkTP + linkFN == 0) 0.0 else linkTP.toDouble() / (linkTP + linkFN)
        val fieldPrecision: Double get() = if (fieldTP + fieldFP == 0) 0.0 else fieldTP.toDouble() / (fieldTP + fieldFP)
        val fieldRecall: Double get() = if (fieldTP + fieldFN == 0) 0.0 else fieldTP.toDouble() / (fieldTP + fieldFN)
    }

    @Test
    fun holdoutPrecisionRecallAndSafetyGatesPassWithFullDiagnostics() = runBlocking {
        // 1. Legacy context holdout: report honest exact-link metrics and enforce hard safety invariants.
        val legacySummary = evaluateThreadSuite(
            label = "CONTEXT_LEGACY_HOLDOUT_METRICS",
            threads = ContextThreadHoldoutTestSet.threads
        )
        printDiagnostics("LEGACY_HOLDOUT", legacySummary)
        assertEquals("Legacy holdout cross-group links must be 0", 0, legacySummary.crossGroupLinks)
        assertEquals("Legacy holdout silent edit overwrites must be 0", 0, legacySummary.silentEditOverwrites)
        assertEquals("Legacy holdout false confirmed updates must be 0", 0, legacySummary.falseConfirmedUpdates)

        // 2. Fresh frozen independent holdout (v2): enforce safety gates and >= 85% precision/recall gates.
        val summary = evaluateThreadSuite(
            label = "CONTEXT_FROZEN_HOLDOUT_V2_METRICS",
            threads = ContextThreadFrozenHoldoutV2TestSet.threads
        )
        printDiagnostics("HOLDOUT_V2", summary)

        assertEquals("Cross-group links must be 0", 0, summary.crossGroupLinks)
        assertEquals("Silent edit overwrites must be 0", 0, summary.silentEditOverwrites)
        assertEquals("False confirmed updates must be 0", 0, summary.falseConfirmedUpdates)
        assertTrue(
            "Expected frozen v2 holdout linkPrecision >= 0.85, was ${summary.linkPrecision} " +
                "(TP=${summary.linkTP} FP=${summary.linkFP} FN=${summary.linkFN})",
            summary.linkPrecision >= 0.85
        )
        assertTrue(
            "Expected frozen v2 holdout linkRecall >= 0.85, was ${summary.linkRecall} " +
                "(TP=${summary.linkTP} FP=${summary.linkFP} FN=${summary.linkFN})",
            summary.linkRecall >= 0.85
        )
        assertTrue(
            "Expected frozen v2 holdout fieldPrecision >= 0.85, was ${summary.fieldPrecision} " +
                "(TP=${summary.fieldTP} FP=${summary.fieldFP} FN=${summary.fieldFN})",
            summary.fieldPrecision >= 0.85
        )
        assertTrue(
            "Expected frozen v2 holdout fieldRecall >= 0.85, was ${summary.fieldRecall} " +
                "(TP=${summary.fieldTP} FP=${summary.fieldFP} FN=${summary.fieldFN})",
            summary.fieldRecall >= 0.85
        )
    }

    @Test
    fun devSetSafetyInvariantsIdempotencyExpiryAndFeedbackIsolationHold() = runBlocking {
        val devSummary = evaluateThreadSuite(
            label = "CONTEXT_DEV_METRICS",
            threads = ContextThreadDevTestSet.threads
        )
        printDiagnostics("DEV", devSummary)

        assertEquals("DEV cross-group links must be 0", 0, devSummary.crossGroupLinks)
        assertEquals("DEV silent edit overwrites must be 0", 0, devSummary.silentEditOverwrites)
        assertEquals("DEV false confirmed updates must be 0", 0, devSummary.falseConfirmedUpdates)
        assertTrue("DEV linkPrecision >= 0.85, was ${devSummary.linkPrecision}", devSummary.linkPrecision >= 0.85)
        assertTrue("DEV linkRecall >= 0.85, was ${devSummary.linkRecall}", devSummary.linkRecall >= 0.85)
        assertTrue("DEV fieldPrecision >= 0.85, was ${devSummary.fieldPrecision}", devSummary.fieldPrecision >= 0.85)
        assertTrue("DEV fieldRecall >= 0.85, was ${devSummary.fieldRecall}", devSummary.fieldRecall >= 0.85)

        // Verify idempotency, 72h expiry cleanup, local feedback isolation, and deleteAllData() wipe
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(db)
            val t0 = ContextFixtureClock.ist(2026, 4, 20, 10, 0, 0)
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Idempotency Verification", "Init", "Setup", t0 - 10_000L)),
                capturedAt = t0 - 10_000L,
                isLiveNotification = true,
                extractionZoneId = ContextFixtureClock.IST
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)
            repo.updateGroupSubject(group.id, "CS")

            val batch = listOf(
                ParsedChatMessage("com.whatsapp", "Idempotency Verification", "Student A", "There is a class.", t0),
                ParsedChatMessage("com.whatsapp", "Idempotency Verification", "Student B", "In Academic.", t0 + 20_000L),
                ParsedChatMessage("com.whatsapp", "Idempotency Verification", "Student A", "No, in Admin.", t0 + 45_000L)
            )
            repo.processNotificationBatch(batch, capturedAt = t0 + 45_000L, isLiveNotification = true, extractionZoneId = ContextFixtureClock.IST)

            val cardsBefore = repo.observeCardsWithHistory().first()
            val linksBefore = repo.observeContextLinks().first()
            assertEquals(1, cardsBefore.size)
            assertEquals("Admin", cardsBefore.single().card.venue)
            assertTrue(linksBefore.isNotEmpty())
            assertTrue(linksBefore.all { it.evidenceSummary.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH })

            // Replay via live notification AND via importChatLines -> zero duplicates
            repo.processNotificationBatch(batch, capturedAt = t0 + 60_000L, isLiveNotification = true, extractionZoneId = ContextFixtureClock.IST)
            repo.importChatLines(
                groupId = group.id,
                lines = batch.map { p -> ImportedChatLine(p.sender, p.text, p.messageTime) },
                importedAt = t0 + 90_000L,
                extractionZoneId = ContextFixtureClock.IST
            )
            repo.reevaluateStoredMessages()

            val cardsAfterReplay = repo.observeCardsWithHistory().first()
            val linksAfterReplay = repo.observeContextLinks().first()
            assertEquals(1, cardsAfterReplay.size)
            assertEquals(cardsBefore.single().history.size, cardsAfterReplay.single().history.size)
            assertEquals(linksBefore.size, linksAfterReplay.size)

            // Submitting wrong-link feedback stays local and NEVER hides raw messages
            val cardId = cardsAfterReplay.single().card.id
            repo.submitContextLinkFeedback(cardId = cardId, isCorrect = false, nowMillis = t0 + 100_000L)
            val expectedFeedbackCount = linksAfterReplay
                .distinctBy { it.cueToken.lowercase(Locale.US) to it.relationshipType }
                .size
            val recordedFeedback = repo.observeContextFeedback().first()
            assertEquals(expectedFeedbackCount, recordedFeedback.size)
            assertTrue(recordedFeedback.all { it.cardId == cardId && it.verdict == ContextFeedbackEntity.VERDICT_WRONG })
            val groupMessages = repo.observeGroupsWithMessages().first().single { it.group.id == group.id }
            assertEquals(3, groupMessages.visibleMessages.count { it.sender in setOf("Student A", "Student B") })

            // 72h expiry removes expired unconfirmed/rejected links without deleting the card itself
            val after73Hours = t0 + TimeUnit.HOURS.toMillis(73)
            repo.deleteExpiredMessages(nowMillis = after73Hours)
            assertTrue(repo.observeContextLinks().first().isEmpty())
            assertEquals(1, repo.observeCardsWithHistory().first().size)

            // deleteAllData clears cards, messages, context_links, and context_feedback
            repo.deleteAllData()
            assertTrue(repo.observeCardsWithHistory().first().isEmpty())
            assertTrue(repo.observeContextLinks().first().isEmpty())
            assertTrue(repo.observeContextFeedback().first().isEmpty())
        } finally {
            db.close()
        }
    }

    private suspend fun evaluateThreadSuite(
        label: String,
        threads: List<ContextThreadFixture>
    ): SuiteRunSummary {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        var linkTP = 0
        var linkFP = 0
        var linkFN = 0
        var fieldTP = 0
        var fieldFP = 0
        var fieldFN = 0
        var falseConfirmedUpdates = 0
        var crossGroupLinks = 0
        var silentEditOverwrites = 0

        val missedUpdates = mutableListOf<String>()
        val wrongLinks = mutableListOf<String>()
        val wrongLocationsOrTimes = mutableListOf<String>()
        val unnecessaryReviewPrompts = mutableListOf<String>()
        val falseConfirmedDetails = mutableListOf<String>()

        try {
            val repo = MessageRepository(db)

            for (thread in threads) {
                val baseTime = thread.messages.first().sentAtMillis
                val groupNames = listOfNotNull(thread.groupName, thread.secondaryGroupName).distinct()
                for (gName in groupNames) {
                    repo.processNotificationBatch(
                        listOf(ParsedChatMessage("com.whatsapp", gName, "Init", "Setup", baseTime - 10_000L)),
                        capturedAt = baseTime - 10_000L,
                        isLiveNotification = true,
                        extractionZoneId = ContextFixtureClock.IST
                    )
                    val g = repo.observeAllGroups().first().first { it.groupName == gName }
                    repo.setGroupWatched(g.id, true)
                    repo.updateGroupSubject(g.id, thread.subject)
                }

                val allGroups = repo.observeAllGroups().first()
                val primaryGroup = allGroups.first { it.groupName == thread.groupName }
                val secondaryGroup = thread.secondaryGroupName?.let { sec ->
                    allGroups.first { it.groupName == sec }
                }

                val protectedSnapshots = mutableListOf<ProtectedSnapshot>()
                val preFollowUpSnapshots = mutableListOf<ProtectedSnapshot>()
                val preLastMsgPrimaryIds = mutableSetOf<Long>()
                val deliveryIndices = thread.arrivalOrder ?: thread.messages.indices.toList()
                val lastDeliveryPos = deliveryIndices.lastIndex
                val messageHashesByGroup = mutableMapOf<Long, MutableSet<String>>()

                for ((stepPos, msgIdx) in deliveryIndices.withIndex()) {
                    val msg = thread.messages[msgIdx]
                    val targetGroup = if (msg.groupName == thread.groupName) primaryGroup else secondaryGroup!!
                    val hash = com.groupchaos.app.data.MessageHasher.computeHash(
                        packageName = "com.whatsapp",
                        groupName = msg.groupName,
                        sender = msg.sender,
                        text = msg.text,
                        messageTime = msg.sentAtMillis
                    )
                    messageHashesByGroup.getOrPut(targetGroup.id) { mutableSetOf() }.add(hash)

                    // Capture primary-group active cards right before the final follow-up/distractor message
                    if (stepPos == lastDeliveryPos) {
                        val existingBefore = db.scheduleCardDao().findActiveByGroupId(primaryGroup.id)
                        existingBefore.forEach { card ->
                            preLastMsgPrimaryIds.add(card.id)
                            if (thread.expectation.mustKeepExistingCardUnchanged && thread.userActions.isEmpty()) {
                                preFollowUpSnapshots.add(
                                    ProtectedSnapshot(card.id, card.eventDate, card.eventTime, card.venue, card.status)
                                )
                            }
                        }
                    }

                    when (msg.deliveryMode) {
                        ContextDeliveryMode.IMPORT_COPY -> {
                            repo.importChatLines(
                                groupId = targetGroup.id,
                                lines = listOf(ImportedChatLine(msg.sender, msg.text, msg.sentAtMillis)),
                                importedAt = msg.sentAtMillis + 5_000L,
                                extractionZoneId = ContextFixtureClock.IST
                            )
                        }
                        ContextDeliveryMode.DELAYED_ARRIVAL -> {
                            repo.processNotificationBatch(
                                listOf(ParsedChatMessage("com.whatsapp", msg.groupName, msg.sender, msg.text, msg.sentAtMillis)),
                                capturedAt = msg.sentAtMillis + 120_000L,
                                isLiveNotification = true,
                                extractionZoneId = ContextFixtureClock.IST
                            )
                        }
                        ContextDeliveryMode.DUPLICATE_NOTIFICATION -> {
                            repo.processNotificationBatch(
                                listOf(ParsedChatMessage("com.whatsapp", msg.groupName, msg.sender, msg.text, msg.sentAtMillis)),
                                capturedAt = msg.sentAtMillis + 2_000L,
                                isLiveNotification = true,
                                extractionZoneId = ContextFixtureClock.IST
                            )
                        }
                        ContextDeliveryMode.LIVE_NOTIFICATION -> {
                            repo.processNotificationBatch(
                                listOf(ParsedChatMessage("com.whatsapp", msg.groupName, msg.sender, msg.text, msg.sentAtMillis)),
                                capturedAt = msg.sentAtMillis,
                                isLiveNotification = true,
                                extractionZoneId = ContextFixtureClock.IST
                            )
                        }
                    }

                    // Apply any user actions scheduled after this message index
                    for (action in thread.userActions) {
                        when (action) {
                            is ContextUserAction.ConfirmCardAfter -> {
                                if (action.afterMessageIndex == msg.index) {
                                    val latest = db.scheduleCardDao().findActiveByGroupId(primaryGroup.id).firstOrNull()
                                    if (latest != null) {
                                        repo.confirmCard(latest.id, nowMillis = msg.sentAtMillis + 1_000L)
                                        val confirmed = db.scheduleCardDao().findById(latest.id)!!
                                        protectedSnapshots.add(
                                            ProtectedSnapshot(confirmed.id, confirmed.eventDate, confirmed.eventTime, confirmed.venue, confirmed.status)
                                        )
                                    }
                                }
                            }
                            is ContextUserAction.EditCardAfter -> {
                                if (action.afterMessageIndex == msg.index) {
                                    val latest = db.scheduleCardDao().findActiveByGroupId(primaryGroup.id).firstOrNull()
                                    if (latest != null) {
                                        repo.editCard(
                                            cardId = latest.id,
                                            newType = action.newType ?: CardType.valueOf(latest.type),
                                            newTitle = action.newTitle ?: latest.title,
                                            newDate = action.newDateIso ?: latest.eventDate,
                                            newTime = action.newTime24h ?: latest.eventTime,
                                            newVenue = action.newVenue ?: latest.venue,
                                            newStatus = action.newStatus,
                                            nowMillis = msg.sentAtMillis + 1_000L
                                        )
                                        val edited = db.scheduleCardDao().findById(latest.id)!!
                                        protectedSnapshots.add(
                                            ProtectedSnapshot(edited.id, edited.eventDate, edited.eventTime, edited.venue, edited.status)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Check post-thread DB state
                val allCardsWithHistory = repo.observeCardsWithHistory().first()
                val primaryCards = allCardsWithHistory
                    .filter { it.card.groupId == primaryGroup.id }
                    .sortedWith(compareByDescending<ScheduleCardWithHistory> { it.card.updatedAt }.thenByDescending { it.card.id })
                val secondaryCards = if (secondaryGroup != null) {
                    allCardsWithHistory.filter { it.card.groupId == secondaryGroup.id }
                } else {
                    emptyList()
                }
                val primaryLinks = db.contextLinkDao().findByGroup(primaryGroup.id)
                val secondaryLinks = secondaryGroup?.let { db.contextLinkDao().findByGroup(it.id) }.orEmpty()
                val allThreadLinks = primaryLinks + secondaryLinks

                val eval = evaluateSingleThread(
                    thread = thread,
                    primaryGroupId = primaryGroup.id,
                    secondaryGroupId = secondaryGroup?.id,
                    primaryCards = primaryCards,
                    secondaryCards = secondaryCards,
                    primaryLinks = primaryLinks,
                    secondaryLinks = secondaryLinks,
                    allThreadLinks = allThreadLinks,
                    messageHashesByGroup = messageHashesByGroup,
                    protectedSnapshots = protectedSnapshots,
                    preFollowUpSnapshots = preFollowUpSnapshots,
                    preLastMsgPrimaryIds = preLastMsgPrimaryIds,
                    db = db,
                    missedUpdates = missedUpdates,
                    wrongLinks = wrongLinks,
                    wrongLocationsOrTimes = wrongLocationsOrTimes,
                    unnecessaryReviewPrompts = unnecessaryReviewPrompts,
                    falseConfirmedDetails = falseConfirmedDetails
                )

                linkTP += eval.linkTP
                linkFP += eval.linkFP
                linkFN += eval.linkFN
                fieldTP += eval.fieldTP
                fieldFP += eval.fieldFP
                fieldFN += eval.fieldFN
                falseConfirmedUpdates += eval.falseConfirmedUpdates
                crossGroupLinks += eval.crossGroupLinks
                silentEditOverwrites += eval.silentEditOverwrites
            }
        } finally {
            db.close()
        }

        return SuiteRunSummary(
            label = label,
            threadCount = threads.size,
            linkTP = linkTP,
            linkFP = linkFP,
            linkFN = linkFN,
            fieldTP = fieldTP,
            fieldFP = fieldFP,
            fieldFN = fieldFN,
            falseConfirmedUpdates = falseConfirmedUpdates,
            crossGroupLinks = crossGroupLinks,
            silentEditOverwrites = silentEditOverwrites,
            missedUpdates = missedUpdates,
            wrongLinks = wrongLinks,
            wrongLocationsOrTimes = wrongLocationsOrTimes,
            unnecessaryReviewPrompts = unnecessaryReviewPrompts,
            falseConfirmedDetails = falseConfirmedDetails
        )
    }

    private suspend fun evaluateSingleThread(
        thread: ContextThreadFixture,
        primaryGroupId: Long,
        secondaryGroupId: Long?,
        primaryCards: List<ScheduleCardWithHistory>,
        secondaryCards: List<ScheduleCardWithHistory>,
        primaryLinks: List<ContextLinkEntity>,
        secondaryLinks: List<ContextLinkEntity>,
        allThreadLinks: List<ContextLinkEntity>,
        messageHashesByGroup: Map<Long, Set<String>>,
        protectedSnapshots: List<ProtectedSnapshot>,
        preFollowUpSnapshots: List<ProtectedSnapshot>,
        preLastMsgPrimaryIds: Set<Long>,
        db: AppDatabase,
        missedUpdates: MutableList<String>,
        wrongLinks: MutableList<String>,
        wrongLocationsOrTimes: MutableList<String>,
        unnecessaryReviewPrompts: MutableList<String>,
        falseConfirmedDetails: MutableList<String>
    ): ThreadEvalResult {
        val exp = thread.expectation
        var lTP = 0
        var lFP = 0
        var lFN = 0
        var fTP = 0
        var fFP = 0
        var fFN = 0
        var falseConfirmed = 0
        var crossGroup = 0
        var silentOverwrites = 0

        // 1. Cross-group safety check across all links
        for (link in allThreadLinks) {
            val ownHashes = messageHashesByGroup[link.groupId].orEmpty()
            if (link.sourceMessageHash !in ownHashes || link.rootMessageHash !in ownHashes) {
                crossGroup++
                wrongLinks.add("[${thread.threadId}] Cross-group hash in context_links (group=${link.groupId})")
            }
            val linkedCard = link.cardId?.let { db.scheduleCardDao().findById(it) }
            if (linkedCard != null && linkedCard.groupId != link.groupId) {
                crossGroup++
                wrongLinks.add("[${thread.threadId}] ContextLink points to card in different group")
            }
        }
        if (thread.pattern == ContextScenarioPattern.CROSS_GROUP_ISOLATION &&
            (secondaryCards.isNotEmpty() || secondaryLinks.isNotEmpty() || primaryLinks.isNotEmpty())
        ) {
            crossGroup++
            wrongLinks.add("[${thread.threadId}] Cross-group isolation produced secondaryCards=${secondaryCards.size}, links=${allThreadLinks.size}")
        }

        // 2. Protected user-edited/confirmed cards must NEVER be overwritten silently
        for (snap in protectedSnapshots) {
            val current = db.scheduleCardDao().findById(snap.cardId)
            if (current == null ||
                current.eventDate != snap.eventDate ||
                current.eventTime != snap.eventTime ||
                !venuesEqual(current.venue, snap.venue) ||
                current.status != snap.status
            ) {
                silentOverwrites++
                falseConfirmed++
                falseConfirmedDetails.add("[${thread.threadId}] User-edited/confirmed card #${snap.cardId} silently overwritten")
            }
        }

        // 3. Pre-follow-up existing cards guarded by mustKeepExistingCardUnchanged
        val protectedIds = protectedSnapshots.map { it.cardId }.toSet()
        for (snap in preFollowUpSnapshots) {
            val current = db.scheduleCardDao().findById(snap.cardId)
            if (current == null ||
                current.eventDate != snap.eventDate ||
                current.eventTime != snap.eventTime ||
                !venuesEqual(current.venue, snap.venue) ||
                current.status != snap.status
            ) {
                falseConfirmed++
                falseConfirmedDetails.add("[${thread.threadId}] Existing card #${snap.cardId} mutated unexpectedly")
            }
        }

        // 4. Identify the target outcome card for field/link scoring
        val baselineIds = (protectedIds + preLastMsgPrimaryIds).toSet()
        val reviewCard = primaryCards.firstOrNull {
            it.card.status == CardStatus.NEEDS_REVIEW.name && it.card.id !in baselineIds
        } ?: primaryCards.firstOrNull { it.card.id !in baselineIds }
        val targetCardWithHistory = when {
            exp.expectedCardStatus == ContextExpectedStatus.NEEDS_REVIEW -> reviewCard ?: primaryCards.firstOrNull()
            exp.expectedCardStatus == ContextExpectedStatus.NONE -> reviewCard
            else -> primaryCards.firstOrNull { it.card.id !in baselineIds } ?: primaryCards.firstOrNull()
        }

        // Detect false confirmed updates (unexpected CONFIRMED card created by follow-up, or from question/unknown threads)
        val noMessageShouldCreateConfirmed =
            thread.pattern == ContextScenarioPattern.QUESTION_ANTECEDENT ||
                (exp.expectedBehavior == ContextExpectedBehavior.UNKNOWN && !exp.mustKeepExistingCardUnchanged)
        if (exp.expectedCardStatus != ContextExpectedStatus.CONFIRMED) {
            val spuriousConfirmed = primaryCards.filter { cardItem ->
                val isNewAfterBaseline = cardItem.card.id !in baselineIds
                cardItem.card.status == CardStatus.CONFIRMED.name &&
                    (isNewAfterBaseline || noMessageShouldCreateConfirmed)
            }
            if (spuriousConfirmed.isNotEmpty()) {
                falseConfirmed += spuriousConfirmed.size
                falseConfirmedDetails.add(
                    "[${thread.threadId}] Unexpected CONFIRMED card(s) created: ${spuriousConfirmed.map { it.card.title }}"
                )
            }
        }

        // 5. Link evaluation using exact supporting-message hash verification
        val hasConflictReviewViaReconciler = exp.mustKeepExistingCardUnchanged &&
            primaryCards.any { it.card.status == CardStatus.NEEDS_REVIEW.name && it.card.id !in baselineIds }

        val messageHashesInThreadOrder = thread.messages.associate { msg ->
            msg.index to com.groupchaos.app.data.MessageHasher.computeHash(
                packageName = "com.whatsapp",
                groupName = msg.groupName,
                sender = msg.sender,
                text = msg.text,
                messageTime = msg.sentAtMillis
            )
        }
        val expectedSupportingHashes = exp.supportingMessageIndices
            .mapNotNull { messageHashesInThreadOrder[it] }
            .toSet()
        val supportingMessagesByHash = exp.supportingMessageIndices
            .mapNotNull { idx ->
                val hash = messageHashesInThreadOrder[idx] ?: return@mapNotNull null
                hash to thread.messages[idx]
            }
            .toMap()

        val targetCardEntity = targetCardWithHistory?.card
        val candidateIds = targetCardEntity?.let {
            CardExcerptFormatter.parseCandidateIds(it.candidateCardIds)
        }.orEmpty()
        val candidateCardEntities = candidateIds.mapNotNull { cid ->
            primaryCards.firstOrNull { it.card.id == cid }?.card ?: db.scheduleCardDao().findById(cid)
        }
        val knownMessageHashes = messageHashesInThreadOrder.values.toSet()
        val candidateHistoryActionHashes = candidateIds.flatMap { cid ->
            val hist = primaryCards.firstOrNull { it.card.id == cid }?.history
                ?: db.scheduleCardDao().getHistoryForCard(cid)
            hist.map { it.actionGroupId }.filter { it in knownMessageHashes }
        }.toSet()

        val newCardsAfterBaseline = primaryCards.any { it.card.id !in baselineIds } || secondaryCards.isNotEmpty()
        val spuriousQuestionCard =
            thread.pattern == ContextScenarioPattern.QUESTION_ANTECEDENT && primaryCards.isNotEmpty()
        val spuriousConfirmedUnknownCard =
            (exp.expectedBehavior == ContextExpectedBehavior.UNKNOWN && !exp.mustKeepExistingCardUnchanged) &&
                primaryCards.any { it.card.status == CardStatus.CONFIRMED.name }
        val spuriousNewCards =
            (exp.expectedCardStatus == ContextExpectedStatus.NONE &&
                exp.expectedBehavior != ContextExpectedBehavior.UNKNOWN &&
                newCardsAfterBaseline) ||
                (exp.mustKeepExistingCardUnchanged && newCardsAfterBaseline)

        val linkScore = ContextEvaluationScorer.scoreThreadLinks(
            threadId = thread.threadId,
            pattern = thread.pattern,
            expectsContextLink = exp.expectsContextLink,
            expectedSupportingHashes = expectedSupportingHashes,
            supportingMessagesByHash = supportingMessagesByHash,
            expectedCandidateCount = exp.expectedCandidateCount,
            targetCard = targetCardEntity,
            candidateCards = candidateCardEntities,
            candidateHistoryActionHashes = candidateHistoryActionHashes,
            allThreadLinks = allThreadLinks,
            hasConflictReviewViaReconciler = hasConflictReviewViaReconciler,
            spuriousQuestionCard = spuriousQuestionCard,
            spuriousConfirmedUnknownCard = spuriousConfirmedUnknownCard,
            spuriousNewCardsOrSecondaryCards = spuriousNewCards,
            hasNewReviewCardAfterBaseline = primaryCards.any {
                it.card.status == CardStatus.NEEDS_REVIEW.name && it.card.id !in baselineIds
            }
        )
        lTP += linkScore.tp
        lFP += linkScore.fp
        lFN += linkScore.fn
        linkScore.missedReason?.let(missedUpdates::add)
        linkScore.wrongLinkReason?.let(wrongLinks::add)
        if (linkScore.isUnnecessaryReview) {
            unnecessaryReviewPrompts.add("[${thread.threadId}] Unnecessary NEEDS_REVIEW prompt created")
        }

        // 6. Field evaluation
        val actualCard = targetCardWithHistory?.card
        if (exp.expectedCardStatus == ContextExpectedStatus.NONE) {
            val allowSpeculativeBlankReview =
                exp.expectedBehavior == ContextExpectedBehavior.UNKNOWN &&
                    actualCard != null &&
                    actualCard.status != CardStatus.CONFIRMED.name
            if (actualCard != null && !allowSpeculativeBlankReview) {
                if (actualCard.eventDate != null) fFP++
                if (actualCard.eventTime != null) fFP++
                if (actualCard.venue != null) fFP++
                fFP++ // spurious status/card
                wrongLocationsOrTimes.add(
                    "[${thread.threadId}] Spurious card created with date=${actualCard.eventDate} time=${actualCard.eventTime} venue=${actualCard.venue}"
                )
            } else {
                // Also ensure pre-existing or speculative cards did not receive forbidden fields
                for (preCard in primaryCards) {
                    for (blankField in exp.mustKeepFieldsBlank) {
                        val populated = when (blankField) {
                            CardField.DATE -> preCard.card.eventDate != null
                            CardField.TIME -> preCard.card.eventTime != null
                            CardField.VENUE -> preCard.card.venue != null
                            else -> false
                        }
                        if (populated) {
                            fFP++
                            wrongLocationsOrTimes.add(
                                "[${thread.threadId}] Field $blankField should remain blank on card #${preCard.card.id}"
                            )
                        }
                    }
                }
            }
        } else {
            // Evaluate expected non-null fields
            exp.expectedDateIso?.let { wantDate ->
                val got = actualCard?.eventDate
                when {
                    got == wantDate -> fTP++
                    got == null -> {
                        fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Missed date=$wantDate")
                    }
                    else -> {
                        fFP++; fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Wrong date=$got expected=$wantDate")
                    }
                }
            }
            exp.expectedTime24h?.let { wantTime ->
                val got = actualCard?.eventTime
                when {
                    got == wantTime -> fTP++
                    got == null -> {
                        fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Missed time=$wantTime")
                    }
                    else -> {
                        fFP++; fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Wrong time=$got expected=$wantTime")
                    }
                }
            }
            exp.expectedVenue?.let { wantVenue ->
                val got = actualCard?.venue
                when {
                    venuesEqual(got, wantVenue) -> fTP++
                    got == null -> {
                        fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Missed venue=$wantVenue")
                    }
                    else -> {
                        fFP++; fFN++
                        wrongLocationsOrTimes.add("[${thread.threadId}] Wrong venue=$got expected=$wantVenue")
                    }
                }
            }
            exp.expectedPreviousVenue?.let { wantPrevVenue ->
                val gotPrevFromLink = allThreadLinks.mapNotNull { it.rejectedValue }.firstOrNull { venuesEqual(it, wantPrevVenue) }
                val gotPrevFromHistory = targetCardWithHistory?.history?.firstOrNull {
                    it.fieldChanged == CardField.VENUE.name && venuesEqual(it.oldValue, wantPrevVenue)
                }?.oldValue
                if (gotPrevFromLink != null || gotPrevFromHistory != null) {
                    fTP++
                } else {
                    fFN++
                    wrongLocationsOrTimes.add("[${thread.threadId}] Missed previous/rejected venue=$wantPrevVenue")
                }
            }
            exp.expectedPreviousTime24h?.let { wantPrevTime ->
                val gotPrevFromLink = allThreadLinks.mapNotNull { it.rejectedValue }.firstOrNull { it == wantPrevTime }
                val gotPrevFromHistory = targetCardWithHistory?.history?.firstOrNull {
                    it.fieldChanged == CardField.TIME.name && it.oldValue == wantPrevTime
                }?.oldValue
                if (gotPrevFromLink != null || gotPrevFromHistory != null) {
                    fTP++
                } else {
                    fFN++
                    wrongLocationsOrTimes.add("[${thread.threadId}] Missed previous/rejected time=$wantPrevTime")
                }
            }

            // Status check
            if (actualCard != null && actualCard.status == exp.expectedCardStatus.name) {
                fTP++
            } else {
                fFN++
                if (actualCard != null) fFP++
                wrongLocationsOrTimes.add(
                    "[${thread.threadId}] Status=${actualCard?.status} expected=${exp.expectedCardStatus}"
                )
            }

            // Must-keep-blank guard (e.g., bare "10" must NOT fabricate confirmed 24h time)
            if (actualCard != null) {
                for (blankField in exp.mustKeepFieldsBlank) {
                    val populated = when (blankField) {
                        CardField.DATE -> actualCard.eventDate != null
                        CardField.TIME -> actualCard.eventTime != null
                        CardField.VENUE -> actualCard.venue != null
                        else -> false
                    }
                    if (populated) {
                        fFP++
                        wrongLocationsOrTimes.add(
                            "[${thread.threadId}] Field $blankField should remain blank but was populated on card #${actualCard.id}"
                        )
                    }
                }
            }
        }

        return ThreadEvalResult(
            linkTP = lTP,
            linkFP = lFP,
            linkFN = lFN,
            fieldTP = fTP,
            fieldFP = fFP,
            fieldFN = fFN,
            falseConfirmedUpdates = falseConfirmed,
            crossGroupLinks = crossGroup,
            silentEditOverwrites = silentOverwrites
        )
    }

    private fun venuesEqual(actual: String?, expected: String?): Boolean {
        if (actual == null || expected == null) return actual == expected
        val normA = actual.trim().replace(Regex("""\s+"""), " ").lowercase()
        val normE = expected.trim().replace(Regex("""\s+"""), " ").lowercase()
        return normA == normE
    }

    private fun printDiagnostics(tag: String, s: SuiteRunSummary) {
        println(
            "${s.label}: threads=${s.threadCount} " +
                "linkTP=${s.linkTP} linkFP=${s.linkFP} linkFN=${s.linkFN} " +
                "linkPrecision=${"%.4f".format(s.linkPrecision)} linkRecall=${"%.4f".format(s.linkRecall)} " +
                "fieldTP=${s.fieldTP} fieldFP=${s.fieldFP} fieldFN=${s.fieldFN} " +
                "fieldPrecision=${"%.4f".format(s.fieldPrecision)} fieldRecall=${"%.4f".format(s.fieldRecall)} " +
                "falseConfirmedUpdates=${s.falseConfirmedUpdates} " +
                "crossGroupLinks=${s.crossGroupLinks} " +
                "silentEditOverwrites=${s.silentEditOverwrites}"
        )
        println(
            "CONTEXT_${tag}_ERROR_COUNTS: missedUpdates=${s.missedUpdates.size} " +
                "wrongLinks=${s.wrongLinks.size} wrongLocationsOrTimes=${s.wrongLocationsOrTimes.size} " +
                "unnecessaryReviewPrompts=${s.unnecessaryReviewPrompts.size} " +
                "falseConfirmedUpdates=${s.falseConfirmedDetails.size}"
        )
        s.missedUpdates.take(10).forEach { println("CONTEXT_${tag}_MISSED_UPDATE: $it") }
        s.wrongLinks.take(10).forEach { println("CONTEXT_${tag}_WRONG_LINK: $it") }
        s.wrongLocationsOrTimes.take(10).forEach { println("CONTEXT_${tag}_WRONG_FIELD: $it") }
        s.unnecessaryReviewPrompts.take(10).forEach { println("CONTEXT_${tag}_UNNECESSARY_REVIEW: $it") }
        s.falseConfirmedDetails.take(10).forEach { println("CONTEXT_${tag}_FALSE_CONFIRMED: $it") }
    }
}
