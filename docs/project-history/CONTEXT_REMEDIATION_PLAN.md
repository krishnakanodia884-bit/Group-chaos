# Group Chaos: plan to resolve the context review findings

Read this plan together with `CONTEXT_AND_CORRECTIONS_PLAN.md`, `PHASE3.md`, `PHASE5.md`, `../../PRIVACY.md`, and `context-implementation-review.md`. It describes work to do; it does not claim the fixes are already implemented.

## Goal and non-negotiable behavior

Make multi-message context suggestions safe and verifiable while preserving the app's local-first behavior. For example:

1. A: “There is a class.”
2. B: “In academic.”
3. A: “No, in admin.”

The app may suggest **Class · Admin** in Updates, marked **Needs review**, with source evidence. It must not silently change a confirmed update, join messages from different groups, invent missing details, or upload chats. Users must be able to review, edit, dismiss, apply to a candidate and undo where applicable.

Keep existing user data, the 72-hour raw-message retention policy, offline functionality and the separately approved community-keyword sharing flow. Do not add AI or send messages to a server. The user separately deferred account backup; it is not required for these fixes.

## Baseline established by the review

- A clean debug build and the project's **142 tests passed** on 2026-12-26. The release APK and AAB also built. These results are historical evidence, not a substitute for running tests after changes.
- Four independent synthetic tests were run against the repository. The original three-person example passed. Three tests failed: expired confirmed context excerpts remain; a venue is attached to the wrong competing event; and a confirmed class is silently cancelled.
- The independent test source is currently at `C:/temp/group-chaos-review-tests/IndependentContextSafetyTest.kt`, with init script `C:/temp/group-chaos-independent-review-init.gradle`. These are temporary files and may disappear. Recreate the tests in the repository before relying on them; do not make the final suite depend on those paths.
- No phone was connected for that review. Superpowers was not connected as an installed plugin; its locally available review and verification instructions were consulted. Do not claim that an installed plugin or device test ran unless it actually does.

## Work sequence

### 1. Preserve the regressions as meaningful tests

1. Add repository-level regression tests with made-up messages for the three failures below, plus the original three-person example. Use isolated in-memory Room databases. Assert the data and visible state, not private implementation details.
2. Before making the fixes, run each regression and record the expected failures. After implementation, rerun them and record the passing result. Do not delete or weaken existing coverage to make the suite green.
3. Add tests for empty or missing sender, different groups, intervening messages, long gaps, exact window boundaries, equal timestamps, out-of-order arrival, repeated notifications and imports.
4. Treat `PHASE3.md`'s original held-back fixtures as existing regression tests. Do not rewrite their expected outcomes solely to make new logic pass.

## Fix A: limit retained context evidence

**Observed:** `ContextLinkEntity` contains `evidenceSummary` and cue data. `ContextLinkDao.deleteExpired` exempts confirmed links attached to cards. After a card was confirmed and cleanup ran at 73 hours, two extra context excerpts remained. Each link can store up to 120 characters, so multiple links can bypass the plan's **total 120-character source-excerpt budget per card**.

**Relevant files:** `app/src/main/java/com/groupchaos/app/data/db/Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `app/src/main/java/com/groupchaos/app/data/MessageRepository.kt`, and `app/src/main/java/com/groupchaos/app/ui/CardScreensComponents.kt`.

1. Map every persisted copy of source-derived text: message text, card source excerpt, card history, context-link evidence, cue tokens and context feedback. Distinguish event values and user-entered content from copied message text. Do not assume limiting each row to 120 characters enforces the per-card budget.
2. Design a single bounded evidence policy consistent with the context plan and `PRIVACY.md`. Full raw messages remain in Room only for the existing 72-hour window. After expiry, remove or redact extra context-derived excerpts and cue text that would retain full messages or exceed the 120-character per-card source-excerpt budget. Keep the card, user-entered values, status, and non-text association/history needed for safe behavior.
3. Use a transaction for cleanup so message expiry and evidence cleanup cannot leave an inconsistent state. Ensure confirmed, dismissed, rejected and unconfirmed links are covered. Ensure delete-all clears the new local data. If storage changes are necessary, use a Room migration, export the schema and test migration from version 12 with existing rows; never wipe or destructively recreate the user's database.
4. Update source/evidence UI for expired or truncated evidence: clearly show when a source is unavailable; do not fabricate content. Ensure confirmation, edit, merge and undo still work after source expiry.
5. Check that feedback learning remains local and does not retain unbounded raw text or cause messages to be hidden solely from learned behavior. Update the privacy explanation if the retention design changes.

**Acceptance tests:** confirm a card, advance the clock past 72 hours, run cleanup and verify raw messages and extra context text are removed/redacted while the card and user decisions remain. Repeat for unconfirmed, rejected and dismissed links, multiple links to the same card, boundary times, restarts, a migration from v12 and delete-all. Verify the total retained source excerpt per card does not exceed 120 characters.

## Fix B: handle competing events before selecting a target

**Observed:** “There is a class” → “In Academic” → “There is a lab” → “In Admin” changed the class review card from Academic to Admin even though the final location could refer to the lab. The ambiguity checks around `matchingInFlight` in `LocalContextEngine.kt` do not cover an in-flight review card competing with another uncarded provisional event.

1. Build the candidate set across all relevant in-flight cards, active cards and uncarded provisional events before selecting a target. Deduplicate representations of the same event using stable IDs and source relationships; do not collapse genuinely different events.
2. If multiple distinct events could match, keep existing values unchanged and create an ambiguous review suggestion with candidate targets, or leave the message unresolved if there is insufficient evidence. Do not infer authority merely from sender name or message order.
3. Preserve same-group isolation and the bounded time/message window. Treat missing messages, missing sender, equal timestamps and delayed arrival as uncertainty; never infer reply metadata that was not captured.
4. Make the proposed location and any previous location visible for review, within the evidence retention limits in Fix A. Replays and imports must not generate duplicate review cards.

**Acceptance tests:** the four-message example must leave the class suggestion's Academic location unchanged and require an explicit choice or remain unresolved. Add independent positive and negative cases for class versus lab, two classes, different groups, multiple senders, harmless and unrelated interruptions, explicit corrections, missing context, delayed order and repeated notifications. Verify that a genuinely unambiguous same-event correction is still offered for review.

## Fix C: review conflicts to confirmed cards

**Observed:** after a user confirmed “Physics class tomorrow at 10 am in LT-2,” a later “Physics class is cancelled” changed the confirmed card to `CANCELLED` without review. Standalone extraction runs before context processing, and `CardReconciler.applyUpdateToExistingCard` protects fields marked edited but can change other fields of a confirmed card.

1. Define a consistent conflict policy for both standalone extraction and multi-message context. A conflicting cancellation or change to the date, time, venue or status of a confirmed card must not overwrite it before the user approves the proposal. Preserve existing stronger protection for manually edited fields.
2. Create a review card or equivalent proposal with the old and proposed values, source evidence, and candidate target(s). Avoid duplicate proposals during replay, import and re-evaluation.
3. Ensure user approval applies the correct proposal, records old and new values, and can be undone. Dismissal must leave the original unchanged. No cross-group update is allowed.
4. Review existing Phase 3 behavior and tests: distinguish safe creation or filling an empty field from a **conflicting change**. Document any deliberate behavior change; do not simply weaken old tests or disable reconciliation.

**Acceptance tests:** repeat the confirmed-class cancellation scenario and verify the original remains confirmed until approval. Add separate date, time, venue and status conflicts, user-edited fields, ambiguous candidates, late messages, duplicate delivery, approval, dismissal and undo. Confirm that no user-edited value is silently changed and that the previous Phase 3 suite has no unexplained regression.

## Fix D: make the evaluation measure the correct links

**Observed:** the holdout evaluator counts `allThreadLinks.isNotEmpty()` as a successful link without checking the expected `supportingMessageIndices`. This can award credit for linking the wrong messages in the correct group.

1. Map each fixture's expected supporting message indices to the actual message identities/hashes produced by the repository. Compare them with the source and root IDs of the links or equivalent evidence for each expected event. Count a wrong association as a false positive and a missed expected association as a false negative; don't count an arbitrary same-group link as correct.
2. Define scoring for multiple valid targets, unresolved ambiguity, intentionally blank fields, review versus confirmed states, duplicates, and user actions. Test the evaluator itself with deliberately wrong links so a broken scorer fails.
3. Record link precision/recall and field precision/recall with TP, FP and FN counts. Separately list missed updates, wrong links, wrong locations/times, unnecessary review prompts, cross-group links, silent overwrites and false confirmed updates.
4. Preserve the existing Phase 3 holdout. Prepare a **new independent whole-thread holdout** if the existing context holdout was used for tuning or cannot be shown to have been frozen beforehand. Freeze its provenance before evaluating, keep it separate from tuning and validation, and avoid changing rules against individual holdout cases. Do not claim real-world accuracy from fictional examples.

**Acceptance tests:** a deliberately wrong same-group link must be scored as wrong, not TP. The original example, competing-event regression and negative cases must be represented. Apply the context plan's proposed 85% precision/recall gates to the corrected scorer; report whether each gate passes and report every safety violation separately.

## Fix E: reconcile release and privacy documentation

`RELEASE_READINESS.md` currently says the app has no internet access, while the manifest requests `INTERNET` for optional community keywords. Review the current implementation and update the release report, release notes, in-app disclosures and any data-safety answers so they agree.

Explain the optional download of the curated list; that only explicitly selected words and a random request ID are sent for review; that words may contain names; that an IP address is retained for rate limiting according to the actual cleanup policy; and that users cannot recall a submitted anonymous word through the app. Verify the actual provider backup/log retention before making specific promises. Preserve the statement that raw chats, sender and group names are not submitted by this flow.

Review the intentionally public security-definer submission function and its rate limits before broad distribution; Supabase's advisor flags the public function. Check grants, row-level security, validation, retry/idempotency and practical abuse controls. Do not put a service-role key in the app or repository. Do not publish, create accounts or pay fees without the user's approval.

## Final verification

Run fresh commands and record exit codes and counts. If OneDrive blocks build output, use a temporary Gradle build directory without changing user data.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain
.\gradlew.bat :app:assembleRelease :app:bundleRelease --console=plain
```

Then verify the release APK signature using the installed Android SDK `apksigner`; report AAB signature warnings separately. Run the new regression tests, migration tests, corrected context holdout and existing Phase 3 holdout. Report exact counts and any misses rather than claiming completion from a green build alone.

On a connected target phone, test with made-up messages: original three-message correction; competing class/lab; confirmed-card cancellation; review/edit/dismiss/undo; 72-hour cleanup using a safe test mechanism; and offline operation. Verify the app update uses the same signing key and retains existing data. If a phone is unavailable or the user defers testing, state that clearly instead of claiming device verification.

Finally, request an independent code review of the actual staged, unstaged and untracked changes. Superpowers can be used if it is connected; otherwise state that limitation and identify any locally followed instructions. Do not claim the work is complete until every required check has evidence and the three independently reproduced regressions are fixed.
