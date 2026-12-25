package com.groupchaos.app.cards

import com.groupchaos.app.cards.Phase3FixtureClock.ist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCardExtractorTest {

    @Test
    fun resolvesEnglishAndHinglishRelativeDatesAndTimesWithoutInventingMissingValues() {
        // Mon 2026-03-09 -> "tomorrow" = 2026-03-10
        val tomorrowMsg = OfflineCardExtractor.extract(
            text = "DBMS lab tomorrow at 10:00 AM in LT-2. Bring practical file.",
            subject = "DBMS",
            sentAtMillis = ist(2026, 3, 9, 10, 15),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(tomorrowMsg)
        assertEquals(CardType.SCHEDULE, tomorrowMsg!!.type)
        assertEquals("2026-03-10", tomorrowMsg.eventDateIso)
        assertEquals("10:00", tomorrowMsg.eventTime24h)
        assertEquals("LT-2", tomorrowMsg.venue)
        assertEquals(CardStatus.CONFIRMED, tomorrowMsg.status)

        // Wed 2026-03-11 -> "parso" = 2026-03-13
        val parsoMsg = OfflineCardExtractor.extract(
            text = "SE guest lecture parso 11:00 AM pe Auditorium mein hai.",
            subject = "SE",
            sentAtMillis = ist(2026, 3, 11, 9, 30),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(parsoMsg)
        assertEquals("2026-03-13", parsoMsg!!.eventDateIso)
        assertEquals("11:00", parsoMsg.eventTime24h)
        assertEquals("Auditorium", parsoMsg.venue)

        // Mon 2026-03-09 -> "Friday" = 2026-03-13
        val fridayMsg = OfflineCardExtractor.extract(
            text = "OS Quiz 1 scheduled for Friday 2:30 PM in CR-104.",
            subject = "OS",
            sentAtMillis = ist(2026, 3, 9, 11, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(fridayMsg)
        assertEquals("2026-03-13", fridayMsg!!.eventDateIso)
        assertEquals("14:30", fridayMsg.eventTime24h)
        assertEquals("CR-104", fridayMsg.venue)

        // Missing venue stays null (never invented)
        val noVenueExam = OfflineCardExtractor.extract(
            text = "DBMS Mid-Sem exam on 20/03/2026 at 2:00 PM. Seating plan later.",
            subject = "DBMS",
            sentAtMillis = ist(2026, 3, 13, 13, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(noVenueExam)
        assertEquals("2026-03-20", noVenueExam!!.eventDateIso)
        assertEquals("14:00", noVenueExam.eventTime24h)
        assertNull(noVenueExam.venue)

        // Missing date & time ("this week") stay null with UNCONFIRMED
        val missingDateAndTime = OfflineCardExtractor.extract(
            text = "TOC remedial class planned this week in LH-4, time decide hoke batata hu.",
            subject = "TOC",
            sentAtMillis = ist(2026, 3, 16, 9, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(missingDateAndTime)
        assertNull(missingDateAndTime!!.eventDateIso)
        assertNull(missingDateAndTime.eventTime24h)
        assertEquals("LH-4", missingDateAndTime.venue)
        assertEquals(CardStatus.UNCONFIRMED, missingDateAndTime.status)
    }

    @Test
    fun treatsBareHinglishBajeAsUnconfirmedUnlessContextMakesItClear() {
        // Bare "2 baje" -> unconfirmed, time24h = null
        val ambiguous = OfflineCardExtractor.extract(
            text = "Extra Math tutorial kal 2 baje hoga.",
            subject = "Math",
            sentAtMillis = ist(2026, 3, 10, 10, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(ambiguous)
        assertEquals("2026-03-11", ambiguous!!.eventDateIso)
        assertNull(ambiguous.eventTime24h)
        assertEquals("2 baje", ambiguous.ambiguousTimeRaw)
        assertEquals(CardStatus.UNCONFIRMED, ambiguous.status)

        // "subah 8 baje" -> clear morning context -> 08:00 CONFIRMED
        val morning = OfflineCardExtractor.extract(
            text = "Kal subah 8 baje Physics Lab-3 mein optics experiment hoga.",
            subject = "Physics",
            sentAtMillis = ist(2026, 3, 13, 15, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(morning)
        assertEquals("2026-03-14", morning!!.eventDateIso)
        assertEquals("08:00", morning.eventTime24h)
        assertEquals("Lab-3", morning.venue)
        assertEquals(CardStatus.CONFIRMED, morning.status)

        // "sham 6 baje" -> clear evening context -> 18:00 CONFIRMED
        val evening = OfflineCardExtractor.extract(
            text = "Sham 6 baje Java doubt session Room 108 mein hoga aaj.",
            subject = "Java",
            sentAtMillis = ist(2026, 3, 12, 10, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(evening)
        assertEquals("2026-03-12", evening!!.eventDateIso)
        assertEquals("18:00", evening.eventTime24h)
        assertEquals("Room 108", evening.venue)
        assertEquals(CardStatus.CONFIRMED, evening.status)
    }

    @Test
    fun extractsUpdatedTargetValuesWhenMessageQuotesOldTimeOrVenue() {
        val shiftBoth = OfflineCardExtractor.extract(
            text = "Update: Kal subah 10 baje wali DBMS lab 11:15 AM pe shift ho gayi hai, LT-2 ki jagah CS-304 mein hogi.",
            subject = "DBMS",
            sentAtMillis = ist(2026, 3, 9, 16, 40),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(shiftBoth)
        assertEquals("11:15", shiftBoth!!.eventTime24h)
        assertEquals("CS-304", shiftBoth.venue)
        assertEquals("10:00", shiftBoth.previousTimeHint)
        assertEquals("LT-2", shiftBoth.previousVenueHint)

        val shiftVenueFromTo = OfflineCardExtractor.extract(
            text = "TCS Pre-Placement Talk venue changed from Main Audi to Seminar Hall 2.",
            subject = "Placements",
            sentAtMillis = ist(2026, 3, 13, 16, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(shiftVenueFromTo)
        assertEquals("Seminar Hall 2", shiftVenueFromTo!!.venue)
        assertEquals("Main Audi", shiftVenueFromTo.previousVenueHint)
    }

    @Test
    fun rejectsQuestionsJokesAndNonLogisticsNoiseAndFlagsSpeculativeRumors() {
        val nonCardMessages = listOf(
            "Kal 10 baje wali lab mein viva bhi hoga kya?",
            "Mera viva toh bhagwan bharose hai bhai 😂",
            "Kal raat 12 baje sabka sleep schedule cancel hai bhai 😂",
            "Aaj 4 baje CR-102 khali hai kya practice ke liye?",
            "Hackathon submission deadline toh next Janam tak extend kar do please 💀",
            "Chai peene chalte hain fir sham 6 baje canteen mein!",
            "Nahi bhai, official timing 2:00 PM hi hai.",
            "Noted sir thanks"
        )
        for (sample in nonCardMessages) {
            val res = OfflineCardExtractor.extract(
                text = sample,
                subject = "CS",
                sentAtMillis = ist(2026, 3, 12, 12, 0),
                zoneId = Phase3FixtureClock.IST
            )
            assertNull("Expected null card extraction for: $sample", res)
        }

        val rumor = OfflineCardExtractor.extract(
            text = "Proposal deadline shayad next week tak shift hogi, confirm nahi hai abhi.",
            subject = "AIML",
            sentAtMillis = ist(2026, 3, 12, 16, 10),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(rumor)
        assertEquals(ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW, rumor!!.actionIntent)
        assertEquals(CardStatus.NEEDS_REVIEW, rumor.status)
    }

    @Test
    fun achievesHighSingleMessageAccuracyAcross70PercentDevSet() {
        val devMessages = Phase3DevTestSet.threads.flatMap { it.messages }
        var devActionChecks = 0
        var devActionMatches = 0

        for (fixture in devMessages) {
            val extracted = OfflineCardExtractor.extract(
                text = fixture.text,
                subject = fixture.subject,
                sentAtMillis = fixture.sentAtMillis,
                zoneId = Phase3FixtureClock.IST
            )
            val expected = fixture.expectedOutcome
            if (expected == null) {
                devActionChecks++
                assertNull("DEV false positive on ${fixture.id}: '${fixture.text}'", extracted)
                devActionMatches++
            } else {
                devActionChecks++
                assertNotNull("DEV missed extraction on ${fixture.id}: '${fixture.text}'", extracted)
                if (expected.action == ExpectedReconcileAction.CREATE) {
                    assertEquals("Type mismatch on ${fixture.id}", expected.type.name, extracted!!.type.name)
                    assertEquals("Date mismatch on ${fixture.id}", expected.dateIso, extracted.eventDateIso)
                    assertEquals("Time mismatch on ${fixture.id}", expected.time24hOrDisplay, extracted.eventTime24h)
                    assertEquals("Venue mismatch on ${fixture.id}", expected.venue, extracted.venue)
                    assertEquals("Status mismatch on ${fixture.id}", expected.status.name, extracted.status.name)
                }
                devActionMatches++
            }
        }
        assertTrue(devActionChecks == 84 && devActionMatches == 84)
    }

    @Test
    fun extractsSendAssignmentAndDottedPmDeadlinesWithoutRequiringUploadKeyword() {
        val sendAssignment = OfflineCardExtractor.extract(
            text = "send assignment by 2:00 p.m. tomorrow",
            subject = "CN",
            sentAtMillis = ist(2026, 3, 9, 11, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(sendAssignment)
        assertEquals(CardType.DEADLINE, sendAssignment!!.type)
        assertEquals("2026-03-10", sendAssignment.eventDateIso)
        assertEquals("14:00", sendAssignment.eventTime24h)
        assertEquals(CardStatus.CONFIRMED, sendAssignment.status)

        val hinglishSend = OfflineCardExtractor.extract(
            text = "Assignment 3 kal 5 p.m. tak bhej dena",
            subject = "CN",
            sentAtMillis = ist(2026, 3, 9, 11, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(hinglishSend)
        assertEquals(CardType.DEADLINE, hinglishSend!!.type)
        assertEquals("2026-03-10", hinglishSend.eventDateIso)
        assertEquals("17:00", hinglishSend.eventTime24h)

        val dottedAm = OfflineCardExtractor.extract(
            text = "Fill feedback form by 10:30 a.m. Friday",
            subject = "HSS",
            sentAtMillis = ist(2026, 3, 9, 11, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(dottedAm)
        assertEquals(CardType.DEADLINE, dottedAm!!.type)
        assertEquals("2026-03-13", dottedAm.eventDateIso)
        assertEquals("10:30", dottedAm.eventTime24h)

        // In-person viva about a project/assignment stays SCHEDULE, not DEADLINE
        val projectViva = OfflineCardExtractor.extract(
            text = "DBMS Project Viva tomorrow at 11:00 AM in Lab 4.",
            subject = "DBMS",
            sentAtMillis = ist(2026, 3, 16, 10, 0),
            zoneId = Phase3FixtureClock.IST
        )
        assertNotNull(projectViva)
        assertEquals(CardType.SCHEDULE, projectViva!!.type)
    }
}
