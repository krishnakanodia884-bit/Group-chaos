# Group Chaos — Setup, Prototype & Phase 1 Delivery Guide

> See the root [README.md](../README.md) for the UI/UX design brief and [PROJECT (1).md](../PROJECT%20(1).md) for the Android Phase 1–4 scope.

## 1. Web Design Prototype (`design-prototype/`)

Built with React 19, TypeScript, Vite, Tailwind CSS v4, Radix/shadcn primitives, and Phosphor Icons (`@phosphor-icons/react`), following [DESIGN.md](./DESIGN.md). Uses fictional English and Hinglish sample data only; Phase 2 and Phase 3 views (`Today`, `Deadlines`, `Links`, `Side panel`) are clearly marked.

### Run Locally
```powershell
cd "C:\Users\Krishna Kanodia\OneDrive\Documents\group-chaos\design-prototype"
npm install
npm run dev
```

### Build & Preview
```powershell
npm run build
npm run preview
```

### Environment Variables
None required (`.env` is not used; everything runs locally with zero external API keys).

---

## 2. Phase 1 Android App (`app/`)

- **Scope:** Phase 1 only (`Messages`, `Groups`, `Access`) — `NotificationListenerService` for `com.whatsapp`, `MessagingStyle` parsing, Room storage with SHA-256 deduplication, 72-hour WorkManager cleanup, and "Delete all data".
- **Offline privacy:** Zero `INTERNET` permission, `android:allowBackup="false"`, and local TTF font bundling (`Instrument Sans`, `Source Sans 3`, `IBM Plex Mono`).

### Run Unit Tests & Build Debug APK
```powershell
cd "C:\Users\Krishna Kanodia\OneDrive\Documents\group-chaos"
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Install & Test on vivo Y300
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"
```
Verify on-device:
1. Grant Notification Access in **Access** (if greyed out for a sideloaded APK on Android 13+, open **App Info** -> 3-dot menu -> **Allow restricted settings**).
2. Confirm detected groups start **Off** in **Groups**, turn one **On**, tag a subject, and verify messages appear in **Messages**.
3. Confirm repeated notification updates do not create duplicate rows, unwatched groups are ignored, and silenced (not disabled) notifications are still captured.
