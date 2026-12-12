# Nth Desktop 3D · Play Console review

Draft for An Nth Experience. Use this with the [release checks](play-release-preparation.md) and the final merged manifest. Confirm the deployed services and their retention before submitting. The app has optional off-device data flows, so a blanket “no data collected” answer would be inaccurate.

## Data safety worksheet

| Feature and control | What leaves the device | Items to review in Console |
| --- | --- | --- |
| Weather card and Nota weather, after weather consent | A chosen city or coordinates from Android coarse location rounded to two decimals. Cloudflare receives the connection IP for rate limiting. WeatherAPI.com receives the lookup. | Approximate location, optional, app functionality. Include it on the form. Confirm downstream retention before selecting ephemeral processing. |
| Cloud questions, off by default | A question, recent completed chat turns, time zone and sometimes launcher settings, search terms, public links or source excerpts. | Review user-generated content, in-app search history and any applicable messaging, interaction and browsing categories. Optional, app functionality. Check providers’ independent use and logging. |
| Report on a reply, even with cloud questions off | On Send report, an editable excerpt, reason, optional details, consent and random report ID. No automatic transcript. The service limits abuse using a daily IP-derived bucket. | Review user-generated content, app functionality and abuse prevention. Stored reports are not ephemeral. Reports older than 30 days are pruned on a later submission. Verify deletion handling. |
| Nth Feed, online answers, Discover and links | Publisher and lookup requests can expose the selected URLs, search terms and connection information. Open-web pages and the Google app have separate behavior. | Distinguish native app requests from open web navigation. Review link history, search and identifier handling with each provider. Check any location derived from IP. |
| Calendar, installed apps, media, photos, scenes, notes and local history | Read locally for launcher functions. A user-selected export can contain private content. A user can also type personal information in a question or report. | Check the final release for any automatic transmission. Separate local-only processing, deliberate file transfers and online text submission. |

Use [Google’s Data safety definitions](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) for the final answers. A transfer to a service provider acting only on the developer’s instructions may qualify for a sharing exception. Verify contracts first. Check all network paths before confirming encryption in transit. The launcher does not require an Nth account. Test the support address and deletion process, including how to identify a specific report without requesting unrelated conversation history.

## Accessibility declaration and recording

Nth Desktop 3D is a launcher. It does not declare itself an accessibility tool. Suggested explanation for the listing and reviewer follows.

> You can optionally use Nth gesture actions to open notifications, show quick settings, view recent apps or lock the screen with a gesture you assign. This uses Android’s AccessibilityService for the selected system action. It does not read screen content or typing. The launcher works without this access.

Use a clean test profile on the final build. Open the launcher, show the setup and settings paths, and scroll through the complete in-app disclosure. Choose Not now and continue using Home. Return to the disclosure, accept, grant access in Android and demonstrate an assigned gesture. Show the result and how to turn access off. Add captions if needed. Review the recording for personal information before sharing it privately with Play reviewers. See [Google’s accessibility video criteria](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en).

## Commercial and signing decisions

- Verify the dedicated weather key and live city and nearby results. The 3,000-call daily ceiling includes disambiguation requests, so a qualified city can consume two calls. Review the [WeatherAPI.com terms](https://www.weatherapi.com/terms) again if changing cache duration, attribution or the number of apps.
- Review the author credits, original links and license links for Global Voices and EFF. See the [Global Voices terms](https://globalvoices.org/about/global-voices-attribution-policy/) and [EFF policy](https://www.eff.org/copyright). Confirm the NASA feed, ESPN endpoints, Tom’s Guide reviews, Wikimedia content, search providers and scene asset provenance. Public access alone does not establish commercial permission.
- Verify the production AI routes, daily quotas, fallback billing caps, retention and report receipt. Record which providers are enabled. Keep test mode disabled. Verify the public web policy anonymously against the offline text.
- On a test device, check the non-debuggable release with the Google overlay unavailable. Test both fallbacks. Check the drawer, folder moves, card and widget resize, scene lighting and rotation. Preserve the owner’s existing install and backup.
- Record the final commit, version code, unsigned bundle SHA-256 and validation result. Confirm the package and the intended Play upload certificate fingerprint with the owner. Keep R2 test updates separate. The existing signed APK workflow publishes a GitHub release and is unsuitable for this step.
- After authorized private signing, validate the signed AAB with bundletool and verify its JAR signature, payload and signer against the reviewed unsigned bundle and approved upload certificate. Record the new SHA-256. Google Play’s app signing certificate for installed APKs may differ. See [Play App Signing](https://developer.android.com/studio/publish/app-signing). Publishing requires separate approval.
