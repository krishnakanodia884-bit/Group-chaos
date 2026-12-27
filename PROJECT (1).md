# Group Chat Logistics Engine (Android)

## Instructions for the coding agent
- Build **Phase 1 only**. Later phases are context, so don't implement them.
- Work through the tasks in order. After each one, make sure the project builds, then stop and tell me how to test it on my phone.
- Explain choices in simple language. Ask before adding a library not listed here.
- Use the current stable versions of all tools and libraries.

## Goal
My college WhatsApp groups are noisy, and important updates (class shifts, venues, deadlines, links) get buried. The final app will turn them into updatable cards. Phase 1 only proves that messages can be captured reliably.

## Tech stack
- Kotlin, Jetpack Compose, Material 3
- Room for storage, Coroutines and Flow, WorkManager for cleanup
- Single `app` module, simple MVVM, minimum SDK 26

## Phase 1 tasks
1. **Setup:** Empty Compose project. Add `.gitignore` covering build output, `local.properties`, keystores, `*.db`, chat exports and API keys. Set `android:allowBackup="false"`.
2. **Permission screen:** Show whether notification access is granted, with a button that opens the system settings for it.
3. **Listener:** Add a `NotificationListenerService`, declared with `BIND_NOTIFICATION_LISTENER_SERVICE`. Handle only `com.whatsapp`.
4. **Parser:** Use `NotificationCompat.MessagingStyle` to get conversation title, sender, text and message time. Skip group summary notifications and non-group chats.
5. **Group picker:** List detected groups, all off by default. Store messages only for groups I turn on. Let me tag each with a subject.
6. **Storage:** Room tables `groups` and `messages`. Prevent duplicates with a unique SHA-256 hash of package, group, sender, text and message time.
7. **Message screen:** Show saved messages by group, newest first, with a "last captured at" time per group.
8. **Cleanup:** Delete message text older than 72 hours. Add a "Delete all data" button.

## Rules
- Phase 1 originally excluded `INTERNET`. The user approved adding it for the optional Phase 5 Supabase integration; backup is not yet implemented.
- No root, accessibility service, WhatsApp database reading or unofficial WhatsApp APIs.
- Never log real message text in release builds.
- Tests use made-up messages only.

## Done when
- A test message in a watched group appears in the app.
- Repeated notification updates create no duplicate rows.
- Messages from groups that are off are not stored.
- Silenced (but not disabled) notifications are still captured on my phone.
- Unit tests cover the parser logic and duplicate hashing.

## Known limits
Messages that never produce a notification can be missed, for example from chats muted in WhatsApp, chats already open or messages read on another device. I will compare the app with the real chats every two days and note the gaps.

## Later phases (do not build yet)
- **Phase 2:** Offline noise filter, link and file vault, keyword alerts, manual chat export import.
- **Phase 3:** Extract schedule and deadline cards from English and Hinglish. Updates change the existing card, show the source message and ask me when unsure. Cloud AI must be opt-in.
- **Phase 4:** Calendar button, search, home screen widget.

## Floating side panel (part of Phase 2, do not build yet)
An optional small tab at the screen edge that floats over WhatsApp. Tapping it opens a side panel with important updates from watched groups.

**Prerequisites**
- Phase 1 "Done when" checks pass on my phone (vivo Y300).
- Until Phase 3, the panel shows recent messages grouped by subject. After that, it shows cards.

**Permissions**
- `SYSTEM_ALERT_WINDOW`: check with `Settings.canDrawOverlays()` and open `ACTION_MANAGE_OVERLAY_PERMISSION`.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_SPECIAL_USE`, with service type `specialUse` and its subtype property in the manifest.
- `POST_NOTIFICATIONS` on Android 13+, so the service's ongoing notification is visible.
- On vivo, show me how to allow floating windows, autostart and background battery use.

**Behaviour**
- Off by default. Explain each permission before asking for it.
- Start the service from the app's own screen.
- Draggable, closes on an outside tap, with a hide button and an off switch.
- Don't show message text on the lock screen.
- Don't read the WhatsApp screen, and don't use accessibility or usage access.
- If a permission is denied, the rest of the app keeps working.

**Done when**
- The tab appears over WhatsApp and opens the panel.
- Turning it off removes the tab and stops the service.
- Typing in WhatsApp still works while the tab is visible.
