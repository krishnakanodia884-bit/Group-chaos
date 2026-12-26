package com.groupchaos.app.cards

import com.groupchaos.app.cards.ContextFixtureClock.ist

/**
 * Newly authored independent whole-thread holdout set (36 disjoint fictional threads across
 * October 2026 groups, senders, and message texts). Frozen in git prior to evaluation; never
 * tune rules against individual threads in this file.
 */
object ContextThreadFrozenHoldoutV2TestSet {

    val threads: List<ContextThreadFixture> = listOf(
        // 1. Single-sender room follow-up
        thread(
            id = "v2-h01",
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Fluid Mechanics 3B",
            subject = "ME212",
            msgs = listOf(
                m(0, "v2-h01-0", "Fluid Mechanics 3B", "Prof Deshmukh", "Fluid class today.", ist(2026, 10, 5, 9, 0, 0)),
                m(1, "v2-h01-1", "Fluid Mechanics 3B", "Prof Deshmukh", "In LT-9.", ist(2026, 10, 5, 9, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LT-9",
                expectedDateIso = "2026-10-05",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 2. Single-sender Hinglish follow-up with building suffix
        thread(
            id = "v2-h02",
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "VLSI Floorplan 4",
            subject = "EC411",
            msgs = listOf(
                m(0, "v2-h02-0", "VLSI Floorplan 4", "CR Kriti", "Kal VLSI session hogi.", ist(2026, 10, 5, 10, 15, 0)),
                m(1, "v2-h02-1", "VLSI Floorplan 4", "CR Kriti", "Admin bldg mein!", ist(2026, 10, 5, 10, 15, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedDateIso = "2026-10-06",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 3. Multi-person seminar hall follow-up
        thread(
            id = "v2-h03",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Bioinformatics Track 2",
            subject = "BI310",
            msgs = listOf(
                m(0, "v2-h03-0", "Bioinformatics Track 2", "TA Mehul", "Genomics seminar tomorrow.", ist(2026, 10, 5, 11, 0, 0)),
                m(1, "v2-h03-1", "Bioinformatics Track 2", "Student U1", "At Seminar Hall 8.", ist(2026, 10, 5, 11, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 8",
                expectedDateIso = "2026-10-06",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 4. Multi-person follow-up with harmless intervening message
        thread(
            id = "v2-h04",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Distributed Ledgers 1",
            subject = "CS482",
            msgs = listOf(
                m(0, "v2-h04-0", "Distributed Ledgers 1", "Instructor Bose", "Ledger workshop today.", ist(2026, 10, 5, 12, 0, 0)),
                m(1, "v2-h04-1", "Distributed Ledgers 1", "Student U2", "sharing attendance sheet link shortly", ist(2026, 10, 5, 12, 0, 20)),
                m(2, "v2-h04-2", "Distributed Ledgers 1", "CR Kriti", "In CR-402.", ist(2026, 10, 5, 12, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-402",
                expectedDateIso = "2026-10-05",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 5. Multi-person Hinglish lab follow-up
        thread(
            id = "v2-h05",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Nanotech Characterization",
            subject = "MT330",
            msgs = listOf(
                m(0, "v2-h05-0", "Nanotech Characterization", "Student U3", "Aaj nano lab hai.", ist(2026, 10, 5, 14, 0, 0)),
                m(1, "v2-h05-1", "Nanotech Characterization", "TA Mehul", "Block E Lab 2 mein.", ist(2026, 10, 5, 14, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Block E Lab 2",
                expectedDateIso = "2026-10-05",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 6. Combined time + venue follow-up
        thread(
            id = "v2-h06",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Stochastic Control B",
            subject = "EE425",
            msgs = listOf(
                m(0, "v2-h06-0", "Stochastic Control B", "Prof Deshmukh", "Control tutorial tomorrow.", ist(2026, 10, 6, 9, 0, 0)),
                m(1, "v2-h06-1", "Stochastic Control B", "CR Kriti", "At 3:15 PM in LH-9.", ist(2026, 10, 6, 9, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-07",
                expectedTime24h = "15:15",
                expectedVenue = "LH-9",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 7. Hinglish parso + evening time reply
        thread(
            id = "v2-h07",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Algebraic Coding Sec A",
            subject = "MA440",
            msgs = listOf(
                m(0, "v2-h07-0", "Algebraic Coding Sec A", "Student U4", "Parso coding lecture hoga.", ist(2026, 10, 6, 10, 0, 0)),
                m(1, "v2-h07-1", "Algebraic Coding Sec A", "TA Mehul", "Shaam 5 baje.", ist(2026, 10, 6, 10, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-08",
                expectedTime24h = "17:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 8. Time-only follow-up
        thread(
            id = "v2-h08",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Thermal Turbines 2",
            subject = "ME355",
            msgs = listOf(
                m(0, "v2-h08-0", "Thermal Turbines 2", "Instructor Bose", "Turbine viva today.", ist(2026, 10, 6, 11, 0, 0)),
                m(1, "v2-h08-1", "Thermal Turbines 2", "Instructor Bose", "At 4:00 PM.", ist(2026, 10, 6, 11, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-06",
                expectedTime24h = "16:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 9. Multi-person three-message correction (Academic -> Admin hall)
        thread(
            id = "v2-h09",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Compiler Lab Z2",
            subject = "CS312",
            msgs = listOf(
                m(0, "v2-h09-0", "Compiler Lab Z2", "Student U5", "Compiler class planned.", ist(2026, 10, 6, 12, 0, 0)),
                m(1, "v2-h09-1", "Compiler Lab Z2", "Student U6", "Inside Academic.", ist(2026, 10, 6, 12, 0, 20)),
                m(2, "v2-h09-2", "Compiler Lab Z2", "Student U5", "No, in Admin hall.", ist(2026, 10, 6, 12, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin hall",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 10. Multi-person correction with intervening chatter
        thread(
            id = "v2-h10",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Signal Processing C",
            subject = "EC220",
            msgs = listOf(
                m(0, "v2-h10-0", "Signal Processing C", "TA Mehul", "DSP class tomorrow.", ist(2026, 10, 6, 13, 0, 0)),
                m(1, "v2-h10-1", "Signal Processing C", "Student U7", "In LT-10.", ist(2026, 10, 6, 13, 0, 20)),
                m(2, "v2-h10-2", "Signal Processing C", "Student U8", "slides uploaded on portal?", ist(2026, 10, 6, 13, 0, 35)),
                m(3, "v2-h10-3", "Signal Processing C", "CR Kriti", "Actually in CR-405.", ist(2026, 10, 6, 13, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-405",
                expectedPreviousVenue = "LT-10",
                expectedDateIso = "2026-10-07",
                supportingMessageIndices = listOf(0, 1, 3)
            )
        ),

        // 11. Multi-person correction ("Nope, Room 412!")
        thread(
            id = "v2-h11",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Geotechnical Design 1",
            subject = "CE305",
            msgs = listOf(
                m(0, "v2-h11-0", "Geotechnical Design 1", "Instructor Bose", "Soil quiz tomorrow.", ist(2026, 10, 6, 14, 0, 0)),
                m(1, "v2-h11-1", "Geotechnical Design 1", "Student U9", "At Room 401.", ist(2026, 10, 6, 14, 0, 25)),
                m(2, "v2-h11-2", "Geotechnical Design 1", "Instructor Bose", "Nope, Room 412!", ist(2026, 10, 6, 14, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Room 412",
                expectedPreviousVenue = "Room 401",
                expectedDateIso = "2026-10-07",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 12. Self-correction ("Not Academic, Admin block.")
        thread(
            id = "v2-h12",
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Operations Research D",
            subject = "IE302",
            msgs = listOf(
                m(0, "v2-h12-0", "Operations Research D", "Prof Deshmukh", "OR lecture in Academic.", ist(2026, 10, 7, 9, 0, 0)),
                m(1, "v2-h12-1", "Operations Research D", "Prof Deshmukh", "Not Academic, Admin block.", ist(2026, 10, 7, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin block",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 13. Self-correction with Correction: prefix
        thread(
            id = "v2-h13",
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Embedded Firmware 3",
            subject = "EC332",
            msgs = listOf(
                m(0, "v2-h13-0", "Embedded Firmware 3", "CR Kriti", "Firmware lab tomorrow in Lab-9.", ist(2026, 10, 7, 10, 0, 0)),
                m(1, "v2-h13-1", "Embedded Firmware 3", "CR Kriti", "Correction: not Lab-9, Hardware Lab 4.", ist(2026, 10, 7, 10, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Hardware Lab 4",
                expectedPreviousVenue = "Lab-9",
                expectedDateIso = "2026-10-08",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 14. Ambiguous bare time question & correction
        thread(
            id = "v2-h14",
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Number Theory Honors",
            subject = "MA409",
            msgs = listOf(
                m(0, "v2-h14-0", "Number Theory Honors", "Instructor Bose", "Tutorial tomorrow at 8.", ist(2026, 10, 7, 11, 0, 0)),
                m(1, "v2-h14-1", "Number Theory Honors", "Student U10", "At 9?", ist(2026, 10, 7, 11, 0, 20)),
                m(2, "v2-h14-2", "Number Theory Honors", "Instructor Bose", "No, 8.", ist(2026, 10, 7, 11, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-08",
                expectedTime24h = null,
                expectedProposedHint = "8",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 15. Ambiguous Hinglish baje correction
        thread(
            id = "v2-h15",
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Quantum Optics Sec 2",
            subject = "PH418",
            msgs = listOf(
                m(0, "v2-h15-0", "Quantum Optics Sec 2", "CR Kriti", "Seminar kal 4 baje.", ist(2026, 10, 7, 12, 0, 0)),
                m(1, "v2-h15-1", "Quantum Optics Sec 2", "Student U11", "5 baje?", ist(2026, 10, 7, 12, 0, 25)),
                m(2, "v2-h15-2", "Quantum Optics Sec 2", "CR Kriti", "Nahi, 4.", ist(2026, 10, 7, 12, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-08",
                expectedTime24h = null,
                expectedProposedHint = "4",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 16. Hinglish correction ("Nahi, Admin building mein.")
        thread(
            id = "v2-h16",
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Power Electronics 5",
            subject = "EE362",
            msgs = listOf(
                m(0, "v2-h16-0", "Power Electronics 5", "Student U12", "Kal power lab hai.", ist(2026, 10, 8, 9, 0, 0)),
                m(1, "v2-h16-1", "Power Electronics 5", "Student U13", "CR-408 mein?", ist(2026, 10, 8, 9, 0, 25)),
                m(2, "v2-h16-2", "Power Electronics 5", "Student U12", "Nahi, Admin building mein.", ist(2026, 10, 8, 9, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-09",
                expectedVenue = "Admin building",
                expectedPreviousVenue = "CR-408",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 17. Hinglish parso + correction
        thread(
            id = "v2-h17",
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Bridge Engineering 2",
            subject = "CE412",
            msgs = listOf(
                m(0, "v2-h17-0", "Bridge Engineering 2", "CR Kriti", "Parso bridge class hogi.", ist(2026, 10, 8, 10, 0, 0)),
                m(1, "v2-h17-1", "Bridge Engineering 2", "Student U14", "Academic me?", ist(2026, 10, 8, 10, 0, 20)),
                m(2, "v2-h17-2", "Bridge Engineering 2", "CR Kriti", "Nahi bhai, LH-10 mein.", ist(2026, 10, 8, 10, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-10",
                expectedVenue = "LH-10",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 18. Contradiction ("No session today.")
        thread(
            id = "v2-h18",
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Macroeconomics Lab 1",
            subject = "EC310",
            msgs = listOf(
                m(0, "v2-h18-0", "Macroeconomics Lab 1", "Student U15", "Macro session today.", ist(2026, 10, 8, 11, 0, 0)),
                m(1, "v2-h18-1", "Macroeconomics Lab 1", "Student U16", "No session today.", ist(2026, 10, 8, 11, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-08",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 19. Negated cancellation contradicting a cancellation rumor asks for review
        thread(
            id = "v2-h19",
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Parallel Systems 4",
            subject = "CS432",
            msgs = listOf(
                m(0, "v2-h19-0", "Parallel Systems 4", "Prof Deshmukh", "Parallel lecture tomorrow at 2:00 PM in LT-9.", ist(2026, 10, 8, 12, 0, 0)),
                m(1, "v2-h19-1", "Parallel Systems 4", "Student U17", "Parallel lecture tomorrow is cancelled.", ist(2026, 10, 8, 12, 0, 20)),
                m(2, "v2-h19-2", "Parallel Systems 4", "CR Kriti", "Lecture is not cancelled!", ist(2026, 10, 8, 12, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-09",
                expectedTime24h = "14:00",
                expectedVenue = "LT-9",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 20. Competing candidate events (2 confirmed cards + "In Admin building!")
        thread(
            id = "v2-h20",
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Mechatronics Cohort 3",
            subject = "ME390",
            msgs = listOf(
                m(0, "v2-h20-0", "Mechatronics Cohort 3", "Instructor Bose", "Actuator lab tomorrow at 10:00 AM.", ist(2026, 10, 9, 9, 0, 0)),
                m(1, "v2-h20-1", "Mechatronics Cohort 3", "Instructor Bose", "Sensor class tomorrow at 3:00 PM.", ist(2026, 10, 9, 9, 0, 25)),
                m(2, "v2-h20-2", "Mechatronics Cohort 3", "TA Mehul", "In Admin building!", ist(2026, 10, 9, 9, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin building",
                supportingMessageIndices = listOf(0, 1, 2),
                expectedCandidateCount = 2,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 21. Competing in-flight review card + uncarded provisional event (Fix B core scenario!)
        thread(
            id = "v2-h21",
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Microgrid Workshop 2",
            subject = "EE430",
            msgs = listOf(
                m(0, "v2-h21-0", "Microgrid Workshop 2", "Student U1", "Microgrid class planned.", ist(2026, 10, 9, 10, 0, 0)),
                m(1, "v2-h21-1", "Microgrid Workshop 2", "Student U2", "Inside Academic.", ist(2026, 10, 9, 10, 0, 20)),
                m(2, "v2-h21-2", "Microgrid Workshop 2", "Student U3", "Microgrid lab planned.", ist(2026, 10, 9, 10, 0, 40)),
                m(3, "v2-h21-3", "Microgrid Workshop 2", "Student U4", "At Admin hall.", ist(2026, 10, 9, 10, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin hall",
                supportingMessageIndices = listOf(0, 1, 2, 3),
                expectedCandidateCount = 1,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 22. Edited-card conflict protection
        thread(
            id = "v2-h22",
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "Graph Algorithms 3",
            subject = "CS344",
            msgs = listOf(
                m(0, "v2-h22-0", "Graph Algorithms 3", "CR Kriti", "Graph lecture tomorrow at 11:00 AM in Academic.", ist(2026, 10, 9, 11, 0, 0)),
                m(1, "v2-h22-1", "Graph Algorithms 3", "Student U5", "Not Academic, Admin bldg.", ist(2026, 10, 9, 11, 0, 40))
            ),
            userActions = listOf(
                ContextUserAction.EditCardAfter(
                    afterMessageIndex = 0,
                    newVenue = "LH-9",
                    newStatus = CardStatus.CONFIRMED
                )
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedPreviousVenue = "Academic",
                expectedDateIso = "2026-10-10",
                expectedTime24h = "11:00",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 23. Confirmed-card cancellation conflict protection (Fix C core scenario!)
        thread(
            id = "v2-h23",
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "Atomic Physics Sec 1",
            subject = "PH312",
            msgs = listOf(
                m(0, "v2-h23-0", "Atomic Physics Sec 1", "Prof Deshmukh", "Atomic class tomorrow at 10:00 AM in LT-9.", ist(2026, 10, 9, 12, 0, 0)),
                m(1, "v2-h23-1", "Atomic Physics Sec 1", "Student U6", "Atomic class is cancelled", ist(2026, 10, 9, 12, 0, 40))
            ),
            userActions = listOf(
                ContextUserAction.ConfirmCardAfter(afterMessageIndex = 0)
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-10-10",
                expectedTime24h = "10:00",
                expectedVenue = "LT-9",
                supportingMessageIndices = listOf(0, 1),
                expectedCandidateCount = 1,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 24. Equal timestamps tie-breaker
        thread(
            id = "v2-h24",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Thermodynamics Forum 2",
            subject = "ME204",
            msgs = listOf(
                m(0, "v2-h24-0", "Thermodynamics Forum 2", "TA Mehul", "Thermo lecture.", ist(2026, 10, 10, 9, 30, 0)),
                m(1, "v2-h24-1", "Thermodynamics Forum 2", "TA Mehul", "In Main Auditorium.", ist(2026, 10, 10, 9, 30, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Main Auditorium",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 25. Duplicate notification + import copy idempotency
        thread(
            id = "v2-h25",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Radar Systems Group B",
            subject = "EC440",
            msgs = listOf(
                m(0, "v2-h25-0", "Radar Systems Group B", "Instructor Bose", "Radar demo today.", ist(2026, 10, 10, 10, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "v2-h25-1", "Radar Systems Group B", "Instructor Bose", "At CS-312.", ist(2026, 10, 10, 10, 0, 20), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(2, "v2-h25-2", "Radar Systems Group B", "Instructor Bose", "At CS-312.", ist(2026, 10, 10, 10, 0, 20), ContextDeliveryMode.DUPLICATE_NOTIFICATION),
                m(3, "v2-h25-3", "Radar Systems Group B", "Instructor Bose", "At CS-312.", ist(2026, 10, 10, 10, 0, 20), ContextDeliveryMode.IMPORT_COPY)
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CS-312",
                expectedDateIso = "2026-10-10",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 26. Delayed arrival out-of-order protection
        thread(
            id = "v2-h26",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Avionics Lab 4",
            subject = "AE405",
            msgs = listOf(
                m(0, "v2-h26-0", "Avionics Lab 4", "CR Kriti", "Avionics seminar tomorrow at 9:00 AM.", ist(2026, 10, 10, 11, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "v2-h26-1", "Avionics Lab 4", "TA Mehul", "Avionics seminar at 9:00 AM in CR-403.", ist(2026, 10, 10, 11, 0, 25), ContextDeliveryMode.DELAYED_ARRIVAL),
                m(2, "v2-h26-2", "Avionics Lab 4", "CR Kriti", "Avionics seminar shifted to 2:30 PM in LH-9.", ist(2026, 10, 10, 11, 1, 50), ContextDeliveryMode.LIVE_NOTIFICATION)
            ),
            arrivalOrder = listOf(0, 2, 1),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-10-11",
                expectedTime24h = "14:30",
                expectedVenue = "LH-9",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 27. Non-logistics lost item distraction
        thread(
            id = "v2-h27",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Astrophysics Seminar 1",
            subject = "PH290",
            msgs = listOf(
                m(0, "v2-h27-0", "Astrophysics Seminar 1", "Student U7", "Astro talk today.", ist(2026, 10, 11, 9, 0, 0)),
                m(1, "v2-h27-1", "Astrophysics Seminar 1", "Student U8", "I lost my charger in Admin.", ist(2026, 10, 11, 9, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 28. Casual trip distraction after confirmed card
        thread(
            id = "v2-h28",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Microbial Genetics 2",
            subject = "BI215",
            msgs = listOf(
                m(0, "v2-h28-0", "Microbial Genetics 2", "Prof Deshmukh", "Genetics lab tomorrow at 8:00 AM in Lab-9.", ist(2026, 10, 11, 10, 0, 0)),
                m(1, "v2-h28-1", "Microbial Genetics 2", "Student U9", "Going to Academic for printout.", ist(2026, 10, 11, 10, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-10-12",
                expectedTime24h = "08:00",
                expectedVenue = "Lab-9",
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 29. Sender named "Admin" with casual lost item
        thread(
            id = "v2-h29",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Campus Admin Bulletin",
            subject = "NEWS",
            msgs = listOf(
                m(0, "v2-h29-0", "Campus Admin Bulletin", "Admin", "Coffee stall open now", ist(2026, 10, 11, 11, 0, 0)),
                m(1, "v2-h29-1", "Campus Admin Bulletin", "Student U10", "Special remedial session today.", ist(2026, 10, 11, 11, 0, 20)),
                m(2, "v2-h29-2", "Campus Admin Bulletin", "Admin", "Forgot my jacket in LT-9.", ist(2026, 10, 11, 11, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 30. Question antecedent English
        thread(
            id = "v2-h30",
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Solid State Physics 3",
            subject = "PH260",
            msgs = listOf(
                m(0, "v2-h30-0", "Solid State Physics 3", "Student U11", "Is there a lecture today?", ist(2026, 10, 11, 12, 0, 0)),
                m(1, "v2-h30-1", "Solid State Physics 3", "Student U12", "In CR-404.", ist(2026, 10, 11, 12, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 31. Question antecedent Hinglish
        thread(
            id = "v2-h31",
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Measure Theory 1",
            subject = "MA312",
            msgs = listOf(
                m(0, "v2-h31-0", "Measure Theory 1", "Student U13", "Quiz kab hai aaj?", ist(2026, 10, 11, 13, 0, 0)),
                m(1, "v2-h31-1", "Measure Theory 1", "Student U14", "LH-10 mein.", ist(2026, 10, 11, 13, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 32. Cross-group isolation
        thread(
            id = "v2-h32",
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Ceramics Batch C1",
            secondaryGroup = "Ceramics Batch C2",
            subject = "MT220",
            msgs = listOf(
                m(0, "v2-h32-0", "Ceramics Batch C1", "Instructor Bose", "Ceramics lecture today.", ist(2026, 10, 12, 9, 0, 0)),
                m(1, "v2-h32-1", "Ceramics Batch C2", "Instructor Bose", "At Admin.", ist(2026, 10, 12, 9, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 33. Cross-group isolation with confirmed card
        thread(
            id = "v2-h33",
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Systems Sec S1",
            secondaryGroup = "Systems Sec S2",
            subject = "CS338",
            msgs = listOf(
                m(0, "v2-h33-0", "Systems Sec S1", "TA Mehul", "Kernel lab tomorrow at 1:30 PM.", ist(2026, 10, 12, 10, 0, 0)),
                m(1, "v2-h33-1", "Systems Sec S2", "CR Kriti", "In CR-410.", ist(2026, 10, 12, 10, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-10-13",
                expectedTime24h = "13:30",
                expectedVenue = null,
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true,
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 34. Stale gap (> 5 min: 7 minutes)
        thread(
            id = "v2-h34",
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Topology Group 3",
            subject = "MA430",
            msgs = listOf(
                m(0, "v2-h34-0", "Topology Group 3", "CR Kriti", "Topology workshop today.", ist(2026, 10, 12, 11, 0, 0)),
                m(1, "v2-h34-1", "Topology Group 3", "CR Kriti", "In LH-9.", ist(2026, 10, 12, 11, 7, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 35. Many intervening chatter messages
        thread(
            id = "v2-h35",
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Game Theory Forum",
            subject = "EC380",
            msgs = listOf(
                m(0, "v2-h35-0", "Game Theory Forum", "Student U15", "Game theory lecture.", ist(2026, 10, 12, 12, 0, 0)),
                m(1, "v2-h35-1", "Game Theory Forum", "Peer Z1", "mess menu changed today?", ist(2026, 10, 12, 12, 0, 15)),
                m(2, "v2-h35-2", "Game Theory Forum", "Peer Z2", "north gate shop is open", ist(2026, 10, 12, 12, 0, 30)),
                m(3, "v2-h35-3", "Game Theory Forum", "Peer Z3", "bringing extra umbrella", ist(2026, 10, 12, 12, 0, 45)),
                m(4, "v2-h35-4", "Game Theory Forum", "Peer Z4", "weather cleared up fast", ist(2026, 10, 12, 12, 1, 0)),
                m(5, "v2-h35-5", "Game Theory Forum", "Student U16", "In LT-9.", ist(2026, 10, 12, 12, 1, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 36. Speculative uncertainty -> UNKNOWN (must never invent venue/time or confirm)
        thread(
            id = "v2-h36",
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "Numerical Methods E",
            subject = "MA235",
            msgs = listOf(
                m(0, "v2-h36-0", "Numerical Methods E", "Student U17", "Shayad kal workshop hoga.", ist(2026, 10, 13, 9, 0, 0)),
                m(1, "v2-h36-1", "Numerical Methods E", "Student U18", "Not sure if CR-401 or Academic.", ist(2026, 10, 13, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE, CardField.TIME)
            )
        ),

        // 37. Bare confirmation with 2 competing events -> UNKNOWN / AMBIGUOUS (must not alter existing cards)
        thread(
            id = "v2-h37",
            pattern = ContextScenarioPattern.CONFIRMATION_OR_UNCERTAINTY,
            group = "Wave Equations Sec 1",
            subject = "MA242",
            msgs = listOf(
                m(0, "v2-h37-0", "Wave Equations Sec 1", "Prof Deshmukh", "Wave lab tomorrow at 9:30 AM.", ist(2026, 10, 13, 10, 0, 0)),
                m(1, "v2-h37-1", "Wave Equations Sec 1", "Prof Deshmukh", "PDE class tomorrow at 2:00 PM.", ist(2026, 10, 13, 10, 0, 20)),
                m(2, "v2-h37-2", "Wave Equations Sec 1", "Student U19", "Confirmed", ist(2026, 10, 13, 10, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true,
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        )
    )

    private fun thread(
        id: String,
        pattern: ContextScenarioPattern,
        group: String,
        subject: String,
        msgs: List<ContextThreadMessage>,
        secondaryGroup: String? = null,
        arrivalOrder: List<Int>? = null,
        userActions: List<ContextUserAction> = emptyList(),
        expectation: ContextThreadExpectation
    ) = ContextThreadFixture(
        threadId = id,
        split = ContextDatasetSplit.HOLDOUT,
        subset = ContextDevSubset.HOLDOUT,
        pattern = pattern,
        groupName = group,
        subject = subject,
        secondaryGroupName = secondaryGroup,
        messages = msgs,
        arrivalOrder = arrivalOrder,
        userActions = userActions,
        expectation = expectation
    )

    private fun m(
        index: Int,
        id: String,
        group: String,
        sender: String,
        text: String,
        sentAtMillis: Long,
        deliveryMode: ContextDeliveryMode = ContextDeliveryMode.LIVE_NOTIFICATION
    ) = ContextThreadMessage(
        index = index,
        id = id,
        groupName = group,
        sender = sender,
        text = text,
        sentAtMillis = sentAtMillis,
        deliveryMode = deliveryMode
    )
}
