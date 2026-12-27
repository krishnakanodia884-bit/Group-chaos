# Phase 2: Offline Usefulness

## Instructions for the coding agent
- This file replaces the "Phase 1 only" and "do not build yet" lines in `PROJECT.md`, for Phase 2 only. All other rules there still apply.
- First inspect the code and report which Phase 1 "Done when" checks pass. Fix failures before starting.
- Do one task at a time. Build, run tests, tell me how to check it on my vivo Y300, then stop.
- No AI, no `INTERNET` permission. Ask before adding a library.
- Add Room migrations. Never wipe saved data to change the database.

## Tasks
1. **Capture health:** Show notification access status and "last captured at" per group. Request a listener rebind if it disconnects.
2. **Noise filter:** Hide greetings, "ok", "haha", emoji-only and sticker messages (English and Hinglish). Keep them viewable. Never hide anything with a link, time, date, room number or watch word.
3. **Link and file vault:** Save URLs and file or photo notices with group, sender and time. Searchable, with a delete option. Only file names and placeholders, not file contents.
4. **Keyword alerts:** Editable watch words (my name, subjects, "cancelled", "deadline", "shift"). Alert once per message, only for watched groups. Request `POST_NOTIFICATIONS` on Android 13+.
5. **Chat import:** Accept WhatsApp `.txt` or `.zip` exports from the share menu (`ACTION_SEND`). Ask which group, import only the last 72 hours, merge without duplicates, and don't keep the file. Handle different date formats and multi-line messages.
6. **Floating side panel:** Build it as described in `PROJECT.md`.

## Data rules
- Message text is still deleted after 72 hours.
- Vault entries stay until I delete them, and keep only the link or file name, group, sender and time.
- "Delete all data" also clears the vault and watch words.
- Alerts hide message text on the lock screen.

## Done when
- Unit tests with made-up messages cover the filter, link extraction, alerts and import parsing.
- Importing the same chat twice adds nothing the second time.
- An imported message already captured by notification isn't duplicated.
- Each feature is checked on my phone, and anything untested is listed.

## Task 7 (optional, after tasks 1-6): Photo matching
- With my permission, use MediaStore to find WhatsApp images saved near a photo notice's time. Show them as "Possible match" for me to confirm.
- Run bundled on-device OCR to flag timetable, syllabus or exam text. Ask before adding the library. No uploads, and the final merged manifest must have no `INTERNET` permission.
- Setup screen: a checklist asking me to turn on WhatsApp photo auto-download and media visibility, with written steps. The app can't read or change these settings, so never show them as verified.
- Explain photo access before requesting it, and handle "selected photos only" or denial without breaking the app.
- Provide a "Test photo capture" button: a friend sends a test photo and the app reports whether it found a matching file.
