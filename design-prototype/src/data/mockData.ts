export type AppTab = "today" | "deadlines" | "links" | "groups" | "setup";
export type DemoScenario = "normal" | "loading" | "empty" | "error" | "permission-denied";

export interface GroupItem {
  id: string;
  packageName: "com.whatsapp";
  groupName: string;
  subject: string;
  isWatched: boolean;
  lastCapturedAt: string | null;
  lastDetectedAt: string;
  messageCount: number;
}

export interface CapturedMessage {
  id: string;
  groupId: string;
  groupName: string;
  subject: string;
  sender: string;
  text: string;
  messageTime: string;
  capturedAt: string;
  dedupeHash: string;
}

export type ShiftKind = "shifted" | "cancelled" | "review" | "venue";

export interface ShiftDiffField {
  label: string;
  oldValue: string;
  newValue: string;
}

export interface ShiftUpdate {
  id: string;
  subject: string;
  title: string;
  kind: ShiftKind;
  statusLabel: string;
  primaryTime?: string;
  summary: string;
  diffs: ShiftDiffField[];
  groupId: string;
  groupName: string;
  sender: string;
  capturedAt: string;
  sourceMessage: string;
  dedupeHash: string;
  reviewOptions?: string[];
  resolved?: boolean;
  confirmedOption?: string;
  dismissed?: boolean;
  windowLabel: string;
}

export type UrgencyBucket = "overdue" | "today" | "week" | "later";

export interface DeadlineItem {
  id: string;
  subject: string;
  title: string;
  dueLabel: string;
  countdown: string;
  bucket: UrgencyBucket;
  groupId: string;
  groupName: string;
  sender: string;
  sourceMessage: string;
  capturedAt: string;
  completed: boolean;
}

export type LinkKind = "pdf" | "doc" | "form" | "url";

export interface LinkNoticeItem {
  id: string;
  title: string;
  url: string;
  domain: string;
  subject: string;
  kind: LinkKind;
  groupName: string;
  sender: string;
  capturedAt: string;
  contextLine: string;
  fileSize?: string;
}

export const INITIAL_GROUPS: GroupItem[] = [
  {
    id: "grp-dbms",
    packageName: "com.whatsapp",
    groupName: "DBMS Lab Section 2",
    subject: "DBMS",
    isWatched: true,
    lastCapturedAt: "2026-12-24T19:12:00+05:30",
    lastDetectedAt: "2026-12-24T19:12:00+05:30",
    messageCount: 3,
  },
  {
    id: "grp-os",
    packageName: "com.whatsapp",
    groupName: "OS & Systems 2026",
    subject: "OS",
    isWatched: true,
    lastCapturedAt: "2026-12-24T18:54:00+05:30",
    lastDetectedAt: "2026-12-24T18:54:00+05:30",
    messageCount: 2,
  },
  {
    id: "grp-cs",
    packageName: "com.whatsapp",
    groupName: "CS-B Official Notices",
    subject: "CS",
    isWatched: true,
    lastCapturedAt: "2026-12-24T18:20:00+05:30",
    lastDetectedAt: "2026-12-24T18:20:00+05:30",
    messageCount: 2,
  },
  {
    id: "grp-math",
    packageName: "com.whatsapp",
    groupName: "Applied Math III",
    subject: "Math",
    isWatched: true,
    lastCapturedAt: "2026-12-24T17:05:00+05:30",
    lastDetectedAt: "2026-12-24T17:05:00+05:30",
    messageCount: 2,
  },
  {
    id: "grp-mess",
    packageName: "com.whatsapp",
    groupName: "Hostel Mess & LostFound",
    subject: "",
    isWatched: false,
    lastCapturedAt: null,
    lastDetectedAt: "2026-12-24T18:40:00+05:30",
    messageCount: 0,
  },
];

export const INITIAL_MESSAGES: CapturedMessage[] = [
  {
    id: "msg-1",
    groupId: "grp-dbms",
    groupName: "DBMS Lab Section 2",
    subject: "DBMS",
    sender: "Aarav (CR)",
    text: "Kal subah 10 baje wali DBMS lab 11:15 pe shift ho gayi hai. LT-2 ki jagah CS-304 mein hogi.",
    messageTime: "2026-12-24T19:12:00+05:30",
    capturedAt: "2026-12-24T19:12:00+05:30",
    dedupeHash: "9f2c4e18b730a14b",
  },
  {
    id: "msg-2",
    groupId: "grp-dbms",
    groupName: "DBMS Lab Section 2",
    subject: "DBMS",
    sender: "Priya N.",
    text: "Assignment 3 PDF aaj raat 11:59 tak LMS pe upload kar dena, late submission nahi chalega.",
    messageTime: "2026-12-24T17:48:00+05:30",
    capturedAt: "2026-12-24T17:48:00+05:30",
    dedupeHash: "3b71dc804a2ef091",
  },
  {
    id: "msg-3",
    groupId: "grp-dbms",
    groupName: "DBMS Lab Section 2",
    subject: "DBMS",
    sender: "Aarav (CR)",
    text: "Lab manual revised copy: https://portal.example.edu/dbms/lab-manual-v4.pdf",
    messageTime: "2026-12-24T15:10:00+05:30",
    capturedAt: "2026-12-24T15:10:00+05:30",
    dedupeHash: "e02a74118c39b5d2",
  },
  {
    id: "msg-4",
    groupId: "grp-os",
    groupName: "OS & Systems 2026",
    subject: "OS",
    sender: "Rohan S.",
    text: "Bhai OS quiz room 108 ya 112 mein hai, sir ne abhi confirm nahi kiya. 9:30 se pehle check kar lena.",
    messageTime: "2026-12-24T18:54:00+05:30",
    capturedAt: "2026-12-24T18:54:00+05:30",
    dedupeHash: "4c19a223f58e76b0",
  },
  {
    id: "msg-5",
    groupId: "grp-os",
    groupName: "OS & Systems 2026",
    subject: "OS",
    sender: "Meera K.",
    text: "Scheduling slides uploaded: https://drive.example.edu/os/unit4-cpu-scheduling.pptx",
    messageTime: "2026-12-24T14:22:00+05:30",
    capturedAt: "2026-12-24T14:22:00+05:30",
    dedupeHash: "a10c92ff61b48e11",
  },
  {
    id: "msg-6",
    groupId: "grp-cs",
    groupName: "CS-B Official Notices",
    subject: "CS",
    sender: "Dept Office (fwd)",
    text: "Friday 14:00 Computer Networks extra class moved to Block B Seminar Hall (room B-201). Attendance mandatory.",
    messageTime: "2026-12-24T18:20:00+05:30",
    capturedAt: "2026-12-24T18:20:00+05:30",
    dedupeHash: "7f41bb29c01d38e6",
  },
  {
    id: "msg-7",
    groupId: "grp-cs",
    groupName: "CS-B Official Notices",
    subject: "CS",
    sender: "Dept Office (fwd)",
    text: "Elective preference form closes 28 Dec at 5 PM: https://forms.example.edu/sem6-electives",
    messageTime: "2026-12-24T12:40:00+05:30",
    capturedAt: "2026-12-24T12:40:00+05:30",
    dedupeHash: "6d0217f8e34a9c22",
  },
  {
    id: "msg-8",
    groupId: "grp-math",
    groupName: "Applied Math III",
    subject: "Math",
    sender: "Ananya T.",
    text: "Aaj 2:00 PM Applied Math lecture cancel hai. Prof is in faculty meeting, makeup slot next week.",
    messageTime: "2026-12-24T17:05:00+05:30",
    capturedAt: "2026-12-24T17:05:00+05:30",
    dedupeHash: "2e55c8b01d7f44a3",
  },
  {
    id: "msg-9",
    groupId: "grp-math",
    groupName: "Applied Math III",
    subject: "Math",
    sender: "Ananya T.",
    text: "Notes ka drive link ye raha: https://drive.example.edu/math3-unit2-laplace",
    messageTime: "2026-12-24T11:30:00+05:30",
    capturedAt: "2026-12-24T11:30:00+05:30",
    dedupeHash: "c8309df42b1a6e75",
  },
];

export const INITIAL_SHIFTS: ShiftUpdate[] = [
  {
    id: "shift-dbms",
    subject: "DBMS",
    title: "DBMS Lab shifted",
    kind: "shifted",
    statusLabel: "Shifted",
    primaryTime: "11:15 AM",
    summary: "Time and room both updated for tomorrow morning.",
    diffs: [
      { label: "Time", oldValue: "10:00 AM", newValue: "11:15 AM" },
      { label: "Venue", oldValue: "LT-2", newValue: "CS-304" },
    ],
    groupId: "grp-dbms",
    groupName: "DBMS Lab Section 2",
    sender: "Aarav (CR)",
    capturedAt: "2026-12-24T19:12:00+05:30",
    sourceMessage:
      "Kal subah 10 baje wali DBMS lab 11:15 pe shift ho gayi hai. LT-2 ki jagah CS-304 mein hogi.",
    dedupeHash: "9f2c4e18b730a14b",
    windowLabel: "Next class",
  },
  {
    id: "shift-os-review",
    subject: "OS",
    title: "OS quiz room needs confirmation",
    kind: "review",
    statusLabel: "Needs review",
    primaryTime: "9:30 AM",
    summary: "Parser saw two possible rooms in this Hinglish message.",
    diffs: [{ label: "Venue", oldValue: "Unassigned", newValue: "108 or 112" }],
    groupId: "grp-os",
    groupName: "OS & Systems 2026",
    sender: "Rohan S.",
    capturedAt: "2026-12-24T18:54:00+05:30",
    sourceMessage:
      "Bhai OS quiz room 108 ya 112 mein hai, sir ne abhi confirm nahi kiya. 9:30 se pehle check kar lena.",
    dedupeHash: "4c19a223f58e76b0",
    reviewOptions: ["Room 108", "Room 112"],
    windowLabel: "Tomorrow",
  },
  {
    id: "shift-math",
    subject: "Math",
    title: "Applied Math III lecture cancelled",
    kind: "cancelled",
    statusLabel: "Cancelled",
    primaryTime: "2:00 PM",
    summary: "Makeup slot will be posted next week.",
    diffs: [{ label: "Slot", oldValue: "2:00 PM LT-1", newValue: "No class" }],
    groupId: "grp-math",
    groupName: "Applied Math III",
    sender: "Ananya T.",
    capturedAt: "2026-12-24T17:05:00+05:30",
    sourceMessage:
      "Aaj 2:00 PM Applied Math lecture cancel hai. Prof is in faculty meeting, makeup slot next week.",
    dedupeHash: "2e55c8b01d7f44a3",
    windowLabel: "Today",
  },
  {
    id: "shift-cn-venue",
    subject: "CS",
    title: "Computer Networks extra class moved",
    kind: "venue",
    statusLabel: "Venue changed",
    primaryTime: "2:00 PM",
    summary: "Attendance marked mandatory by department office.",
    diffs: [{ label: "Venue", oldValue: "Main Hall", newValue: "B-201" }],
    groupId: "grp-cs",
    groupName: "CS-B Official Notices",
    sender: "Dept Office (fwd)",
    capturedAt: "2026-12-24T18:20:00+05:30",
    sourceMessage:
      "Friday 14:00 Computer Networks extra class moved to Block B Seminar Hall (room B-201). Attendance mandatory.",
    dedupeHash: "7f41bb29c01d38e6",
    windowLabel: "Friday",
  },
];

export const INITIAL_DEADLINES: DeadlineItem[] = [
  {
    id: "dl-1",
    subject: "CS",
    title: "Lab attendance sheet sign-off",
    dueLabel: "Today, 5:00 PM",
    countdown: "2h overdue",
    bucket: "overdue",
    groupId: "grp-cs",
    groupName: "CS-B Official Notices",
    sender: "Dept Office (fwd)",
    sourceMessage:
      "Kindly verify lab attendance sheet before 5 PM today outside Block A cabin.",
    capturedAt: "2026-12-24T13:15:00+05:30",
    completed: false,
  },
  {
    id: "dl-2",
    subject: "DBMS",
    title: "Assignment 3 PDF upload on LMS",
    dueLabel: "Tonight, 11:59 PM",
    countdown: "Due in 4h 39m",
    bucket: "today",
    groupId: "grp-dbms",
    groupName: "DBMS Lab Section 2",
    sender: "Priya N.",
    sourceMessage:
      "Assignment 3 PDF aaj raat 11:59 tak LMS pe upload kar dena, late submission nahi chalega.",
    capturedAt: "2026-12-24T17:48:00+05:30",
    completed: false,
  },
  {
    id: "dl-3",
    subject: "OS",
    title: "Process scheduling quiz prep check",
    dueLabel: "Tomorrow, 9:30 AM",
    countdown: "Due in 14h",
    bucket: "week",
    groupId: "grp-os",
    groupName: "OS & Systems 2026",
    sender: "Rohan S.",
    sourceMessage:
      "Bhai OS quiz room 108 ya 112 mein hai, sir ne abhi confirm nahi kiya. 9:30 se pehle check kar lena.",
    capturedAt: "2026-12-24T18:54:00+05:30",
    completed: false,
  },
  {
    id: "dl-4",
    subject: "CS",
    title: "Semester 6 elective preference form",
    dueLabel: "28 Dec, 5:00 PM",
    countdown: "4 days left",
    bucket: "week",
    groupId: "grp-cs",
    groupName: "CS-B Official Notices",
    sender: "Dept Office (fwd)",
    sourceMessage:
      "Elective preference form closes 28 Dec at 5 PM: https://forms.example.edu/sem6-electives",
    capturedAt: "2026-12-24T12:40:00+05:30",
    completed: false,
  },
  {
    id: "dl-5",
    subject: "Math",
    title: "Unit 2 Laplace problem set",
    dueLabel: "2 Jan, 11:00 AM",
    countdown: "9 days left",
    bucket: "later",
    groupId: "grp-math",
    groupName: "Applied Math III",
    sender: "Ananya T.",
    sourceMessage:
      "Unit 2 practice sheet next Friday morning tak submit karni hai tutorials mein.",
    capturedAt: "2026-12-24T11:30:00+05:30",
    completed: false,
  },
];

export const INITIAL_LINKS: LinkNoticeItem[] = [
  {
    id: "lnk-1",
    title: "DBMS Lab Manual v4 (revised queries)",
    url: "https://portal.example.edu/dbms/lab-manual-v4.pdf",
    domain: "portal.example.edu",
    subject: "DBMS",
    kind: "pdf",
    groupName: "DBMS Lab Section 2",
    sender: "Aarav (CR)",
    capturedAt: "2026-12-24T15:10:00+05:30",
    contextLine: "Updated trigger examples for tomorrow's shifted lab.",
    fileSize: "1.8 MB PDF",
  },
  {
    id: "lnk-2",
    title: "OS Unit 4 CPU Scheduling slides",
    url: "https://drive.example.edu/os/unit4-cpu-scheduling.pptx",
    domain: "drive.example.edu",
    subject: "OS",
    kind: "doc",
    groupName: "OS & Systems 2026",
    sender: "Meera K.",
    capturedAt: "2026-12-24T14:22:00+05:30",
    contextLine: "Covers round-robin and MLFQ questions for tomorrow's quiz.",
    fileSize: "4.2 MB PPTX",
  },
  {
    id: "lnk-3",
    title: "Semester 6 elective preference form",
    url: "https://forms.example.edu/sem6-electives",
    domain: "forms.example.edu",
    subject: "CS",
    kind: "form",
    groupName: "CS-B Official Notices",
    sender: "Dept Office (fwd)",
    capturedAt: "2026-12-24T12:40:00+05:30",
    contextLine: "Closes 28 Dec at 5:00 PM. One response per roll number.",
  },
  {
    id: "lnk-4",
    title: "Applied Math III Unit 2 Laplace notes",
    url: "https://drive.example.edu/math3-unit2-laplace",
    domain: "drive.example.edu",
    subject: "Math",
    kind: "url",
    groupName: "Applied Math III",
    sender: "Ananya T.",
    capturedAt: "2026-12-24T11:30:00+05:30",
    contextLine: "Notes ka drive link ye raha. Includes solved PYQs.",
  },
];

export const NOISE_EXAMPLE = {
  group: "Hostel Mess & LostFound",
  sample: "Aaj mess mein paneer bana hai ya aloo? Anyone coming down?",
  reason: "Ignored because this group watch switch is off.",
};
