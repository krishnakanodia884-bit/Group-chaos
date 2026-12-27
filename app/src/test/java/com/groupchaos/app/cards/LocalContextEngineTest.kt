package com.groupchaos.app.cards

import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LocalContextEngineTest {

    private val ist: ZoneId = ZoneId.of("Asia/Kolkata")
    private val baseMillis: Long = ZonedDateTime.of(2026, 3, 9, 10, 0, 0, 0, ist)
        .toInstant()
        .toEpochMilli()

    private fun msg(
        id: Long,
        groupId: Long = 1L,
        sender: String,
        text: String,
        offsetMs: Long
    ): MessageEntity {
        val time = baseMillis + offsetMs
        return MessageEntity(
            id = id,
            groupId = groupId,
            packageName = "com.whatsapp",
            groupName = "Group $groupId",
            sender = sender,
            text = text,
            messageTime = time,
            capturedAt = time,
            dedupeHash = MessageHasher.computeHash("com.whatsapp", "Group $groupId", sender, text, time)
        )
    }

    private fun card(
        id: Long,
        groupId: Long = 1L,
        title: String = "Class",
        eventDate: String? = null,
        eventTime: String? = null,
        venue: String? = null,
        status: CardStatus = CardStatus.NEEDS_REVIEW,
        reviewReason: String? = LocalContextEngine.REASON_MULTI_PERSON_CONTEXT,
        editedFields: String = "",
        sourceSender: String = "Student B",
        sourceTime: Long = baseMillis + 20_000L,
        sourceExcerpt: String = "There is a class. / In academic.",
        sourceMessageHash: String = ""
    ) = ScheduleCardEntity(
        id = id,
        type = CardType.SCHEDULE.name,
        title = title,
        eventDate = eventDate,
        eventTime = eventTime,
        venue = venue,
        status = status.name,
        subject = "CS",
        groupId = groupId,
        groupName = "Group $groupId",
        confidence = if (status == CardStatus.CONFIRMED) CardConfidence.HIGH.name else CardConfidence.LOW.name,
        sourceSender = sourceSender,
        sourceTime = sourceTime,
        sourceExcerpt = sourceExcerpt,
        sourceMessageHash = sourceMessageHash,
        editedFields = editedFields,
        reviewReason = reviewReason,
        createdAt = sourceTime,
        updatedAt = sourceTime
    )

    @Test
    fun case1_singlePersonLocationFollowUpCreatesNeedsReviewCard() {
        val m1 = msg(1, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val m2 = msg(2, sender = "Person A", text = "In Admin.", offsetMs = 30_000)

        assertEquals(ContextProposal.NoMatch, LocalContextEngine.evaluate(m1, emptyList(), emptyList(), "CS", ist))

        val proposal = LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist)
        assertTrue(proposal is ContextProposal.CreateReviewCard)
        val create = proposal as ContextProposal.CreateReviewCard
        assertEquals("Class", create.extracted.title)
        assertEquals("Admin", create.extracted.venue)
        assertEquals(CardStatus.NEEDS_REVIEW, create.extracted.status)
        assertEquals(LocalContextEngine.REASON_FOLLOW_UP_LOCATION, create.extracted.reviewReason)
        assertTrue(create.sourceText.contains("There is a class."))
        assertTrue(create.sourceText.contains("In Admin."))
        assertEquals(ContextRelationshipType.LOCATION_REPLY, create.linkRecords.single().relationshipType)
        assertEquals("Admin", create.linkRecords.single().proposedValue)
    }

    @Test
    fun case2_multiPersonCorrectionUpdatesInFlightNeedsReviewCardAndPreservesHistory() {
        val m1 = msg(1, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val m2 = msg(2, sender = "Person B", text = "In academic.", offsetMs = 20_000)
        val m3 = msg(3, sender = "Person A", text = "No, in admin.", offsetMs = 45_000)

        val step2 = LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist)
        assertTrue(step2 is ContextProposal.CreateReviewCard)
        val createPlan = LocalContextEngine.toCreateCardPlan(
            proposal = step2 as ContextProposal.CreateReviewCard,
            groupId = 1L,
            groupName = "Group 1",
            subject = "CS",
            sender = m2.sender,
            sentAtMillis = m2.messageTime,
            sourceMessageHash = m2.dedupeHash
        )
        assertEquals("Academic", createPlan.card.venue)
        assertEquals(CardStatus.NEEDS_REVIEW.name, createPlan.card.status)
        assertEquals(LocalContextEngine.REASON_MULTI_PERSON_CONTEXT, createPlan.card.reviewReason)

        val inFlightCard = createPlan.card.copy(id = 10L)
        val step3 = LocalContextEngine.evaluate(
            currentMessage = m3,
            recentGroupMessages = listOf(m1, m2),
            existingGroupCards = listOf(inFlightCard),
            subject = "CS",
            zoneId = ist
        )
        assertTrue(step3 is ContextProposal.UpdateReviewSuggestion)
        val update = step3 as ContextProposal.UpdateReviewSuggestion
        assertEquals(10L, update.targetCardId)
        assertEquals("Admin", update.updatedCard.venue)
        assertEquals(CardStatus.NEEDS_REVIEW.name, update.updatedCard.status)
        assertEquals(LocalContextEngine.REASON_CONTEXT_CORRECTION, update.updatedCard.reviewReason)
        assertTrue(update.updatedCard.sourceExcerpt.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH)
        assertTrue(update.updatedCard.sourceExcerpt.contains("In academic."))
        assertTrue(update.updatedCard.sourceExcerpt.contains("No, in admin."))

        val venueHistory = update.newHistory.single { it.fieldChanged == CardField.VENUE.name }
        assertEquals("Academic", venueHistory.oldValue)
        assertEquals("Admin", venueHistory.newValue)
        assertEquals(ContextRelationshipType.CORRECTION, update.linkRecord.relationshipType)
        assertEquals("Academic", update.linkRecord.rejectedValue)
        assertEquals("Admin", update.linkRecord.proposedValue)
    }

    @Test
    fun case3_bareTimeQuestionAndCorrectionKeepsTimeAmbiguousAndProtectsConfirmedTime() {
        val m1 = msg(1, sender = "Person A", text = "Class tomorrow at 10.", offsetMs = 0)
        val m2 = msg(2, sender = "Person B", text = "At 11?", offsetMs = 20_000)
        val m3 = msg(3, sender = "Person A", text = "No, 10.", offsetMs = 40_000)

        // Surgical fix check on OfflineCardExtractor
        val extracted1 = OfflineCardExtractor.extract(m1.text, "CS", m1.messageTime, ist)
        assertNotNull(extracted1)
        assertEquals("2026-03-10", extracted1!!.eventDateIso)
        assertNull(extracted1.eventTime24h)
        assertEquals("10", extracted1.ambiguousTimeRaw)
        assertEquals(CardStatus.UNCONFIRMED, extracted1.status)
        assertEquals("AMBIGUOUS_TIME", extracted1.reviewReason)

        val unconfirmedCard = card(
            id = 21L,
            title = "Class",
            eventDate = "2026-03-10",
            eventTime = null,
            status = CardStatus.UNCONFIRMED,
            reviewReason = "AMBIGUOUS_TIME",
            sourceSender = m1.sender,
            sourceTime = m1.messageTime,
            sourceExcerpt = m1.text,
            sourceMessageHash = m1.dedupeHash
        )

        // "At 11?" must NOT change card or create spurious card
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(m2, listOf(m1), listOf(unconfirmedCard), "CS", ist)
        )

        // "No, 10." proposes ambiguous 10 for review without inventing AM/PM
        val step3 = LocalContextEngine.evaluate(m3, listOf(m1, m2), listOf(unconfirmedCard), "CS", ist)
        assertTrue(step3 is ContextProposal.CreateReviewCard)
        val review = step3 as ContextProposal.CreateReviewCard
        assertNull(review.extracted.eventTime24h)
        assertEquals("10", review.extracted.ambiguousTimeRaw)
        assertEquals("2026-03-10", review.extracted.eventDateIso)
        assertEquals(CardStatus.NEEDS_REVIEW, review.extracted.status)
        assertEquals(LocalContextEngine.REASON_AMBIGUOUS_TIME, review.extracted.reviewReason)
        assertEquals(listOf(21L), review.targetCandidateIds)
        assertEquals("11", review.linkRecords.single().rejectedValue)
        assertEquals("10", review.linkRecords.single().proposedValue)

        // Also verify a confirmed time card is NEVER silently overwritten by "No, 10."
        val confirmedCard = card(
            id = 22L,
            title = "Class",
            eventDate = "2026-03-10",
            eventTime = "10:00",
            status = CardStatus.CONFIRMED,
            reviewReason = null,
            sourceSender = m1.sender,
            sourceTime = m1.messageTime,
            sourceExcerpt = "Class tomorrow at 10:00 AM.",
            sourceMessageHash = m1.dedupeHash
        )
        val step3Confirmed = LocalContextEngine.evaluate(m3, listOf(m1, m2), listOf(confirmedCard), "CS", ist)
        assertTrue(step3Confirmed is ContextProposal.CreateReviewCard)
        assertEquals(listOf(22L), (step3Confirmed as ContextProposal.CreateReviewCard).targetCandidateIds)
    }

    @Test
    fun case4_nonLogisticsChatterInAdminDoesNotLink() {
        val m1 = msg(1, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val chatterSamples = listOf(
            "I lost my pen in Admin.",
            "I am in Admin.",
            "Waiting in Admin for my friend",
            "Forgot my water bottle in Academic."
        )
        chatterSamples.forEachIndexed { idx, text ->
            val m2 = msg(2L + idx, sender = "Person B", text = text, offsetMs = 15_000)
            val proposal = LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist)
            assertEquals("Expected NoMatch for chatter '$text'", ContextProposal.NoMatch, proposal)
        }
    }

    @Test
    fun case5_contradictionCreatesReviewWithoutAutoCancellingExistingCard() {
        val m1 = msg(1, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val m2 = msg(2, sender = "Person B", text = "No class today.", offsetMs = 30_000)

        val proposal = LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist)
        assertTrue(proposal is ContextProposal.CreateReviewCard)
        val review = proposal as ContextProposal.CreateReviewCard
        assertEquals(CardStatus.NEEDS_REVIEW, review.extracted.status)
        assertEquals(LocalContextEngine.REASON_CONTEXT_CONTRADICTION, review.extracted.reviewReason)
        assertEquals(ContextRelationshipType.CONTRADICTION, review.linkRecords.single().relationshipType)

        // With an existing CONFIRMED card, contradiction offers targetCandidateIds and does NOT cancel it
        val confirmed = card(
            id = 30L,
            title = "Class",
            eventDate = "2026-03-09",
            eventTime = "14:00",
            venue = "LT-2",
            status = CardStatus.CONFIRMED,
            reviewReason = null,
            sourceMessageHash = m1.dedupeHash
        )
        val proposalWithCard = LocalContextEngine.evaluate(m2, listOf(m1), listOf(confirmed), "CS", ist)
        assertTrue(proposalWithCard is ContextProposal.CreateReviewCard)
        val reviewWithCard = proposalWithCard as ContextProposal.CreateReviewCard
        assertEquals(LocalContextEngine.REASON_CONTEXT_CONTRADICTION, reviewWithCard.extracted.reviewReason)
        assertEquals(listOf(30L), reviewWithCard.targetCandidateIds)
    }

    @Test
    fun case6_questionAntecedentNeverProducesClassCard() {
        val questions = listOf(
            "Is there a class?",
            "Class hogi kya?",
            "Where is today's class?"
        )
        questions.forEachIndexed { idx, q ->
            val m1 = msg(10L + idx * 2, sender = "Person A", text = q, offsetMs = 0)
            val m2 = msg(11L + idx * 2, sender = "Person B", text = "In Admin.", offsetMs = 20_000)
            assertEquals(
                "Expected NoMatch for question antecedent '$q'",
                ContextProposal.NoMatch,
                LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist)
            )
        }
    }

    @Test
    fun case7_crossGroupMessagesAndCardsAreNeverLinked() {
        val g1Msg = msg(1, groupId = 100L, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val g2Msg = msg(2, groupId = 200L, sender = "Person A", text = "In Admin.", offsetMs = 15_000)
        val g1Card = card(id = 40L, groupId = 100L, venue = "Academic", status = CardStatus.NEEDS_REVIEW)

        val proposal = LocalContextEngine.evaluate(
            currentMessage = g2Msg,
            recentGroupMessages = listOf(g1Msg),
            existingGroupCards = listOf(g1Card),
            subject = "CS",
            zoneId = ist
        )
        assertEquals(ContextProposal.NoMatch, proposal)
    }

    @Test
    fun case8_staleGapInterveningNoiseWindowLimitAndMissingMiddle() {
        // 1. > 5 min stale gap
        val m1 = msg(1, sender = "Person A", text = "There is a class.", offsetMs = 0)
        val m2Stale = msg(2, sender = "Person B", text = "In Admin.", offsetMs = LocalContextEngine.MAX_CONTEXT_WINDOW_MS + 1L)
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(m2Stale, listOf(m1), emptyList(), "CS", ist)
        )

        // Exact 5 min boundary still works
        val m2Boundary = msg(3, sender = "Person B", text = "In Admin.", offsetMs = LocalContextEngine.MAX_CONTEXT_WINDOW_MS)
        assertTrue(LocalContextEngine.evaluate(m2Boundary, listOf(m1), emptyList(), "CS", ist) is ContextProposal.CreateReviewCard)

        // 2. >= 3 unrelated intervening messages drop confidence to NoMatch
        val u1 = msg(4, sender = "C", text = "Anyone bringing notes?", offsetMs = 10_000)
        val u2 = msg(5, sender = "D", text = "I need coffee", offsetMs = 20_000)
        val u3 = msg(6, sender = "E", text = "Good morning guys", offsetMs = 30_000)
        val mAfter3 = msg(7, sender = "B", text = "In Admin.", offsetMs = 40_000)
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(mAfter3, listOf(m1, u1, u2, u3), emptyList(), "CS", ist)
        )

        // 2 intervening messages (< 3) still links
        val mAfter2 = msg(8, sender = "B", text = "In Admin.", offsetMs = 35_000)
        assertTrue(
            LocalContextEngine.evaluate(mAfter2, listOf(m1, u1, u2), emptyList(), "CS", ist) is ContextProposal.CreateReviewCard
        )

        // 3. Antecedent pushed beyond MAX_CONTEXT_MESSAGES (10) -> NoMatch
        val tenFillers = (1..10).map { i ->
            msg(100L + i, sender = "F", text = "msg $i", offsetMs = i * 5_000L)
        }
        val mBeyond10 = msg(200L, sender = "B", text = "In Admin.", offsetMs = 60_000L)
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(mBeyond10, listOf(m1) + tenFillers, emptyList(), "CS", ist)
        )

        // 4. Missing event antecedent (only "No, in Admin.") -> NoMatch
        val orphanCorrection = msg(300L, sender = "A", text = "No, in Admin.", offsetMs = 10_000)
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(orphanCorrection, emptyList(), emptyList(), "CS", ist)
        )
    }

    @Test
    fun case9_inlineAcademicThenNotAcademicAdminBuildingProtectsEditedAndConfirmedCards() {
        val m1 = msg(1, sender = "Person A", text = "Class in Academic.", offsetMs = 0)
        val m2 = msg(2, sender = "Person A", text = "Not Academic, Admin building.", offsetMs = 30_000)

        // Unedited NEEDS_REVIEW card updates cleanly via UpdateReviewSuggestion
        val step1 = LocalContextEngine.evaluate(m1, emptyList(), emptyList(), "CS", ist)
        assertTrue(step1 is ContextProposal.CreateReviewCard)
        val card1 = LocalContextEngine.toCreateCardPlan(
            step1 as ContextProposal.CreateReviewCard, 1L, "Group 1", "CS", m1.sender, m1.messageTime, m1.dedupeHash
        ).card.copy(id = 51L)
        assertEquals("Academic", card1.venue)

        val step2 = LocalContextEngine.evaluate(m2, listOf(m1), listOf(card1), "CS", ist)
        assertTrue(step2 is ContextProposal.UpdateReviewSuggestion)
        val upd = step2 as ContextProposal.UpdateReviewSuggestion
        assertEquals("Admin building", upd.updatedCard.venue)
        assertEquals("Academic", upd.linkRecord.rejectedValue)
        assertEquals("Admin building", upd.linkRecord.proposedValue)
        assertEquals("Academic", upd.newHistory.single().oldValue)
        assertEquals("Admin building", upd.newHistory.single().newValue)

        // If the card was user-edited OR confirmed, NEVER update silently -> create conflict review card
        val userEditedCard = card1.copy(
            status = CardStatus.CONFIRMED.name,
            editedFields = CardExcerptFormatter.serializeEditedFields(setOf(CardField.VENUE)),
            reviewReason = null
        )
        val conflictStep = LocalContextEngine.evaluate(m2, listOf(m1), listOf(userEditedCard), "CS", ist)
        assertTrue(conflictStep is ContextProposal.CreateReviewCard)
        val conflict = conflictStep as ContextProposal.CreateReviewCard
        assertEquals(LocalContextEngine.REASON_USER_EDIT_CONFLICT, conflict.extracted.reviewReason)
        assertEquals("Admin building", conflict.extracted.venue)
        assertEquals("Academic", conflict.extracted.previousVenueHint)
        assertEquals(listOf(51L), conflict.targetCandidateIds)
    }

    @Test
    fun case10_hinglishKalClassAcademicMeinNahiAdminMeinResolvesDateFromOriginalMessage() {
        // Message 1 sent 2026-03-09 23:57 IST -> "kal" must resolve to 2026-03-10 even if correction arrives after midnight!
        val lateNightBase = ZonedDateTime.of(2026, 3, 9, 23, 57, 0, 0, ist).toInstant().toEpochMilli()
        val m1 = MessageEntity(
            id = 1, groupId = 1, packageName = "com.whatsapp", groupName = "G1",
            sender = "A", text = "Kal class hai.", messageTime = lateNightBase, capturedAt = lateNightBase,
            dedupeHash = "h1"
        )
        val m2 = MessageEntity(
            id = 2, groupId = 1, packageName = "com.whatsapp", groupName = "G1",
            sender = "B", text = "Academic mein?", messageTime = lateNightBase + 60_000L, capturedAt = lateNightBase + 60_000L,
            dedupeHash = "h2"
        )
        val m3 = MessageEntity(
            id = 3, groupId = 1, packageName = "com.whatsapp", groupName = "G1",
            sender = "A", text = "Nahi, Admin mein.", messageTime = lateNightBase + 240_000L, capturedAt = lateNightBase + 240_000L,
            dedupeHash = "h3"
        )

        val kalCard = card(
            id = 60L,
            title = "Class",
            eventDate = "2026-03-10",
            status = CardStatus.CONFIRMED,
            reviewReason = null,
            sourceSender = "A",
            sourceTime = m1.messageTime,
            sourceExcerpt = "Kal class hai.",
            sourceMessageHash = "h1"
        )

        // "Academic mein?" is a question -> NoMatch
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(m2, listOf(m1), listOf(kalCard), "CS", ist)
        )

        // "Nahi, Admin mein." creates review card keeping "2026-03-10" and proposing Admin (preserving Academic as rejected)
        val proposal = LocalContextEngine.evaluate(m3, listOf(m1, m2), listOf(kalCard), "CS", ist)
        assertTrue(proposal is ContextProposal.CreateReviewCard)
        val create = proposal as ContextProposal.CreateReviewCard
        assertEquals("2026-03-10", create.extracted.eventDateIso)
        assertEquals("Admin", create.extracted.venue)
        assertEquals("Academic", create.extracted.previousVenueHint)
        assertEquals(CardStatus.NEEDS_REVIEW, create.extracted.status)
        assertEquals(LocalContextEngine.REASON_CONTEXT_CORRECTION, create.extracted.reviewReason)
        assertEquals(listOf(60L), create.targetCandidateIds)
        assertNull(create.linkRecords.single().cardId)
        assertEquals("Academic", create.linkRecords.single().rejectedValue)
        assertEquals("Admin", create.linkRecords.single().proposedValue)
        val plan = LocalContextEngine.toCreateCardPlan(create, 1L, "G1", "CS", m3.sender, m3.messageTime, m3.dedupeHash)
        assertEquals("60", plan.card.candidateCardIds)
        assertTrue(plan.initialHistory.any { it.fieldChanged == CardField.VENUE.name && it.oldValue == "Academic" && it.newValue == "Admin" })
    }

    @Test
    fun case11_twoCompetingClassesNeverChooseSilently() {
        val dbmsCard = card(
            id = 71L,
            title = "DBMS lab",
            eventDate = "2026-03-10",
            eventTime = "10:00",
            status = CardStatus.CONFIRMED,
            reviewReason = null,
            sourceMessageHash = "h_dbms"
        )
        val osCard = card(
            id = 72L,
            title = "OS class",
            eventDate = "2026-03-10",
            eventTime = "14:00",
            status = CardStatus.CONFIRMED,
            reviewReason = null,
            sourceMessageHash = "h_os"
        )
        val mFollow = msg(3, sender = "Student C", text = "in Admin.", offsetMs = 45_000)

        val proposal = LocalContextEngine.evaluate(
            currentMessage = mFollow,
            recentGroupMessages = emptyList(),
            existingGroupCards = listOf(dbmsCard, osCard),
            subject = "CS",
            zoneId = ist
        )
        assertTrue(proposal is ContextProposal.CreateReviewCard)
        val review = proposal as ContextProposal.CreateReviewCard
        assertEquals(LocalContextEngine.REASON_AMBIGUOUS_CONTEXT_TARGET, review.extracted.reviewReason)
        assertEquals("Admin", review.extracted.venue)
        assertEquals(setOf(71L, 72L), review.targetCandidateIds.toSet())
        assertEquals(ContextRelationshipType.AMBIGUOUS_TARGET, review.linkRecords.single().relationshipType)
    }

    @Test
    fun case12_edgeCasesNegatedCancelConfirmationsTimesEqualTimestampsBlankAndAdminSender() {
        // 1. Negated cancellation ("Class is not cancelled") never produces CANCELLED
        assertNull(OfflineCardExtractor.extract("Class is not cancelled.", "CS", baseMillis, ist))
        assertNull(OfflineCardExtractor.extract("Tomorrow's class is not cancelled.", "CS", baseMillis, ist))
        val notCancelledWithTime = OfflineCardExtractor.extract("Class is not cancelled, it is at 2:00 PM in LT-2.", "CS", baseMillis, ist)
        assertNotNull(notCancelledWithTime)
        assertEquals(CardStatus.CONFIRMED, notCancelledWithTime!!.status)
        assertEquals("14:00", notCancelledWithTime.eventTime24h)

        // Negated cancellation with no cancelled card -> NoMatch
        val mNotCancel = msg(2, sender = "A", text = "Class is not cancelled", offsetMs = 15_000)
        assertEquals(ContextProposal.NoMatch, LocalContextEngine.evaluate(mNotCancel, emptyList(), emptyList(), "CS", ist))

        // Negated cancellation contradicting a CANCELLED card -> CONTEXT_CONTRADICTION
        val cancelledCard = card(id = 80L, title = "Class", status = CardStatus.CANCELLED, reviewReason = null)
        val contra = LocalContextEngine.evaluate(mNotCancel, emptyList(), listOf(cancelledCard), "CS", ist)
        assertTrue(contra is ContextProposal.CreateReviewCard)
        assertEquals(LocalContextEngine.REASON_CONTEXT_CONTRADICTION, (contra as ContextProposal.CreateReviewCard).extracted.reviewReason)

        // 2. "at 2 pm" and "2 baje" follow-ups
        val mProv = msg(10, sender = "A", text = "There is a class.", offsetMs = 0)
        val m2pm = msg(11, sender = "B", text = "at 2 pm", offsetMs = 10_000)
        val prop2pm = LocalContextEngine.evaluate(m2pm, listOf(mProv), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertEquals("14:00", prop2pm.extracted.eventTime24h)
        assertEquals(CardStatus.NEEDS_REVIEW, prop2pm.extracted.status)

        val m2baje = msg(12, sender = "B", text = "2 baje", offsetMs = 10_000)
        val prop2baje = LocalContextEngine.evaluate(m2baje, listOf(mProv), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertNull(prop2baje.extracted.eventTime24h)
        assertEquals("2 baje", prop2baje.extracted.ambiguousTimeRaw)
        assertEquals(LocalContextEngine.REASON_AMBIGUOUS_TIME, prop2baje.extracted.reviewReason)

        // 3. "yes" / "confirmed" never auto-confirm, and bare "yes" after CONFIRMED card is NoMatch
        val confirmedCard = card(id = 81L, status = CardStatus.CONFIRMED, reviewReason = null, sourceMessageHash = mProv.dedupeHash)
        val mYes = msg(13, sender = "B", text = "yes", offsetMs = 15_000)
        assertEquals(ContextProposal.NoMatch, LocalContextEngine.evaluate(mYes, listOf(mProv), listOf(confirmedCard), "CS", ist))

        val mAcademic = msg(15, sender = "B", text = "In academic.", offsetMs = 18_000)
        val reviewCard = card(
            id = 82L,
            venue = "Academic",
            status = CardStatus.NEEDS_REVIEW,
            sourceTime = mAcademic.messageTime,
            sourceMessageHash = mAcademic.dedupeHash
        )
        val mConfirmed = msg(14, sender = "C", text = "confirmed", offsetMs = 25_000)
        val confUpdate = LocalContextEngine.evaluate(mConfirmed, listOf(mProv, mAcademic), listOf(reviewCard), "CS", ist)
        assertTrue(confUpdate is ContextProposal.UpdateReviewSuggestion)
        assertEquals(CardStatus.NEEDS_REVIEW.name, (confUpdate as ContextProposal.UpdateReviewSuggestion).updatedCard.status)
        assertEquals(82L, confUpdate.linkRecord.cardId)

        // 4. Equal timestamps sorted deterministically by (messageTime ASC, id ASC)
        val eq1 = msg(20L, sender = "A", text = "There is a class.", offsetMs = 5_000)
        val eq2 = msg(21L, sender = "B", text = "In Admin.", offsetMs = 5_000)
        val eqProp = LocalContextEngine.evaluate(eq2, listOf(eq1), emptyList(), "CS", ist)
        assertTrue(eqProp is ContextProposal.CreateReviewCard)
        assertEquals("Admin", (eqProp as ContextProposal.CreateReviewCard).extracted.venue)

        // 5. Missing/blank senders and sender named "Admin" never auto-confirm or grant authority
        val blank1 = msg(30L, sender = "", text = "There is a class.", offsetMs = 0)
        val blank2 = msg(31L, sender = "", text = "In Academic.", offsetMs = 10_000)
        val blankProp = LocalContextEngine.evaluate(blank2, listOf(blank1), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertEquals(CardStatus.NEEDS_REVIEW, blankProp.extracted.status)
        assertEquals(LocalContextEngine.REASON_MULTI_PERSON_CONTEXT, blankProp.extracted.reviewReason)

        val adminSender1 = msg(32L, sender = "Admin", text = "There is a class.", offsetMs = 0)
        val adminSender2 = msg(33L, sender = "Admin", text = "In Academic.", offsetMs = 10_000)
        val adminProp = LocalContextEngine.evaluate(adminSender2, listOf(adminSender1), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertEquals(CardStatus.NEEDS_REVIEW, adminProp.extracted.status)
    }

    @Test
    fun feedbackHintsSuppressRepeatedlyRejectedWeakCuesWithoutHidingMessages() {
        val m1 = msg(1, sender = "A", text = "There is a class.", offsetMs = 0)
        val intervening = msg(2, sender = "C", text = "hello everyone", offsetMs = 10_000)
        val m2 = msg(3, sender = "B", text = "In Admin.", offsetMs = 20_000)

        // 1 wrong feedback requires 0 intervening messages -> intervening message blocks link
        val strictHint = LocalContextFeedbackHint(
            cueToken = "in admin",
            relationshipType = ContextRelationshipType.LOCATION_REPLY.name,
            wrongCount = 1,
            correctCount = 0
        )
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(m2, listOf(m1, intervening), emptyList(), "CS", ist, listOf(strictHint))
        )

        // >=2 wrong feedback suppresses weak location reply even with 0 intervening messages
        val suppressHint = strictHint.copy(wrongCount = 3)
        assertEquals(
            ContextProposal.NoMatch,
            LocalContextEngine.evaluate(m2, listOf(m1), emptyList(), "CS", ist, listOf(suppressHint))
        )

        // Explicit contrastive correction ("Not Academic, Admin building.") still works if direct
        val mContrast = msg(4, sender = "A", text = "Not Academic, Admin building.", offsetMs = 25_000)
        val contrastProp = LocalContextEngine.evaluate(
            mContrast, listOf(m1), emptyList(), "CS", ist, listOf(suppressHint)
        )
        assertTrue(contrastProp is ContextProposal.CreateReviewCard)
    }

    @Test
    fun longSourceExcerptsTruncateVisiblyWithin120CharsAndKeepCorrectionVisible() {
        val longFirst = "There is a very important extra remedial class planned for the entire computer science batch today."
        val longSecond = "Actually in the newly renovated Academic building."
        val longThird = "No, shifted to Admin building ground floor right now."
        val formatted = LocalContextEngine.formatContextExcerpt(listOf(longFirst, longSecond, longThird))
        assertTrue("Length was ${formatted.length}", formatted.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH)
        assertTrue("Expected visible ellipsis in '$formatted'", formatted.contains("…"))
        assertTrue("Expected correction preserved in '$formatted'", formatted.contains("No,"))
    }

    @Test
    fun provisionalFilteringCombinedRepliesTypoNormalizationAndPastRecapGuards() {
        // Bare date-only, venue-only containing Lab/Seminar, and speculative lines stay null in OfflineCardExtractor
        listOf(
            "Kal class hai.",
            "Kal OS tut hai.",
            "In Seminar Hall 3.",
            "At Block C Lab 2.",
            "Hardware Lab 2 mein.",
            "Sorry, Lab-3.",
            "Correction: not LT-6, Seminar Hall 4.",
            "Kal shayad class hai."
        ).forEach { sample ->
            assertNull(
                "Expected null standalone extraction for '$sample'",
                OfflineCardExtractor.extract(sample, "CS", baseMillis, ist)
            )
        }

        // Combined time + venue follow-up ("At 11:30 AM in LT-4.")
        val q1 = msg(1, sender = "Prof", text = "Database quiz tomorrow.", offsetMs = 0)
        val q2 = msg(2, sender = "TA", text = "At 11:30 AM in LT-4.", offsetMs = 20_000)
        val quizProp = LocalContextEngine.evaluate(q2, listOf(q1), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertEquals("2026-03-10", quizProp.extracted.eventDateIso)
        assertEquals("11:30", quizProp.extracted.eventTime24h)
        assertEquals("LT-4", quizProp.extracted.venue)
        assertEquals(CardStatus.NEEDS_REVIEW, quizProp.extracted.status)

        // Typo + bldg suffix preservation + LT space normalization
        val t1 = msg(3, sender = "CR", text = "Tommorow clas scheduled", offsetMs = 0)
        val t2 = msg(4, sender = "Peer", text = "At LT 1", offsetMs = 15_000)
        val t3 = msg(5, sender = "CR", text = "no, admin bldg.", offsetMs = 30_000)
        val ltProp = LocalContextEngine.evaluate(t2, listOf(t1), emptyList(), "CS", ist) as ContextProposal.CreateReviewCard
        assertEquals("2026-03-10", ltProp.extracted.eventDateIso)
        assertEquals("LT-1", ltProp.extracted.venue)
        val bldgCard = LocalContextEngine.toCreateCardPlan(ltProp, 1L, "G1", "CS", t2.sender, t2.messageTime, t2.dedupeHash).card.copy(id = 91L)
        val bldgUpdate = LocalContextEngine.evaluate(t3, listOf(t1, t2), listOf(bldgCard), "CS", ist) as ContextProposal.UpdateReviewSuggestion
        assertEquals("Admin bldg", bldgUpdate.updatedCard.venue)
        assertEquals("LT-1", bldgUpdate.linkRecord.rejectedValue)

        // Past-tense retrospection never links
        val past1 = msg(6, sender = "A", text = "Yesterday's lecture was great.", offsetMs = 0)
        val past2 = msg(7, sender = "B", text = "In Auditorium.", offsetMs = 10_000)
        assertEquals(ContextProposal.NoMatch, LocalContextEngine.evaluate(past2, listOf(past1), emptyList(), "CS", ist))

        // Speculative bare message never links
        val spec1 = msg(8, sender = "A", text = "Kal shayad class hai.", offsetMs = 0)
        val spec2 = msg(9, sender = "B", text = "In Admin.", offsetMs = 10_000)
        assertEquals(ContextProposal.NoMatch, LocalContextEngine.evaluate(spec2, listOf(spec1), emptyList(), "CS", ist))

        // Unframed "<Subject> Lab" stays an event while framed "In Physics Lab" / "Physics Lab mein" stays a venue
        val phys1 = msg(10, sender = "CR", text = "Kal physics lab hai.", offsetMs = 0)
        val phys2 = msg(11, sender = "CR", text = "Subah 9 baje.", offsetMs = 20_000)
        val physProp = LocalContextEngine.evaluate(phys2, listOf(phys1), emptyList(), "PH104", ist) as ContextProposal.CreateReviewCard
        assertEquals("2026-03-10", physProp.extracted.eventDateIso)
        assertEquals("09:00", physProp.extracted.eventTime24h)
        assertEquals(CardStatus.NEEDS_REVIEW, physProp.extracted.status)

        val venueClass = msg(12, sender = "CR", text = "There is a class.", offsetMs = 0)
        val physVenue1 = msg(13, sender = "CR", text = "In Physics Lab.", offsetMs = 10_000)
        val physVenue2 = msg(14, sender = "CR", text = "Physics Lab mein.", offsetMs = 15_000)
        assertEquals(
            "Physics Lab",
            (LocalContextEngine.evaluate(physVenue1, listOf(venueClass), emptyList(), "PH104", ist) as ContextProposal.CreateReviewCard).extracted.venue
        )
        assertEquals(
            "Physics Lab",
            (LocalContextEngine.evaluate(physVenue2, listOf(venueClass), emptyList(), "PH104", ist) as ContextProposal.CreateReviewCard).extracted.venue
        )
    }
}
