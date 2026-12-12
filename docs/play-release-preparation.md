# Google Play preparation — 0.10.63

This is a documentation and in-app legal-information change, not a production signing or approval claim.

- About → Legal & privacy includes an offline privacy policy, original-work copyright/license, third-party notices and the full Apache 2.0 license.
- Public HTML policy: docs/privacy.html. Publish GitHub Pages from main /docs (or host the same HTML on the developer website). Confirm anonymous HTTPS access before entering the URL in Play Console. Expected Pages URL if enabled: https://bdredenbach.github.io/Nth-Desktop-3D/privacy.html.
- Keep docs/licenses/PRIVACY.txt and docs/privacy.html in sync. Review actual deployed AI provider list, retention settings and privacy contact before launch. Do not claim no data collection: weather and cloud questions transmit data.
- Confirm commercial rights for every scene/asset and service. Open-Meteo's free hosted API is non-commercial; arrange an appropriate commercial plan, alternative, or disable the weather feature for a commercial build. Preserve Apache and CC0 notices.
- Review AccessibilityService declaration and prominent disclosure/consent (including alternative permission entry points), notification listener, calendar and approximate location, AI-generated-content reporting, Data safety, content rating and target SDK requirements. Review Google Discover compatibility and store policy; do not ship a debuggable production variant.
- Verify production AI gateway quotas, provider permissions and retention; switch NOTA_TESTING_MODE off for public traffic and retain FREE_ONLY_CONFIRMED=yes unless deliberately changing billing safeguards. Do not expose provider secrets.
- Build, inspect merged manifest and run Android device tests before signing a production AAB. Keep R2 test signing distinct from production upload signing. No key or signing workflow changes in this commit.
