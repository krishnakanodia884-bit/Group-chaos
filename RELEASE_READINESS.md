# Group Chaos — Release Readiness Report

## 1. Privacy Architecture & Data Safety Summary

Group Chaos is built as a **100% offline, local-only** Android app (`minSdk 26`, `targetSdk 36`):

- **Zero network access:** `android.permission.INTERNET` is explicitly removed in `app/src/main/AndroidManifest.xml` via `tools:node="remove"`. No analytics SDKs, crash reporters, ads, or remote endpoints exist in the app.
- **Zero cloud backup / device transfer:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `app/src/main/res/xml/data_extraction_rules.xml` excludes `root`, `file`, `database`, `sharedpref`, and `external` from both `cloud-backup` and `device-transfer`.
- **Opt-in watched groups:** All detected WhatsApp (`com.whatsapp`) groups start **off by default**. Messages from unwatched groups are never saved.
- **72-hour auto-deletion:** Raw message text in `messages` is automatically purged after 72 hours by WorkManager (`CleanupWorker`, periodic every 6 hours) and throttled resume maintenance.
- **Minimal metadata retention:** Vault items (`vault_items`) and extracted Schedule/Deadline cards (`schedule_cards`, `card_history`) keep only minimal metadata (links, filenames, schedule/deadline fields, short excerpts) until deleted by the user.
- **Immediate wipe:** **Delete all data** clears Room tables, resets capture health timestamps, and resets onboarding preferences immediately.
- **Zero PII in release logging:** `WhatsAppNotificationListener` logs only non-PII lifecycle diagnostics guarded by `BuildConfig.DEBUG` and never logs message text, sender names, or group titles.

### Google Play Data Safety Answers (Summary)

| Question | Answer | Notes |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **No** | All processing happens on-device; `INTERNET` permission is removed. |
| Data collected off-device | **None (0 types)** | Messages, contacts, links, photos, and cards never leave the phone. |
| Data shared with third parties | **Review required** | No third-party SDK sends data over the network. Calendar export sends selected card details to the calendar app the user opens. Assess the calendar provider's handling separately. |
| Ephemeral vs persistent storage | **Local only** | Raw chat messages auto-delete after 72 hours; user can wipe all local data at any time. |
| Encryption in transit | **N/A (no network)** | App cannot make network requests. |
| Account / deletion mechanism | **In-app wipe** | No accounts exist; **Delete all data** deletes all local DB records immediately. |

---

## 2. Google Play Policy Risks & Mitigations

Deploying Group Chaos beyond personal sideloading onto Google Play triggers several high-scrutiny Android permission policies:

### Risk 1: Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`)
- **Policy surface:** Google Play restricts apps reading notifications from other apps (User Data / Sensitive Permissions review). Reviewers check for a clear core functional need, minimal scope, and non-deceptive disclosure.
- **What Group Chaos does:**
  - `WhatsAppNotificationListener` filters strictly for `com.whatsapp` group conversations and skips non-group chats and summary notifications.
  - Groups are off by default; nothing is persisted unless the user turns a group on.
  - `FirstRunPrivacyDialog` explains notification access before the user opens Android Notification Listener settings.
- **Play Store mitigation:** Provide a short screen-recorded demo showing the user enabling Notification Access, selecting a group, and receiving local cards—plus emphasize offline-only storage (`INTERNET` removed). If rejected for Play distribution, distribute via signed APK sideloading / F-Droid-style personal release.

### Risk 2: Photo Permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, `READ_EXTERNAL_STORAGE` `maxSdkVersion="32"`)
- **Policy surface:** Google Play's **Photo and Video Permissions** policy strongly discourages broad `READ_MEDIA_IMAGES` access unless photo management is a core app purpose, preferring the Android Photo Picker (`PickVisualMedia`) for one-off selection.
- **What Group Chaos does:**
  - Photo matching is **optional** (`PhotoAccessLevel`: `FULL`, `SELECTED_ONLY`, `DENIED`); the rest of the app works normally if denied.
  - On Android 14+ (API 34+), the app explicitly requests and supports `READ_MEDIA_VISUAL_USER_SELECTED` (selected photos only) alongside `READ_MEDIA_IMAGES`.
  - Runs offline bundled ML Kit Text Recognition (`com.google.mlkit:text-recognition`) only when matching Vault photo items, discarding raw OCR text and storing only structured academic flags.
- **Play Store mitigation:** For a public Play release, either pass the Photo & Video Permissions declaration (narrowly justified as timestamp-matching local WhatsApp image notifications) or replace automatic `MediaStore` scanning with user-triggered Android Photo Picker selection.

### Risk 3: Floating Overlay (`SYSTEM_ALERT_WINDOW`) + Foreground Service (`FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`)
- **Policy surface:** Google Play requires strict foreground service type declarations and a Console declaration justifying `specialUse` (`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`). Reviewers reject apps using overlays for ad fraud, clickjacking, or invisible background persistence.
- **What Group Chaos does:**
  - Overlay & side panel are **off by default**, started only by explicit user action from the Access screen.
  - `AndroidManifest.xml` declares `android:foregroundServiceType="specialUse"` with `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.
  - Displays a visible ongoing notification (`POST_NOTIFICATIONS` on Android 13+), a draggable edge tab, an outside-tap dismiss, a hide action, and an explicit Stop control.
  - Does **not** use Accessibility Services, Usage Stats, or screen capture (`MediaProjection`).
- **Play Store mitigation:** Include a Play Console foreground service declaration video showing the user starting the floating tab, tapping it to view watched updates, and stopping the service.

### Risk 4: `ACTION_SEND` (Inbound Share Sheet) & `ACTION_INSERT` (Outbound Calendar)
- **`ACTION_SEND` (`text/plain`, `application/zip`, `application/x-zip-compressed`, `application/octet-stream`):**
  - Low policy risk because it is explicitly user-initiated from WhatsApp's "Export chat" share sheet.
  - `ImportChatDialog` streams only the last 72h directly from the content URI without duplicating the exported zip/text file onto disk, and asks the user which watched group to target.
- **`ACTION_INSERT` (`CalendarContract.Events.CONTENT_URI`):**
  - Group Chaos requests no calendar permissions. The calendar app receives the selected card details, and the user decides whether to save them.

### Current policy references
- Notification content is sensitive data. Review the in-app disclosure and consent flow against the [Google Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311).
- Broad image access requires an eligible core use case and a declaration explaining why the system picker is insufficient. See [Google Play's sensitive permissions policy](https://support.google.com/googleplay/android-developer/answer/16558241).
- The overlay foreground service requires a valid type and a Play Console declaration. Review the [foreground service policy](https://support.google.com/googleplay/android-developer/answer/16559646).

---

## 3. Signed Release Build & Local APK Verification (No Publishing)

> **Important:** Keystores and signing credentials (`*.jks`, `keystore.properties`) are excluded via `.gitignore` and must never be committed.

### Local Signing Artifacts
- Keystore path (untracked): `app/group-chaos-release.jks` (RSA 2048-bit, alias `groupchaos`, PKCS12, valid 10,000 days)
- Config file (untracked): `keystore.properties` at repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`)
- `app/build.gradle.kts` loads `keystore.properties` safely when present, enables `isMinifyEnabled = true` and `isShrinkResources = true` for `release` only (leaving `debug` untouched), and applies `app/proguard-rules.pro`.

### Build & Verify Locally (PowerShell)

```powershell
Set-Location "C:\Users\Krishna Kanodia\OneDrive\Documents\group-chaos"

# 1. Run unit tests + debug + signed minified release build
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --console=plain

# 2. Verify release APK signature with Android SDK apksigner
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs "app\build\outputs\apk\release\app-release.apk"

# 3. Verify merged release manifest has no INTERNET or Calendar permissions and allowBackup="false"
Select-String -Path "app\build\intermediates\merged_manifest\release\processReleaseManifest\AndroidManifest.xml" -Pattern "INTERNET|CALENDAR|allowBackup"

# 4. Install only over an app signed with the same release key.
adb install -r "app\build\outputs\apk\release\app-release.apk"
```

The current phone installation uses the debug key, which differs from the release key. Android will reject a release APK update over that installation. Keep the current installation and its data until a data-preserving migration is available.

---

## 4. Vivo Y300 24-Hour Battery & Performance Measurement (Task 4)

Run this measurement over 24 hours of normal college-day usage on the Vivo Y300 (`com.groupchaos.app`):

```powershell
# Step 1: Connect Vivo Y300 via USB and verify device
adb devices -l

# Step 2: Reset battery stats on a full/charged baseline, then unplug USB
adb shell dumpsys batterystats --reset

# Step 3: Use the phone normally for ~24 hours (WhatsApp notifications active, widget pinned, occasional app opens)

# Step 4: Reconnect USB after 24 hours and capture package-specific battery stats
adb shell dumpsys batterystats com.groupchaos.app > batterystats_groupchaos_24h.txt

# Step 5: Inspect key idle/CPU/wakelock metrics
Select-String -Path batterystats_groupchaos_24h.txt -Pattern "Estimated power use|Total cpu time|Wake lock|Foreground|Job|Service|Uid u0a"
```

### What to check in `batterystats_groupchaos_24h.txt`
1. **Estimated power use (mAh) & % of drain:** Should remain near-zero during idle hours.
2. **Wake locks & partial wakelock count:** Confirm `WhatsAppNotificationListener` and `CleanupWorker` do not hold lingering wakelocks.
3. **CPU time (user + system):** Verify throttled `ON_RESUME` maintenance and zero widget polling keep background CPU minimal.
4. **Foreground service time:** Only non-zero when the user manually enabled the optional floating side panel.
5. **JobScheduler / WorkManager runs:** Confirm `message_retention_cleanup` runs on its 6-hour cadence without retry storms.

## 5. Android developer verification

Google's limited distribution account is free and intended for personal, student and hobby projects. Its registration guide requires a Google account with two-step verification, a linked payments profile and a contact email. It says no government ID is required. Google documents disagree on the device limit: the [limited distribution guide](https://developer.android.com/developer-verification/guides/limited-distribution) says 20, while [Console account guidance](https://support.google.com/android-developer-console/answer/16604405) says 50. Confirm the current limit in the console before relying on it.

Full distribution supports wider distribution, requires identity verification and has a one-time $25 Android Developer Console registration fee. Play Console has its own account and app requirements. See the [distribution comparison](https://developer.android.com/developer-verification/guides) and [account guidance](https://support.google.com/android-developer-console/answer/16604405).

Google describes a regional rollout beginning in 2026 and expansion in 2027. Check the applicable rules and installation experience before distributing in a particular country. Registration and accounts have not been created.
