package com.groupchaos.app.cards

import com.groupchaos.app.cards.ContextFixtureClock.ist

/**
 * 72 distinct fictional multi-message conversation threads (48 tuning + 24 validation)
 * for developing and validating local multi-person context linking and corrections.
 * 100% synthetic groups, senders, texts, and April 2026 timestamps.
 */
object ContextThreadDevTestSet {

    val threads: List<ContextThreadFixture> = listOf(
        // =========================================================================
        // PART A: TUNING SUBSET (48 threads)
        // =========================================================================

        // 1. Single-sender canonical location follow-up
        thread(
            id = "dev-t01",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Intro Computing Alpha",
            subject = "CS101",
            msgs = listOf(
                m(0, "dev-t01-0", "Intro Computing Alpha", "Student A", "There is a class.", ist(2026, 4, 6, 9, 0, 0)),
                m(1, "dev-t01-1", "Intro Computing Alpha", "Student A", "In Admin.", ist(2026, 4, 6, 9, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 2. Single-sender tutorial + abbreviation with punctuation
        thread(
            id = "dev-t02",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Circuits Section 1",
            subject = "EE102",
            msgs = listOf(
                m(0, "dev-t02-0", "Circuits Section 1", "CR Meera", "Extra tutorial today.", ist(2026, 4, 6, 10, 15, 0)),
                m(1, "dev-t02-1", "Circuits Section 1", "CR Meera", "at LT-2!", ist(2026, 4, 6, 10, 15, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LT-2",
                expectedDateIso = "2026-04-06",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 3. Single-sender lab tomorrow
        thread(
            id = "dev-t03",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Organic Chem Lab B",
            subject = "CH201",
            msgs = listOf(
                m(0, "dev-t03-0", "Organic Chem Lab B", "Instructor Rao", "Lab session tomorrow.", ist(2026, 4, 6, 11, 30, 0)),
                m(1, "dev-t03-1", "Organic Chem Lab B", "Instructor Rao", "in Lab-4", ist(2026, 4, 6, 11, 30, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Lab-4",
                expectedDateIso = "2026-04-07",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 4. Single-sender Hinglish short lecture + Academic building mein
        thread(
            id = "dev-t04",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Microeconomics Hall",
            subject = "EC104",
            msgs = listOf(
                m(0, "dev-t04-0", "Microeconomics Hall", "Student B", "Aaj lec hai", ist(2026, 4, 6, 13, 0, 0)),
                m(1, "dev-t04-1", "Microeconomics Hall", "Student B", "Academic building mein", ist(2026, 4, 6, 13, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Academic building",
                expectedDateIso = "2026-04-06",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 5. Single-sender typos and CR abbreviation
        thread(
            id = "dev-t05",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Thermodynamics Sec C",
            subject = "ME202",
            msgs = listOf(
                m(0, "dev-t05-0", "Thermodynamics Sec C", "CR Dev", "Tommorow clas scheduled", ist(2026, 4, 6, 14, 10, 0)),
                m(1, "dev-t05-1", "Thermodynamics Sec C", "CR Dev", "at CR-105", ist(2026, 4, 6, 14, 11, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-105",
                expectedDateIso = "2026-04-07",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 6. Multi-person unambiguous venue follow-up
        thread(
            id = "dev-t06",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Compiler Design A",
            subject = "CS304",
            msgs = listOf(
                m(0, "dev-t06-0", "Compiler Design A", "Student A", "Compiler lecture today.", ist(2026, 4, 6, 15, 0, 0)),
                m(1, "dev-t06-1", "Compiler Design A", "Student B", "In LH-3.", ist(2026, 4, 6, 15, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-3",
                expectedDateIso = "2026-04-06",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 7. Multi-person viva + room follow-up
        thread(
            id = "dev-t07",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Network Security B",
            subject = "CS312",
            msgs = listOf(
                m(0, "dev-t07-0", "Network Security B", "CR Nisha", "Networks viva tomorrow.", ist(2026, 4, 6, 16, 0, 0)),
                m(1, "dev-t07-1", "Network Security B", "TA Rohan", "At CS-204.", ist(2026, 4, 6, 16, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CS-204",
                expectedDateIso = "2026-04-07",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 8. Multi-person follow-up with 1 harmless intervening message
        thread(
            id = "dev-t08",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Modern Literature 1",
            subject = "HS110",
            msgs = listOf(
                m(0, "dev-t08-0", "Modern Literature 1", "Student E", "There is a quiz.", ist(2026, 4, 6, 17, 0, 0)),
                m(1, "dev-t08-1", "Modern Literature 1", "Student F", "wait checking syllabus", ist(2026, 4, 6, 17, 0, 20)),
                m(2, "dev-t08-2", "Modern Literature 1", "CR Aarav", "At LT 1", ist(2026, 4, 6, 17, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LT-1",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 9. Multi-person Hinglish tutorial + bldg abbreviation
        thread(
            id = "dev-t09",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Operating Systems C",
            subject = "CS206",
            msgs = listOf(
                m(0, "dev-t09-0", "Operating Systems C", "Student D", "Kal OS tut hai.", ist(2026, 4, 7, 9, 0, 0)),
                m(1, "dev-t09-1", "Operating Systems C", "CR Tanya", "Admin bldg mein.", ist(2026, 4, 7, 9, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedDateIso = "2026-04-08",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 10. Multi-person lab + Hardware Lab 2 Hinglish
        thread(
            id = "dev-t10",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "VLSI Design Group",
            subject = "EC308",
            msgs = listOf(
                m(0, "dev-t10-0", "VLSI Design Group", "Instructor Sen", "Electronics lab session.", ist(2026, 4, 7, 10, 0, 0)),
                m(1, "dev-t10-1", "VLSI Design Group", "TA Priya", "Hardware Lab 2 mein.", ist(2026, 4, 7, 10, 1, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Hardware Lab 2",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 11. Time reply single-sender
        thread(
            id = "dev-t11",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Linear Systems 101",
            subject = "MA102",
            msgs = listOf(
                m(0, "dev-t11-0", "Linear Systems 101", "CR Meera", "There is an algebra class.", ist(2026, 4, 7, 11, 0, 0)),
                m(1, "dev-t11-1", "Linear Systems 101", "CR Meera", "At 2 pm.", ist(2026, 4, 7, 11, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedTime24h = "14:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 12. Multi-person time + venue reply
        thread(
            id = "dev-t12",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Relational DB Batch 2",
            subject = "CS210",
            msgs = listOf(
                m(0, "dev-t12-0", "Relational DB Batch 2", "Prof Verma", "Database quiz tomorrow.", ist(2026, 4, 7, 12, 0, 0)),
                m(1, "dev-t12-1", "Relational DB Batch 2", "TA Kabir", "At 11:30 AM in LT-4.", ist(2026, 4, 7, 12, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-08",
                expectedTime24h = "11:30",
                expectedVenue = "LT-4",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 13. Hinglish subah 9 baje time reply
        thread(
            id = "dev-t13",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Optics Lab Group 1",
            subject = "PH104",
            msgs = listOf(
                m(0, "dev-t13-0", "Optics Lab Group 1", "Student G", "Kal physics lab hai.", ist(2026, 4, 8, 9, 0, 0)),
                m(1, "dev-t13-1", "Optics Lab Group 1", "Student G", "Subah 9 baje.", ist(2026, 4, 8, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-09",
                expectedTime24h = "09:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 14. Date + time follow-up
        thread(
            id = "dev-t14",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Software Capstone 4",
            subject = "CS490",
            msgs = listOf(
                m(0, "dev-t14-0", "Software Capstone 4", "Instructor Das", "Project review session.", ist(2026, 4, 8, 10, 0, 0)),
                m(1, "dev-t14-1", "Software Capstone 4", "Instructor Das", "Tomorrow 4:15 PM", ist(2026, 4, 8, 10, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-09",
                expectedTime24h = "16:15",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 15. Duplicate notification + import copy idempotency
        thread(
            id = "dev-t15",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Pattern Recognition B",
            subject = "CS420",
            msgs = listOf(
                m(0, "dev-t15-0", "Pattern Recognition B", "CR Kabir", "Graphics lab today.", ist(2026, 4, 8, 11, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "dev-t15-1", "Pattern Recognition B", "CR Kabir", "At Lab-1.", ist(2026, 4, 8, 11, 0, 25), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(2, "dev-t15-2", "Pattern Recognition B", "CR Kabir", "At Lab-1.", ist(2026, 4, 8, 11, 0, 25), ContextDeliveryMode.DUPLICATE_NOTIFICATION),
                m(3, "dev-t15-3", "Pattern Recognition B", "CR Kabir", "At Lab-1.", ist(2026, 4, 8, 11, 0, 25), ContextDeliveryMode.IMPORT_COPY)
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Lab-1",
                expectedDateIso = "2026-04-08",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 16. Equal timestamps tie-breaker
        thread(
            id = "dev-t16",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Number Theory Circle",
            subject = "MA310",
            msgs = listOf(
                m(0, "dev-t16-0", "Number Theory Circle", "Student H", "Discrete math lecture.", ist(2026, 4, 8, 12, 0, 0)),
                m(1, "dev-t16-1", "Number Theory Circle", "Student H", "In LH-2.", ist(2026, 4, 8, 12, 0, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-2",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 17. Canonical multi-person correction ("There is a class." -> "In Academic." -> "No, in Admin.")
        thread(
            id = "dev-t17",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Foundations CS-1",
            subject = "CS105",
            msgs = listOf(
                m(0, "dev-t17-0", "Foundations CS-1", "Student A", "There is a class.", ist(2026, 4, 8, 13, 0, 0)),
                m(1, "dev-t17-1", "Foundations CS-1", "Student B", "In Academic.", ist(2026, 4, 8, 13, 0, 20)),
                m(2, "dev-t17-2", "Foundations CS-1", "Student A", "No, in Admin.", ist(2026, 4, 8, 13, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 18. Multi-person correction ("Nope, in LT-3!")
        thread(
            id = "dev-t18",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Relational Lab Sec 3",
            subject = "CS211",
            msgs = listOf(
                m(0, "dev-t18-0", "Relational Lab Sec 3", "CR Tanya", "We have a DBMS tutorial today.", ist(2026, 4, 8, 14, 0, 0)),
                m(1, "dev-t18-1", "Relational Lab Sec 3", "Peer Dev", "In LT-1.", ist(2026, 4, 8, 14, 0, 30)),
                m(2, "dev-t18-2", "Relational Lab Sec 3", "CR Tanya", "Nope, in LT-3!", ist(2026, 4, 8, 14, 1, 10))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LT-3",
                expectedPreviousVenue = "LT-1",
                expectedDateIso = "2026-04-08",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 19. Three-person correction ("Wait, actually in Seminar Hall 2.")
        thread(
            id = "dev-t19",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Cell Biology Cohort",
            subject = "BI201",
            msgs = listOf(
                m(0, "dev-t19-0", "Cell Biology Cohort", "Student X", "Extra bio lecture tomorrow.", ist(2026, 4, 8, 15, 0, 0)),
                m(1, "dev-t19-1", "Cell Biology Cohort", "Student Y", "At Auditorium.", ist(2026, 4, 8, 15, 0, 45)),
                m(2, "dev-t19-2", "Cell Biology Cohort", "Student Z", "Wait, actually in Seminar Hall 2.", ist(2026, 4, 8, 15, 1, 5))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 2",
                expectedPreviousVenue = "Auditorium",
                expectedDateIso = "2026-04-09",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 20. Multi-person correction with intervening msg + "Correction:" prefix
        thread(
            id = "dev-t20",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Distributed Systems D",
            subject = "CS415",
            msgs = listOf(
                m(0, "dev-t20-0", "Distributed Systems D", "Instructor Rao", "Systems class today.", ist(2026, 4, 9, 9, 0, 0)),
                m(1, "dev-t20-1", "Distributed Systems D", "Student K", "At CR-101.", ist(2026, 4, 9, 9, 0, 20)),
                m(2, "dev-t20-2", "Distributed Systems D", "Student M", "anyone got slide deck 4?", ist(2026, 4, 9, 9, 0, 35)),
                m(3, "dev-t20-3", "Distributed Systems D", "CR Meera", "Correction: CR-104.", ist(2026, 4, 9, 9, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-104",
                expectedPreviousVenue = "CR-101",
                expectedDateIso = "2026-04-09",
                supportingMessageIndices = listOf(0, 1, 3)
            )
        ),

        // 21. Typo + Hinglish + bldg abbreviation multi-person correction
        thread(
            id = "dev-t21",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Applied Mechanics 2",
            subject = "ME105",
            msgs = listOf(
                m(0, "dev-t21-0", "Applied Mechanics 2", "Student P", "Tomorow lec hai.", ist(2026, 4, 9, 10, 0, 0)),
                m(1, "dev-t21-1", "Applied Mechanics 2", "Student Q", "in Block B?", ist(2026, 4, 9, 10, 0, 30)),
                m(2, "dev-t21-2", "Applied Mechanics 2", "Student P", "no, admin bldg.", ist(2026, 4, 9, 10, 1, 5))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedPreviousVenue = "Block B",
                expectedDateIso = "2026-04-10",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 22. Self-correction canonical ("Class in Academic." -> "Not Academic, Admin building.")
        thread(
            id = "dev-t22",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Data Mining Practicum",
            subject = "CS430",
            msgs = listOf(
                m(0, "dev-t22-0", "Data Mining Practicum", "Instructor Rao", "Class in Academic.", ist(2026, 4, 9, 11, 0, 0)),
                m(1, "dev-t22-1", "Data Mining Practicum", "Instructor Rao", "Not Academic, Admin building.", ist(2026, 4, 9, 11, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin building",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 23. Self-correction on a tomorrow lab venue
        thread(
            id = "dev-t23",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Embedded Micro 2026",
            subject = "EC320",
            msgs = listOf(
                m(0, "dev-t23-0", "Embedded Micro 2026", "CR Dev", "Microprocessors lab tomorrow in LT-2.", ist(2026, 4, 9, 12, 0, 0)),
                m(1, "dev-t23-1", "Embedded Micro 2026", "CR Dev", "Correction: not LT-2, LH-4.", ist(2026, 4, 9, 12, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-4",
                expectedPreviousVenue = "LT-2",
                expectedDateIso = "2026-04-10",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 24. Self-correction preserving confirmed time while flagging venue conflict
        thread(
            id = "dev-t24",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Digital Circuits Sec A",
            subject = "EC202",
            msgs = listOf(
                m(0, "dev-t24-0", "Digital Circuits Sec A", "Prof Kulkarni", "Quiz at 10:00 AM in CR-201.", ist(2026, 4, 9, 13, 0, 0)),
                m(1, "dev-t24-1", "Digital Circuits Sec A", "Prof Kulkarni", "Wait, venue is CR-205, not CR-201.", ist(2026, 4, 9, 13, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-205",
                expectedPreviousVenue = "CR-201",
                expectedTime24h = "10:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 25. Ambiguous bare time canonical ("Class tomorrow at 10." -> "At 11?" -> "No, 10.")
        thread(
            id = "dev-t25",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Discrete Logic 2",
            subject = "CS202",
            msgs = listOf(
                m(0, "dev-t25-0", "Discrete Logic 2", "Student A", "Class tomorrow at 10.", ist(2026, 4, 9, 14, 0, 0)),
                m(1, "dev-t25-1", "Discrete Logic 2", "Student B", "At 11?", ist(2026, 4, 9, 14, 0, 25)),
                m(2, "dev-t25-2", "Discrete Logic 2", "Student A", "No, 10.", ist(2026, 4, 9, 14, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-10",
                expectedTime24h = null,
                expectedProposedHint = "10",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 26. Ambiguous Hinglish bare time correction ("kal 3 baje" -> "4 baje?" -> "Nahi, 3.")
        thread(
            id = "dev-t26",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Numerical Analysis B",
            subject = "MA215",
            msgs = listOf(
                m(0, "dev-t26-0", "Numerical Analysis B", "CR Meera", "Tutorial kal 3 baje.", ist(2026, 4, 9, 15, 0, 0)),
                m(1, "dev-t26-1", "Numerical Analysis B", "Student C", "4 baje?", ist(2026, 4, 9, 15, 0, 30)),
                m(2, "dev-t26-2", "Numerical Analysis B", "CR Meera", "Nahi, 3.", ist(2026, 4, 9, 15, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-10",
                expectedTime24h = null,
                expectedProposedHint = "3",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 27. Confirmed AM time questioned and reaffirmed without silent overwrite
        thread(
            id = "dev-t27",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Graph Theory Sec 1",
            subject = "MA304",
            msgs = listOf(
                m(0, "dev-t27-0", "Graph Theory Sec 1", "Prof Rao", "Graph lecture tomorrow at 10:00 AM.", ist(2026, 4, 9, 16, 0, 0)),
                m(1, "dev-t27-1", "Graph Theory Sec 1", "Student D", "At 11 AM?", ist(2026, 4, 9, 16, 0, 40)),
                m(2, "dev-t27-2", "Graph Theory Sec 1", "Prof Rao", "No, 10:00 AM.", ist(2026, 4, 9, 16, 1, 10))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-10",
                expectedTime24h = "10:00",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 28. Hinglish canonical correction ("Kal class hai." -> "Academic mein?" -> "Nahi, Admin mein.")
        thread(
            id = "dev-t28",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Hinglish Core Batch",
            subject = "CS112",
            msgs = listOf(
                m(0, "dev-t28-0", "Hinglish Core Batch", "Student A", "Kal class hai.", ist(2026, 4, 9, 17, 0, 0)),
                m(1, "dev-t28-1", "Hinglish Core Batch", "Student B", "Academic mein?", ist(2026, 4, 9, 17, 0, 25)),
                m(2, "dev-t28-2", "Hinglish Core Batch", "Student A", "Nahi, Admin mein.", ist(2026, 4, 9, 17, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin",
                expectedPreviousVenue = "Academic",
                expectedDateIso = "2026-04-10",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 29. Hinglish parso correction
        thread(
            id = "dev-t29",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Automata Theory B",
            subject = "CS301",
            msgs = listOf(
                m(0, "dev-t29-0", "Automata Theory B", "CR Aarav", "Parso lab hogi.", ist(2026, 4, 10, 9, 0, 0)),
                m(1, "dev-t29-1", "Automata Theory B", "Student K", "LT-2 mein?", ist(2026, 4, 10, 9, 0, 20)),
                m(2, "dev-t29-2", "Automata Theory B", "CR Aarav", "Nahi bhai, CS-301 mein.", ist(2026, 4, 10, 9, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CS-301",
                expectedPreviousVenue = "LT-2",
                expectedDateIso = "2026-04-12",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 30. Contradiction canonical ("There is a class." -> "No class today.")
        thread(
            id = "dev-t30",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Stochastic Models 1",
            subject = "MA320",
            msgs = listOf(
                m(0, "dev-t30-0", "Stochastic Models 1", "Student A", "There is a class.", ist(2026, 4, 10, 10, 0, 0)),
                m(1, "dev-t30-1", "Stochastic Models 1", "Student B", "No class today.", ist(2026, 4, 10, 10, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-10",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 31. Contradiction against confirmed class must NOT auto-cancel
        thread(
            id = "dev-t31",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Electromagnetism A",
            subject = "PH202",
            msgs = listOf(
                m(0, "dev-t31-0", "Electromagnetism A", "Prof Nair", "Physics lecture today at 3:00 PM in LT-1.", ist(2026, 4, 10, 11, 0, 0)),
                m(1, "dev-t31-1", "Electromagnetism A", "Student R", "No class today, prof busy.", ist(2026, 4, 10, 11, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-10",
                expectedTime24h = "15:00",
                expectedVenue = "LT-1",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 32. Negated cancellation without prior cancel notice must NEVER mark CANCELLED
        thread(
            id = "dev-t32",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Inorganic Chem Batch 4",
            subject = "CH204",
            msgs = listOf(
                m(0, "dev-t32-0", "Inorganic Chem Batch 4", "Prof Nair", "Chemistry lab tomorrow at 9:00 AM in Lab-2.", ist(2026, 4, 10, 12, 0, 0)),
                m(1, "dev-t32-1", "Inorganic Chem Batch 4", "CR Meera", "Wait, lab is not cancelled!", ist(2026, 4, 10, 12, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-04-11",
                expectedTime24h = "09:00",
                expectedVenue = "Lab-2",
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 33. Competing candidate events canonical ("DBMS lab..." + "OS class..." + "In Admin.")
        thread(
            id = "dev-t33",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Core Systems Track",
            subject = "CS-CORE",
            msgs = listOf(
                m(0, "dev-t33-0", "Core Systems Track", "CR Meera", "DBMS lab tomorrow at 10:00 AM.", ist(2026, 4, 10, 13, 0, 0)),
                m(1, "dev-t33-1", "Core Systems Track", "CR Meera", "OS class tomorrow at 2:00 PM.", ist(2026, 4, 10, 13, 0, 20)),
                m(2, "dev-t33-2", "Core Systems Track", "Student B", "In Admin.", ist(2026, 4, 10, 13, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin",
                supportingMessageIndices = listOf(0, 1, 2),
                expectedCandidateCount = 2,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 34. Competing candidate tutorials
        thread(
            id = "dev-t34",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Probability Seminar 3",
            subject = "MA-STAT",
            msgs = listOf(
                m(0, "dev-t34-0", "Probability Seminar 3", "Instructor Rao", "Math tutorial Friday 9:00 AM.", ist(2026, 4, 10, 14, 0, 0)),
                m(1, "dev-t34-1", "Probability Seminar 3", "Instructor Rao", "Stats tutorial Friday 11:00 AM.", ist(2026, 4, 10, 14, 0, 25)),
                m(2, "dev-t34-2", "Probability Seminar 3", "TA Kabir", "At LH-3.", ist(2026, 4, 10, 14, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-3",
                supportingMessageIndices = listOf(0, 1, 2),
                expectedCandidateCount = 2,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 35. Edited-card conflict protection (user edited venue must NEVER be overwritten)
        thread(
            id = "dev-t35",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "Deep Learning Sec B",
            subject = "CS440",
            msgs = listOf(
                m(0, "dev-t35-0", "Deep Learning Sec B", "CR Dev", "AI class tomorrow at 10:00 AM in Academic.", ist(2026, 4, 10, 15, 0, 0)),
                m(1, "dev-t35-1", "Deep Learning Sec B", "Student B", "Not Academic, Admin building.", ist(2026, 4, 10, 15, 0, 45))
            ),
            userActions = listOf(
                ContextUserAction.EditCardAfter(
                    afterMessageIndex = 0,
                    newVenue = "LH-2",
                    newStatus = CardStatus.CONFIRMED
                )
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin building",
                expectedPreviousVenue = "Academic",
                expectedDateIso = "2026-04-11",
                expectedTime24h = "10:00",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 36. Confirmed-card protection against bare venue correction follow-up
        thread(
            id = "dev-t36",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "Packet Switching Lab",
            subject = "CS325",
            msgs = listOf(
                m(0, "dev-t36-0", "Packet Switching Lab", "Instructor Sen", "Network lab tomorrow at 2:00 PM in Lab-1.", ist(2026, 4, 10, 16, 0, 0)),
                m(1, "dev-t36-1", "Packet Switching Lab", "Student C", "No, in Lab-3.", ist(2026, 4, 10, 16, 0, 30))
            ),
            userActions = listOf(
                ContextUserAction.ConfirmCardAfter(afterMessageIndex = 0)
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Lab-3",
                expectedPreviousVenue = "Lab-1",
                expectedDateIso = "2026-04-11",
                expectedTime24h = "14:00",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 37. Non-logistics lost-item distraction canonical ("I lost my pen in Admin.")
        thread(
            id = "dev-t37",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "General Humanities 1",
            subject = "HS101",
            msgs = listOf(
                m(0, "dev-t37-0", "General Humanities 1", "Student A", "There is a class.", ist(2026, 4, 11, 9, 0, 0)),
                m(1, "dev-t37-1", "General Humanities 1", "Student B", "I lost my pen in Admin.", ist(2026, 4, 11, 9, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 38. Lost item distraction after existing confirmed card
        thread(
            id = "dev-t38",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Database Practice C",
            subject = "CS212",
            msgs = listOf(
                m(0, "dev-t38-0", "Database Practice C", "Prof Nair", "DBMS class tomorrow at 11:00 AM in LT-2.", ist(2026, 4, 11, 10, 0, 0)),
                m(1, "dev-t38-1", "Database Practice C", "Student C", "Left my water bottle in Admin.", ist(2026, 4, 11, 10, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-04-12",
                expectedTime24h = "11:00",
                expectedVenue = "LT-2",
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 39. Sender literally named "Admin" must not act as authority or venue
        thread(
            id = "dev-t39",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Admin Chatter Group",
            subject = "GEN",
            msgs = listOf(
                m(0, "dev-t39-0", "Admin Chatter Group", "Admin", "Maybe coffee after noon?", ist(2026, 4, 11, 11, 0, 0)),
                m(1, "dev-t39-1", "Admin Chatter Group", "Student H", "There is a class.", ist(2026, 4, 11, 11, 0, 20)),
                m(2, "dev-t39-2", "Admin Chatter Group", "Admin", "I forgot my charger in LT-3.", ist(2026, 4, 11, 11, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 40. Question antecedent canonical ("Is there a class?" -> "In Admin.")
        thread(
            id = "dev-t40",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Philosophy Ethics 2",
            subject = "HS205",
            msgs = listOf(
                m(0, "dev-t40-0", "Philosophy Ethics 2", "Student A", "Is there a class?", ist(2026, 4, 11, 12, 0, 0)),
                m(1, "dev-t40-1", "Philosophy Ethics 2", "Student B", "In Admin.", ist(2026, 4, 11, 12, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 41. Hinglish question antecedent ("Kal lab hai kya?" -> "LT-2 mein.")
        thread(
            id = "dev-t41",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Analog Lab Group 5",
            subject = "EC210",
            msgs = listOf(
                m(0, "dev-t41-0", "Analog Lab Group 5", "Student C", "Kal lab hai kya?", ist(2026, 4, 11, 13, 0, 0)),
                m(1, "dev-t41-1", "Analog Lab Group 5", "Student D", "LT-2 mein.", ist(2026, 4, 11, 13, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 42. Cross-group isolation canonical ("There is a class." in Alpha, "In Admin." in Beta)
        thread(
            id = "dev-t42",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Theory Section Alpha",
            secondaryGroup = "Theory Section Beta",
            subject = "CS220",
            msgs = listOf(
                m(0, "dev-t42-0", "Theory Section Alpha", "Student A", "There is a class.", ist(2026, 4, 11, 14, 0, 0)),
                m(1, "dev-t42-1", "Theory Section Beta", "Student A", "In Admin.", ist(2026, 4, 11, 14, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 43. Cross-group existing confirmed card isolation
        thread(
            id = "dev-t43",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Controls Batch X",
            secondaryGroup = "Controls Batch Y",
            subject = "EE301",
            msgs = listOf(
                m(0, "dev-t43-0", "Controls Batch X", "Instructor Sen", "Control systems lab tomorrow at 9:00 AM.", ist(2026, 4, 11, 15, 0, 0)),
                m(1, "dev-t43-1", "Controls Batch Y", "CR Meera", "In LH-2.", ist(2026, 4, 11, 15, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-04-12",
                expectedTime24h = "09:00",
                expectedVenue = null,
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true,
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 44. Stale gap (> 5 min: 6 min gap)
        thread(
            id = "dev-t44",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Calculus Morning 1",
            subject = "MA101",
            msgs = listOf(
                m(0, "dev-t44-0", "Calculus Morning 1", "Student A", "There is a class.", ist(2026, 4, 12, 9, 0, 0)),
                m(1, "dev-t44-1", "Calculus Morning 1", "Student A", "In Admin.", ist(2026, 4, 12, 9, 6, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 45. > 10 intervening messages pushing antecedent out of 10-message context window
        thread(
            id = "dev-t45",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Linear Algebra B",
            subject = "MA104",
            msgs = listOf(
                m(0, "dev-t45-0", "Linear Algebra B", "Student A", "There is a class.", ist(2026, 4, 12, 10, 0, 0)),
                m(1, "dev-t45-1", "Linear Algebra B", "Peer 1", "anyone watching the match tonight", ist(2026, 4, 12, 10, 0, 10)),
                m(2, "dev-t45-2", "Linear Algebra B", "Peer 2", "yes batting looks solid", ist(2026, 4, 12, 10, 0, 20)),
                m(3, "dev-t45-3", "Linear Algebra B", "Peer 3", "hostel mess menu changed again", ist(2026, 4, 12, 10, 0, 30)),
                m(4, "dev-t45-4", "Linear Algebra B", "Peer 4", "paneer was decent today though", ist(2026, 4, 12, 10, 0, 40)),
                m(5, "dev-t45-5", "Linear Algebra B", "Peer 5", "library wifi acting slow", ist(2026, 4, 12, 10, 0, 50)),
                m(6, "dev-t45-6", "Linear Algebra B", "Peer 6", "try eduroam near gate", ist(2026, 4, 12, 10, 1, 0)),
                m(7, "dev-t45-7", "Linear Algebra B", "Peer 1", "thanks worked", ist(2026, 4, 12, 10, 1, 10)),
                m(8, "dev-t45-8", "Linear Algebra B", "Peer 2", "who has bike keys", ist(2026, 4, 12, 10, 1, 20)),
                m(9, "dev-t45-9", "Linear Algebra B", "Peer 3", "left at desk", ist(2026, 4, 12, 10, 1, 30)),
                m(10, "dev-t45-10", "Linear Algebra B", "Peer 4", "got them", ist(2026, 4, 12, 10, 1, 40)),
                m(11, "dev-t45-11", "Linear Algebra B", "Peer 5", "heading to tea stall", ist(2026, 4, 12, 10, 1, 50)),
                m(12, "dev-t45-12", "Linear Algebra B", "Student B", "In Admin.", ist(2026, 4, 12, 10, 2, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 46. Joke antecedent never creates a card on location follow-up
        thread(
            id = "dev-t46",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Astro Banter Squad",
            subject = "AS101",
            msgs = listOf(
                m(0, "dev-t46-0", "Astro Banter Squad", "Student A", "Class on Mars today 😂", ist(2026, 4, 12, 11, 0, 0)),
                m(1, "dev-t46-1", "Astro Banter Squad", "Student A", "In Admin.", ist(2026, 4, 12, 11, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 47. UNKNOWN speculative Hinglish uncertainty
        thread(
            id = "dev-t47",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "Statics Doubt Forum",
            subject = "CE102",
            msgs = listOf(
                m(0, "dev-t47-0", "Statics Doubt Forum", "Student A", "Kal shayad class hai.", ist(2026, 4, 12, 12, 0, 0)),
                m(1, "dev-t47-1", "Statics Doubt Forum", "Student B", "Maybe in Admin?", ist(2026, 4, 12, 12, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.TIME)
            )
        ),

        // 48. UNKNOWN bare "Yes" with two candidate classes
        thread(
            id = "dev-t48",
            subset = ContextDevSubset.TUNING,
            pattern = ContextScenarioPattern.CONFIRMATION_OR_UNCERTAINTY,
            group = "Systems Dual Track",
            subject = "CS-SYS",
            msgs = listOf(
                m(0, "dev-t48-0", "Systems Dual Track", "CR Meera", "DBMS lab tomorrow at 10:00 AM.", ist(2026, 4, 12, 13, 0, 0)),
                m(1, "dev-t48-1", "Systems Dual Track", "CR Meera", "OS tutorial tomorrow at 2:00 PM.", ist(2026, 4, 12, 13, 0, 20)),
                m(2, "dev-t48-2", "Systems Dual Track", "Student C", "Yes", ist(2026, 4, 12, 13, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true,
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // =========================================================================
        // PART B: VALIDATION SUBSET (24 threads)
        // =========================================================================

        // 49. Single-sender seminar + Auditorium
        thread(
            id = "dev-v01",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Macroeconomics Sec 2",
            subject = "EC204",
            msgs = listOf(
                m(0, "dev-v01-0", "Macroeconomics Sec 2", "TA Kabir", "Seminar starting shortly.", ist(2026, 4, 15, 10, 0, 0)),
                m(1, "dev-v01-1", "Macroeconomics Sec 2", "TA Kabir", "In Auditorium.", ist(2026, 4, 15, 10, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Auditorium",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 50. Multi-person workshop with typo + Seminar Hall 1
        thread(
            id = "dev-v02",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Artificial Intelligence A",
            subject = "CS410",
            msgs = listOf(
                m(0, "dev-v02-0", "Artificial Intelligence A", "Prof Iyer", "Artifical intelligence workshop tomorrow.", ist(2026, 4, 15, 11, 0, 0)),
                m(1, "dev-v02-1", "Artificial Intelligence A", "Student C", "At Seminar Hall 1.", ist(2026, 4, 15, 11, 1, 10))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 1",
                expectedDateIso = "2026-04-16",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 51. Hinglish evening time + room follow-up
        thread(
            id = "dev-v03",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Bioinformatics Lab 3",
            subject = "BI310",
            msgs = listOf(
                m(0, "dev-v03-0", "Bioinformatics Lab 3", "CR Vivaan", "Machine learning tutorial.", ist(2026, 4, 15, 12, 0, 0)),
                m(1, "dev-v03-1", "Bioinformatics Lab 3", "TA Sana", "Sham 5 baje CR-102 mein.", ist(2026, 4, 15, 12, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedTime24h = "17:00",
                expectedVenue = "CR-102",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 52. Delayed out-of-order message arriving after newer update must not regress state
        thread(
            id = "dev-v04",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Mechatronics Lab 4",
            subject = "ME318",
            msgs = listOf(
                m(0, "dev-v04-0", "Mechatronics Lab 4", "Club Lead", "Robotics workshop tomorrow at 11:00 AM.", ist(2026, 4, 15, 14, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "dev-v04-1", "Mechatronics Lab 4", "TA Kabir", "Robotics workshop at 11:00 AM in LT-3.", ist(2026, 4, 15, 14, 0, 30), ContextDeliveryMode.DELAYED_ARRIVAL),
                m(2, "dev-v04-2", "Mechatronics Lab 4", "Club Lead", "Robotics workshop shifted to 2:00 PM in LH-1.", ist(2026, 4, 15, 14, 2, 0), ContextDeliveryMode.LIVE_NOTIFICATION)
            ),
            arrivalOrder = listOf(0, 2, 1),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-04-16",
                expectedTime24h = "14:00",
                expectedVenue = "LH-1",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 53. Context boundary inside 5 minutes (4m 50s -> links cleanly)
        thread(
            id = "dev-v05",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Quantum Mechanics 1",
            subject = "PH301",
            msgs = listOf(
                m(0, "dev-v05-0", "Quantum Mechanics 1", "CR Meera", "Quantum lecture tomorrow.", ist(2026, 4, 16, 9, 0, 0)),
                m(1, "dev-v05-1", "Quantum Mechanics 1", "CR Meera", "In LT-4.", ist(2026, 4, 16, 9, 4, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-17",
                expectedVenue = "LT-4",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 54. Context boundary outside 5 minutes (5m 05s -> must NOT link)
        thread(
            id = "dev-v06",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Solid State Physics",
            subject = "PH305",
            msgs = listOf(
                m(0, "dev-v06-0", "Solid State Physics", "CR Meera", "Solid state lecture tomorrow.", ist(2026, 4, 16, 10, 0, 0)),
                m(1, "dev-v06-1", "Solid State Physics", "CR Meera", "In LT-4.", ist(2026, 4, 16, 10, 5, 5))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 55. Four-message multi-person correction chain
        thread(
            id = "dev-v07",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Parallel Computing B",
            subject = "CS418",
            msgs = listOf(
                m(0, "dev-v07-0", "Parallel Computing B", "TA Isha", "Lab test today.", ist(2026, 4, 16, 11, 0, 0)),
                m(1, "dev-v07-1", "Parallel Computing B", "Student R", "In Lab-1.", ist(2026, 4, 16, 11, 0, 15)),
                m(2, "dev-v07-2", "Parallel Computing B", "Student S", "Actually Lab-2.", ist(2026, 4, 16, 11, 0, 35)),
                m(3, "dev-v07-3", "Parallel Computing B", "TA Isha", "Sorry, Lab-3.", ist(2026, 4, 16, 11, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Lab-3",
                expectedPreviousVenue = "Lab-2",
                expectedDateIso = "2026-04-16",
                supportingMessageIndices = listOf(0, 1, 2, 3)
            )
        ),

        // 56. Self-correction typo phrasing
        thread(
            id = "dev-v08",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Sociology Elective 2",
            subject = "HS302",
            msgs = listOf(
                m(0, "dev-v08-0", "Sociology Elective 2", "TA Kabir", "Tutorial today in Academic block.", ist(2026, 4, 16, 12, 0, 0)),
                m(1, "dev-v08-1", "Sociology Elective 2", "TA Kabir", "Sorry typo, Admin block.", ist(2026, 4, 16, 12, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin block",
                expectedPreviousVenue = "Academic block",
                expectedDateIso = "2026-04-16",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 57. Multi-person explicit time correction (2 PM -> 3 PM? -> No, 4 PM.)
        thread(
            id = "dev-v09",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Real Analysis Sec 3",
            subject = "MA201",
            msgs = listOf(
                m(0, "dev-v09-0", "Real Analysis Sec 3", "Instructor Sen", "Seminar today at 2:00 PM.", ist(2026, 4, 16, 13, 0, 0)),
                m(1, "dev-v09-1", "Real Analysis Sec 3", "Student E", "At 3 PM?", ist(2026, 4, 16, 13, 0, 30)),
                m(2, "dev-v09-2", "Real Analysis Sec 3", "Instructor Sen", "No, 4 PM.", ist(2026, 4, 16, 13, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-16",
                expectedTime24h = "16:00",
                expectedPreviousTime24h = "14:00",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 58. Bare time clarified by explicit AM/PM + venue
        thread(
            id = "dev-v10",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Fluid Dynamics 2",
            subject = "ME212",
            msgs = listOf(
                m(0, "dev-v10-0", "Fluid Dynamics 2", "Student A", "Seminar today at 2.", ist(2026, 4, 17, 9, 0, 0)),
                m(1, "dev-v10-1", "Fluid Dynamics 2", "CR Meera", "2 PM in LH-1.", ist(2026, 4, 17, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-17",
                expectedTime24h = "14:00",
                expectedVenue = "LH-1",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 59. Hinglish "nai" / "me" spelling variants correction
        thread(
            id = "dev-v11",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Compiler Theory C",
            subject = "CS306",
            msgs = listOf(
                m(0, "dev-v11-0", "Compiler Theory C", "Student M", "Aaj extra tut hai.", ist(2026, 4, 17, 10, 0, 0)),
                m(1, "dev-v11-1", "Compiler Theory C", "Student N", "LH-1 me?", ist(2026, 4, 17, 10, 0, 35)),
                m(2, "dev-v11-2", "Compiler Theory C", "Student M", "Nai, CR-106 mein.", ist(2026, 4, 17, 10, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-106",
                expectedPreviousVenue = "LH-1",
                expectedDateIso = "2026-04-17",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 60. Hinglish negated cancellation after cancellation rumor ("cancel nahi hua") -> asks for review
        thread(
            id = "dev-v12",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Cloud Architecture 1",
            subject = "CS450",
            msgs = listOf(
                m(0, "dev-v12-0", "Cloud Architecture 1", "Instructor Rao", "Cloud lecture tomorrow at 4:00 PM in LT-2.", ist(2026, 4, 17, 11, 0, 0)),
                m(1, "dev-v12-1", "Cloud Architecture 1", "Peer Z", "Cloud lecture tomorrow is cancelled.", ist(2026, 4, 17, 11, 0, 20)),
                m(2, "dev-v12-2", "Cloud Architecture 1", "Student K", "Bhai lecture cancel nahi hua hai!", ist(2026, 4, 17, 11, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-18",
                expectedTime24h = "16:00",
                expectedVenue = "LT-2",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 61. Competing quizzes in same group ("In CR-202.")
        thread(
            id = "dev-v13",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Graphics & Vision A",
            subject = "CS340",
            msgs = listOf(
                m(0, "dev-v13-0", "Graphics & Vision A", "Prof Iyer", "Compiler quiz today at 1:00 PM.", ist(2026, 4, 17, 12, 0, 0)),
                m(1, "dev-v13-1", "Graphics & Vision A", "Prof Iyer", "Graphics quiz today at 4:00 PM.", ist(2026, 4, 17, 12, 0, 30)),
                m(2, "dev-v13-2", "Graphics & Vision A", "Student C", "In CR-202.", ist(2026, 4, 17, 12, 1, 10))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-202",
                supportingMessageIndices = listOf(0, 1, 2),
                expectedCandidateCount = 2,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 62. Edited-card conflict on both time and venue
        thread(
            id = "dev-v14",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "Software Testing Lab",
            subject = "CS355",
            msgs = listOf(
                m(0, "dev-v14-0", "Software Testing Lab", "TA Kabir", "Testing lab tomorrow at 10:00 AM in Lab-1.", ist(2026, 4, 17, 13, 0, 0)),
                m(1, "dev-v14-1", "Software Testing Lab", "Student D", "Testing lab shifted to 1:00 PM in Lab-4.", ist(2026, 4, 17, 13, 0, 50))
            ),
            userActions = listOf(
                ContextUserAction.EditCardAfter(
                    afterMessageIndex = 0,
                    newTime24h = "11:00",
                    newVenue = "Lab-3",
                    newStatus = CardStatus.CONFIRMED
                )
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-04-18",
                expectedTime24h = "13:00",
                expectedVenue = "Lab-4",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 63. Non-logistics personal trip to Academic building
        thread(
            id = "dev-v15",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Environmental Studies 1",
            subject = "ES101",
            msgs = listOf(
                m(0, "dev-v15-0", "Environmental Studies 1", "Student D", "There is a lecture.", ist(2026, 4, 18, 9, 0, 0)),
                m(1, "dev-v15-1", "Environmental Studies 1", "Student E", "Went to Academic for ID card stamp.", ist(2026, 4, 18, 9, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 64. Person name "Rahul" must not become a venue
        thread(
            id = "dev-v16",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Structural Engg Batch 2",
            subject = "CE205",
            msgs = listOf(
                m(0, "dev-v16-0", "Structural Engg Batch 2", "Student F", "Tutorial today.", ist(2026, 4, 18, 10, 0, 0)),
                m(1, "dev-v16-1", "Structural Engg Batch 2", "Student G", "Rahul is coming.", ist(2026, 4, 18, 10, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 65. Question antecedent followed by question reply
        thread(
            id = "dev-v17",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Control Systems Q",
            subject = "EE315",
            msgs = listOf(
                m(0, "dev-v17-0", "Control Systems Q", "Student E", "Are we having a quiz tomorrow?", ist(2026, 4, 18, 11, 0, 0)),
                m(1, "dev-v17-1", "Control Systems Q", "CR Meera", "Wait, checking with prof", ist(2026, 4, 18, 11, 0, 30)),
                m(2, "dev-v17-2", "Control Systems Q", "Student F", "In CR-104?", ist(2026, 4, 18, 11, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 66. Cross-group correction isolation
        thread(
            id = "dev-v18",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Physics Lab P1",
            secondaryGroup = "Physics Lab P2",
            subject = "PH110",
            msgs = listOf(
                m(0, "dev-v18-0", "Physics Lab P1", "Student A", "Physics quiz today.", ist(2026, 4, 18, 12, 0, 0)),
                m(1, "dev-v18-1", "Physics Lab P2", "Student B", "No, in Admin.", ist(2026, 4, 18, 12, 0, 15))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 67. Stale 45-minute gap across multi-person sequence
        thread(
            id = "dev-v19",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Modern History Sec 4",
            subject = "HS215",
            msgs = listOf(
                m(0, "dev-v19-0", "Modern History Sec 4", "Student A", "History class today.", ist(2026, 4, 18, 13, 0, 0)),
                m(1, "dev-v19-1", "Modern History Sec 4", "Student B", "In Academic.", ist(2026, 4, 18, 13, 20, 0)),
                m(2, "dev-v19-2", "Modern History Sec 4", "Student A", "No, in Admin.", ist(2026, 4, 18, 13, 45, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 68. Many unrelated intervening chatter messages (>= 4 intervening) lower confidence / block auto-link
        thread(
            id = "dev-v20",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Cultural Fest Prep",
            subject = "CLUB",
            msgs = listOf(
                m(0, "dev-v20-0", "Cultural Fest Prep", "CR Dev", "Seminar today.", ist(2026, 4, 19, 10, 0, 0)),
                m(1, "dev-v20-1", "Cultural Fest Prep", "Peer A", "snacks coupons arrived?", ist(2026, 4, 19, 10, 0, 20)),
                m(2, "dev-v20-2", "Cultural Fest Prep", "Peer B", "still printing passes", ist(2026, 4, 19, 10, 0, 40)),
                m(3, "dev-v20-3", "Cultural Fest Prep", "Peer C", "send poster png please", ist(2026, 4, 19, 10, 1, 0)),
                m(4, "dev-v20-4", "Cultural Fest Prep", "Peer D", "uploading drive link soon", ist(2026, 4, 19, 10, 1, 20)),
                m(5, "dev-v20-5", "Cultural Fest Prep", "Peer E", "cool bring water crates", ist(2026, 4, 19, 10, 1, 40)),
                m(6, "dev-v20-6", "Cultural Fest Prep", "Student C", "In Seminar Hall.", ist(2026, 4, 19, 10, 2, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 69. Past-tense retrospection must not become an upcoming schedule card
        thread(
            id = "dev-v21",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Workshop Retro Chat",
            subject = "ME110",
            msgs = listOf(
                m(0, "dev-v21-0", "Workshop Retro Chat", "Student B", "Yesterday's lecture was great.", ist(2026, 4, 19, 11, 0, 0)),
                m(1, "dev-v21-1", "Workshop Retro Chat", "Student C", "In Auditorium.", ist(2026, 4, 19, 11, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 70. Bare "Confirmed." without clear event antecedent -> UNKNOWN
        thread(
            id = "dev-v22",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "General Campus Info",
            subject = "CAMPUS",
            msgs = listOf(
                m(0, "dev-v22-0", "General Campus Info", "Student A", "Anyone free right now?", ist(2026, 4, 19, 12, 0, 0)),
                m(1, "dev-v22-1", "General Campus Info", "Student B", "Confirmed.", ist(2026, 4, 19, 12, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 71. Missing middle message / orphan denial -> UNKNOWN
        thread(
            id = "dev-v23",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "Robotics Missing Mid",
            subject = "RO202",
            msgs = listOf(
                m(0, "dev-v23-0", "Robotics Missing Mid", "Student A", "There is a class.", ist(2026, 4, 19, 13, 0, 0)),
                m(1, "dev-v23-1", "Robotics Missing Mid", "Student B", "No, not that one.", ist(2026, 4, 19, 13, 3, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE, CardField.TIME, CardField.DATE)
            )
        ),

        // 72. Missing blank sender + vague competing venues -> UNKNOWN
        thread(
            id = "dev-v24",
            subset = ContextDevSubset.VALIDATION,
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "Anonymous Notice Board",
            subject = "MISC",
            msgs = listOf(
                m(0, "dev-v24-0", "Anonymous Notice Board", "", "Class someday soon.", ist(2026, 4, 19, 14, 0, 0)),
                m(1, "dev-v24-1", "Anonymous Notice Board", "", "Maybe LH-1 or LT-2", ist(2026, 4, 19, 14, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.DATE, CardField.TIME)
            )
        )
    )

    private fun thread(
        id: String,
        subset: ContextDevSubset,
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
        split = ContextDatasetSplit.DEV,
        subset = subset,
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
