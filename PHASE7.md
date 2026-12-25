# Phase 7: Reliability, Feedback and Maintenance (WhatsApp only)

## Instructions for the coding agent
- One task at a time: test, then stop. `PROJECT.md` rules still apply.
- Ask before adding libraries or services. Don't upload anything without my approval.
- Tasks 1 and 2 should be done now, not left until the end.

## Tasks
1. **Known bugs:** Check that these are fixed, with tests: normal "added/removed" messages being hidden, and deleted vault items returning.
2. **Git:** Set up the repository and `.gitignore`, and check that no keys, databases or real messages are committed.
3. **Design:** Follow `README.md`, then apply the approved design to the Android app.
4. **Device testing:** A checklist for vivo and friends' phones: background capture, restart, silent groups, permissions and battery.
5. **Feedback:** A short form for missed messages, wrong cards and suggestions. Ask testers not to paste real messages.
6. **Error reports:** Local crash log with no message text, sender or group names. The tester chooses whether to share it.
7. **Backup and restore:** Export cards, vault and settings to a file the user chooses. Warn that it is private, and test restoring it.
8. **Upgrade testing:** Confirm each release keeps data from earlier versions.
9. **Maintenance:** A checklist to rerun after WhatsApp or Android updates, plus a changelog and dependency review.

## Done when
- Each task is tested, and anything untested is listed.
- A tester can report a problem without exposing group chats.

## Not included
Discord, Telegram and Gmail belong to part 2.
