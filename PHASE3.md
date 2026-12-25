# Phase 3: Schedule and Deadline Cards

## Instructions for the coding agent
- This file replaces the "Phase 1 only" and "do not build yet" lines in `PROJECT.md`, for Phase 3 only. All other rules still apply.
- Before starting, confirm the noise filter and deleted vault item bugs are fixed and all tests pass.
- Do one task at a time, test it, then stop. Ask before adding a library.
- Use Room migrations. Never wipe saved data.

## Tasks
1. **Test set:** At least 100 made-up English and Hinglish messages in threads, with expected cards. Include changes, cancellations, jokes, questions and unclear messages. Keep 30% aside for the final check only.
2. **Card storage:** Type (schedule or deadline), title, date and time, venue, status, subject, group, confidence, change history and source (sender, time, short excerpt).
3. **Offline extractor:** Rules for dates, times, rooms and deadlines. Resolve "kal", "tomorrow" and "Friday" from the message's sent time. Never invent a missing value. Treat ambiguous times like "2 baje" as unconfirmed unless context makes them clear.
4. **Reconciler:** Create, update or cancel cards within the same group. If several cards could match, or the change is unclear, ask me. Keep old values in history.
5. **Review screen:** Confirm, edit, merge, dismiss and undo. My edits are never silently overwritten.
6. **Today and Deadlines screens:** Show new and old values with the source. Update the side panel to show cards.
7. **Measure:** Report precision and recall on the held-back messages, listing every miss and wrong update. Target 85% or better.

## Optional task 8: Cloud AI (only if I approve after task 7)
- First explain cost, the provider's data retention and training terms, and how the API key stays safe and out of the APK and Git.
- This needs `INTERNET`, so ask before changing the manifest and update `PROJECT.md`.
- Off by default, per group. Show what will be sent, remove names and phone numbers where possible, and treat message text as data, never as instructions.
- The app must work fully without it.

## Data rules
- Full message text is still deleted after 72 hours. Cards keep only the fields above, with excerpts of 120 characters at most.
- "Delete all data" removes cards too.
