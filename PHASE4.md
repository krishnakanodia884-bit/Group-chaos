# Phase 4: Calendar, Search, Widget and Polish

## Instructions for the coding agent
- This file replaces the "Phase 1 only" and "do not build yet" lines in `PROJECT.md`, for Phase 4 only. All other rules still apply.
- Start only after I confirm Phase 3 cards are reliable enough in daily use.
- Do one task at a time, test it on my vivo Y300, then stop. Ask before adding a library.

## Tasks
1. **Calendar:** "Add to calendar" opens a prefilled event with `ACTION_INSERT`, with no calendar permission. Disable it if the date or time is unconfirmed. If a card changes later, warn me that my calendar event may be outdated.
2. **Search:** Offline search over cards and vault, understanding simple queries like "kal ki lab" or "DBMS deadline". Show the answer with its source and time, or say nothing was found.
3. **Widget:** Today's changes and next deadlines, with "last updated". Tapping opens the card. Offer an option to hide details.
4. **Battery and performance:** Measure over a full day of normal use. Report battery and CPU use and fix the biggest costs. Idle battery drain by the app should be close to zero.
5. **Polish:** Check accessibility, large fonts, light and dark, and empty and error states.
6. **Release readiness:** Privacy explanation, first-run setup, a signed release build, and a list of Google Play policy risks (notification access, photo access, overlay). Don't publish anything.

## Done when
- Tests pass and each feature is checked on my phone.
- Updating the app keeps existing data.
- Anything untested or imperfect is listed.
