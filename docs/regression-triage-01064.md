# Regression triage — 0.10.64

Baseline: Android build 48926650127 (0.10.63), compile/lint/unit job successful; nine emulator jobs failed.

| Suite | Observed failure | Next action |
| --- | --- | --- |
| cards | Assertion: Dialog action missing: Resize | Reproduce context menu and inspect actual card action target. |
| anchors | Assertion: Light controls missing | Inspect current scene-light settings navigation and fixture. |
| adaptive | Input-dispatch ANR | Capture main-thread trace and profile rendering/layout on physical device. |
| nota_threads_novice | Input-dispatch ANR | Capture main-thread trace and profile chat transitions. |
| device API 36; nota | Instrumentation aborted: system crashed | Re-run on a fresh emulator, retain system log. |
| crystal; interaction; nota_threads_intermediate | No conclusive assertion in inspected excerpts; timeouts or interruption suspected | Inspect full logs and re-run separately; do not classify as passing. |

No failures suppressed. API 36/37 tests and actual Pixel verification are still required. No claim of Play approval or signed production build.
