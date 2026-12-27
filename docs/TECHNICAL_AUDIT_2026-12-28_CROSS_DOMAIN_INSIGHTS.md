# Technical audit — Cross-domain Insights Engine

Date: 2026-12-28  
Branch: `feature/yandex-music-history`  
Application/source commit: `4cb4bf85a69089edcaa99ce2f942218b6546eca7`

## Scope

This follow-up records the Cross-domain Insights Engine added to Analytics. It does not replace the original product specification or change the persistence model.

## Implementation

- Added `CrossDomainInsightsEngine` and focused JVM tests.
- Default analysis window: 180 calendar days.
- Daily music activity is counted only from events with an explicit, valid `occurredDate`. Undated and malformed events are excluded.
- Daily mood, energy and stress values are averaged within each observed day.
- Calendar-day lags 0–3 are evaluated. Positive lag means the music event day precedes the mood observation day.
- Results include Pearson and Spearman coefficients, sample size, matched-day count, music-observed days, mood-observed days and an evidence-level label from the existing statistical analysis utility.
- Unobserved music days are not converted to zero activity because source completeness is not established.
- No p-values, significance claims, causal claims or arbitrary effect-size thresholds are introduced.
- Analytics UI presents the selected analysis window and the sampling/missingness caveats.

## Data integrity and schema

No Room entities, schema versions or migrations were changed. No historical observations are rewritten. The implementation uses explicitly dated source events and observed daily mood values only.

## Automated verification

Both terminal CI runs passed on the exact application/source SHA above:

| Run | Event | Result |
|---|---|---|
| [#640](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52182165674) | push | success |
| [#641](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52182171749) | pull_request | success |

Verified steps include AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests, Android 36 SQLite Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. The push run also published the raw beta APK.

## Build artifact

- Workflow artifact ID: `18006230163`
- Artifact ZIP size: 20,013,160 bytes
- Artifact archive SHA-256: `3e17f3bbd3ccb623a12bf43211de81524d7b0e49dbec003c2792218c0d8f46e4`
- Release tag: `beta-4cb4bf85a690`
- APK: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-4cb4bf85a690/app-debug.apk)
- APK size: 20,817,694 bytes
- APK SHA-256: `93a8eb2c7b1cd9bba44f9d774c936c6d6c6f1bb494acef85fd33f6a212afaba3`

The APK digest was checked against the downloaded workflow artifact and agrees with the GitHub release asset digest. This is a Debug APK, not a production-signed release. Physical device installation and behavior are not verified.

## Remaining limitations

- Correlation and lag results are descriptive associations, not causal inference.
- Daily date precision does not establish within-day ordering.
- Source completeness and stable upstream play-event identity remain unresolved.
- No physical TECNO CAMON 30 / CL6 Android 16 validation is claimed.
- Marker-linked insight overlays and richer experiment scenarios remain future work.

## Repository boundaries

PR #2 remains open and Draft. No merge was performed. The `main` branch, `feature/full-ui-ux-redesign` and Room schema/migrations were not changed by this implementation.
