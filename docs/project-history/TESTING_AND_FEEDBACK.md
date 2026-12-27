# Device testing and feedback

## Device-test safety

On the Vivo Y300, the Gradle `connectedDebugAndroidTest` task uninstalled the tested app after running on 2026-12-26. That removed the existing local app data. Do not use that task on an installation whose data matters. The debug APK must use the same signing key as the installed app; do not uninstall the app to fix a signing mismatch.

For the synthetic instrumentation suite, build the APKs without running the connected task, install only the test APK, and invoke the runner directly. Keep the phone unlocked. The suite uses in-memory data and callbacks; the optional cloud integration test skips unless disposable test-account arguments are supplied.

```powershell
.\gradlew.bat assembleDebug assembleDebugAndroidTest
adb install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -r com.groupchaos.app.test/androidx.test.runner.AndroidJUnitRunner
```

On 2026-12-26, invoking this runner directly left a separate sentinel file and the app installation time unchanged. This does not prove every future test is safe: inspect new tests before running them, and keep an exported backup of important data.

Use a test group and made-up messages. Do not include real chat text, names, phone numbers, group names, links, screenshots of chats or photos in feedback.

## Device checklist

Record the phone model, Android version, app version and date. Mark each item passed, failed or untested.

- Enable notification access and watch a test group. Confirm a new notification appears once in the app.
- Turn watching off for another group and confirm its messages are not saved.
- Restart the phone. Confirm notification access and watched-group settings remain, then check capture again.
- Check a silenced notification and record whether it is captured. A WhatsApp-muted conversation may produce no notification.
- Deny optional photo and overlay permissions and confirm the rest of the app remains usable.
- Enable the optional side panel, open and dismiss it, and check that typing in WhatsApp still works. Turn it off after testing.
- Check the widget, its hide-details control, and whether a card opens from its row.
- Test calendar export with an invented card and review the prefilled event.
- Use the device normally for a full day. Record battery and CPU statistics using the measurement procedure in RELEASE_READINESS.md.
- Update over a build signed with the same key. Confirm groups, vault items, cards and settings remain.

## Feedback form

- App version and phone model
- Android version
- Issue type: missed message, wrong card, capture, calendar, widget or other
- Steps using invented example text
- What you expected and what happened
- Approximate time and whether notification access was enabled
- Reproducible every time, sometimes or once

The tester chooses whether to share the form. Remove any identifying details before sharing it.

## Maintenance after WhatsApp or Android updates

- Re-run the device checklist and compare notification capture with the test group.
- Run `testDebugUnitTest`, build debug and signed release variants, and inspect manifest permissions.
- Review library updates, signing-key availability and the current Play policies before a release.
- Verify upgrade migrations with existing data and update release notes.
