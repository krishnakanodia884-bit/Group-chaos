# Group Chaos

**Turn selected WhatsApp group notifications into useful updates, on your Android phone.**

Group Chaos is a local-first Android app for people who need to keep track of class changes, deadlines, links and files buried in busy group chats. It reads notifications only after you grant Android notification access, and saves messages only for groups you choose to watch. Its core capture, filtering, cards, search and review features work offline.

> **Early test release:** Group Chaos 0.1.0 is a prerelease. Some real-world phone, upgrade and battery checks remain outstanding. Review extracted information before acting on it; a message that does not produce a notification can be missed.

[Download the test release](https://github.com/krishnakanodia884-bit/Group-chaos/releases/tag/v0.1.0) · [Download and privacy page](https://krishnakanodia884-bit.github.io/Group-chaos/) · [Privacy policy](PRIVACY.md) · [Release notes](RELEASE_NOTES.md)

## What the app does

- **Capture selected groups:** Detects WhatsApp group notifications, shows capture health and lets you choose which groups to watch. Newly detected groups start off.
- **Reduce noise:** Filters common greetings and low-information messages while keeping them available to view. Watch words and important message content help identify updates worth checking.
- **Save links and file notices:** Collects links and file or photo notices in a searchable vault, with controls to delete entries.
- **Build schedule and deadline cards:** Uses on-device rules to extract events and deadlines. It can suggest changes, cancellations and context from follow-up messages; uncertain or conflicting changes need review. Cards show source information and change history.
- **Review and organize:** Browse Today, Deadlines, messages, groups and the vault; search offline; confirm, edit, dismiss or reconcile cards.
- **Use Android integrations:** Open a prefilled calendar event, add a home-screen widget with a hide-details option, or explicitly enable a floating side panel. Calendar export does not require calendar permission.
- **Import and back up:** Import recent messages from a WhatsApp text or ZIP export, with duplicate checks. Export and restore a private local backup of supported app data.
- **Learn with your input:** Mark messages important or not important and review suggested watch words and trusted senders before adding them.
- **Optional extras:** Match local photos to photo notices and run on-device text recognition; download curated community keywords; or sign in for a user-initiated backup of selected settings and watch words.

Group Chaos is an independent project. It is not affiliated with WhatsApp. It does not read the WhatsApp database or use an unofficial WhatsApp API.

## How it works

1. Android delivers eligible WhatsApp notifications to the app's notification listener after you grant access.
2. The app detects groups locally. You decide which groups to watch; messages from unwatched groups are not saved.
3. Watched messages are deduplicated, filtered and stored locally. Links, file notices and possible schedule or deadline details are extracted on the phone.
4. Cards and follow-up suggestions are presented with their source and, when applicable, previous values. Review uncertain information before relying on it.
5. Optional features run only when you choose them: calendar handoff, photo matching, the floating panel, community keywords and account backup.

The app cannot capture messages that do not generate a notification. This may happen when a chat is open, muted in WhatsApp or read on another device. Notification formats and Android background restrictions can also affect capture.

## Privacy and data

The core app is local-first, but it requests internet access for optional Supabase features. See the [full privacy policy](PRIVACY.md) for the complete description and retention details.

| Data or feature | What happens |
| --- | --- |
| Watched group notifications | Message text is stored locally and scheduled for deletion after 72 hours. Extra context snippets and history evidence are also deleted or redacted on that schedule. |
| Cards and vault | Cards and vault entries remain until deleted. They can include group and sender information, dates, links, filenames and at most one short source excerpt per card. |
| Local backup | A user-selected private file can contain cards, vault entries, group settings, watch words and preferences. It excludes raw messages and crash reports. Treat the file as private. |
| Community keywords | Downloading the list does not upload chats. If you explicitly submit selected individual words, those words and a random request ID are sent for review; selected words can themselves contain personal information. Anonymous submissions cannot be recalled from the app. |
| Account backup | Optional sign-in uses an email and password. A manual backup sends only the watch words you review and selected appearance and widget settings; it excludes chats, group and sender fields, cards, vault entries and photos. |
| Calendar and photos | Calendar export shares selected card details with your chosen calendar app. Optional photo matching accesses local photos and uses on-device text recognition. |
| Deletion | **Access → Delete all data** clears local app data. Account deletion is a separate action; it removes the account and account-owned cloud data. |

Supabase receives network metadata for optional online features. The keyword submission service stores IP addresses for rate limiting; expired records are removed on a later successful submission. Provider log and backup retention still need confirmation for the active plan. Android system backup and device transfer are disabled for app data.

## Install the test release

1. Open the [0.1.0 release](https://github.com/krishnakanodia884-bit/Group-chaos/releases/tag/v0.1.0) and download `app-release.apk` and `app-release.apk.sha256`.
2. Verify the APK's SHA-256 against the checksum file. The published APK's expected SHA-256 is:

   ```text
   ff19465cacde7884f6bfcf93dc7b836d61f272dd2685e6b360790385d2c7b747
   ```

   On Windows PowerShell, run `Get-FileHash .\app-release.apk -Algorithm SHA256` and compare the result.
3. Open the APK on an Android device and follow the system installation prompts. Play Protect may warn about or block the build; do not disable it.
4. Open the app, read the privacy explanation, enable notification access if you want capture, and turn on only the groups you want to watch. Photo access and the floating panel are optional.

Android updates require the same application ID and signing key. The release APK cannot update an existing debug installation signed with a different key. Do not uninstall an installation containing data you need; export a private backup first and use a separately verified migration path.

## Project history and phases

The phase documents capture the original plans; the status below distinguishes implemented work from checks still needed. The optional cloud AI proposal has not been implemented.

| Phase | Work completed | Remaining evidence or work |
| --- | --- | --- |
| **1 · Capture** | Android setup, notification permission and listener, group selection, local storage, deduplication and 72-hour cleanup. | Verify live notifications in watched and unwatched test groups, including silent notifications. |
| **2 · Offline usefulness** | Capture health, noise filtering, vault, watch-word alerts, chat import, floating panel and optional local photo matching. | Check real WhatsApp traffic, imports, optional permission flows and overlay behavior interactively. |
| **3 · Cards** | Local schedule and deadline extraction, card storage, reconciliation, history, review and synthetic evaluation. | Establish reliability through normal use with real-world patterns; review uncertain suggestions. |
| **4 · Android integrations** | Calendar handoff, offline search, widget, themes, accessibility checks and release-readiness work. A calendar handler issue was fixed on the Vivo Y300. | Complete the full-day battery measurement, interactive widget/calendar checks and a release-signed upgrade test. |
| **5 · Learning and backend** | Local feedback and user-approved suggestions; optional community words, account sign-in, manual settings backup and account deletion. A synthetic two-user backend isolation test passed. | Test interactive sign-up and confirmation, confirm provider retention, and review security-advisor findings before broader distribution. |
| **6 · Distribution** | Signed APK and AAB, release notes, privacy policy, public source, GitHub prerelease and GitHub Pages download page. | Verify a supported install/update route with testers; Google Play registration and submission have not been completed. |
| **7 · Reliability** | Regression tests, local crash report, private backup/restore, tester feedback guidance, migration coverage and maintenance checklist. | Complete the manual device checklist, second-device testing and upgrade verification. |

For the detailed evidence and limitations, read [PHASE_REVIEW.md](PHASE_REVIEW.md), [RELEASE_READINESS.md](RELEASE_READINESS.md), and [TESTING_AND_FEEDBACK.md](TESTING_AND_FEEDBACK.md).

## Build from source

### Requirements

- JDK 21 and an Android SDK with the platform required by `app/build.gradle.kts` (currently API 37, minor API level 2), build tools and platform tools.
- Android Studio or the included Gradle wrapper.
- An Android device or emulator running Android 8.0 / API 26 or later. Real notification capture requires a supported phone and WhatsApp.

Set the Android SDK path in a local `local.properties` file using `sdk.dir`, or configure the SDK through Android Studio. This file is intentionally excluded from Git.

```powershell
# From the repository root on Windows
.\gradlew.bat testDebugUnitTest assembleDebug
```

On macOS or Linux, use `./gradlew testDebugUnitTest assembleDebug`. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

For a signed release, configure the existing local signing credentials and run:

```powershell
.\gradlew.bat assembleRelease writeReleaseApkChecksum bundleRelease
```

The release APK and checksum are in `app/build/outputs/apk/release/`; the AAB is in `app/build/outputs/bundle/release/`. Keep keystores, passwords, environment files and local databases out of Git. Back up the release signing key and credentials securely: future updates must use the same signing key. An AAB is intended for distribution services and is not installed directly like an APK.

## Testing and current evidence

The 27 December 2026 review recorded:

- **169 Android unit tests passed**, with no failures or skips, alongside debug and signed release builds.
- **Eight selected synthetic device tests passed** on a Vivo Y300, including offline data flow, screens, large text and dark mode, a calendar intent and widget views.
- The backend account-deletion function's **three tests passed**. A synthetic two-user database isolation test passed in a rolled-back transaction.
- A roughly **18 hour 55 minute** battery observation was recorded; it is not a full 24-hour test.

These results do not establish live capture reliability or prove every device works. See the [device checklist](TESTING_AND_FEEDBACK.md) for interactive tests and use invented messages in feedback.

**Device data warning:** On 26 December 2026, `connectedDebugAndroidTest` uninstalled the app from the test phone and removed its local data. Do not run it against an installation containing data you need. The testing guide describes a direct instrumentation approach, but test code must still be inspected and important data backed up first.

## Repository guide

| Path | Purpose |
| --- | --- |
| `app/` | Android application, resources, Room schemas, unit tests and device tests. |
| `supabase/` | Optional backend migrations, account-deletion function and backend tests. |
| `docs/` | GitHub Pages download page, implementation notes and the original UI/UX brief. |
| `design-prototype/` | Separate web design prototype; it is not the Android app. |
| `demo-video/` | Source for the project demonstration video. |
| `PHASE2.md`–`PHASE7.md` | Original phase plans and acceptance criteria. |
| `PHASE_REVIEW.md` | Detailed implementation status, evidence and open checks. |
| `PRIVACY.md` | Privacy information, online features and deletion details. |
| `RELEASE_READINESS.md` | Signing, distribution, device and policy review material. |
| `TESTING_AND_FEEDBACK.md` | Safe testing guidance, device checklist and feedback form. |

The project uses Kotlin, Jetpack Compose, Material 3, Room, WorkManager, Android notification APIs, bundled on-device text recognition and optional Supabase services. The prototype and video have their own separate toolchains.

## Feedback and maintenance

When reporting a problem, share the app version, phone model, Android version, steps, expected result and actual result. Use made-up examples; do not send real chat text, names, phone numbers, private links or photos. The app's local crash report is shared only if you choose to share it.

After WhatsApp or Android updates, rerun the device checklist, inspect capture and permissions, verify migrations and review dependency and release requirements. See [CHANGELOG.md](CHANGELOG.md) for recorded changes.

## License and contact

Group Chaos is available under the [MIT License](LICENSE). Developer contact: [krishnakanodia884@gmail.com](mailto:krishnakanodia884@gmail.com).
