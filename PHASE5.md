# Phase 5: Learning From Use, With an Optional Backend

## Instructions for the coding agent
- Start only after Phases 3 and 4 work and I approve.
- One step at a time: test, then stop. Ask before adding libraries or services.
- `PROJECT.md` rules still apply, except where I approve a change for this phase.

## Step 1: Learn on the phone (no backend)
- Add "Important" and "Not important" buttons on messages and alerts.
- Suggest new watch words and trusted senders from my feedback. I approve each one.
- Show what was learned and let me delete or reset it.
- Never automatically hide a message only because of learned behaviour.

## Step 2: Optional Supabase backend (ask before starting)
- First give me a short plan: what is sent, why, where it is stored, for how long, and the cost.
- Use it for sign-in, settings and watch word backup, and a shared list of common English and Hinglish keywords.
- Turn on Row Level Security for every table. Never put the service role key in the app or Git.
- Do not upload messages, sender names, group names, phone numbers or photos.
- Provide "Delete my account and data".
- The app must work fully offline without signing in.
- This needs the `INTERNET` permission: ask first and update the privacy text.

## Step 3: Optional AI for unclear messages (ask separately)
- Call the AI through a Supabase Edge Function so the API key never reaches the phone.
- Off by default, per group. Show what will be sent and remove names and numbers where possible.
- Don't store or log message text on the server. Explain the AI provider's retention and training terms.
- Test against the Phase 3 held-back messages and keep it only if it clearly does better than the rules.

## Done when
- Feedback improves results on made-up test messages without hiding important ones.
- Tests show one user can't read another user's data.
- Turning the backend off leaves the app working.
