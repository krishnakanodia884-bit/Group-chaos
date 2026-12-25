package com.groupchaos.app.cards

import com.groupchaos.app.cards.Phase3FixtureClock.ist

/**
 * Held-back 30% evaluation dataset (36 made-up English and Hinglish messages across 6 threads).
 * Kept strictly isolated for Task 7 precision/recall measurement only.
 */
object Phase3HoldoutTestSet {

    val threads: List<ThreadFixture> = listOf(
        // 1. Database Viva reschedule + room change (Mon Mar 16)
        ThreadFixture(
            threadId = "hold-db-viva",
            split = DatasetSplit.HOLDOUT,
            groupName = "Database Systems B",
            subject = "DBMS",
            messages = listOf(
                msg(
                    id = "hold-001",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Dr Iyer",
                    text = "DBMS Project Viva tomorrow at 11:00 AM in Lab 4.",
                    sentAtMillis = ist(2026, 3, 16, 10, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-db-viva-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS Project Viva",
                        dateIso = "2026-03-17",
                        time24hOrDisplay = "11:00",
                        venue = "Lab 4",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-002",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Raghav",
                    text = "Roll number wise hoga ya team wise?",
                    sentAtMillis = ist(2026, 3, 16, 10, 3),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-003",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Neeraj",
                    text = "Mera SQL query khud run hone se mana kar rahi hai 😂",
                    sentAtMillis = ist(2026, 3, 16, 10, 6),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-004",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Dr Iyer",
                    text = "Correction: Tomorrow DBMS Project Viva shifted to 2:15 PM in Room 310.",
                    sentAtMillis = ist(2026, 3, 16, 15, 30),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-db-viva-1",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DBMS Project Viva",
                        dateIso = "2026-03-17",
                        time24hOrDisplay = "14:15",
                        venue = "Room 310",
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousTime = "11:00",
                        expectedPreviousVenue = "Lab 4"
                    )
                ),
                msg(
                    id = "hold-005",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Pallavi",
                    text = "Report hard copy laani hai kya?",
                    sentAtMillis = ist(2026, 3, 16, 15, 34),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-006",
                    threadId = "hold-db-viva",
                    groupName = "Database Systems B",
                    subject = "DBMS",
                    sender = "Kunal",
                    text = "Okay thank you sir",
                    sentAtMillis = ist(2026, 3, 16, 15, 36),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 2. Cloud Computing deadline + extension (Mon Mar 16 - Tue Mar 17)
        ThreadFixture(
            threadId = "hold-cloud-deadline",
            split = DatasetSplit.HOLDOUT,
            groupName = "Cloud Computing",
            subject = "Cloud",
            messages = listOf(
                msg(
                    id = "hold-007",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Prof Joshi",
                    text = "AWS Lab 3 submission due tomorrow at 8:00 PM on Classroom.",
                    sentAtMillis = ist(2026, 3, 16, 12, 0),
                    category = ThreadCategory.DEADLINE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-cloud-dl-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "AWS Lab 3 submission",
                        dateIso = "2026-03-17",
                        time24hOrDisplay = "20:00",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-008",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Devansh",
                    text = "AWS credit zero ho gaye ab kidney bechni padegi 😭",
                    sentAtMillis = ist(2026, 3, 16, 12, 5),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-009",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Prof Joshi",
                    text = "AWS Lab 3 deadline extended to Thursday 11:59 PM.",
                    sentAtMillis = ist(2026, 3, 17, 17, 0),
                    category = ThreadCategory.DEADLINE_EXTEND,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-cloud-dl-1",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.DEADLINE,
                        titleKeyword = "AWS Lab 3",
                        dateIso = "2026-03-19",
                        time24hOrDisplay = "23:59",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED,
                        expectedPreviousDateIso = "2026-03-17",
                        expectedPreviousTime = "20:00"
                    )
                ),
                msg(
                    id = "hold-010",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Megha",
                    text = "Screenshots ke sath code bhi upload karna hai?",
                    sentAtMillis = ist(2026, 3, 17, 17, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-011",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Sameer",
                    text = "Noted ma'am",
                    sentAtMillis = ist(2026, 3, 17, 17, 7),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-012",
                    threadId = "hold-cloud-deadline",
                    groupName = "Cloud Computing",
                    subject = "Cloud",
                    sender = "Anshul",
                    text = "ok bhai",
                    sentAtMillis = ist(2026, 3, 17, 17, 9),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 3. Discrete Structures "parso" + cancellation (Tue Mar 17)
        ThreadFixture(
            threadId = "hold-discrete-math",
            split = DatasetSplit.HOLDOUT,
            groupName = "Discrete Structures",
            subject = "DM",
            messages = listOf(
                msg(
                    id = "hold-013",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Dr Bansal",
                    text = "DM special lecture parso 11:30 AM pe LT-3 mein hoga.",
                    sentAtMillis = ist(2026, 3, 17, 9, 15),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-dm-lec-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DM special lecture",
                        dateIso = "2026-03-19",
                        time24hOrDisplay = "11:30",
                        venue = "LT-3",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-014",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Rohan",
                    text = "Attendance count hogi kya Thursday lecture mein?",
                    sentAtMillis = ist(2026, 3, 17, 9, 19),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-015",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Dr Bansal",
                    text = "Notice: DM special lecture on 19 March is cancelled.",
                    sentAtMillis = ist(2026, 3, 18, 19, 0),
                    category = ThreadCategory.CANCELLATION,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-dm-lec-1",
                        action = ExpectedReconcileAction.CANCEL,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "DM special lecture",
                        dateIso = "2026-03-19",
                        time24hOrDisplay = "11:30",
                        venue = "LT-3",
                        status = ExpectedCardStatus.CANCELLED
                    )
                ),
                msg(
                    id = "hold-016",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Kabir",
                    text = "Graph theory ne aaj jaan bacha li haha",
                    sentAtMillis = ist(2026, 3, 18, 19, 2),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-017",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Tanya",
                    text = "Syllabus PDF group pe hai?",
                    sentAtMillis = ist(2026, 3, 18, 19, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-018",
                    threadId = "hold-discrete-math",
                    groupName = "Discrete Structures",
                    subject = "DM",
                    sender = "Rohan",
                    text = "accha theek hai",
                    sentAtMillis = ist(2026, 3, 18, 19, 7),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                )
            )
        ),

        // 4. Multi-card ambiguity + unclear Hinglish time (Wed Mar 18)
        ThreadFixture(
            threadId = "hold-multi-quiz-ambig",
            split = DatasetSplit.HOLDOUT,
            groupName = "ECE Batch 2027",
            subject = "ECE",
            messages = listOf(
                msg(
                    id = "hold-019",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "ECE Dept",
                    text = "Signals Quiz on Friday 10:00 AM in CR-201.",
                    sentAtMillis = ist(2026, 3, 18, 10, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-signals-quiz",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Signals Quiz",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "10:00",
                        venue = "CR-201",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-020",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "ECE Dept",
                    text = "Digital Quiz on Friday 2:00 PM in CR-202.",
                    sentAtMillis = ist(2026, 3, 18, 10, 2),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-digital-quiz",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Digital Quiz",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "14:00",
                        venue = "CR-202",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-021",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "Aarti",
                    text = "Dono quiz MCQ hain kya?",
                    sentAtMillis = ist(2026, 3, 18, 10, 6),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-022",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "CR Rohit",
                    text = "Friday ka quiz 4 baje shift ho gaya hai.",
                    sentAtMillis = ist(2026, 3, 19, 13, 0),
                    category = ThreadCategory.MULTI_CARD_AMBIGUITY,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-quiz-ambig",
                        action = ExpectedReconcileAction.ASK_USER_REVIEW,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "quiz",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = null,
                        venue = null,
                        status = ExpectedCardStatus.NEEDS_REVIEW,
                        requiresAmbiguousTimeFlag = true,
                        asksUserCandidateCount = 2
                    )
                ),
                msg(
                    id = "hold-023",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "Prateek",
                    text = "Signals wala ya Digital wala? Aur 4 PM hi na?",
                    sentAtMillis = ist(2026, 3, 19, 13, 3),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-024",
                    threadId = "hold-multi-quiz-ambig",
                    groupName = "ECE Batch 2027",
                    subject = "ECE",
                    sender = "Harsh",
                    text = "CR ne adha message bhej ke phone rakh diya haha",
                    sentAtMillis = ist(2026, 3, 19, 13, 5),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                )
            )
        ),

        // 5. Ethics seminar missing venue -> venue added later + joke filter (Wed Mar 18)
        ThreadFixture(
            threadId = "hold-ethics-seminar",
            split = DatasetSplit.HOLDOUT,
            groupName = "Professional Ethics",
            subject = "HSS",
            messages = listOf(
                msg(
                    id = "hold-025",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Prof Sen",
                    text = "Ethics seminar on 21/03 at 10:30 AM. Room will be shared soon.",
                    sentAtMillis = ist(2026, 3, 18, 14, 0),
                    category = ThreadCategory.SCHEDULE_CREATE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-ethics-sem-1",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Ethics seminar",
                        dateIso = "2026-03-21",
                        time24hOrDisplay = "10:30",
                        venue = null,
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-026",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Isha",
                    text = "Ma'am dress code formal hai kya?",
                    sentAtMillis = ist(2026, 3, 18, 14, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-027",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Nikhil",
                    text = "Kal 2 baje terrace pe seminar kar lete hain lol 😂",
                    sentAtMillis = ist(2026, 3, 18, 14, 6),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-028",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Prof Sen",
                    text = "Ethics seminar (21/03, 10:30 AM) will be held in Seminar Hall 3.",
                    sentAtMillis = ist(2026, 3, 19, 11, 0),
                    category = ThreadCategory.VENUE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-ethics-sem-1",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Ethics seminar",
                        dateIso = "2026-03-21",
                        time24hOrDisplay = "10:30",
                        venue = "Seminar Hall 3",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-029",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Isha",
                    text = "Thanks ma'am",
                    sentAtMillis = ist(2026, 3, 19, 11, 2),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-030",
                    threadId = "hold-ethics-seminar",
                    groupName = "Professional Ethics",
                    subject = "HSS",
                    sender = "Aman",
                    text = "Seminar Hall 3 admin block mein hai na?",
                    sentAtMillis = ist(2026, 3, 19, 11, 5),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                )
            )
        ),

        // 6. Robotics Club ambiguous time ("3 baje") vs clear schedule + venue change (Thu Mar 19)
        ThreadFixture(
            threadId = "hold-robotics-workshop",
            split = DatasetSplit.HOLDOUT,
            groupName = "Robotics Club",
            subject = "Robotics",
            messages = listOf(
                msg(
                    id = "hold-031",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Club Lead",
                    text = "Arduino workshop kal 3 baje hoga.",
                    sentAtMillis = ist(2026, 3, 19, 11, 0),
                    category = ThreadCategory.UNCLEAR_AMBIGUOUS,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-arduino-ws",
                        action = ExpectedReconcileAction.CREATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Arduino workshop",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = null,
                        venue = null,
                        status = ExpectedCardStatus.UNCONFIRMED,
                        requiresAmbiguousTimeFlag = true
                    )
                ),
                msg(
                    id = "hold-032",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Riya",
                    text = "Bhai laptop laana hai kya?",
                    sentAtMillis = ist(2026, 3, 19, 11, 4),
                    category = ThreadCategory.NO_CARD_QUESTION,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-033",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Samar",
                    text = "Hamara bot toh deadline se pehle hi dhuaan chhod gaya haha",
                    sentAtMillis = ist(2026, 3, 19, 11, 6),
                    category = ThreadCategory.NO_CARD_JOKE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-034",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Club Lead",
                    text = "Confirmed: Arduino workshop on 20/03 at 3:30 PM in Block C Lab 1.",
                    sentAtMillis = ist(2026, 3, 19, 16, 0),
                    category = ThreadCategory.SCHEDULE_CHANGE,
                    expectedOutcome = ExpectedCardOutcome(
                        stableCardKey = "hold-arduino-ws",
                        action = ExpectedReconcileAction.UPDATE,
                        type = ExpectedCardType.SCHEDULE,
                        titleKeyword = "Arduino workshop",
                        dateIso = "2026-03-20",
                        time24hOrDisplay = "15:30",
                        venue = "Block C Lab 1",
                        status = ExpectedCardStatus.CONFIRMED
                    )
                ),
                msg(
                    id = "hold-035",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Riya",
                    text = "Great thanks!",
                    sentAtMillis = ist(2026, 3, 19, 16, 3),
                    category = ThreadCategory.NO_CARD_NOISE,
                    expectedOutcome = null
                ),
                msg(
                    id = "hold-036",
                    threadId = "hold-robotics-workshop",
                    groupName = "Robotics Club",
                    subject = "Robotics",
                    sender = "Kabir",
                    text = "Block C Lab 1 ground floor pe hai?",
                    sentAtMillis = ist(2026, 3, 19, 16, 6),
                    category = ThreadCategory.NO_CARD_QUESTION,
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
