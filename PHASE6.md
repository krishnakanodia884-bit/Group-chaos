# Phase 6: Reaching More People

## Instructions for the coding agent
- Start only after the app is stable and I approve. One step at a time.
- Never try to bypass or hide from Play Protect, and never tell users to turn it off.
- Ask before publishing anything, creating accounts or paying fees.

## Steps
1. **Release build:** Signed release APK and AAB with version numbers. Keep the signing key and passwords out of Git, and remind me to back them up.
2. **GitHub:** Before making the repo public, check files and history for keys, real messages and personal data. Add a README, licence choice, privacy policy and known limits.
3. **GitHub Releases:** Attach the signed APK, its SHA-256 checksum and release notes. State clearly that Play Protect may block installing it, especially in India.
4. **Download page:** A simple page (GitHub Pages) explaining what the app reads, what stays on the phone and how to delete it.
5. **Developer verification:** Check Google's current rules. Compare limited distribution and full distribution, and tell me what each needs.
6. **Play testing:** Prepare a Play internal testing release for friends, then closed testing. List policy risks for notification, photo and overlay access.
7. **Play Protect appeal:** If it wrongly blocks the signed release, help me prepare an appeal to Google. Approval isn't guaranteed.

## Done when
- A tester can install and update the app through a supported route without losing data.
- The install instructions are honest about warnings and blocks.
- The privacy policy matches what the app really does.
