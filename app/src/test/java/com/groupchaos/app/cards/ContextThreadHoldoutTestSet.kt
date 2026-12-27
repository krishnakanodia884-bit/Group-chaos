package com.groupchaos.app.cards

import com.groupchaos.app.cards.ContextFixtureClock.ist

/**
 * Fresh frozen >=33% held-back evaluation dataset (38 distinct fictional multi-message
 * conversation threads across disjoint August 2026 groups, senders, and message texts).
 * Split strictly by whole conversation thread; NEVER tune rules on holdout items.
 */
object ContextThreadHoldoutTestSet {

    val threads: List<ContextThreadFixture> = listOf(
        // 1. Single-sender session + room reply
        thread(
            id = "hold-b01",
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Photonics Elective 1",
            subject = "PH402",
            msgs = listOf(
                m(0, "hold-b01-0", "Photonics Elective 1", "Dr Kulkarni", "Photonics lecture today.", ist(2026, 8, 3, 9, 0, 0)),
                m(1, "hold-b01-1", "Photonics Elective 1", "Dr Kulkarni", "In LT-6.", ist(2026, 8, 3, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LT-6",
                expectedDateIso = "2026-08-03",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 2. Single-sender abbreviation + Admin bldg suffix preserved
        thread(
            id = "hold-b02",
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Urban Planning Studio B",
            subject = "AR210",
            msgs = listOf(
                m(0, "hold-b02-0", "Urban Planning Studio B", "CR Pragya", "Studio session tmrw.", ist(2026, 8, 3, 10, 0, 0)),
                m(1, "hold-b02-1", "Urban Planning Studio B", "CR Pragya", "In Admin bldg!", ist(2026, 8, 3, 10, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedDateIso = "2026-08-04",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 3. Single-sender Hinglish + spelling variant
        thread(
            id = "hold-b03",
            pattern = ContextScenarioPattern.SINGLE_SENDER_FOLLOW_UP,
            group = "Cryptography Honors 2",
            subject = "CS460",
            msgs = listOf(
                m(0, "hold-b03-0", "Cryptography Honors 2", "Student S1", "Aaj crypto lectur hai", ist(2026, 8, 3, 11, 0, 0)),
                m(1, "hold-b03-1", "Cryptography Honors 2", "Student S1", "CR-308 mein.", ist(2026, 8, 3, 11, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-308",
                expectedDateIso = "2026-08-03",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 4. Multi-person seminar hall follow-up
        thread(
            id = "hold-b04",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Marine Robotics Lab",
            subject = "RO415",
            msgs = listOf(
                m(0, "hold-b04-0", "Marine Robotics Lab", "Prof Chatterjee", "Marine talk today.", ist(2026, 8, 3, 12, 0, 0)),
                m(1, "hold-b04-1", "Marine Robotics Lab", "TA Farhan", "At Seminar Hall 5.", ist(2026, 8, 3, 12, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 5",
                expectedDateIso = "2026-08-03",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 5. Multi-person follow-up with harmless intervening message
        thread(
            id = "hold-b05",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Polymer Science Batch 3",
            subject = "MT305",
            msgs = listOf(
                m(0, "hold-b05-0", "Polymer Science Batch 3", "Instructor Dutta", "Polymer practical tomorrow.", ist(2026, 8, 3, 14, 0, 0)),
                m(1, "hold-b05-1", "Polymer Science Batch 3", "Student S2", "checking lab manual link", ist(2026, 8, 3, 14, 0, 20)),
                m(2, "hold-b05-2", "Polymer Science Batch 3", "CR Nirav", "In Block D Lab 3.", ist(2026, 8, 3, 14, 1, 5))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Block D Lab 3",
                expectedDateIso = "2026-08-04",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 6. Multi-person Hinglish lab follow-up
        thread(
            id = "hold-b06",
            pattern = ContextScenarioPattern.MULTI_PERSON_FOLLOW_UP,
            group = "Virology Techniques 1",
            subject = "BI340",
            msgs = listOf(
                m(0, "hold-b06-0", "Virology Techniques 1", "TA Zoya", "Kal virology lab session hai.", ist(2026, 8, 3, 15, 0, 0)),
                m(1, "hold-b06-1", "Virology Techniques 1", "Student S3", "Lab-7 mein.", ist(2026, 8, 3, 15, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Lab-7",
                expectedDateIso = "2026-08-04",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 7. Combined time + venue reply
        thread(
            id = "hold-b07",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Aerospace Structures A",
            subject = "AE308",
            msgs = listOf(
                m(0, "hold-b07-0", "Aerospace Structures A", "Prof Sengupta", "Structures tutorial tomorrow.", ist(2026, 8, 4, 9, 0, 0)),
                m(1, "hold-b07-1", "Aerospace Structures A", "CR Pragya", "At 2:45 PM in LH-6.", ist(2026, 8, 4, 9, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-05",
                expectedTime24h = "14:45",
                expectedVenue = "LH-6",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 8. Hinglish parso + morning time reply
        thread(
            id = "hold-b08",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Bayesian Inference B",
            subject = "MA405",
            msgs = listOf(
                m(0, "hold-b08-0", "Bayesian Inference B", "Student S4", "Parso stats tutorial hogi.", ist(2026, 8, 4, 10, 0, 0)),
                m(1, "hold-b08-1", "Bayesian Inference B", "CR Nirav", "Subah 10 baje.", ist(2026, 8, 4, 10, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-06",
                expectedTime24h = "10:00",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 9. Time reply on bare class announcement
        thread(
            id = "hold-b09",
            pattern = ContextScenarioPattern.TIME_OR_DATE_FOLLOW_UP,
            group = "Linguistics Seminar 4",
            subject = "HS315",
            msgs = listOf(
                m(0, "hold-b09-0", "Linguistics Seminar 4", "TA Farhan", "Phonetics workshop today.", ist(2026, 8, 4, 11, 0, 0)),
                m(1, "hold-b09-1", "Linguistics Seminar 4", "TA Farhan", "At 4:30 PM", ist(2026, 8, 4, 11, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-04",
                expectedTime24h = "16:30",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 10. Equal timestamps tie-breaker
        thread(
            id = "hold-b10",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Acoustics Research 2",
            subject = "PH332",
            msgs = listOf(
                m(0, "hold-b10-0", "Acoustics Research 2", "Instructor Dutta", "Acoustics colloquium.", ist(2026, 8, 4, 12, 30, 0)),
                m(1, "hold-b10-1", "Acoustics Research 2", "Instructor Dutta", "In Main Auditorium.", ist(2026, 8, 4, 12, 30, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Main Auditorium",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 11. Duplicate notification + import copy idempotency
        thread(
            id = "hold-b11",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Solar Grid Lab C",
            subject = "EE418",
            msgs = listOf(
                m(0, "hold-b11-0", "Solar Grid Lab C", "Club Lead Rhea", "Solar grid demo today.", ist(2026, 8, 4, 13, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "hold-b11-1", "Solar Grid Lab C", "Club Lead Rhea", "At CS-309.", ist(2026, 8, 4, 13, 0, 20), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(2, "hold-b11-2", "Solar Grid Lab C", "Club Lead Rhea", "At CS-309.", ist(2026, 8, 4, 13, 0, 20), ContextDeliveryMode.DUPLICATE_NOTIFICATION),
                m(3, "hold-b11-3", "Solar Grid Lab C", "Club Lead Rhea", "At CS-309.", ist(2026, 8, 4, 13, 0, 20), ContextDeliveryMode.IMPORT_COPY)
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CS-309",
                expectedDateIso = "2026-08-04",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 12. Delayed out-of-order message arriving after newer update must not regress state
        thread(
            id = "hold-b12",
            pattern = ContextScenarioPattern.DUPLICATE_EQUAL_TS_OR_DELAYED,
            group = "Telemetry Systems 5",
            subject = "AE412",
            msgs = listOf(
                m(0, "hold-b12-0", "Telemetry Systems 5", "Club Lead Rhea", "Telemetry briefing tomorrow at 9:30 AM.", ist(2026, 8, 5, 9, 0, 0), ContextDeliveryMode.LIVE_NOTIFICATION),
                m(1, "hold-b12-1", "Telemetry Systems 5", "TA Zoya", "Telemetry briefing at 9:30 AM in CR-211.", ist(2026, 8, 5, 9, 0, 25), ContextDeliveryMode.DELAYED_ARRIVAL),
                m(2, "hold-b12-2", "Telemetry Systems 5", "Club Lead Rhea", "Telemetry briefing shifted to 1:30 PM in LH-7.", ist(2026, 8, 5, 9, 1, 50), ContextDeliveryMode.LIVE_NOTIFICATION)
            ),
            arrivalOrder = listOf(0, 2, 1),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.LINK_AND_SUGGEST,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-08-06",
                expectedTime24h = "13:30",
                expectedVenue = "LH-7",
                supportingMessageIndices = listOf(0, 2)
            )
        ),

        // 13. Multi-person Academic -> Admin block correction
        thread(
            id = "hold-b13",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Kernel Hacking Sec 2",
            subject = "CS472",
            msgs = listOf(
                m(0, "hold-b13-0", "Kernel Hacking Sec 2", "Student S5", "Kernel lecture scheduled.", ist(2026, 8, 5, 10, 0, 0)),
                m(1, "hold-b13-1", "Kernel Hacking Sec 2", "Student S6", "In Academic block.", ist(2026, 8, 5, 10, 0, 25)),
                m(2, "hold-b13-2", "Kernel Hacking Sec 2", "Student S5", "No, in Admin block.", ist(2026, 8, 5, 10, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin block",
                expectedPreviousVenue = "Academic block",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 14. Multi-person correction with intervening chatter
        thread(
            id = "hold-b14",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Kinematics Design 3",
            subject = "ME314",
            msgs = listOf(
                m(0, "hold-b14-0", "Kinematics Design 3", "Prof Chatterjee", "Kinematics class today.", ist(2026, 8, 5, 11, 0, 0)),
                m(1, "hold-b14-1", "Kinematics Design 3", "Student S7", "In LT-6.", ist(2026, 8, 5, 11, 0, 20)),
                m(2, "hold-b14-2", "Kinematics Design 3", "Student S8", "need drawing sheets today?", ist(2026, 8, 5, 11, 0, 40)),
                m(3, "hold-b14-3", "Kinematics Design 3", "CR Pragya", "Actually in LH-7.", ist(2026, 8, 5, 11, 1, 10))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-7",
                expectedPreviousVenue = "LT-6",
                expectedDateIso = "2026-08-05",
                supportingMessageIndices = listOf(0, 1, 3)
            )
        ),

        // 15. Three-person correction ("Nope, CR-312!")
        thread(
            id = "hold-b15",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Microwave Circuits 4",
            subject = "EE342",
            msgs = listOf(
                m(0, "hold-b15-0", "Microwave Circuits 4", "TA Farhan", "Microwave viva tomorrow.", ist(2026, 8, 5, 12, 0, 0)),
                m(1, "hold-b15-1", "Microwave Circuits 4", "Student S9", "At CR-307.", ist(2026, 8, 5, 12, 0, 30)),
                m(2, "hold-b15-2", "Microwave Circuits 4", "TA Farhan", "Nope, CR-312!", ist(2026, 8, 5, 12, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "CR-312",
                expectedPreviousVenue = "CR-307",
                expectedDateIso = "2026-08-06",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 16. Multi-person correction with Wait, actually
        thread(
            id = "hold-b16",
            pattern = ContextScenarioPattern.MULTI_PERSON_CORRECTION,
            group = "Geodesy Survey Sec 1",
            subject = "CE240",
            msgs = listOf(
                m(0, "hold-b16-0", "Geodesy Survey Sec 1", "Student A2", "Survey briefing tomorrow.", ist(2026, 8, 6, 9, 0, 0)),
                m(1, "hold-b16-1", "Geodesy Survey Sec 1", "Student B2", "At Library.", ist(2026, 8, 6, 9, 0, 25)),
                m(2, "hold-b16-2", "Geodesy Survey Sec 1", "CR Nirav", "Wait, actually in Seminar Hall 6.", ist(2026, 8, 6, 9, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 6",
                expectedPreviousVenue = "Library",
                expectedDateIso = "2026-08-07",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 17. Self-correction ("Not Academic, Admin building instead.")
        thread(
            id = "hold-b17",
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Hydrology Lab Cohort",
            subject = "CE320",
            msgs = listOf(
                m(0, "hold-b17-0", "Hydrology Lab Cohort", "Dr Kulkarni", "Hydrology class in Academic.", ist(2026, 8, 6, 10, 0, 0)),
                m(1, "hold-b17-1", "Hydrology Lab Cohort", "Dr Kulkarni", "Not Academic, Admin building instead.", ist(2026, 8, 6, 10, 0, 35))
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

        // 18. Self-correction with Correction: prefix
        thread(
            id = "hold-b18",
            pattern = ContextScenarioPattern.SELF_CORRECTION,
            group = "Plasticity Mechanics 2",
            subject = "ME422",
            msgs = listOf(
                m(0, "hold-b18-0", "Plasticity Mechanics 2", "CR Pragya", "Plasticity workshop tomorrow in LT-7.", ist(2026, 8, 6, 11, 0, 0)),
                m(1, "hold-b18-1", "Plasticity Mechanics 2", "CR Pragya", "Correction: not LT-7, Seminar Hall 7.", ist(2026, 8, 6, 11, 0, 40))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Seminar Hall 7",
                expectedPreviousVenue = "LT-7",
                expectedDateIso = "2026-08-07",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 19. Ambiguous bare time question & correction ("at 9." -> "At 10?" -> "No, 9.")
        thread(
            id = "hold-b19",
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Galois Theory Honors",
            subject = "MA418",
            msgs = listOf(
                m(0, "hold-b19-0", "Galois Theory Honors", "Instructor Dutta", "Lecture tomorrow at 9.", ist(2026, 8, 6, 12, 0, 0)),
                m(1, "hold-b19-1", "Galois Theory Honors", "Student C2", "At 10?", ist(2026, 8, 6, 12, 0, 20)),
                m(2, "hold-b19-2", "Galois Theory Honors", "Instructor Dutta", "No, 9.", ist(2026, 8, 6, 12, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-07",
                expectedTime24h = null,
                expectedProposedHint = "9",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 20. Ambiguous Hinglish bare time correction ("kal 5 baje." -> "6 baje?" -> "Nahi, 5.")
        thread(
            id = "hold-b20",
            pattern = ContextScenarioPattern.AMBIGUOUS_TIME_CORRECTION,
            group = "Coding Theory Sec B",
            subject = "CS446",
            msgs = listOf(
                m(0, "hold-b20-0", "Coding Theory Sec B", "CR Nirav", "Quiz kal 5 baje.", ist(2026, 8, 6, 13, 0, 0)),
                m(1, "hold-b20-1", "Coding Theory Sec B", "Student D2", "6 baje?", ist(2026, 8, 6, 13, 0, 25)),
                m(2, "hold-b20-2", "Coding Theory Sec B", "CR Nirav", "Nahi, 5.", ist(2026, 8, 6, 13, 0, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-07",
                expectedTime24h = null,
                expectedProposedHint = "5",
                supportingMessageIndices = listOf(0, 1, 2),
                mustKeepFieldsBlank = setOf(CardField.TIME),
                expectsAmbiguousTime = true
            )
        ),

        // 21. Hinglish room -> Admin block correction
        thread(
            id = "hold-b21",
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "High Voltage Lab 2",
            subject = "EE350",
            msgs = listOf(
                m(0, "hold-b21-0", "High Voltage Lab 2", "Student E2", "Kal hv lab hai.", ist(2026, 8, 7, 9, 0, 0)),
                m(1, "hold-b21-1", "High Voltage Lab 2", "Student F2", "CR-214 mein?", ist(2026, 8, 7, 9, 0, 30)),
                m(2, "hold-b21-2", "High Voltage Lab 2", "Student E2", "Nahi, Admin block mein.", ist(2026, 8, 7, 9, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-08",
                expectedVenue = "Admin block",
                expectedPreviousVenue = "CR-214",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 22. Hinglish parso + typo correction
        thread(
            id = "hold-b22",
            pattern = ContextScenarioPattern.HINGLISH_CORRECTION,
            group = "Seismic Analysis C",
            subject = "CE415",
            msgs = listOf(
                m(0, "hold-b22-0", "Seismic Analysis C", "CR Pragya", "Parso seismic class hogi.", ist(2026, 8, 7, 10, 0, 0)),
                m(1, "hold-b22-1", "Seismic Analysis C", "Student G2", "Academic me?", ist(2026, 8, 7, 10, 0, 25)),
                m(2, "hold-b22-2", "Seismic Analysis C", "CR Pragya", "Nahi yaar, LT-8 mein.", ist(2026, 8, 7, 10, 0, 55))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-09",
                expectedVenue = "LT-8",
                expectedPreviousVenue = "Academic",
                supportingMessageIndices = listOf(0, 1, 2)
            )
        ),

        // 23. Contradiction ("Game theory workshop today." -> "No workshop today.")
        thread(
            id = "hold-b23",
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Behavioral Economics 4",
            subject = "EC360",
            msgs = listOf(
                m(0, "hold-b23-0", "Behavioral Economics 4", "Student H2", "Behavioral workshop today.", ist(2026, 8, 7, 11, 0, 0)),
                m(1, "hold-b23-1", "Behavioral Economics 4", "Student J2", "No workshop today.", ist(2026, 8, 7, 11, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-07",
                supportingMessageIndices = listOf(0, 1)
            )
        ),

        // 24. Negated cancellation on active scheduled event asks for review without cancelling card
        thread(
            id = "hold-b24",
            pattern = ContextScenarioPattern.CONTRADICTION_OR_NEGATION,
            group = "Convex Optimization 1",
            subject = "MA345",
            msgs = listOf(
                m(0, "hold-b24-0", "Convex Optimization 1", "Prof Sengupta", "Convex tutorial tomorrow at 11:00 AM in CR-115.", ist(2026, 8, 7, 12, 0, 0)),
                m(1, "hold-b24-1", "Convex Optimization 1", "CR Nirav", "Tutorial is not cancelled!", ist(2026, 8, 7, 12, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedDateIso = "2026-08-08",
                expectedTime24h = "11:00",
                expectedVenue = "CR-115",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 25. Competing candidate classes + "In Admin building!"
        thread(
            id = "hold-b25",
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Integrated Photonics",
            subject = "EC-PHO",
            msgs = listOf(
                m(0, "hold-b25-0", "Integrated Photonics", "Dr Kulkarni", "Optics lab tomorrow at 9:30 AM.", ist(2026, 8, 8, 9, 0, 0)),
                m(1, "hold-b25-1", "Integrated Photonics", "Dr Kulkarni", "Laser class tomorrow at 3:00 PM.", ist(2026, 8, 8, 9, 0, 20)),
                m(2, "hold-b25-2", "Integrated Photonics", "TA Zoya", "In Admin building!", ist(2026, 8, 8, 9, 0, 50))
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

        // 26. Competing candidate quizzes + "At LH-8."
        thread(
            id = "hold-b26",
            pattern = ContextScenarioPattern.COMPETING_CANDIDATE_EVENTS,
            group = "Molecular Modeling 2",
            subject = "BI355",
            msgs = listOf(
                m(0, "hold-b26-0", "Molecular Modeling 2", "Prof Chatterjee", "Docking quiz Friday 10:00 AM.", ist(2026, 8, 8, 10, 0, 0)),
                m(1, "hold-b26-1", "Molecular Modeling 2", "Prof Chatterjee", "Folding quiz Friday 4:00 PM.", ist(2026, 8, 8, 10, 0, 25)),
                m(2, "hold-b26-2", "Molecular Modeling 2", "CR Pragya", "At LH-8.", ist(2026, 8, 8, 10, 1, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "LH-8",
                supportingMessageIndices = listOf(0, 1, 2),
                expectedCandidateCount = 2,
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 27. Edited-card conflict protection (preserving Admin bldg suffix)
        thread(
            id = "hold-b27",
            pattern = ContextScenarioPattern.EDITED_CARD_CONFLICT,
            group = "RTOS Firmware C",
            subject = "CS380",
            msgs = listOf(
                m(0, "hold-b27-0", "RTOS Firmware C", "CR Nirav", "RTOS class tomorrow at 2:00 PM in Academic.", ist(2026, 8, 8, 11, 0, 0)),
                m(1, "hold-b27-1", "RTOS Firmware C", "Student K2", "Not Academic, Admin bldg.", ist(2026, 8, 8, 11, 0, 40))
            ),
            userActions = listOf(
                ContextUserAction.EditCardAfter(
                    afterMessageIndex = 0,
                    newVenue = "LT-8",
                    newStatus = CardStatus.CONFIRMED
                )
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.ASK_FOR_REVIEW,
                expectsContextLink = true,
                expectedCardStatus = ContextExpectedStatus.NEEDS_REVIEW,
                expectedVenue = "Admin bldg",
                expectedPreviousVenue = "Academic",
                expectedDateIso = "2026-08-09",
                expectedTime24h = "14:00",
                supportingMessageIndices = listOf(0, 1),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 28. Non-logistics lost-item distraction
        thread(
            id = "hold-b28",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Propulsion Seminar",
            subject = "AE225",
            msgs = listOf(
                m(0, "hold-b28-0", "Propulsion Seminar", "Student L2", "Propulsion talk today.", ist(2026, 8, 9, 9, 0, 0)),
                m(1, "hold-b28-1", "Propulsion Seminar", "Student M2", "I misplaced my compass in Admin.", ist(2026, 8, 9, 9, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 29. Casual visit distraction after confirmed card
        thread(
            id = "hold-b29",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Enzymology Lab 6",
            subject = "BI235",
            msgs = listOf(
                m(0, "hold-b29-0", "Enzymology Lab 6", "Dr Kulkarni", "Enzyme lab tomorrow at 8:30 AM in Lab-8.", ist(2026, 8, 9, 10, 0, 0)),
                m(1, "hold-b29-1", "Enzymology Lab 6", "Student N2", "Stopped by Academic for forms.", ist(2026, 8, 9, 10, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-08-10",
                expectedTime24h = "08:30",
                expectedVenue = "Lab-8",
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true
            )
        ),

        // 30. Sender named "Admin" with casual lost item
        thread(
            id = "hold-b30",
            pattern = ContextScenarioPattern.NON_LOGISTICS_DISTRACTION,
            group = "Hostel Admin Notice",
            subject = "INFO",
            msgs = listOf(
                m(0, "hold-b30-0", "Hostel Admin Notice", "Admin", "Tea break in fifteen mins", ist(2026, 8, 9, 11, 0, 0)),
                m(1, "hold-b30-1", "Hostel Admin Notice", "Student P4", "Special tutorial today.", ist(2026, 8, 9, 11, 0, 20)),
                m(2, "hold-b30-2", "Hostel Admin Notice", "Admin", "Dropped my umbrella in LT-6.", ist(2026, 8, 9, 11, 0, 45))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 31. Question antecedent ("Are we having a seminar today?" -> "In CR-215.")
        thread(
            id = "hold-b31",
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Statistical Optics 2",
            subject = "PH224",
            msgs = listOf(
                m(0, "hold-b31-0", "Statistical Optics 2", "Student Q5", "Are we having a seminar today?", ist(2026, 8, 9, 12, 0, 0)),
                m(1, "hold-b31-1", "Statistical Optics 2", "Student Q6", "In CR-215.", ist(2026, 8, 9, 12, 0, 20))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 32. Hinglish question antecedent ("Viva kab hai aaj?" -> "LT-8 mein.")
        thread(
            id = "hold-b32",
            pattern = ContextScenarioPattern.QUESTION_ANTECEDENT,
            group = "Functional Analysis 1",
            subject = "MA318",
            msgs = listOf(
                m(0, "hold-b32-0", "Functional Analysis 1", "Student Q7", "Viva kab hai aaj?", ist(2026, 8, 9, 13, 0, 0)),
                m(1, "hold-b32-1", "Functional Analysis 1", "Student Q8", "LT-8 mein.", ist(2026, 8, 9, 13, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 33. Cross-group isolation across metallurgy batches
        thread(
            id = "hold-b33",
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Metallurgy Batch K1",
            secondaryGroup = "Metallurgy Batch K2",
            subject = "MT215",
            msgs = listOf(
                m(0, "hold-b33-0", "Metallurgy Batch K1", "Instructor Dutta", "Metallurgy lecture today.", ist(2026, 8, 10, 9, 0, 0)),
                m(1, "hold-b33-1", "Metallurgy Batch K2", "Instructor Dutta", "At Admin.", ist(2026, 8, 10, 9, 0, 25))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 34. Cross-group isolation with confirmed card in primary group
        thread(
            id = "hold-b34",
            pattern = ContextScenarioPattern.CROSS_GROUP_ISOLATION,
            group = "Routing Track R1",
            secondaryGroup = "Routing Track R2",
            subject = "CS334",
            msgs = listOf(
                m(0, "hold-b34-0", "Routing Track R1", "TA Zoya", "Switching lab tomorrow at 1:00 PM.", ist(2026, 8, 10, 10, 0, 0)),
                m(1, "hold-b34-1", "Routing Track R2", "CR Pragya", "In CR-315.", ist(2026, 8, 10, 10, 0, 30))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.CONFIRMED,
                expectedDateIso = "2026-08-11",
                expectedTime24h = "13:00",
                expectedVenue = null,
                supportingMessageIndices = listOf(0),
                mustKeepExistingCardUnchanged = true,
                mustKeepFieldsBlank = setOf(CardField.VENUE)
            )
        ),

        // 35. Stale gap (> 5 min: 8 minutes)
        thread(
            id = "hold-b35",
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Algebraic Topology 2",
            subject = "MA422",
            msgs = listOf(
                m(0, "hold-b35-0", "Algebraic Topology 2", "CR Nirav", "Topology talk today.", ist(2026, 8, 10, 11, 0, 0)),
                m(1, "hold-b35-1", "Algebraic Topology 2", "CR Nirav", "In LH-6.", ist(2026, 8, 10, 11, 8, 0))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 36. Many unrelated intervening messages (>= 6 intervening chatter messages)
        thread(
            id = "hold-b36",
            pattern = ContextScenarioPattern.STALE_GAP_OR_INTERVENING,
            group = "Auction Theory Seminar",
            subject = "EC370",
            msgs = listOf(
                m(0, "hold-b36-0", "Auction Theory Seminar", "Student R1", "Auction theory lecture.", ist(2026, 8, 10, 12, 0, 0)),
                m(1, "hold-b36-1", "Auction Theory Seminar", "Peer Y1", "canteen counter open today?", ist(2026, 8, 10, 12, 0, 15)),
                m(2, "hold-b36-2", "Auction Theory Seminar", "Peer Y2", "only east gate bakery open", ist(2026, 8, 10, 12, 0, 30)),
                m(3, "hold-b36-3", "Auction Theory Seminar", "Peer Y3", "anyone carrying raincoats", ist(2026, 8, 10, 12, 0, 45)),
                m(4, "hold-b36-4", "Auction Theory Seminar", "Peer Y4", "drizzle stopped ten mins ago", ist(2026, 8, 10, 12, 1, 0)),
                m(5, "hold-b36-5", "Auction Theory Seminar", "Peer Y5", "great heading out now", ist(2026, 8, 10, 12, 1, 15)),
                m(6, "hold-b36-6", "Auction Theory Seminar", "Peer Y6", "collect courier at reception", ist(2026, 8, 10, 12, 1, 30)),
                m(7, "hold-b36-7", "Auction Theory Seminar", "Student R2", "In LT-6.", ist(2026, 8, 10, 12, 1, 50))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.DO_NOT_LINK,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList()
            )
        ),

        // 37. Speculative Hinglish uncertainty -> UNKNOWN (must never mark confirmed or invent venue/time)
        thread(
            id = "hold-b37",
            pattern = ContextScenarioPattern.UNKNOWN_INSUFFICIENT_CONTEXT,
            group = "Spline Methods D",
            subject = "MA228",
            msgs = listOf(
                m(0, "hold-b37-0", "Spline Methods D", "Student W3", "Shayad kal seminar hoga.", ist(2026, 8, 11, 9, 0, 0)),
                m(1, "hold-b37-1", "Spline Methods D", "Student W4", "Not sure if CR-307 or Academic.", ist(2026, 8, 11, 9, 0, 35))
            ),
            expectation = ContextThreadExpectation(
                expectedBehavior = ContextExpectedBehavior.UNKNOWN,
                expectsContextLink = false,
                expectedCardStatus = ContextExpectedStatus.NONE,
                supportingMessageIndices = emptyList(),
                mustKeepFieldsBlank = setOf(CardField.VENUE, CardField.TIME)
            )
        ),

        // 38. Bare "Confirmed" with 2 competing events -> UNKNOWN
        thread(
            id = "hold-b38",
            pattern = ContextScenarioPattern.CONFIRMATION_OR_UNCERTAINTY,
            group = "Partial Diff Equations",
            subject = "MA218",
            msgs = listOf(
                m(0, "hold-b38-0", "Partial Diff Equations", "Prof Sengupta", "Heat lab tomorrow at 10:00 AM.", ist(2026, 8, 11, 10, 0, 0)),
                m(1, "hold-b38-1", "Partial Diff Equations", "Prof Sengupta", "Wave class tomorrow at 3:00 PM.", ist(2026, 8, 11, 10, 0, 20)),
                m(2, "hold-b38-2", "Partial Diff Equations", "Student W5", "Confirmed", ist(2026, 8, 11, 10, 0, 45))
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
