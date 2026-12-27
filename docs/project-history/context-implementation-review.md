# Context implementation review

Reviewed the working tree on 2026-12-26 against `CONTEXT_AND_CORRECTIONS_PLAN.md` in this folder. This is a review of the implementation, not an approval to release it.

## Result

**The requested context workflow is not complete.** A fresh debug build and the project's 142 unit tests passed. An independently authored repository-level test set produced one pass and three failures. A release APK and AAB also built; the APK signature verified. The AAB's JAR verification succeeded with self-signed-certificate and archive-format warnings. No device was connected for runtime verification.

The exact fictional conversation “there is a class” / “in academic” / “no in admin” produced one Needs Review card suggesting Admin; its locally stored evidence included the three relevant text fragments. This does not establish reliability for different conversations.

## Findings to address

### 1. Confirmed context links retain additional message excerpts after 72 hours

`ContextLinkEntity.evidenceSummary` stores a separate excerpt for each link. `ContextLinkDao.deleteExpired` explicitly retains links in the `CONFIRMED` state when attached to a card. In the independent test, confirming the three-message suggestion and running cleanup after 73 hours left **two context-link excerpts** behind. Separate excerpts can exceed the context plan's total 120-character source-excerpt budget per card, and short excerpts can be complete message text.

Relevant locations: `app/src/main/java/com/groupchaos/app/data/db/Entities.kt` (`ContextLinkEntity`), `app/src/main/java/com/groupchaos/app/data/db/Daos.kt` (`deleteExpired`), and `app/src/main/java/com/groupchaos/app/data/MessageRepository.kt` (`deleteExpiredMessages`).

Required outcome: settle how links and card history retain bounded evidence, remove or redact extra message text when its retention period expires, preserve cards and user actions, and test confirmed as well as unconfirmed links and delete-all.

### 2. A location can be attached to the wrong event

Independent example: “There is a class” → “In Academic” → “There is a lab” → “In Admin.” The existing class review card's venue changed from Academic to Admin even though the last message could refer to the lab. The ambiguity guards in `LocalContextEngine.kt` around `matchingInFlight` do not consider an in-flight review card competing with a separate uncarded provisional event.

Required outcome: preserve distinct candidate events and present the ambiguity for review or avoid linking. Add tests for multiple events, interleaving, same/different senders and unrelated follow-ups.

### 3. A confirmed card can be cancelled without review

Independent example: a user confirms “Physics class tomorrow at 10 am in LT-2”; another message says “Physics class is cancelled.” The test observed the confirmed card change directly to `CANCELLED`. `MessageRepository.reconcileMessageIntoCardsLocked` gives the standalone reconciler precedence, and `CardReconciler.applyUpdateToExistingCard` permits changes unless a field is marked as manually edited.

Required outcome: preserve confirmed cards when an incoming message conflicts, create a reviewable proposal and retain the ability to approve, edit, dismiss and undo. Test cancellation and date/time/venue changes through the full repository path.

### 4. Holdout scores do not establish that the correct messages were linked

The link evaluator in `ContextHoldoutMeasurementTest.kt` counts a positive thread as linked when `allThreadLinks.isNotEmpty()` or a conflict review exists. The fixtures' `supportingMessageIndices` are checked for validity but are not compared against the source/root messages of the produced links. The reported link precision can therefore count a link to the wrong same-group message as correct. The independent competing-events example above illustrates why this matters.

The 38-thread holdout run reported link precision 100%, recall 88.46%, field precision 98.84% and field recall 90.43%; it also listed three missed updates and nine field discrepancies. Treat those numbers as results of the current scoring procedure, not verified real-world accuracy. The untracked holdout file and lack of version history also do not establish that the set was frozen before tuning.

Required outcome: score actual source/root relationships against the fixture's expected supporting message IDs, use an independently frozen whole-thread holdout, and report all misses, wrong links and field errors.

### 5. Release documentation contradicts the app's current network behavior

`RELEASE_READINESS.md` says internet permission is removed and describes the app as 100% offline. `app/src/main/AndroidManifest.xml` requests `INTERNET`, and the app has an optional Supabase community-keyword workflow. `PRIVACY.md` describes the current workflow more accurately. The release report and any distribution/data-safety statements must be updated and reviewed before publishing.

## How the independent checks were run

The extra tests and Gradle init script were kept outside the project working tree:

- `C:/temp/group-chaos-review-tests/IndependentContextSafetyTest.kt`
- `C:/temp/group-chaos-independent-review-init.gradle`

Run from the repository root:

```powershell
.\gradlew.bat --init-script 'C:\temp\group-chaos-independent-review-init.gradle' :app:testDebugUnitTest --tests 'com.groupchaos.app.cards.IndependentContextSafetyTest' --console=plain
```

The latest run had four tests: the original three-message example passed and the three checks above failed. The test build directory is temporary and separate from the app's normal build directory.

## Verification limits

- No phone was connected, so the installed phone version, real notification capture, UI, offline operation and device-specific behavior were not verified in this review.
- Superpowers was not connected as an installed plugin. Its locally available verification and code-review instructions were consulted, and an independent reviewer inspected the code. Connect the plugin to invoke it as an installed plugin.
- Supabase's security advisor flags the intentionally public security-definer submission function. Anonymous clients could read the curated list but lacked privileges to edit it or access the private schema in the read-only privilege checks. This is not a complete abuse-resistance or penetration test.
- The code remains staged, unstaged and untracked in the user's working tree; this review did not commit or change the implementation.
