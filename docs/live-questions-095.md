# Opt-in live questions — 0.10.71

Enable Cloud questions for Nth Nota AI in Settings → Search & Nth Nota AI or on Ask Nota. The switch defaults off and is excluded from backups and presets. Existing explicit choices survive upgrades. Typing prepares a draft. Send starts the request. Turning consent off, tapping Stop or leaving the screen cancels the request and discards late answers.

## Schedules and battery tests

- For an upcoming game, ask “Who do the Buffalo Bills play next?” Include the city and league when a nickname is ambiguous. Nota checks for a search result with a source, a team reference and a date of today or later. It rejects responses marked canceled, postponed or completed. Check the opponent, local start time and any last-minute changes on the linked schedule.
- For a measured battery result, ask “How long did the Pixel 10 last in a battery test?” Check the model, duration and workload in the cited review. A browsing test and a video test can produce very different results.
- Both questions use the existing Nota web search service. The launcher no longer requests a separate sports catalog or downloads review pages. Search coverage varies. The app checks response fields and HTTPS links but cannot independently verify each claim on a cited page.

## Data and privacy

The gateway receives the question and may receive recent cloud turns and time zone. Search services can receive search terms or public URLs. Current launcher setting values are supplied for launcher questions. Direct requests for other features include scoped news feeds and Wikipedia. See the [privacy policy](privacy.html) for details.

## Checks

The Android live suite uses controlled responses. It covers dated schedules, cancellations, ambiguous teams, stale dates, missing sources, battery conditions, consent, cancellation, offline commands and opening links. These tests do not establish live provider coverage.

## Phone tests

1. With consent off, send the Bills question. Expect guidance on enabling cloud questions. “Turn off tilt” should still work.
2. Enable cloud questions and repeat the Bills question. Compare the answer with the linked schedule. Try “Who do the Giants play next?” and then specify a league.
3. Ask the Pixel battery question. Compare the exact model and test conditions against the cited review. If evidence is missing, expect an explanation that the result could not be verified.
4. Start a reply and tap Stop, switch consent off, leave the page or put the app in the background. A late reply should not replace the screen.
5. Try offline. Expect a clear unavailable message while local launcher commands keep working.
