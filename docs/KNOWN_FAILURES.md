# Known failures, cancellations and validation gaps

Last reviewed: 2026-12-27

This register separates confirmed build failures from cancelled runs, tool/API failures and work that has not yet been validated. It intentionally does not invent stderr excerpts.

## Observed CI cancellations

| Run | Source SHA | Event | Terminal result | Evidence / interpretation |
|---|---|---|---|---|
| [#455](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014797615) | `c0a2a64b91591f946c8e4af6ee5d5896e3d3cd74` | pull_request | cancelled | Run ended as cancelled; no build-failure stderr is recorded in the available run metadata. |
| [#456](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014808123) | `49e791a63da44637bd7842c743d0e67db0a196ad` | pull_request | cancelled | Run ended as cancelled; do not classify as a failed compilation. |
| [#457](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014813532) | `49e791a63da44637bd7842c743d0e67db0a196ad` | pull_request | cancelled | Run ended as cancelled; do not classify as a failed compilation. |

The workflow declares `concurrency.cancel-in-progress: true`. That setting can cancel an earlier run when a newer run in the same concurrency group starts. The metadata is consistent with superseded runs, but the exact cancellation actor/reason and stderr are not asserted here.

## Current successful comparison

For source SHA `d08f74483d329f269fc6e3664f20b32b2fce2467`, both [push run #458](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014816397) and [PR run #459](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014823271) completed successfully, including AAR metadata audit, AndroidX/Compose audit, unit tests, Debug APK assembly and artifact upload. See [BUILD.md](BUILD.md).

## Known validation gaps (not CI failures)

- No Gradle Wrapper is present; local reproducibility requires a separately installed Gradle 8.13/JDK 17/Android SDK 36.
- Room migration instrumentation against a real SQLite database remains outstanding.
- Full backup/restore round-trip, crash-injection and cross-device restore are not established by current tests.
- Physical installation and behavior on TECNO CAMON 30 / TECNO CL6 with Android 16 are not verified.
- Yandex history is sourced from an unofficial API; stable event identity, pagination/completeness and exact playback timestamps are not guaranteed.
- The planned full CSV fixture matrix is not yet evidenced; see [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md).

## Logging rule for future failures

When a genuine failed job occurs, add a dated entry with:
- exact branch and commit SHA;
- workflow/run/job/step IDs and URL;
- runner/toolchain versions;
- exact stderr excerpt or log link (do not paraphrase inside quotation marks);
- expected versus observed behavior;
- attempted fix and its result;
- terminal status after retry.

If logs are unavailable, state that explicitly. Never invent an error message, root cause, environment value or attempted fix.
