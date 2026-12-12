# Google Play preparation — 0.10.63

This is a documentation and in-app legal-information change, not a production signing or approval claim.

- About → Legal & privacy includes an offline privacy policy, original-work copyright/license, third-party notices and the full Apache 2.0 license.
- Public HTML policy: docs/privacy.html. Publish GitHub Pages from main /docs (or host the same HTML on the developer website). Confirm anonymous HTTPS access before entering the URL in Play Console. Expected Pages URL if enabled: https://bdredenbach.github.io/Nth-Desktop-3D/privacy.html.
- Keep docs/licenses/PRIVACY.txt and docs/privacy.html in sync. Review actual deployed AI provider list, retention settings and privacy contact before launch. Do not claim no data collection: weather and cloud questions transmit data.
- Confirm commercial rights for every scene/asset and service. Open-Meteo's free hosted API is non-commercial; arrange an appropriate commercial plan, alternative, or disable the weather feature for a commercial build. Preserve Apache and CC0 notices.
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
