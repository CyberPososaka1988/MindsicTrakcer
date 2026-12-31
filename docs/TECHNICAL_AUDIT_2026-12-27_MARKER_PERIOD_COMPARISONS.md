# Marker-linked period comparison — technical follow-up

Date: 2026-12-27  
Repository: `CyberPososaka1988/MindsicTrakcer`  
Branch: `feature/yandex-music-history`  
Application/source SHA: `499783400a2473cabaf6320af93b6852f146aab2`

## Scope

Implemented descriptive comparisons around existing user-managed markers. The change does not alter the Room schema, marker storage, imported observation contracts, or existing analytics calculations.

## Behavior

- Each marker in Analytics can be compared over equal 7-, 14-, or 30-calendar-day windows.
- The marker's own calendar date is excluded. The comparison uses the full dates immediately before and after the marker.
- Mood, energy and stress are averaged within each observed date first; observed dates receive equal weight. UI output includes observed-day counts for both windows.
- A difference is shown only when both sides have a valid mean. Missing metric values remain missing.
- Music output reports the number of explicitly dated listening events and the number of dates containing those events. Undated events are excluded. Dates without imported events are not treated as zero listening.
- UI text states that the comparison is descriptive and does not establish causality.

The calendar-day design avoids inventing cross-source within-day ordering where the source precision is day-only or otherwise insufficient.

## Files

- `app/src/main/java/com/mindsictrakcer/app/domain/markers/MarkerPeriodComparisonEngine.kt`
- `app/src/main/java/com/mindsictrakcer/app/ui/MindsicApp.kt`
- `app/src/test/java/com/mindsictrakcer/app/domain/markers/MarkerPeriodComparisonEngineTest.kt`

No migration or generated Room schema update was required.

## Tests and CI evidence

Unit tests cover:
- equal window boundaries and exclusion of the marker date;
- equal weighting of daily means when a date has multiple entries;
- missing mood values and the absence of a difference when one side is missing;
- explicitly dated music counts, distinct event dates, undated-event exclusion;
- invalid window lengths.

The first implementation commit `168c85e74156e30cbf65049f775b62bc967a5896` failed Kotlin compilation because the helper extension accepted `List<Double>` while filtered map values were a `Collection<Double>`. The exact failure and correction are recorded in [KNOWN_FAILURES.md](KNOWN_FAILURES.md). Commit `499783400a2473cabaf6320af93b6852f146aab2` changes the receiver type to `Collection<Double>`.

Both verification runs passed on the corrected source SHA:
- [Push Run #634](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52156987916) — success.
- [PR Run #635](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52156994031) — success.

Both runs passed AAR metadata, AndroidX/Compose audit, JVM unit tests, Android 36 migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Push Run #634 published the beta APK.

## Remaining limits

- Comparisons are descriptive and do not establish causal effects.
- Music-history completeness is not guaranteed by the unofficial source; counts represent imported events only.
- Marker-linked insight overlays and broader cross-domain Insights Engine integration remain unimplemented.
- No physical TECNO CAMON 30 / Android 16 validation was performed.
- The APK is a Debug build, not a signed production release.
