# Device testing and feedback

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
