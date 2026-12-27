# Changelog

All notable local release changes for **Group Chaos** are documented here.

## 0.1.0 (Pre-release)

### Core & Features (Phases 1–5)
- **Notification capture & opt-in groups:** Captures WhatsApp (`com.whatsapp`) group notifications locally with every group off by default, SHA-256 deduplication, and 72-hour automatic cleanup (`CleanupWorker` every 6h + throttled resume sweep).
- **Offline noise filtering & alerts:** Filters Hinglish/English greetings, acknowledgements, stickers/media, and WhatsApp system notices (`added`/`removed` preserved when referring to real academic updates), with customizable local watch words.
- **Vault, photo matching & stream import:** Saves shared links/documents/media notices (`Vault`) with deleted-item suppression, optional on-device ML Kit photo OCR matching, and bounded 72-hour WhatsApp `.txt`/`.zip` import.
- **Schedule/deadline cards & bounded context engine:** Extracts schedule shifts and deadlines (`Today` / `Deadlines`), tracks multi-message same-group context and corrections (`user_confirmed` Room v12 → v13 protection against silent overwrites), offers 1-tap `Review` merging, calendar export with snapshot staleness detection, home-screen widget (`Details hidden` privacy mode), and optional floating side panel.
- **Optional community keywords (off by default):** HTTPS Supabase curated word-list fetch and explicit single-word submission queue with zero automatic chat upload.

### Reliability, Privacy & Distribution Prep (Phases 6–7)
- **Local private backup & restore (`LocalBackupCodec`):** Exports and restores saved cards (with history), context links/feedback, vault items (with deleted-key suppression), watched group settings, watch words, and UI settings to a user-chosen JSON file with a privacy warning, excluding raw 72-hour chat messages and crash logs.
- **Tester feedback & local error report (`LocalCrashReport`):** Adds an in-app privacy-first tester feedback dialog (invented example text only) and local timestamp/version crash log viewer without exception traces, senders, or group names.
- **Local importance feedback & trusted senders (`LocalFeedbackLearner`, Room `v13` → `v14`):** Suggests candidate watch words and per-group trusted senders strictly from user-marked `Important` messages on-device (`trusted_senders` table, `MIGRATION_13_14`), lets users approve, remove, or reset trusted senders in `Access` settings (`Local feedback & trusted senders`), and preserves trusted-sender follow-ups without hiding `Important` items or relaxing pure-emoji/sticker/system filters.
- **Calendar & widget Vivo Y300 fix:** Sets explicit `vnd.android.cursor.dir/event` MIME type in `CalendarIntentLauncher.buildInsertIntent` and adds Android 11+ `<queries>` calendar declarations in `AndroidManifest.xml` so system calendar apps resolve reliably on modern Android / Vivo builds.
- **Context remediation & verification:** Bounds retained context snippets to <=120 characters after 72 hours, handles competing target events before selection, adds exact link-level evaluation + frozen holdout v2, adds Robolectric & on-device Compose UI tests (dark theme, `1.5f` font scale, `>=48dp` targets, calendar & widget `RemoteViews`), adds MIT `LICENSE`, and generates `app-release.apk.sha256` alongside signed APK/AAB builds.

---

## Dependency Review ([gradle/libs.versions.toml](gradle/libs.versions.toml))

| Dependency | Version | Purpose | Privacy / Network Notes |
| --- | --- | --- | --- |
| Android Gradle Plugin / Kotlin / KSP | `9.5.3` / `2.5.0` / `2.3.16` | Build toolchain & Compose compiler | Build-time only |
| Jetpack Compose BOM + Core / Activity / Lifecycle | `2026.12.00` / `1.20.0` / `1.13.1` / `2.11.1` | Material 3 UI & ViewModel state | Offline UI framework |
| AndroidX Room (`room-runtime`, `room-ktx`, `room-compiler`) | `2.8.5` | Local SQLite DB (`v14`) & migrations (`1→14`) | On-device only (`allowBackup="false"`) |
| AndroidX WorkManager (`work-runtime-ktx`) | `2.12.0` | 6h retention cleanup & optional keyword sync | Cleanup runs locally; keyword sync only when enabled |
| Google ML Kit Text Recognition (`text-recognition`) | `16.0.1` | Bundled on-device OCR for optional photo matching | Bundled model; no cloud upload; raw OCR discarded |
| Supabase (`postgrest-kt` BOM) + Ktor Android client | `3.9.0` / `3.6.2` | Optional, off-by-default community keywords | Active **only** if user turns on Community keywords or submits words |
| Test stack (`junit`, `kotlinx-coroutines-test`, `robolectric`, `room-testing`, `androidx-test`, `compose-ui-test`) | `4.13.2` / `1.11.0` / `4.18.1` / `2.8.5` / `1.7.0` | Unit, Room migration, Robolectric & device UI tests | Test-only (`debug` / `test` / `androidTest` — not shipped in release APK/AAB) |

- **Excluded SDKs:** Zero analytics SDKs, zero third-party crash reporters, zero ad SDKs, and zero remote logging SDKs.
- **Maintenance cadence:** Re-check dependency updates, Room migration coverage, merged release `AndroidManifest.xml` permissions, and the [testing and feedback checklist](docs/project-history/TESTING_AND_FEEDBACK.md) before every release.
