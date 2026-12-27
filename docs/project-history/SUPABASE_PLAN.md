# Proposed Supabase integration

Supabase is optional and off by default. Local capture, cards, filtering and search remain usable without signing in or a network connection.

## Data and retention

- Optional manual backup uses Supabase Auth with email and password to associate reviewed watch words and appearance/widget settings with an account. Sign-in is held in memory while the account screen is open; there is no automatic sync.
- User-approved watch-word feedback may be synced only after an explicit choice showing the exact words. Words can themselves contain personal information, so the app must allow review and deletion before upload. Sender names stay on the phone.
- A separate shared list contains curated common English and Hinglish keywords, not individual chat content. Individual feedback must not automatically become public.
- Do not upload messages, group names, sender names, phone numbers or photos. Do not send unclear messages to AI without a separate per-group opt-in and preview.
- Account backup data remains until replaced or the user deletes their account. Account deletion removes account-owned settings, words and feedback; anonymous community submissions are separate. Provider backups and logs may have separate retention periods that need confirmation for the chosen Supabase plan before launch.

## Access and testing

Enable row-level security and restrict every user-owned table to its authenticated owner. Use a publishable key in the app with least-privilege grants. Keep service-role keys in server-side secret storage and out of the APK and repository. Test that each account is denied access to another account's data, and test offline operation and account deletion.

The implementation needs internet permission and an updated in-app privacy explanation. Sync should be opt-in, retry safely and expose errors without blocking local use. The optional AI step needs a separate provider decision, cost estimate and verification of retention and training terms before sending any message.

## Shared keyword improvement

- The app should identify possible keywords locally from messages a user marks important; users do not directly edit the shared list.
- Before any candidate words are uploaded, show the exact words and let the user explicitly approve or remove each one. Words may include names or other personal information. Never upload the source message or its sender, group or chat links.
- Approved candidates are submitted privately for the developer to review. They do not become shared keywords automatically. The developer curates the public list, which the app can download and cache for offline use without requiring sign-in.
- The private submission queue accepts at most 10 individual words per request, with per-network, global daily and queue-size limits. A network address is kept for a one-hour rate-limit window and expired entries are cleaned on the next successful new submission. Request IDs are kept in a separate capped table for at least 24 hours and cleaned on a later successful new submission; IDs attached to queued words remain until the developer deletes them. No message, sender, group or link is sent. Suggestions remain in the queue until the developer deletes them. The submission endpoint is anonymous, so a user cannot retrieve or delete a particular submission afterwards; the review screen makes this clear before sending.

## Cost

Supabase's free tier currently lists two active projects, a 500 MB database per project and 50,000 monthly active users. Low-activity free projects may pause. Paid plans and usage beyond included limits can incur charges. Confirm the selected organization's current terms and spending controls before enabling billing.

Sources: [Supabase pricing](https://supabase.com/pricing), [free project pausing](https://supabase.com/docs/guides/platform/free-project-pausing), [API key security](https://supabase.com/docs/guides/getting-started/api-keys), [row-level security](https://supabase.com/docs/guides/database/postgres/row-level-security).
