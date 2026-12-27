# Plan: Understand related messages and corrections on the phone

## Goal

Group Chaos should identify when several messages in the same WhatsApp group describe one class, deadline or other update—even if different people send them. It should show a useful update and ask for confirmation whenever the relationship or the final detail is uncertain.

The first implementation will use **local context rules**, not an AI model. Message text stays on the phone. The existing Supabase keyword-sharing feature is separate: it must never receive these conversations automatically.

## Example to solve

Imagine these messages arrive close together in one group:

1. Person A: “There is a class.”
2. Person B: “In academic.”
3. Person A: “No, in admin.”

Here, “academic” and “admin” refer to buildings. The intended result is a **Class** update with **Admin** as the suggested location. The app should show the source messages and mark the result **Needs review**, because proximity and sender names do not prove that messages are related. The user can confirm, edit or dismiss it. The proposed Academic location should not silently become the confirmed location.

If a verified reply or quote is actually available in the notification, it can provide an additional clue. The app must not assume WhatsApp reply metadata was captured: the notification may omit it or omit a message entirely.

## Current state and limitation

- The existing offline extractor can identify dates, times, venues and schedule changes in individual messages. The card reconciler matches updates within the same group and protects user-edited fields.
- `LocalFollowUp` currently considers only the immediately preceding message in that group, from the same sender, within three minutes. It recognizes a limited set of short venue expressions and creates a review suggestion.
- The three-message example above does **not** match that rule: the immediately preceding message is from another person, and “No, in admin” is not currently a recognized follow-up.
- This document is a proposed design. It does not mean the multi-person workflow or automatic learning described below has already been implemented.

## How to collect examples safely

### 1. Start with made-up examples

Build a versioned test set of at least **100 fictional conversation threads**. Each thread should contain its messages in order, fictional group and sender identifiers, relative timestamps, and the expected result. Include English, Hinglish, spelling variants, punctuation, abbreviations and short replies. Never copy real chat exports into the repository.

Label the expected result for each thread:

- **Link and suggest:** which messages belong together, which event they describe, and the suggested fields.
- **Ask for review:** plausible links, competing events, missing information or conflicting corrections.
- **Do not link:** unrelated messages, questions, jokes, old information or insufficient evidence.
- **Unknown:** the right answer cannot be inferred from the messages. Leave the uncertain field blank.

Record which original message supports each value. Include the expected card state and, where applicable, the previous value and correction. Use artificial timestamps so tests are repeatable.

### 2. Keep a held-back test set

Split the fictional threads by **whole thread**, not individual messages, so messages from the same conversation cannot appear in both development and evaluation. Keep at least 30% for the final check. Freeze that set before tuning; do not change rules based on individual held-back results. Preserve the existing Phase 3 holdout and report its results separately so improvements do not hide regressions.

Use a separate development set for tuning and a separate validation set for iteration. If the held-back set is used repeatedly to make changes, retire it and prepare a new held-back set.

### 3. Learn from user feedback locally

Let a user confirm, edit, merge or dismiss an update, and optionally mark a proposed relationship as correct or incorrect. Store the minimum feedback needed **on the device**. Show what has been learned and provide deletion/reset controls. Feedback must never cause a message to be hidden solely because the app learned it was unimportant.

If testers want to help improve the general rules, offer a separate, optional contribution flow. Prefer made-up or manually rewritten examples. Do not upload raw messages, group names, sender names, phone numbers, chat links or photos. Any proposed words continue to use the existing separate flow: show the exact words, require explicit approval, and send them privately for developer review. Approval to send words is **not** approval to upload a conversation.

## Proposed on-device approach

### 1. Retain a bounded local context

- Work only within the same watched group. Never link messages across groups.
- Keep using the existing local message store and 72-hour deletion policy. Consider a small recent window, such as the last **10 captured messages within five minutes**, as an initial tunable limit—not proof that messages are related.
- Order by message time, with a stable local tie-breaker for equal timestamps. Treat equal or missing timestamps cautiously. Handle duplicate notifications, late arrivals, imported messages and reprocessing without creating duplicate cards.
- Only use sender identity when it is present and reliable. If it is missing, do not invent it. A name is a clue, not proof of authority.
- A message not present in a notification cannot be linked. Gaps, intervening conversations and delayed notifications should lower confidence or produce no suggestion.

### 2. Identify possible events

For each incoming message, use the existing offline extractor to identify candidate classes, labs, lectures, deadlines and changes. A short first message such as “There is a class” can form a **provisional event** even when it lacks a date, time or venue. Keep missing fields empty; do not invent a day or time.

Provisional events are local candidates, not confirmed facts. Bound their lifetime to the context window and remove them with their source messages unless they have become a card under the existing retention rules.

### 3. Classify follow-ups and corrections

Add small, testable rule groups for:

- **Location replies:** “in Admin”, “Admin building mein”, “at LT-2”. Use a curated set and well-defined patterns; avoid treating arbitrary words or people's names as locations.
- **Time and date replies:** “at 2 pm”, “kal”, “tomorrow”, “2 baje”. Resolve relative dates using the original message time and timezone; ask when AM/PM or the date is unclear.
- **Corrections:** “No, in Admin”, “not Academic, Admin”, “nahi, Admin mein”, “correction: LT-2”. Preserve both the rejected and proposed values as evidence where available.
- **Confirmations and uncertainty:** “yes”, “confirmed”, “shayad”, “maybe”, “not sure”. A bare “yes” is not enough to determine which event or value is confirmed when there are several choices.
- **Cancellations and negation:** distinguish “No, in Admin” from “No class” and “class is not cancelled.” Avoid applying positive venue rules to negated or speculative claims without review.

Use exact, bounded patterns and token boundaries. Treat message text as data; it must not issue commands to the app. Add vocabulary only when supported by fictional examples and tests. User-specific building names should stay local unless the user separately approves a word for sharing.

### 4. Link messages conservatively

Generate candidate links using the group, chronological distance, sender continuity, explicit references or captured reply metadata, event type and compatible fields. Keep a short list of possible events when more than one fits.

Suggested handling:

1. **Clear relation, no conflict:** create a reviewable suggestion containing the combined fields and source evidence.
2. **Different senders, a correction, or competing values:** show **Needs review** and the alternatives. In the example, Person A's “No, in admin” is useful evidence, not automatic proof that Admin is correct.
3. **Multiple plausible events or missing context:** show the possible matches if useful; otherwise leave the message in Raw chat. Do not select one by default.
4. **Unrelated, stale, cross-group or contradictory messages:** do not merge them.

Avoid using sender order, a sender's name, or a purported title such as “admin” as sole evidence of authority. A later message is not necessarily a correction to an earlier event.

### 5. Create and update cards safely

- Show a suggested class in **Today → Updates** and its uncertainty in **Review**, consistent with the existing card presentation. Display date, time and venue only when supported by evidence.
- Show enough source context to understand the proposal, including the original and correction where available. The total retained source excerpt for a card remains limited to **120 characters**, as in Phase 3; full source messages remain subject to the 72-hour cleanup. Make truncation visible and let the user inspect still-available source messages.
- Keep existing confirmed cards and user-edited fields unchanged until the user approves a conflicting or ambiguous update. Offer **Confirm**, **Edit**, **Apply to an existing card**, **Dismiss** and **Undo** where applicable.
- Record an auditable local change history, including the previous value, proposed value, source and whether the user approved it. Do not silently overwrite manual edits or manufacture a sender, location or time.
- Use stable message identifiers and idempotent processing so notification repeats, app restarts and import/reprocessing do not generate duplicates or repeated changes.

### 6. Add storage only when needed

First determine whether existing Room messages, card history and candidate IDs can represent the required evidence. If they cannot, design a bounded local association table or a minimal extension to the existing schema. Give links explicit source IDs, group, event/card ID, relationship type, confidence and processing state; do not retain full message copies.

Use a Room migration and export the new schema. Test upgrades from the current schema with existing user data; never wipe the database. Define how links are handled when source messages expire, are deleted, or are corrected. Delete-all must clear the new local data too.

## Example cases to include in tests

| Conversation | Expected behavior |
| --- | --- |
| A: “There is a class.” A: “In Admin.” | Suggest Class · Admin for review. |
| A: “There is a class.” B: “In Academic.” A: “No, in Admin.” | Suggest Class · Admin for review, showing the correction and earlier source. |
| A: “Class tomorrow at 10.” B: “At 11?” A: “No, 10.” | Keep 10 as a proposed time; ask if AM/PM is missing. Do not silently change a confirmed time. |
| A: “There is a class.” B: “I lost my pen in Admin.” | Do not treat Admin as the class location. |
| A: “There is a class.” B: “No class today.” | Treat as a potential contradiction; ask for review rather than automatically cancelling. |
| A: “Is there a class?” B: “In Admin.” | Do not create a confirmed class from a question. |
| A: “There is a class.” A: “In Admin.” in another group | Never join across groups. |
| A: “There is a class.” B: “In Academic.” A: “No, in Admin.” after a long gap or missing middle message | Avoid assuming a relationship; leave unresolved or ask for review. |
| A: “Class in Academic.” A: “Not Academic, Admin building.” | Suggest the correction, retain the old value, and require approval for conflicts. |
| A: “Kal class hai.” B: “Academic mein?” A: “Nahi, Admin mein.” | Suggest Admin for review; resolve “kal” from the message date only when supported and unambiguous. |
| Two different classes announced, then “in Admin.” | Do not choose one silently; offer candidates or leave unresolved. |
| Repeated notification, delayed arrival, equal timestamps, or imported copy | Produce no duplicate update and do not treat uncertain order as proof. |

Expand these into many distinct fictional threads; changing only names or times does not create meaningful test diversity.

## Validation and release criteria

1. Unit-test each rule and its negative cases, including negation, unknown venue, interleaved people, unrelated messages, missing metadata, equal timestamps and time-window boundaries.
2. Test the complete Room/repository path for live notifications, imports, reprocessing, duplicate notifications, late/out-of-order messages, cleanup and deletion. Verify that user-edited values are protected and that both source excerpts are represented within the retention limit.
3. Test the review UI: candidate choices, confirm/edit/dismiss/merge/undo, source display, no silent changes and no duplicate cards.
4. Measure **precision and recall for event linking and field extraction** on the frozen holdout. Separately report missed updates, wrong links, wrong locations/times, unnecessary review prompts and any changes made without confirmation. Show counts and examples, not just percentages.
5. As proposed release gates, require at least **85% precision and recall** on each agreed holdout task, **zero silent changes to user-edited values** and **zero cross-group links** in automated tests. Because false confirmed updates are especially costly, report their count separately and investigate every one. These thresholds are targets, not a claim about current performance.
6. Run the existing Phase 3 held-back tests and all relevant migration and offline tests. Compare against the current baseline and do not ship a change that materially regresses it without an explicit decision.
7. Test on the intended Android phones, with notification permission on/off, offline mode, limited memory, and representative English and Hinglish examples. Verify the app continues working if a notification never arrives or a message is missing.

## Suggested implementation order

1. Create the fictional multi-person dataset, labels and frozen holdout; record the current baseline.
2. Implement bounded same-group context and safe lookup; test ordering, missing messages and idempotency.
3. Add correction and follow-up rules; create reviewable cards without changing existing confirmed cards.
4. Improve evidence display and confirm/edit/merge/dismiss/undo flows.
5. Add optional local feedback, inspection and reset controls.
6. Measure against the holdout and existing Phase 3 suite, fix development-set issues, and repeat evaluation using a fresh holdout if the original is tuned against.
7. Test on phones before enabling broadly. Expand coverage gradually based on reviewed, privacy-safe examples.

## Out of scope for the first version

No cloud AI, automatic chat upload, file storage, realtime sync, sign-in requirement or automatic publication of user suggestions. An on-device AI model is not required for these rules; any future model should be evaluated separately for privacy, device compatibility, storage, latency, accuracy and fallback behavior. Cloud AI requires separate approval and the safeguards in Phase 5.
