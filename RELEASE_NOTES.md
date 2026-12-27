# Group Chaos 0.1.0

This Android build captures notifications from selected WhatsApp groups and organizes local schedules, deadlines, links and file notices. It includes multi-message local context and correction suggestions (marked Needs review), offline search, a calendar event form, an optional home-screen widget, an optional floating panel, and an optional community-keywords list.

Raw message text and extra context snippets are automatically removed or redacted after 72 hours, keeping at most a single <=120-character source excerpt per card. Confirmed cards and user-edited fields are protected against silent overwrites and require review before applying conflicting updates.

The app requests internet permission for optional community keywords and optional account backup. Downloading the curated list sends no chat data; user-approved suggestions send selected words plus a random request ID. Account backup sends reviewed watch words and appearance/widget settings, and uses an email address for sign-in. Raw chats, group names, sender fields and links stay on the phone; watch words may themselves contain names. IP rate-limit records expire after 1 hour and clear on a later successful new submission.

The app can miss messages that do not produce a notification. Review extracted cards and their sources. Calendar export opens a new event form and shares the selected details with the chosen calendar app.

Android updates require the same application ID and signing key. The current debug installation uses a different key from this release APK, so it cannot be replaced by this APK as an update. Keep the existing installation and its data.

Play Protect may warn about or block installation, including in India. Its decision depends on the device and distribution route. Do not disable Play Protect. Verify any downloaded APK against the accompanying `app-release.apk.sha256` checksum before installing.

Source code is licensed under the MIT License (`LICENSE`). Local private-file backup/restore (excluding raw messages) and an offline tester feedback dialog are included. Optional account backup covers watch words and appearance/widget settings, not cards or vault items. Full-day 24-hour battery measurement and signed release-key upgrade testing remain incomplete. This build has not been published.
