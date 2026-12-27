# Phase review — 27 December 2026

This review excludes the optional AI work. “Implemented” means code and automated tests exist; it is not a claim that every feature has been verified in normal use on the phone.

## Important device-data incident

The Gradle `connectedDebugAndroidTest` task uninstalled the existing Group Chaos app after testing on 2026-12-26. Its first-install time reset after reinstallation and the app database directory was absent, so the previous local data was lost. The user confirmed that no exported backup was available. The debug app was reinstalled with the same debug signing key (`d40f87aa`, `firstInstallTime=2026-12-26 18:23:17`). See `TESTING_AND_FEEDBACK.md` for the direct `am instrument` procedure, which preserved `firstInstallTime=2026-12-26 18:23:17` across multiple safe runs including 2026-12-27 (`lastUpdateTime=2026-12-27 10:08:29`). Do not use `connectedDebugAndroidTest` on an installation containing data to keep.

## Phase 2 — offline usefulness: implemented; live multi-device capture check still human-run

Capture health, noise filtering, vault, watch-word alerts, text/zip import, the floating panel and optional photo matching have implementations. Unit tests cover filtering, parsing, extraction and alerts. `WhatsAppNotificationListener` was observed bound and primary on the connected Vivo Y300 (`ComponentInfo{com.groupchaos.app/com.groupchaos.app.notifications.WhatsAppNotificationListener} (user 0)`), and the on-phone in-memory integration test (`OfflineDeviceIntegrationTest`) passed for capture processing, alert generation, cross-source and repeat import deduplication, deleted-vault suppression and local backup/restore. Multi-device live WhatsApp message traffic, phone reboot persistence, muted-group behavior and interactive photo/overlay permission flows still require human interaction on the phone. The app requests `INTERNET` permission for optional community keywords and optional account backup, so it exceeds Phase 2's original zero-internet design.

## Phase 3 — schedule and deadline cards: implemented; real-world reliability unconfirmed

The extractor, storage, reconciliation, review workflow, Today and Deadlines screens, Room migrations (`1→14`, `13→14`), and side panel card support exist and pass unit/migration tests (`AppDatabaseMigrationTest`: 18 tests passed). The Phase 3 synthetic holdout test reports 100% precision and recall across its 36 messages; a separate context holdout reports 95.65% link precision and 84.62% recall. Real daily-use reliability across unscripted group chats remains unverified.

## Phase 4 — calendar, search, widget and polish: implemented; Vivo intent resolution fixed & battery measured

Calendar insertion, offline search, widget, dark theme, large-font layout, settings and release-readiness material exist.

- **Real-device Calendar fix (2026-12-27):** On the connected Vivo Y300 (`V2416`), `PackageManager.queryIntentActivities` returned empty for `ACTION_INSERT` without an explicit MIME type and `<queries>` declaration. `CalendarIntentLauncher.buildInsertIntent` now sets `setDataAndType(CalendarContract.Events.CONTENT_URI, "vnd.android.cursor.dir/event")` and `AndroidManifest.xml` declares `<queries>` for calendar insert MIME types. On-device `GroupChaosDeviceUiTest#calendarIntentAndWidgetRemoteViewsBuildCleanlyOnDevice` then passed on the Vivo Y300, resolving calendar handler resolution (`queryIntentActivities` non-empty) and inflating real `RemoteViews` (`GroupChaosWidgetProvider.buildRemoteViews`) for both `Hide` and `Show` privacy states.
- **Vivo Y300 ~18h 55m battery measurement:** Captured from `adb shell dumpsys batterystats --charged com.groupchaos.app` (`Start clock time: 2026-12-26-11-58-53`, `Time on battery: 18h 55m 13s`, `Discharge: 3767 mAh`, `Computed drain: 3418`): `UID u0a483` consumed `5.76 mAh` total (`0.17%` of `3418 mAh`; `fg: 12.4 mAh / 14m 26s`, `fgs: 3.44 mAh / 14h 22m`, `bg: 0.000181`, `cpu=1.76 mAh / 52s 549ms`, `wakelock=0.000656 mAh / 140ms`, `mobile_radio=0.00593 mAh`, `64 packets`).
- **UI, dark mode, large font & accessibility:** Robolectric `GroupChaosComposeUiTest` (7/7 tests passed) verifies `LocalFeedbackLearningCard`, all `ListenerStatus` states (`ACTIVE`, `DISCONNECTED`, `PERMISSION_OFF`), empty states across `TodayScreen`, `DeadlinesScreen`, `VaultScreen`, `SearchScreen`, and `GroupPickerScreen`, dark theme (`GroupChaosTheme(darkTheme = true)`), `1.5f` font scale, and `>= 48.dp` button heights. On the locked Vivo Y300 screen (`screenState=SCREEN_STATE_OFF`), `createComposeRule()` UI tests fail with `No compose hierarchies found` because keyguard blocks `ComponentActivity` window attachment; interactive device UI tests require keeping the phone screen unlocked (`TESTING_AND_FEEDBACK.md`).
- **Signed release upgrade check:** Upgrading over an identical release-key installation (`2bbe3eea`) remains unverified on the phone until a release-signed APK is installed first (debug key `d40f87aa` differs).

## Phase 5 — learning and optional backend: local learning complete; cloud interactive sign-up untested

Message importance feedback, keyword suggestions (`LocalFeedbackLearner`), approved `trusted_senders` persistence (Room v14 `MIGRATION_13_14` + `TrustedSenderDao` + `NoiseFilter` trusted-sender preservation + `LocalBackupCodec` `trustedSenders` support + Settings `Local feedback & trusted senders` UI to approve, remove, or reset learned entries), curated community keywords, optional account sign-in, and manually selected watch-word/appearance backup, restore, and account deletion exist.

- **Phase 5 synthetic feedback evaluation (`ImportanceFeedbackTest`):** Passed (`baselineRecall=0.75` (`6/8`) -> `postFeedbackRecall=1.0` (`8/8`) after approving suggested watch words and trusted sender, `alertsBefore=0` -> `postNewAlerts=1`, `hiddenImportant=0`), while pure emoji/sticker/system noise remains filtered and `Important`-marked messages are never hidden.
- Cloud backup excludes messages, groups, sender fields, cards, vault entries, trusted senders and photos. Interactive account sign-up email-confirmation UX and provider backup/log retention confirmation remain outstanding before public launch.
- The synthetic two-user isolation script `supabase/tests/owner_isolation.sql` passed against the app's configured Supabase project in a transaction that rolled back. A follow-up query confirmed that neither synthetic account remained. This checks the tested operations at the time of the review.
- Supabase's security advisor reports that leaked-password protection is disabled. Supabase documents this feature as available on Pro plans and above; assess that cost and account protection before broad release. It also flags the intentionally anonymous keyword-submission function for review.

## Phase 6 — distribution: release artifacts & secrets audit ready; external console upload remains

MIT `LICENSE`, signing config, signed minified APK (`app-release.apk`, SHA-256 `ff19465cacde7884f6bfcf93dc7b836d61f272dd2685e6b360790385d2c7b747`), signed AAB (`app-release.aab`), `apksigner` (`2bbe3eeda07af998147fe5f23ab7e92d9f2a831a1c829cbcc6d06406eda5a11d`) & `jarsigner` (`jar verified.`) verification, privacy policy (`PRIVACY.md`), GitHub Pages draft (`docs/index.html`) with developer email, and Play testing / Play Protect documentation exist. Full git-history & working-tree audit (`git log --all --name-only` and `git grep` across `git rev-list --all`) found zero tracked/historical `.jks`, `.keystore`, `keystore.properties`, `local.properties`, `.db`/`.sqlite`, private keys, service-role tokens, or developer phone numbers. The APK has been published as a GitHub prerelease; nothing has been uploaded to Google Play.

The public GitHub repository is configured as `origin`. The reviewed source was published on `main`, and a 0.1.0 prerelease contains the signed APK and checksum. GitHub Pages and the remaining manual tests must be checked separately. The Supabase CLI cache was removed from the index and added to `.gitignore`.

## Phase 7 — reliability and maintenance: implemented & unit-verified; manual tester pass remains

Regression tests cover noise filtering, deleted-vault suppression, Room migrations `1→14`, local private backup/restore (`trustedSenders` backward-compatible), tester feedback formatting, and `LocalCrashReport`. Full day-to-day manual phone checklist (`TESTING_AND_FEEDBACK.md`) and phone-to-phone testing remain unverified.

## Evidence (verified after final code edit on 2026-12-27)

- `.\gradlew.bat :app:testDebugUnitTest`: `38` suites, `169` tests, `0` failures, `0` errors, `0` skipped.
- `.\gradlew.bat :app:assembleRelease :app:writeReleaseApkChecksum :app:bundleRelease`: succeeded; `app-release.apk.sha256` matches (`ff19465cacde7884f6bfcf93dc7b836d61f272dd2685e6b360790385d2c7b747`); `apksigner` & `jarsigner` verified.
- Connected Vivo Y300 direct instrumentation (`OfflineDeviceIntegrationTest` + all `GroupChaosDeviceUiTest` tests): `8/8` passed with the phone unlocked; `firstInstallTime=2026-12-26 18:23:17` unchanged. These synthetic tests do not replace the manual device checklist.
- `node --test supabase\tests\delete-account.test.mjs`: `3` pass, `0` fail.
- `demo-video` `npm run lint` (`eslint src && tsc`): passed cleanly.
