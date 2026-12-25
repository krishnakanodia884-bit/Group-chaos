# Proposed Supabase integration

Supabase is optional and off by default. Local capture, cards, filtering and search remain usable without signing in or a network connection.

## Data and retention

- Supabase Auth handles sign-in. Account identifiers and approved settings and watch words are associated with the signed-in account.
- User-approved watch-word feedback may be synced only after an explicit choice showing the exact words. Words can themselves contain personal information, so the app must allow review and deletion before upload. Sender names stay on the phone.
- A separate shared list contains curated common English and Hinglish keywords, not individual chat content. Individual feedback must not automatically become public.
- Do not upload messages, group names, sender names, phone numbers or photos. Do not send unclear messages to AI without a separate per-group opt-in and preview.
- Proposed account data retention is until the user deletes it or their account. Deletion must remove the account's settings, words and feedback. Backups and provider logs may have separate retention periods that need confirmation for the chosen Supabase plan before launch.

## Access and testing

Enable row-level security and restrict every user-owned table to its authenticated owner. Use a publishable key in the app with least-privilege grants. Keep service-role keys in server-side secret storage and out of the APK and repository. Test that each account is denied access to another account's data, and test offline operation and account deletion.

The implementation needs internet permission and an updated in-app privacy explanation. Sync should be opt-in, retry safely and expose errors without blocking local use. The optional AI step needs a separate provider decision, cost estimate and verification of retention and training terms before sending any message.

## Cost

Supabase's free tier currently lists two active projects, a 500 MB database per project and 50,000 monthly active users. Low-activity free projects may pause. Paid plans and usage beyond included limits can incur charges. Confirm the selected organization's current terms and spending controls before enabling billing.

Sources: [Supabase pricing](https://supabase.com/pricing), [free project pausing](https://supabase.com/docs/guides/platform/free-project-pausing), [API key security](https://supabase.com/docs/guides/getting-started/api-keys), [row-level security](https://supabase.com/docs/guides/database/postgres/row-level-security).
