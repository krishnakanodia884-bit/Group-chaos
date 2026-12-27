# Group Chaos — Release Readiness Report

## 1. Privacy Architecture & Data Safety Summary

Group Chaos is built as a **local-first, offline-capable** Android app (`minSdk 26`, `targetSdk 36`):

- **Local-first core with optional internet use:** `app/src/main/AndroidManifest.xml` requests `android.permission.INTERNET` for optional Supabase community keywords and manual account backup. Notification capture, filtering, card extraction, search, calendar export, widget, side panel, and on-device OCR work offline. No analytics SDKs, crash-upload SDKs or ad networks are included.
- **Optional account backup:** Supabase Auth receives the user's email and password. A user-initiated backup sends only reviewed watch words and appearance/widget privacy settings; the user's session is kept in memory while the account screen is open. Account deletion uses a server-side function and deletes account-owned rows. Provider log and backup retention must be confirmed before release.
- **Optional community keywords (curated download & word suggestions):**
  - **Download (off by default):** When enabled in **Access → Community keywords**, the app fetches the public `shared_keywords` table from Supabase over HTTPS (`WorkManager` daily or manual refresh) and caches it locally. Downloading sends no chat content.
  - **Explicit word submission:** Only when a user marks a message **Important** and explicitly selects 1–10 individual alphabetic words (`[a-z]{3,32}`), the app sends those selected words with a random UUID (`p_request_id`) to `submit_keyword_suggestions` for developer review. Selected words may contain names or personal information. Raw chat messages, sender names, group names, and chat links are **never** sent.
  - **Retention & recall limits:** Suggestions sit in `private.keyword_suggestions` until a developer approves or deletes them. Because submission is anonymous, a user cannot recall or delete submitted words through the app.
  - **Rate-limit IP handling:** `private.keyword_submission_limits` stores the client IP (`cf-connecting-ip`) for a **1-hour rate-limit window** (max 30 batches/hour per IP, 1,000 tracked IPs, 200 suggestions/day, 5,000 queue cap). Expired rate-limit entries are deleted on the **next successful submission** (so if no later submission succeeds, an expired entry remains until one does). Supabase also receives standard network metadata, and actual Supabase backup/log retention periods must be verified for the chosen plan before public launch.
- **Android system backup / device transfer disabled:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `app/src/main/res/xml/data_extraction_rules.xml` excludes app data from Android system backup and device transfer. The separate optional account backup above is user initiated.
- **Opt-in watched groups:** All detected WhatsApp (`com.whatsapp`) groups start **off by default**. Messages from unwatched groups are never saved.
- **72-hour auto-deletion & bounded evidence:** Raw message text in `messages` is automatically purged after 72 hours by WorkManager (`CleanupWorker`, periodic every 6 hours) and throttled resume maintenance. Unconfirmed, dismissed, rejected, and orphan `context_links` expire after 72 hours; confirmed `context_links` redact `evidence_summary` and `cue_token` after 72 hours; `card_history.source_excerpt` and `context_feedback.evidence_summary` also redact after 72 hours, keeping at most a single `<= 120`-character `source_excerpt` per card in `schedule_cards`.
- **Minimal metadata retention:** Vault items (`vault_items`) and extracted Schedule/Deadline cards (`schedule_cards`, `card_history`) keep only minimal metadata (links, filenames, schedule/deadline fields, and a single `<= 120`-character excerpt per card) until deleted by the user.
- **Immediate wipe:** **Delete all data** clears Room tables (including `context_links` and `context_feedback`), clears cached community keywords and disables the periodic refresh worker, resets capture health timestamps, clears any local crash report, and resets preferences. It does not recall words already submitted anonymously to Supabase.
- **Zero PII in release logging:** `WhatsAppNotificationListener` logs only non-PII lifecycle diagnostics guarded by `BuildConfig.DEBUG` and never logs message text, sender names, or group titles.

### Google Play Data Safety Answers (Summary)

| Question | Answer | Notes |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **Yes (optional features) — verify before Play submission** | Optional account sign-in sends an email address to Supabase; manual backup sends selected watch words and appearance settings. Community suggestions send selected words, a random `request_id` and network metadata/IP. Watch words may contain personal information despite the review warning. |
| Data collected off-device | **Optional account details, watch words and settings; optional keyword suggestions and network metadata** | Supabase receives an email address for an optional account, reviewed watch words and settings for manual backup, or separately approved keyword suggestions. Watch words can include names. Calendar export hands selected card details to the user's calendar app. |
| Data shared with third parties | **Review required** | No ad/analytics SDKs. Supabase hosts optional accounts, account backups and community keywords; calendar export passes selected card details to the user's chosen calendar app. |
| Ephemeral vs persistent storage | **Local 72h + user-controlled cards/vault; optional account backup and server queue** | Raw messages and extra context snippets purge/redact after 72h; cards/vault remain until deleted. Account backup remains until replaced or the account is deleted. Anonymous suggestions remain until developer removal; verify Supabase backup/log retention before launch. |
| Encryption in transit | **Yes (HTTPS / TLS)** | Account operations, community keyword fetch and suggestion RPC connect over `https://` (`SupabaseConnection.URL`). |
| Account / deletion mechanism | **In-app account deletion and separate local wipe; anonymous submissions cannot be recalled** | The account screen deletes the Auth user and account-owned cloud data. **Delete all data** separately wipes local app data; anonymous word submissions cannot be recalled from the app. |

### Pre-Launch Security Review of Supabase `submit_keyword_suggestions`

- **Advisor flag:** Supabase's security advisor flags `public.submit_keyword_suggestions(uuid, text[])` because it is a `SECURITY DEFINER` function callable by `anon`. This is intentional for the account-free submission flow and must be reviewed (along with upstream gateway/WAF abuse controls) before broad distribution.
- **Grants & RLS:** `public` execute is revoked and granted only to `anon, authenticated` with `set search_path = ''`. The `private` schema, `private.keyword_suggestions`, and `private.keyword_submission_limits` have RLS enabled and all privileges revoked from `public, anon, authenticated`. `public.shared_keywords` allows `SELECT` only for `anon, authenticated`.
- **Validation & idempotency:** Validates `p_request_id` non-null and 1–10 words matching `^[[:alpha:]]{3,32}$` lowercase, requires `cf-connecting-ip`, uses `pg_advisory_xact_lock`, and skips words already in `shared_keywords` or `keyword_suggestions`. A private request-ID table records successful submissions, including no-op batches, so retries do not consume another rate-limit slot. IDs expire after 24 hours and are removed on a later successful new submission; IDs attached to queued words remain until those words are removed. The separate request-ID table has a 10,000-entry cap.
- **Secrets:** Only the Supabase publishable key (`sb_publishable_...`) is present in `SupabaseConnection.kt`; no `service_role` key exists anywhere in the app or repository.

---

## 2. Google Play Policy Risks & Mitigations

Deploying Group Chaos beyond personal sideloading onto Google Play triggers several high-scrutiny Android permission policies:

### Risk 1: Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`)
- **Policy surface:** Google Play restricts apps reading notifications from other apps (User Data / Sensitive Permissions review). Reviewers check for a clear core functional need, minimal scope, and non-deceptive disclosure.
- **What Group Chaos does:**
  - `WhatsAppNotificationListener` filters strictly for `com.whatsapp` group conversations and skips non-group chats and summary notifications.
  - Groups are off by default; nothing is persisted unless the user turns a group on.
  - `FirstRunPrivacyDialog` explains notification access before the user opens Android Notification Listener settings.
- **Play Store mitigation:** Provide a short screen-recorded demo showing the user enabling Notification Access, selecting a group, and receiving local cards—plus emphasize local-first storage (only optional, off-by-default community keywords use `INTERNET`). If rejected for Play distribution, distribute via signed APK sideloading / F-Droid-style personal release.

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
# Run these commands from the project root.

# 1. Run unit tests + debug + signed minified release build, SHA-256 checksum & bundle
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease writeReleaseApkChecksum bundleRelease --console=plain

# 2. Verify release APK signature and SHA-256 checksum file
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs "app\build\outputs\apk\release\app-release.apk"
Get-Content "app\build\outputs\apk\release\app-release.apk.sha256"
(Get-FileHash "app\build\outputs\apk\release\app-release.apk" -Algorithm SHA256).Hash.ToLowerInvariant()

# 3. Verify merged release manifest permissions (INTERNET present for optional community keywords, no Calendar permission, allowBackup="false")
Select-String -Path "app\build\intermediates\merged_manifest\release\processReleaseMainManifest\AndroidManifest.xml" -Pattern "INTERNET|CALENDAR|allowBackup"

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

### Recorded Vivo Y300 (`V2416`) Baseline (`2026-12-26` → `2026-12-27`, `18h 55m` on battery)
- Command: `adb shell dumpsys batterystats --charged com.groupchaos.app` (`Start clock time: 2026-12-26-11-58-53`, `Time on battery: 18h 55m 13s`, `Discharge: 3767 mAh`, `Computed drain: 3418`)
- `UID u0a483` (`com.groupchaos.app`): `5.76 mAh` total (`0.17%` of `3418 mAh`; `fg: 12.4 mAh / 14m 26s`, `fgs: 3.44 mAh / 14h 22m`, `bg: 0.000181`, `cpu: 1.76 mAh / 52s 549ms`, `wakelock: 0.000656 mAh / 140ms`, `mobile_radio: 0.00593 mAh`, `64 packets`).

## 5. Android developer verification

Google's limited distribution account is free and intended for personal, student and hobby projects. Its registration guide requires a Google account with two-step verification, a linked payments profile and a contact email; it says no government ID is required. As checked on 26 December 2026, both the [limited distribution guide](https://developer.android.com/developer-verification/guides/limited-distribution) and [Console account guidance](https://support.google.com/android-developer-console/answer/16604405) state a limit of 50 authorized devices. Confirm current requirements in the console before relying on them.

Full distribution supports wider distribution, requires identity verification and has a one-time $25 Android Developer Console registration fee. Play Console has its own account and app requirements. See the [distribution comparison](https://developer.android.com/developer-verification/guides) and [account guidance](https://support.google.com/android-developer-console/answer/16604405).

Google describes a regional rollout beginning in 2026 and expansion in 2027. Check the applicable rules and installation experience before distributing in a particular country. Registration and accounts have not been created.

---

## 6. Google Play Internal & Closed Testing Checklist

Nothing has been uploaded or published to Google Play. Before uploading `app/build/outputs/bundle/release/app-release.aab`:

1. **Pre-submission prerequisites:**
   - Complete Android Developer / Play Console registration and verify account identity/contact details (requires user approval and registration fee if using Play Console).
   - Developer contact email (`krishnakanodia884@gmail.com`) is listed in `PRIVACY.md` and `docs/index.html`; keep your personal mobile number strictly inside private Google Play / Android Developer Console account verification and out of public repo files.
   - Host `PRIVACY.md` / `docs/index.html` at a public HTTPS URL.
   - Verify Supabase backup/log retention if keeping the optional community-keywords workflow enabled.
2. **Internal testing release (up to 100 invited testers):**
   - Upload signed `app-release.aab` (`versionCode = 1`, `versionName = "0.1.0"`) to **Testing -> Internal testing**.
   - Share the opt-in link only with trusted friends/testers and remind them never to replace the existing debug installation directly (release APK/AAB uses a different signing key).
3. **Required Play Console App Content & Permission Declarations (before closed testing / review):**
   - **Data safety:** Match Section 1 above, including optional account email and selected watch-word backup, community submissions, and IP/provider metadata.
   - **Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`):** Provide a short screen-recording showing `FirstRunPrivacyDialog`, enabling notification access, selecting one group, and viewing extracted local cards.
   - **Photo Permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`):** Justify timestamp-matching local image notices, or switch to Android Photo Picker if Play review rejects `READ_MEDIA_IMAGES`.
   - **Floating Overlay (`SYSTEM_ALERT_WINDOW`) + Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`):** Provide a screen recording showing explicit start/dismiss/hide/stop controls from the Access screen.
4. **Closed testing track (personal Play Console accounts):**
   - Promote the verified AAB from Internal testing to Closed testing, invite opted-in testers, and satisfy Google Play's active closed-testing window and feedback fixes before any production track application.

---

## 7. Play Protect Appeal Preparation Template

Never disable or advise users to bypass Google Play Protect. If testers hit an unrecognized-app block or Play Protect warning after you publish a signed `app-release.apk`, verify the local APK matches `app-release.apk.sha256` and gather the following details before submitting Google's Play Protect appeal form:

- **App name & package:** `Group Chaos` (`com.groupchaos.app`)
- **Version:** `0.1.0` (`versionCode = 1`)
- **Signing certificate SHA-256 (`apksigner verify --print-certs`):** `2bbe3eeda07af998147fe5f23ab7e92d9f2a831a1c829cbcc6d06406eda5a11d`
- **APK SHA-256 checksum:** Copy from `app/build/outputs/apk/release/app-release.apk.sha256` attached to that GitHub Release.
- **Public source & privacy URLs:** Repository URL (MIT License) and GitHub Pages `docs/index.html` / `PRIVACY.md` link.
- **Truthful functional summary:** Local-first college utility organizing opt-in WhatsApp group notifications into schedule/deadline cards on the phone, with 72-hour auto-deletion/redaction of raw text, Android system backup disabled, no ads or analytics, and internet used for optional community keywords and user-initiated account backup.

*Note: Appeal submission cannot proceed until the signed APK is published at a concrete release URL, and Google approval is not guaranteed.*

---

## 8. Pre-Publish GitHub & Secrets Audit

Before pushing to a remote or making the GitHub repository public:

1. Run `git status --short` and commit only intended files (keep `keystore.properties`, `app/group-chaos-release.jks`, `local.properties`, and any `chat_exports/` / `*.db` files excluded via `.gitignore`).
2. Verify zero tracked secrets, databases, or real chat exports exist across git history (`git log --all --stat -- "*.jks" "*.keystore" "keystore.properties" "local.properties" "*.db" "*.sqlite*"` and `git grep -I -n -E "AIza[0-9A-Za-z_-]{20,}|BEGIN (RSA|EC|PRIVATE|OPENSSH) KEY|sb_secret_|service_role"`).
3. Wire the GitHub Release URL + APK SHA-256 checksum into `docs/index.html` when publishing (developer contact email `krishnakanodia884@gmail.com` is already set in `PRIVACY.md` and `docs/index.html`; do not commit private phone numbers).
