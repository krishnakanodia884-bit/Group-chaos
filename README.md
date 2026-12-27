# Group Chaos: UI/UX Design Brief

## Role
Act as a world-class product designer and senior frontend engineer.

## Product
An Android app that turns noisy college WhatsApp groups into clear, actionable updates: class shifts, venues, deadlines and links. The user checks it quickly between classes, so the most urgent change must be obvious within seconds. Read `PROJECT.md` for scope and limits.

## Approach
1. **Web prototype** in `design-prototype/` (React, TypeScript, Vite, Tailwind, shadcn/ui) to settle the design.
2. **Port to the Android app** in Jetpack Compose and Material 3, only after I approve the prototype.

Do not replace or break the Kotlin app. React and shadcn/ui stay inside `design-prototype/`.

## Step 1: Design first (no code yet)
- Use the **UI/UX Pro Max** skill to generate a complete design system. If it isn't installed, tell me before continuing.
- Use **Frontend Design** principles to establish a distinctive visual identity.
- Write `design-prototype/DESIGN.md` covering colors (light and dark), typography, spacing, corner radius, icons, motion, and the component architecture with each component's states.
- **Stop and wait for my approval.**

## Screens
- **Today:** schedule and venue changes, showing old and new values.
- **Deadlines:** sorted by urgency.
- **Links:** searchable links and file notices.
- **Groups:** watch switch, subject tag, "last captured at".
- **Setup:** permissions and capture health.
- **Side panel:** the floating tab view described in `PROJECT.md`.

Features not yet built in the Android app must be marked as future designs.

## Step 2: Build
- Premium, production-quality interface that avoids generic AI website aesthetics.
- Professional typography, carefully chosen colors, consistent spacing.
- Reusable, typed React components, using shadcn/ui where appropriate.
- Purposeful micro-interactions that respect reduced-motion settings.
- Fully responsive, designed for mobile first.
- Every button and interaction works. No dead controls.
- Include empty, loading, error and permission-denied states.
- Accessibility: WCAG 2.2 AA contrast, keyboard support, visible focus, labels, touch targets of at least 48px.
- Made-up English and Hinglish sample data only. Never use real chats.

## Step 3: Verify
- Use **Playwright** to open the running app and test every interaction.
- Take screenshots at 360×800, 412×915 and 1440×900, in light and dark.
- Review them, list the visual problems, fix them and capture again.
- Show me the final screenshots and anything still imperfect.

## Step 4: Android port (after approval)
- Turn the design tokens into a Compose theme and rebuild the components natively.
- Keep existing capture, storage and privacy behaviour unchanged.
- Test on my vivo Y300. Playwright cannot test the native app, so use Compose UI tests and phone screenshots.

## Priorities
Visual quality, usability, accessibility and maintainability.

## Android build and calendar check

Do not run `connectedDebugAndroidTest` against a phone containing data you need: on 26 December 2026 that task uninstalled this app and removed its local data. See `TESTING_AND_FEEDBACK.md` for the direct instrumentation procedure tested afterward.

Use JDK 21 and the Android SDK with platform 37, minor API level 2. Set `sdk.dir` in `local.properties` to your SDK folder. From the project root in PowerShell, run

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices -l
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

Use the same signing key as the installed app to keep its data. If Android rejects the update because the signatures differ, stop and use a build signed with the original key.

For signed release artifacts, configure the existing `keystore.properties` and run `.\gradlew.bat assembleRelease bundleRelease`. The APK is in `app/build/outputs/apk/release/` and the app bundle is in `app/build/outputs/bundle/release/`. Back up the release keystore and its passwords securely. An AAB is intended for app distribution services and cannot be installed directly like an APK.

The installed debug build and the release build use different signing keys. Keep the debug installation and its data until a data-preserving migration is available.

On the vivo Y300, use a made-up test card in a watched group.

1. Check that a card with an unclear time such as “2 baje” has a disabled calendar button. Edit it to a confirmed date and time.
2. Tap **Add to calendar** and check the title, start time and venue. Cancel the editor and check that the app offers **New calendar event**.
3. Open the editor again and save the event. Change the card’s time in Group Chaos. Check for **Calendar event may be outdated** and the new time.
4. Check the saved event in your calendar app before creating another. Group Chaos opens a new event form and cannot tell whether you saved it.
