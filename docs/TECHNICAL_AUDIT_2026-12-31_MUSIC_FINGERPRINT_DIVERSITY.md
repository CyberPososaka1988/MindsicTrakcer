# Music fingerprint and diversity — technical follow-up

Date: 2026-12-31  
Application/source SHA: `d41d0f92e4b71671008b6a27106cf152a0d8cf8c`  
Branch: `feature/music-fingerprint-diversity-2026-12-31`  
PR: [#18](https://github.com/CyberPososaka1988/MindsicTrakcer/pull/18), open and unmerged

## Scope

This increment advances the music fingerprint and diversity requirements in the original specification's music analytics sections (§§8.3–8.5). It extends the existing Music screen and existing Room-backed event flow. It does not create a new route or persistence layer.

## Calculations

- Only rows with a parseable `occurredDate` participate. Undated events are not assigned to a guessed date or period.
- Genre groups are trimmed and grouped case-insensitively. The denominator is every dated event, not only events with known genre. Null/blank genre is counted and displayed separately. The UI also lists the five most frequent tracks and artists whose events have unknown genre (with a remainder count); genre is never inferred from artist or track metadata.
- The UI displays the eight most frequent known genres and aggregates any remaining known genres into a visible remainder.
- Track identity uses a nonblank source track ID. If unavailable, the engine falls back to the exact trimmed title/artist pair; a completely blank pair falls back to the row ID so unrelated unknown rows are not collapsed.
- Artist credits follow the existing comma-separated representation used by MusicEraEngine. Each distinct artist credit in one event contributes one count.
- Repeat-event count is dated event rows minus unique track identities. Top-five share is calculated over artist credits, not event rows.
- Normalized artist evenness is Shannon entropy divided by `ln(uniqueArtists)`, bounded to 0–1. It describes evenness of the observed artist-credit distribution, not preference, quality, or benefit.
- The 7/30/90-day current window is compared with the immediately preceding equal-length calendar window. Both event counts and active-day counts are displayed. All-time mode does not invent a prior window. Comparisons are descriptive only.

## Tests and verification

Eight focused JVM tests were added in `MusicFingerprintEngineTest.kt`. They cover genre denominator/unknown handling, case-insensitive grouping, repeated track identity, multiple artist credits, blank track fallback, undated rows, missing comparison data and all-time behavior.

The isolated domain engine compiled with local Kotlin/JVM compiler against a minimal `ListeningEventEntity` stub. This verifies Kotlin syntax and types for the isolated engine only; it does not replace the Gradle/JUnit suite or Android/Compose compilation.

Exact-SHA Android CI has not run. The current workflow triggers pull-request builds only when the base branch is `main` or `fix/androidx-api36-aar-metadata`; PR #18 targets `feature/yandex-music-history`. The workflow supports manual dispatch, but the connected GitHub toolset exposes no workflow-dispatch action and no authenticated GitHub browser session is available. Changing CI trigger policy requires explicit approval. No APK or populated-screen emulator review is claimed for this SHA.

## Integrity boundaries

No Room schema or migration, DAO query contract, source identity/deduplication semantics, CSV behavior, backup format, navigation architecture, dependency, CI workflow, or `main` branch was changed. Existing unknown and missing source values remain unknown.


## Specification traceability correction

The original specification §8.3 explicitly requires separately showing tracks and artists whose genre is unknown. The initial increment showed only the unknown count/share; the follow-up commit `d41d0f92e4b71671008b6a27106cf152a0d8cf8c` closes that gap by listing the five most frequent unknown-genre tracks and artists and reporting how many additional distinct items remain. Test coverage includes repeated unknown-genre tracks and multi-artist events. This clarification is included before requesting CI verification.
