# Opt-in live questions — 1.0.0

Enable Cloud questions for Nth Nota AI in Settings → Search & Nth Nota AI or on Ask Nota. The switch defaults off and is excluded from backups and presets. The audience check requires fresh consent when upgrading from earlier builds. Typing prepares a draft. Send starts the request. Turning consent off, tapping Stop or leaving the screen cancels the request and discards late answers.

## Age and consent

Both switches use the same local choice. Unknown age, under 13 and missing consent block cloud AI. The age band stays on this Android profile. The launcher does not verify a parent’s identity or read Family Link data. Weather cards have separate permission and consent.

Teen help asks for parent or guardian permission and handles a limited set of educational topics. The launcher sends a standard topic prompt through the writing endpoint. The words typed, conversation, settings and web links stay out of that request. Unsafe and unsupported inputs get a local response. Replies are screened locally. This filter cannot guarantee safe answers. Report concerns with the Report button. The chat may still be saved locally or included in a full desktop backup.

The Worker excludes Gemini across Desktop chat, writing, search and page reading. Desktop identifies itself by its existing User-Agent and the explicit X-Nth-Client header. This is routing information, not authentication.

## Adult schedules and battery tests

- For an upcoming game, ask “Who do the Buffalo Bills play next?” Include the city and league when a nickname is ambiguous. Nota checks for a search result with a source, a team reference and a date of today or later. It rejects responses marked canceled, postponed or completed. Check the opponent, local start time and any last-minute changes on the linked schedule.
- For a measured battery result, ask “How long did the Pixel 10 last in a battery test?” Check the model, duration and workload in the cited review. A browsing test and a video test can produce very different results.
- Both questions use the existing Nota web search service. The launcher no longer requests a separate sports catalog or downloads review pages. Search coverage varies. The app checks response fields and HTTPS links but cannot independently verify each claim on a cited page.

## Data and privacy

For adults, the gateway receives the question and may receive recent cloud turns and time zone. Search services can receive search terms or public URLs. Current launcher setting values are supplied for launcher questions. Direct requests for other features include scoped news feeds and Wikipedia. See the [privacy policy](privacy.html) for details.

## Checks

The Android live suite uses controlled responses. It covers dated schedules, cancellations, ambiguous teams, stale dates, missing sources, battery conditions, consent, cancellation, offline commands and opening links. These tests do not establish live provider coverage.

## Phone tests

1. With consent off, send the Bills question. Expect guidance on enabling cloud questions. “Turn off tilt” should still work.
2. Enable cloud questions and repeat the Bills question. Compare the answer with the linked schedule. Try “Who do the Giants play next?” and then specify a league.
3. Ask the Pixel battery question. Compare the exact model and test conditions against the cited review. If evidence is missing, expect an explanation that the result could not be verified.
4. Start a reply and tap Stop, switch consent off, leave the page or put the app in the background. A late reply should not replace the screen.
5. Try offline. Expect a clear unavailable message while local launcher commands keep working.
