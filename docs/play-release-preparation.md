# Google Play preparation

Use the [Console worksheet](play-console-review.md) for the Data safety review, accessibility recording and final owner checks.

## 0.10.63 About and legal information

- About → Legal & privacy includes an offline privacy policy, original-work copyright/license, third-party notices and the full Apache 2.0 license.
- The [public privacy policy](https://bdredenbach.github.io/Nth-Desktop-3D/privacy.html) is hosted from the gh-pages branch. Keep both HTML files there identical to docs/privacy.html.
- Keep docs/licenses/PRIVACY.txt and docs/privacy.html in sync. Review actual deployed AI provider list, retention settings and privacy contact before launch. Do not claim no data collection: weather and cloud questions transmit data.
- Confirm commercial rights for every scene/asset and service. Use a dedicated WeatherAPI.com key for this app and verify live conditions and provider attribution before release. Preserve Apache and CC0 notices.
- Review AccessibilityService declaration and prominent disclosure/consent (including alternative permission entry points), notification listener, calendar and approximate location, AI-generated-content reporting, Data safety, content rating and target SDK requirements. Review Google Discover compatibility and store policy; do not ship a debuggable production variant.
- Verify production AI gateway quotas, provider permissions and retention; switch NOTA_TESTING_MODE off for public traffic and retain FREE_ONLY_CONFIRMED=yes unless deliberately changing billing safeguards. Do not expose provider secrets.
- Build, inspect merged manifest and run Android device tests before signing a production AAB. Keep R2 test signing distinct from production upload signing. No key or signing workflow changes in this commit.

## 0.10.64 SDK and consent preparation

- Main app, fixture and companion compile/target API 36; AGP 8.10.1 uses the existing Gradle 8.11.1 wrapper. Production signing remains separate.
- Preserve custom Back handling with the documented temporary predictive-back opt-out. The launcher already manages system-bar/cutout/IME insets and explicitly opts into edge-to-edge layout; verify on API 36 and 37, in portrait and landscape.
- The setup gesture permission entry point now shows a dedicated affirmative consent dialog before system settings. Existing Android grants require app consent before executing global actions. Consent is not exported in desktop backups. Users can decline and continue setup.
- A separate setup-consent test phase is available. Existing failed tests are not skipped or marked successful. See docs/regression-triage-01064.md.

## 0.10.65 regression repairs

- Embedded CrystalCards start paused until activated by the foreground desktop; rebuilding under a panel cannot leave them logically unpaused. Replacing panels keeps the desktop modal rather than briefly reactivating observers. Card test now checks rebuilding while covered and resuming after close.
- Scene light sliders were present but the old smoke lookup matched caption TextViews before the SeekBars. Match stable control tags inside the editor, assert visible/enabled SeekBars, accessibility labels and saved values; retain corner cycling, apply, backup, restore and pixel animation assertions.
- These are source changes, not a passing regression claim. Drawer/Nota timeouts, remaining emulator crashes and any unresolved native card drag/resize failures require separate verification.

## Release evidence for 0.10.66 (10181)

The ordinary Android build now creates and validates an unsigned AAB. Download the
bundle and verification report together and retain the commit and artifact ID.
The artifact for commit `16661fb` is
[16600219495](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/48937127978/artifacts/16600219495).
Its AAB SHA-256 is `5d6094394262603a21f5fbf8712e406bc4eb645c2ea2bd7aacecbba91f3b5297`.
Signing will change that checksum.

The bundle passed bundletool validation. Its base module declares
`com.nth.desktop3d`, minimum SDK 26 and target SDK 36. The release is
non-debuggable and contains no native shared libraries. All five legal text
assets match the source files byte for byte.

| Merged permission | Purpose to verify in the release |
| --- | --- |
| INTERNET | Online weather, opt-in cloud answers and feed requests |
| ACCESS_COARSE_LOCATION | Optional approximate location for weather |
| READ_CALENDAR | Upcoming events in the calendar card |
| BIND_APPWIDGET | Android widget hosting and system-mediated binding |
| REQUEST_DELETE_PACKAGES | Android confirmation when the user requests an uninstall |

The accessibility and media listener services also declare system permissions
on their service components. The initial device-help, disconnected and restart
phases each passed on API 36 and API 37 in [run 48936498452](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/48936498452).

### Reviewer walkthrough for the release candidate

1. Open the launcher and use Next to skip optional access. Tap Finish. In
   Android's Default apps, choose Nth Desktop 3D as Home if testing Home gestures.
2. Open Settings → Launcher → Setup & permissions. On System gesture access,
   tap Enable system gesture access. Read the disclosure and choose Not now.
   Repeat, choose Agree & continue, and enable Nth gesture actions in Android.
   Assign a notification-shade or quick-settings gesture and invoke it from Home.
   Disable the service in Android and repeat. Record both consent choices and
   the actual user gesture on a clean device for the declaration.
3. Use the weather card with a manual city, then separately exercise the optional
   approximate-location flow. Confirm the displayed attribution and final privacy
   URL against the commercial provider chosen for launch.
4. Open Nth Nota AI with cloud questions off and try a launcher command. Review
   cloud consent before enabling it. For the launch candidate, confirm that a
   report on a generated answer reaches the developer and a failed report can
   be retried without transmitting unrelated conversation history.
5. Try the feed edge gesture with and without a reachable Google overlay. Check
   Open Google app and Open Nth Feed in the fallback panel. Repeat with the
   non-debuggable Play build on the owner's Pixel.

The GitHub Pages policy was reachable anonymously on December 12. Recheck
the live URL against the bundled policy after each change. The owner
reviews provider retention, the Data safety form, the accessibility declaration,
the listing and the Play signing certificate in Console.


### AI service checks on December 12

The deployed Nth Nota Worker has its report database bound and checks explicit
consent on `POST /v1/report`. A successful write acknowledges the submitted
report ID. The release client requires that matching receipt. The reporting
route limits submissions to five per IP-derived daily bucket and 50 overall
per day. It prunes reports older than 30 days on submission. A low-traffic
period can extend retention until the next submission.

The live general gateway has `FREE_ONLY_CONFIRMED=yes` and
`NOTA_TESTING_MODE=no`. Both daily question limits are set to zero, which the
deployed configuration uses to disable those limits. Agree on daily production
quotas and review each active provider’s billing and retention settings before
launch. The in-app reporting regression uses synthetic text and an isolated
transport. For release acceptance, confirm receipt of an explicitly consented
synthetic report through the deployed endpoint.

## 0.10.67 regression checkpoint and 0.10.68 weather migration

All 28 jobs passed on [ab39088](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49005453974).
The [unsigned 0.10.67 bundle](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49005453974/artifacts/16630515353)
has SHA-256 `9f69b98aa8483cb78c564e79ebc90a49aabe2c4fb8e3ef5b47bb6f388caaf37e`.
This checkpoint predates the WeatherAPI.com migration.

Both weather entry points now use the dedicated `nth-desktop-3d-weather` Worker.
Store the dedicated `WEATHERAPI_KEY` only in `nth-nota-free-ai` alongside the
other provider secrets. The weather Worker has no provider credentials.
Its private service binding `PROVIDER` targets the `WeatherProvider` named
entry point on `nth-nota-free-ai`. Only the weather gateway may use this
dedicated key. Keep the [provider terms](https://www.weatherapi.com/terms)
and one-application limit in mind when deploying any other launcher.

Deploy the shared backend first with `entry.mjs` as its main module, preserving
the existing modules, bindings, secrets and public handler. Then deploy
`weather/worker.mjs` with the service binding and the two limits below.
Keep the private entry point when updating the AI service. It performs a
fixed WeatherAPI.com lookup without invoking an AI model. No public AI
route handles weather. Never put the key in the launcher's build or tests.
The Worker uses a SQLite Durable Object named `WeatherBudget` bound as `BUDGET`
and a `REQUESTS` rate limit binding of six requests per minute per IP at each edge.
The global counter caps provider calls at 3,000 per UTC day, including city
searches. The endpoint accepts a city or rounded coordinates by HTTPS POST.
Run `node --test weather/worker.test.mjs` for the isolated provider tests.

Verify a real city with a state, a nearby location, C/F switching, denied
location access and the offline fallback. Check the reporting flow separately.
Review business use rights for the remaining data sources before a paid release.


## 0.10.69 interaction and release checks

The [0.10.68 run](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49006865948) passed 26 of 28 jobs. Cards and drawer failed. Version 0.10.69 defers catalog refreshes while a gesture or layout edit is active. Both regressions now inject a refresh during interaction.

The [first 0.10.69 run](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49007739691) produced [unsigned bundle 16630523668](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49007739691/artifacts/16630523668), SHA-256 `1f07d6f0a6a95a94064048097f288a7fe28f8285e5b3a78f32d0a6348cac2d68`. The drawer passed. The widgets log showed Android relaunching Home during a system color overlay update. The instrumentation now follows the live launcher through startup. Widget and drawer screenshots use private test directories for retrieval on recent images.

The unsigned bundle check compares offline and web policy text, checks the five required legal assets, verifies manifest access against the reviewed permissions and exported components, and rejects duplicate or corrupt ZIP entries. A successful build alone does not establish device acceptance or signing identity.


## 0.10.70 publisher migration

All 28 jobs passed in the [0.10.69 weather run](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49010205720).
The [unsigned bundle](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49010205720/artifacts/16631543518) has SHA-256 `e477637effd44b8299165f7426bd88298b2f11c32a52d11002e7cff081556463`.
Both live weather paths passed. The approved synthetic report returned a matching receipt and exactly one matching database row.
This version replaces the original BBC presets in Nth Feed and Nota with
attributed Global Voices and EFF feeds. Check [source migration](native-feed.md)
including disabled feeds, restored bookmarks, author names and original links.
Keep the public policy in GitHub and bundled in About. Verify its public URL
before entering it into Console. No test signing workflow publishes a Play bundle.

## 0.10.71 sourced answers

Schedule and battery test questions now use consented Nota web search. Check the
[phone tests](live-questions-095.md) against current source pages before launch.
The [0.10.70 run](https://github.com/bdredenbach/Nth-Desktop-3D/actions/runs/49041516744)
passed 27 of 28 jobs. The updated attribution test checks all rendered paragraphs
and verifies that the exact article URL survives a conversation reload.

## 0.10.72 pre-signing verification

The Android tests cover wrong-team citations within the same city, abbreviated
dates and natural battery test phrasing. Invalid links are constructed before
JSON serialization so that Android's slash escaping cannot mask the case.
The widget test waits for a real long press on the bound view before moving it.
Both half-cell offsets, widget span and restored positions are still required.

Before signing, validate the exact unsigned AAB with tools/verify-play-bundle.py.
Record its SHA-256 and the approved upload certificate SHA-256 independently.
After authorized signing, use JDK 17 or newer on a trusted machine with the two
bundles and the recorded hashes. No keystore is required for verification.

```sh
java tools/VerifyUpload.java "$UNSIGNED_AAB" "$SIGNED_AAB" "$REVIEWED_SHA256" "$UPLOAD_CERT_SHA256"
java -jar "$BUNDLETOOL" validate --bundle="$SIGNED_AAB"
```

The first command rejects changed payloads, missing or additional files, invalid
signatures and an unexpected signer. Preserve both hashes with the commit.
Use a private destination for signed output. Public repository artifacts are
unsuitable for a private release candidate. Signing and publishing are separate
decisions. No upload key material belongs in this repository.
