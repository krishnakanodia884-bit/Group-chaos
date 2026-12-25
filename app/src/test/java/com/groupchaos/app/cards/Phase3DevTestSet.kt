package com.groupchaos.app.cards

import com.groupchaos.app.cards.Phase3FixtureClock.ist

/**
 * 70% development dataset (84 made-up English and Hinglish messages across 14 WhatsApp threads)
 * used to design and verify Phase 3 Tasks 2-6 without touching the 30% holdout set.
 */
object Phase3DevTestSet {

    val threads: List<ThreadFixture> = listOf(
        // 1. DBMS Lab time + venue shift (Mon Mar 9)
        ThreadFixture(
            threadId = "dev-dbms-lab-shift",
            split = DatasetSplit.DEV,
            groupName = "DBMS Lab Section 2",
            subject = "DBMS",
            messages = listOf(
                msg(
                    id = "dev-001",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Prof Nair",
                    text = "DBMS lab tomorrow at 10:00 AM in LT-2. Bring practical file.",
                    sentAtMillis = ist(2026, 3, 9, 10, 15),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "dbms-lab-slot",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS lab",
                        dateIso = "2026-03-10",
                        time24hOrDisplay = "10:00",
                        venue = "LT-2",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-002",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Rohan",
                    text = "Kal 10 baje wali lab mein viva bhi hoga kya?",
                    sentAtMillis = ist(2026, 3, 9, 10, 18),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-003",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Kabir",
                    text = "Mera viva toh bhagwan bharose hai bhai 😂",
                    sentAtMillis = ist(2026, 3, 9, 10, 20),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-004",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Prof Nair",
                    text = "Update: Kal subah 10 baje wali DBMS lab 11:15 AM pe shift ho gayi hai, LT-2 ki jagah CS-304 mein hogi.",
                    sentAtMillis = ist(2026, 3, 9, 16, 40),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "dbms-lab-slot",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS lab",
                        dateIso = "2026-03-10",
                        time24hOrDisplay = "11:15",
                        venue = "CS-304",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousTime = "10:00",
                        expectedPreviousVenue = "LT-2"
                    )
                ),
                msg(
                    id = "dev-005",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Priya",
                    text = "Noted sir thanks",
                    sentAtMillis = ist(2026, 3, 9, 16, 42),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-006",
                    threadId = "dev-dbms-lab-shift",
                    groupName = "DBMS Lab Section 2",
                    subject = "DBMS",
                    sender = "Ananya",
                    text = "CS-304 third floor pe hai na?",
                    sentAtMillis = ist(2026, 3, 9, 16, 45),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                )
            )
        ),

        // 2. OS Quiz announcement -> cancellation (Mon Mar 9 - Tue Mar 10)
        ThreadFixture(
            threadId = "dev-os-quiz-cancel",
            split = DatasetSplit.DEV,
            groupName = "OS & Systems 2026",
            subject = "OS",
            messages = listOf(
                msg(
                    id = "dev-007",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Dr Verma",
                    text = "OS Quiz 1 scheduled for Friday 2:30 PM in CR-104.",
                    sentAtMillis = ist(2026, 3, 9, 11, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "os-quiz-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "OS Quiz 1",
                        dateIso = "2026-03-13",
                        time24hOrDisplay = "14:30",
                        venue = "CR-104",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-008",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Siddharth",
                    text = "Sir calculator allowed hai kya quiz mein?",
                    sentAtMillis = ist(2026, 3, 9, 11, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-009",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Aman",
                    text = "OS quiz se zyada scary toh attendance sheet hai 💀",
                    sentAtMillis = ist(2026, 3, 9, 11, 8),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-010",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Dr Verma",
                    text = "Attention: Friday OS Quiz 1 is cancelled due to tech fest prep.",
                    sentAtMillis = ist(2026, 3, 10, 14, 15),
                    category = ThreadCategory.CANCELLATION,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "os-quiz-1",
                        action = ExpectedReconcileAction.CANCEL,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "OS Quiz 1",
                        dateIso = "2026-03-13",
                        time24hOrDisplay = "14:30",
                        venue = "CR-104",
                        status = ExpectedCardStatus.CANCELLED
                    )
                ),
                msg(
                    id = "dev-011",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Kabir",
                    text = "Tech fest zindabad! Next week bhi cancel karwa do lol",
                    sentAtMillis = ist(2026, 3, 10, 14, 17),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-012",
                    threadId = "dev-os-quiz-cancel",
                    groupName = "OS & Systems 2026",
                    subject = "OS",
                    sender = "Neha",
                    text = "Toh ab quiz kab hoga?",
                    sentAtMillis = ist(2026, 3, 10, 14, 20),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                )
            )
        ),

        // 3. Computer Networks deadline creation + extension (Mon Mar 9 - Wed Mar 11)
        ThreadFixture(
            threadId = "dev-cn-assignment",
            split = DatasetSplit.DEV,
            groupName = "CN Section A",
            subject = "CN",
            messages = listOf(
                msg(
                    id = "dev-013",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Prof Kulkarni",
                    text = "Assignment 2 PDF must be uploaded on Moodle by Wednesday 11:59 PM.",
                    sentAtMillis = ist(2026, 3, 9, 12, 0),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "cn-assg-2",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "Assignment 2",
                        dateIso = "2026-03-11",
                        time24hOrDisplay = "23:59",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-014",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Aarav",
                    text = "Bhai Question 4 ka screenshot bhejna kisi ke paas ho toh",
                    sentAtMillis = ist(2026, 3, 9, 19, 10),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-015",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Dev",
                    text = "Maine abhi Moodle khola bhi nahi hai haha",
                    sentAtMillis = ist(2026, 3, 9, 19, 14),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-016",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Prof Kulkarni",
                    text = "Assignment 2 deadline extended till Friday 6:00 PM.",
                    sentAtMillis = ist(2026, 3, 11, 18, 0),
                    category = ThreadCategory.DEADLINE_EXTEND,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "cn-assg-2",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "Assignment 2",
                        dateIso = "2026-03-13",
                        time24hOrDisplay = "18:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousDateIso = "2026-03-11",
                        expectedPreviousTime = "23:59"
                    )
                ),
                msg(
                    id = "dev-017",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Meera",
                    text = "Thank you ma'am!!",
                    sentAtMillis = ist(2026, 3, 11, 18, 2),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-018",
                    threadId = "dev-cn-assignment",
                    groupName = "CN Section A",
                    subject = "CN",
                    sender = "Ishaan",
                    text = "Submit zip karna hai ya single pdf?",
                    sentAtMillis = ist(2026, 3, 11, 18, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                )
            )
        ),

        // 4. Ambiguous Hinglish time ("2 baje") -> unconfirmed until clarified (Tue Mar 10)
        ThreadFixture(
            threadId = "dev-math-ambiguous",
            split = DatasetSplit.DEV,
            groupName = "Applied Math III",
            subject = "Math",
            messages = listOf(
                msg(
                    id = "dev-019",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "CR Vivek",
                    text = "Extra Math tutorial kal 2 baje hoga.",
                    sentAtMillis = ist(2026, 3, 10, 10, 0),
                    category = ThreadCategory.UNCLEAR_AMBIGUOUS,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "math-tut-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Math tutorial",
                        dateIso = "2026-03-11",
                        time24hOrDisplay = null,
                        venue = null,
                        status = ExpectedCardStatus.UNCONFIRMED,
                        requiresAmbiguousTimeFlag = true
                    )
                ),
                msg(
                    id = "dev-020",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "Riya",
                    text = "Sir 2 PM dopahar mein ya online link aayega?",
                    sentAtMillis = ist(2026, 3, 10, 10, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-021",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "CR Vivek",
                    text = "Haan 2:00 PM dopahar ko Seminar Hall 1 mein hogi Math tutorial.",
                    sentAtMillis = ist(2026, 3, 10, 10, 15),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "math-tut-1",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Math tutorial",
                        dateIso = "2026-03-11",
                        time24hOrDisplay = "14:00",
                        venue = "Seminar Hall 1",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-022",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "Karan",
                    text = "2 baje sone ka time hota hai yaar tutorial nahi 😭",
                    sentAtMillis = ist(2026, 3, 10, 10, 18),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-023",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "Tanya",
                    text = "Notes PDF drive pe daal di hai kya?",
                    sentAtMillis = ist(2026, 3, 10, 10, 22),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-024",
                    threadId = "dev-math-ambiguous",
                    groupName = "Applied Math III",
                    subject = "Math",
                    sender = "Mohit",
                    text = "ok sir",
                    sentAtMillis = ist(2026, 3, 10, 10, 24),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 5. Multi-card ambiguity within same group ("Thursday extra class" matches 2 cards)
        ThreadFixture(
            threadId = "dev-multi-lab-ambiguity",
            split = DatasetSplit.DEV,
            groupName = "CS-B Official Notices",
            subject = "CS-B",
            messages = listOf(
                msg(
                    id = "dev-025",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "HOD Office",
                    text = "DBMS extra class Thursday 10:00 AM in LH-1.",
                    sentAtMillis = ist(2026, 3, 10, 11, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "csb-dbms-extra",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS extra class",
                        dateIso = "2026-03-12",
                        time24hOrDisplay = "10:00",
                        venue = "LH-1",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-026",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "HOD Office",
                    text = "DSA extra class Thursday 3:00 PM in LH-2.",
                    sentAtMillis = ist(2026, 3, 10, 11, 2),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "csb-dsa-extra",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DSA extra class",
                        dateIso = "2026-03-12",
                        time24hOrDisplay = "15:00",
                        venue = "LH-2",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-027",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "Sanya",
                    text = "Dono extra classes compulsory hain?",
                    sentAtMillis = ist(2026, 3, 10, 11, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-028",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "CR Nitin",
                    text = "Thursday ki extra class room changed to Audi-1.",
                    sentAtMillis = ist(2026, 3, 11, 15, 0),
                    category = ThreadCategory.MULTI_CARD_AMBIGUITY,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "csb-ambig-extra",
                        action = ExpectedReconcileAction.ASK_USER_REVIEW,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "extra class",
                        dateIso = "2026-03-12",
                        time24hOrDisplay = null,
                        venue = "Audi-1",
                        status = ExpectedCardStatus.NEEDS_REVIEW,
                        asksUserCandidateCount = 2
                    )
                ),
                msg(
                    id = "dev-029",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "Raghav",
                    text = "Which extra class shifted to Audi-1? DBMS or DSA?",
                    sentAtMillis = ist(2026, 3, 11, 15, 3),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-030",
                    threadId = "dev-multi-lab-ambiguity",
                    groupName = "CS-B Official Notices",
                    subject = "CS-B",
                    sender = "Nitin",
                    text = "Wait sir se puch kar batata hu",
                    sentAtMillis = ist(2026, 3, 11, 15, 5),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 6. AI & ML Deadline + speculative unconfirmed rumor (Tue Mar 10)
        ThreadFixture(
            threadId = "dev-aiml-deadline",
            split = DatasetSplit.DEV,
            groupName = "AI & ML Elective",
            subject = "AIML",
            messages = listOf(
                msg(
                    id = "dev-031",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Dr Menon",
                    text = "AIML Mini Project proposal form last date is 14/03 at 5:00 PM.",
                    sentAtMillis = ist(2026, 3, 10, 12, 30),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "aiml-proposal-dl",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "AIML Mini Project proposal",
                        dateIso = "2026-03-14",
                        time24hOrDisplay = "17:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-032",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Vikram",
                    text = "Teammate ka roll number bhi bharna hai form mein?",
                    sentAtMillis = ist(2026, 3, 10, 12, 35),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-033",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Yash",
                    text = "Hamara project title abhi tak ChatGPT soch raha hai 😂",
                    sentAtMillis = ist(2026, 3, 10, 12, 37),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-034",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Arjun",
                    text = "Proposal deadline shayad next week tak shift hogi, confirm nahi hai abhi.",
                    sentAtMillis = ist(2026, 3, 12, 16, 10),
                    category = ThreadCategory.UNCLEAR_AMBIGUOUS,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "aiml-proposal-dl",
                        action = ExpectedReconcileAction.ASK_USER_REVIEW,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "Proposal deadline",
                        dateIso = null,
                        time24hOrDisplay = null,
                        venue = null,
                        status = ExpectedCardStatus.NEEDS_REVIEW
                    )
                ),
                msg(
                    id = "dev-035",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Shreya",
                    text = "Official mail aaye bina mat maano yaar",
                    sentAtMillis = ist(2026, 3, 12, 16, 12),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-036",
                    threadId = "dev-aiml-deadline",
                    groupName = "AI & ML Elective",
                    subject = "AIML",
                    sender = "Vikram",
                    text = "True bhai",
                    sentAtMillis = ist(2026, 3, 12, 16, 14),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 7. Software Engineering "parso" date + explicit date shift + separate roster deadline (Wed Mar 11)
        ThreadFixture(
            threadId = "dev-se-guest-lecture",
            split = DatasetSplit.DEV,
            groupName = "Software Engineering",
            subject = "SE",
            messages = listOf(
                msg(
                    id = "dev-037",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Prof Deshmukh",
                    text = "SE guest lecture parso 11:00 AM pe Auditorium mein hai.",
                    sentAtMillis = ist(2026, 3, 11, 9, 30),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "se-guest-lec",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "SE guest lecture",
                        dateIso = "2026-03-13",
                        time24hOrDisplay = "11:00",
                        venue = "Auditorium",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-038",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Tanvi",
                    text = "Parso matlab Friday ko na?",
                    sentAtMillis = ist(2026, 3, 11, 9, 32),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-039",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Prof Deshmukh",
                    text = "Update: SE guest lecture moved to 16 March 4:00 PM, Room 205.",
                    sentAtMillis = ist(2026, 3, 11, 14, 0),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "se-guest-lec",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "SE guest lecture",
                        dateIso = "2026-03-16",
                        time24hOrDisplay = "16:00",
                        venue = "Room 205",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousDateIso = "2026-03-13",
                        expectedPreviousTime = "11:00",
                        expectedPreviousVenue = "Auditorium"
                    )
                ),
                msg(
                    id = "dev-040",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Manav",
                    text = "Auditorium ka AC chalega ya Room 205 mein hi paseena bahayein?",
                    sentAtMillis = ist(2026, 3, 11, 14, 3),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-041",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Prof Deshmukh",
                    text = "Also submit SE team roster today by 9:00 PM.",
                    sentAtMillis = ist(2026, 3, 11, 14, 10),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "se-roster-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "SE team roster",
                        dateIso = "2026-03-11",
                        time24hOrDisplay = "21:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-042",
                    threadId = "dev-se-guest-lecture",
                    groupName = "Software Engineering",
                    subject = "SE",
                    sender = "Kriti",
                    text = "Done sir",
                    sentAtMillis = ist(2026, 3, 11, 14, 15),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 8. Java workshop contextual "sham 6 baje" -> postponed -> canteen joke (Thu Mar 12)
        ThreadFixture(
            threadId = "dev-java-evening-session",
            split = DatasetSplit.DEV,
            groupName = "Java Workshop",
            subject = "Java",
            messages = listOf(
                msg(
                    id = "dev-043",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Mentor Raj",
                    text = "Sham 6 baje Java doubt session Room 108 mein hoga aaj.",
                    sentAtMillis = ist(2026, 3, 12, 10, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "java-doubt-session",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Java doubt session",
                        dateIso = "2026-03-12",
                        time24hOrDisplay = "18:00",
                        venue = "Room 108",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-044",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Nikhil",
                    text = "Online link bhi milega kya?",
                    sentAtMillis = ist(2026, 3, 12, 10, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-045",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Mentor Raj",
                    text = "Aaj ka Java doubt session cancelled due to lab maintenance.",
                    sentAtMillis = ist(2026, 3, 12, 15, 20),
                    category = ThreadCategory.CANCELLATION,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "java-doubt-session",
                        action = ExpectedReconcileAction.CANCEL,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Java doubt session",
                        dateIso = "2026-03-12",
                        time24hOrDisplay = "18:00",
                        venue = "Room 108",
                        status = ExpectedCardStatus.CANCELLED
                    )
                ),
                msg(
                    id = "dev-046",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Tarun",
                    text = "Chai peene chalte hain fir sham 6 baje canteen mein!",
                    sentAtMillis = ist(2026, 3, 12, 15, 25),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-047",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Nikhil",
                    text = "Haan chalo done",
                    sentAtMillis = ist(2026, 3, 12, 15, 27),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-048",
                    threadId = "dev-java-evening-session",
                    groupName = "Java Workshop",
                    subject = "Java",
                    sender = "Aditi",
                    text = "Good morning everyone",
                    sentAtMillis = ist(2026, 3, 12, 15, 30),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 9. Placement drive schedule + deadline + venue-only update (Thu Mar 12)
        ThreadFixture(
            threadId = "dev-placement-drive",
            split = DatasetSplit.DEV,
            groupName = "Placement Cell 2026",
            subject = "Placements",
            messages = listOf(
                msg(
                    id = "dev-049",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "TPO Coordinator",
                    text = "TCS Pre-Placement Talk on 18-03-2026 at 09:30 AM in Main Audi.",
                    sentAtMillis = ist(2026, 3, 12, 11, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "tcs-ppt-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "TCS Pre-Placement Talk",
                        dateIso = "2026-03-18",
                        time24hOrDisplay = "09:30",
                        venue = "Main Audi",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-050",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "TPO Coordinator",
                    text = "TCS registration link closes tomorrow 11:00 AM, fill before deadline.",
                    sentAtMillis = ist(2026, 3, 12, 11, 5),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "tcs-reg-dl",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "TCS registration",
                        dateIso = "2026-03-13",
                        time24hOrDisplay = "11:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-051",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "Sahil",
                    text = "Backlog wale apply kar sakte hain kya?",
                    sentAtMillis = ist(2026, 3, 12, 11, 9),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-052",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "TPO Coordinator",
                    text = "TCS Pre-Placement Talk venue changed from Main Audi to Seminar Hall 2.",
                    sentAtMillis = ist(2026, 3, 13, 16, 0),
                    category = ThreadCategory.VENUE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "tcs-ppt-1",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "TCS Pre-Placement Talk",
                        dateIso = "2026-03-18",
                        time24hOrDisplay = "09:30",
                        venue = "Seminar Hall 2",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousVenue = "Main Audi"
                    )
                ),
                msg(
                    id = "dev-053",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "Kunal",
                    text = "Package sunke meri neend udd gayi bhai 😂",
                    sentAtMillis = ist(2026, 3, 13, 16, 4),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-054",
                    threadId = "dev-placement-drive",
                    groupName = "Placement Cell 2026",
                    subject = "Placements",
                    sender = "Pooja",
                    text = "Thank you",
                    sentAtMillis = ist(2026, 3, 13, 16, 7),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 10. Exam without venue -> venue added later + rumor resistance (Fri Mar 13 - Mon Mar 16)
        ThreadFixture(
            threadId = "dev-dbms-midsem",
            split = DatasetSplit.DEV,
            groupName = "DBMS Theory Batch",
            subject = "DBMS",
            messages = listOf(
                msg(
                    id = "dev-055",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "Exam Cell",
                    text = "DBMS Mid-Sem exam on 20/03/2026 at 2:00 PM. Seating plan later.",
                    sentAtMillis = ist(2026, 3, 13, 13, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "dbms-midsem",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS Mid-Sem exam",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "14:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-056",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "Gaurav",
                    text = "Syllabus units 1 to 3 hai na?",
                    sentAtMillis = ist(2026, 3, 13, 13, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-057",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "Exam Cell",
                    text = "Seating plan out: DBMS Mid-Sem is in Examination Hall C on 20/03/2026 at 2:00 PM.",
                    sentAtMillis = ist(2026, 3, 16, 12, 0),
                    category = ThreadCategory.VENUE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "dbms-midsem",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS Mid-Sem",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "14:00",
                        venue = "Examination Hall C",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-058",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "Harsh",
                    text = "Exam Hall C matlab AC toh pakka band hoga 😭",
                    sentAtMillis = ist(2026, 3, 16, 12, 3),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-059",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "Varun",
                    text = "Lagta hai exam 3 baje hoga shayad?",
                    sentAtMillis = ist(2026, 3, 16, 12, 6),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-060",
                    threadId = "dev-dbms-midsem",
                    groupName = "DBMS Theory Batch",
                    subject = "DBMS",
                    sender = "CR Deepika",
                    text = "Nahi bhai, official timing 2:00 PM hi hai.",
                    sentAtMillis = ist(2026, 3, 16, 12, 9),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 11. Physics early morning Hinglish "subah 8 baje" -> time shift (Fri Mar 13)
        ThreadFixture(
            threadId = "dev-physics-lab",
            split = DatasetSplit.DEV,
            groupName = "Engineering Physics",
            subject = "Physics",
            messages = listOf(
                msg(
                    id = "dev-061",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Lab Assistant",
                    text = "Kal subah 8 baje Physics Lab-3 mein optics experiment hoga.",
                    sentAtMillis = ist(2026, 3, 13, 15, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "physics-optics-lab",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Physics",
                        dateIso = "2026-03-14",
                        time24hOrDisplay = "08:00",
                        venue = "Lab-3",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-062",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Samar",
                    text = "Subah 8 baje kaun lab rakhta hai yaar, neend bhi nahi khulti",
                    sentAtMillis = ist(2026, 3, 13, 15, 4),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-063",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Diya",
                    text = "Lab coat zaroori hai kal?",
                    sentAtMillis = ist(2026, 3, 13, 15, 7),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-064",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Lab Assistant",
                    text = "Note: Kal ki Physics lab 8:00 AM ki jagah 9:30 AM pe shuru hogi in Lab-3.",
                    sentAtMillis = ist(2026, 3, 13, 18, 30),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "physics-optics-lab",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Physics",
                        dateIso = "2026-03-14",
                        time24hOrDisplay = "09:30",
                        venue = "Lab-3",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousTime = "08:00"
                    )
                ),
                msg(
                    id = "dev-065",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Diya",
                    text = "Thank you sir!",
                    sentAtMillis = ist(2026, 3, 13, 18, 32),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-066",
                    threadId = "dev-physics-lab",
                    groupName = "Engineering Physics",
                    subject = "Physics",
                    sender = "Rohan",
                    text = "Haan lab coat le aana",
                    sentAtMillis = ist(2026, 3, 13, 18, 35),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 12. Banter-only stress thread (zero false-positive cards allowed!)
        ThreadFixture(
            threadId = "dev-club-banter-only",
            split = DatasetSplit.DEV,
            groupName = "Coding Club",
            subject = "Club",
            messages = listOf(
                msg(
                    id = "dev-067",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Aryan",
                    text = "Hey guys kaise ho sab?",
                    sentAtMillis = ist(2026, 3, 14, 21, 0),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-068",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Zoya",
                    text = "Kal raat 12 baje sabka sleep schedule cancel hai bhai 😂",
                    sentAtMillis = ist(2026, 3, 14, 21, 2),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-069",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Aryan",
                    text = "Aaj 4 baje CR-102 khali hai kya practice ke liye?",
                    sentAtMillis = ist(2026, 3, 14, 21, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-070",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Pranav",
                    text = "Hackathon submission deadline toh next Janam tak extend kar do please 💀",
                    sentAtMillis = ist(2026, 3, 14, 21, 7),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-071",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Kabir",
                    text = "Koi kal ki lab shift karwa do yaar pls",
                    sentAtMillis = ist(2026, 3, 14, 21, 10),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-072",
                    threadId = "dev-club-banter-only",
                    groupName = "Coding Club",
                    subject = "Club",
                    sender = "Zoya",
                    text = "lol true haha",
                    sentAtMillis = ist(2026, 3, 14, 21, 12),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 13. Unconfirmed missing date & time ("Never invent missing value") -> later confirmed (Mon Mar 16)
        ThreadFixture(
            threadId = "dev-toc-remedial",
            split = DatasetSplit.DEV,
            groupName = "Theory of Computation",
            subject = "TOC",
            messages = listOf(
                msg(
                    id = "dev-073",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Prof Rao",
                    text = "TOC remedial class planned this week in LH-4, time decide hoke batata hu.",
                    sentAtMillis = ist(2026, 3, 16, 9, 0),
                    category = ThreadCategory.UNCLEAR_AMBIGUOUS,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "toc-remedial",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "TOC remedial class",
                        dateIso = null,
                        time24hOrDisplay = null,
                        venue = "LH-4",
                        status = ExpectedCardStatus.UNCONFIRMED
                    )
                ),
                msg(
                    id = "dev-074",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Riya",
                    text = "Wednesday 3 PM rakh lein sir?",
                    sentAtMillis = ist(2026, 3, 16, 9, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-075",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Prof Rao",
                    text = "Confirmed: TOC remedial class is on Wednesday 3:00 PM in LH-4.",
                    sentAtMillis = ist(2026, 3, 16, 11, 0),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "toc-remedial",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "TOC remedial class",
                        dateIso = "2026-03-18",
                        time24hOrDisplay = "15:00",
                        venue = "LH-4",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-076",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Siddharth",
                    text = "3 baje toh chai break hota hai sir 😅",
                    sentAtMillis = ist(2026, 3, 16, 11, 3),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-077",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Neha",
                    text = "Will Turing machine topics be covered?",
                    sentAtMillis = ist(2026, 3, 16, 11, 6),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-078",
                    threadId = "dev-toc-remedial",
                    groupName = "Theory of Computation",
                    subject = "TOC",
                    sender = "Meera",
                    text = "Ok noted",
                    sentAtMillis = ist(2026, 3, 16, 11, 8),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 14. Two distinct cards in same group (Record Deadline vs Viva Schedule) updated independently
        ThreadFixture(
            threadId = "dev-mpmc-record-vs-viva",
            split = DatasetSplit.DEV,
            groupName = "Microprocessors",
            subject = "MPMC",
            messages = listOf(
                msg(
                    id = "dev-079",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Dr Saxena",
                    text = "8085 Lab record submission deadline is Thursday 4:00 PM.",
                    sentAtMillis = ist(2026, 3, 16, 10, 0),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "mpmc-record",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "8085 Lab record submission",
                        dateIso = "2026-03-19",
                        time24hOrDisplay = "16:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-080",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Dr Saxena",
                    text = "8085 Viva is on Friday 10:30 AM in Embedded Lab.",
                    sentAtMillis = ist(2026, 3, 16, 10, 2),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "mpmc-viva",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "8085 Viva",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "10:30",
                        venue = "Embedded Lab",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "dev-081",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Dr Saxena",
                    text = "8085 Lab record submission extended to Saturday 12:00 PM.",
                    sentAtMillis = ist(2026, 3, 17, 14, 0),
                    category = ThreadCategory.DEADLINE_EXTEND,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "mpmc-record",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "8085 Lab record submission",
                        dateIso = "2026-03-21",
                        time24hOrDisplay = "12:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousDateIso = "2026-03-19",
                        expectedPreviousTime = "16:00"
                    )
                ),
                msg(
                    id = "dev-082",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Dr Saxena",
                    text = "Friday 8085 Viva venue shifted to Hardware Lab 2.",
                    sentAtMillis = ist(2026, 3, 18, 9, 15),
                    category = ThreadCategory.VENUE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "mpmc-viva",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "8085 Viva",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "10:30",
                        venue = "Hardware Lab 2",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousVenue = "Embedded Lab"
                    )
                ),
                msg(
                    id = "dev-083",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Aman",
                    text = "Index page print karwana hai kya?",
                    sentAtMillis = ist(2026, 3, 18, 9, 18),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "dev-084",
                    threadId = "dev-mpmc-record-vs-viva",
                    groupName = "Microprocessors",
                    subject = "MPMC",
                    sender = "Karan",
                    text = "Viva mein agar pin diagram pucha toh main bhi blink karunga 😭",
                    sentAtMillis = ist(2026, 3, 18, 9, 21),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                )
            )
        )
    )

    private fun msg(
        id: String,
        threadId: String,
        groupName: String,
        subject: String,
        sender: String,
        text: String,
        sentAtMillis: Long,
        category: ThreadCategory,
        expectedOutcome: ExpectedCardOutcome?
    ) = ThreadMessageFixture(
        id = id,
        threadId = threadId,
        groupName = groupName,
        subject = subject,
        sender = sender,
        text = text,
        sentAtMillis = sentAtMillis,
        category = category,
        expectedOutcome = expectedOutcome
    )
}
