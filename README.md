# Mindsic Trakcer — Android

**Application ID:** `com.mindsictrakcer.app` · **Android:** API 26+ · **Compile/Target SDK:** 36 · **Kotlin/Compose/Material 3** · **Storage:** local Room/SQLite.

This is an active, incomplete implementation of the original 29-section specification. It is not a feature-complete release. The authoritative implementation traceability, 30-case test matrix, known defects and completion plan are in [docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md](docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md). The clarified technical specification is [docs/TECHNICAL_SPECIFICATION_V2.md](docs/TECHNICAL_SPECIFICATION_V2.md).

## Verified implementation scope

- Compose app with Home, Music, Records, Analytics, Reports and More destinations.
- Room schema v2, indexes and migration 1→2. Migration preserves rows with colliding legacy deduplication keys by assigning a deterministic migration suffix before creating the unique index.
- Mind Tracker CSV share/open flow, preview, parsing of UTF-8/UTF-16 BOM and Windows-1251 fallback, comma/semicolon/tab delimiters, quoted/multiline fields, date parsing, and storage of only mood, energy and stress. Missing values remain null.
- Import batch audit, idempotent repeat-import detection, and conservative correction of an existing row when the same source filename, row number and local timestamp are found. If a corrected fingerprint collides with another row, the previous observation is retained and counted as a duplicate rather than deleted. Ambiguous/changed timestamps are retained as separate rows rather than overwritten.
- AES-GCM Yandex token storage using Android Keystore.
- Read-only Yandex Music adapter for account status and day-based music history. User confirmed a real-token validation and successful history sync in an earlier session. A transient API validation failure preserves the stored token and allows retry/manual sync. The API is unofficial and subject to change.
- Manual sync into Room, sync audit counters, unique local deduplication key.
- Music overview and paged history, plus a period-aware genre fingerprint with explicit unknown-genre coverage plus separate lists of tracks/artists lacking genre metadata, unique artists/tracks, active days, repeat-event share, top-five concentration and normalized artist-distribution evenness. The 7/30/90-day views compare with the preceding equal-length window descriptively; no genre, played duration or exact playback time is inferred.
- Analytics includes same-day Pearson/Spearman associations and a cross-domain lag analysis (0–3 calendar days) between explicitly dated music-event counts and daily mood/energy/stress means. Coefficients are suppressed below 8 matched days. Results are descriptive associations, not causation; no p-values or significance claims are made. Missing music dates are not imputed as zero.
- Personal Baseline compares recent daily means with a preceding reference period, reports median/quartiles and guarded baseline deviations; readiness requires at least 14 reference days and 3 recent days.
- Music Eras profiles monthly artist distributions and detects persistent transitions, with source-coverage limitations.
- Descriptive mood/energy/stress summaries.
- User-managed markers in Records support create/edit/delete and calendar drilldown. Analytics compares equal 7/14/30-day calendar windows before and after each marker, excludes the marker date, equally weights observed daily mood means and counts only explicitly dated music events. Analytics also shows active persisted insight overlays when their explicit periods overlap marker comparison windows. The Records calendar marks explicit insight periods and opens the saved observation on covered dates; no dates are inferred.
- Local notification channels/dispatcher, rule-evaluation Worker, quiet-hour and deferred-delivery policy, persisted notification history/center and user controls are implemented. Actual system delivery and background timing on TECNO CAMON 30 remain unverified.
- Custom rules have a typed editor, validation, versioned persistence and evidence-aware execution, including periodic WorkManager evaluation. The current action model is evaluation/notification-oriented, not general-purpose automation.
- Reports supports arbitrary ISO date ranges, 7/30-day presets, date-bounded summaries, top lists and daily mood/energy/stress rows with missing-day gaps, CSV export through Android SAF and saved report snapshots/history.
- ZIP database backup v1 includes a manifest, SHA-256 verification, bounded extraction and SQLite integrity checks. Export/Restore share a 512 MiB database limit. Android 10+ uses `VACUUM INTO`; API 26–28 use a Room-transaction-protected database/WAL snapshot. Restore retains `.previous` until Room validates the replacement and applies backup-owned settings. Instrumentation covers five durable interruption stages and restore into an independent application-data sandbox on API 36/28/26. These are emulator/sandbox tests, not a physical two-device transfer. Password encryption is not implemented.

**Important semantics:** music counts are imported history events, not verified completed plays. Yandex history currently provides calendar-day precision; exact playback time, played duration, within-day order and sessions are not inferred. Track duration is not played duration. A successful prior sync does not prove that the token remains valid today.

- A user-facing diagnostic report action is available under **More → Отчёт об ошибке**. It shares app version, device/Android version, record counts and latest sync status; it excludes token, track titles/artists and emotional values. The user chooses the receiving app and can add an error description.

## Not implemented / not verified

The project does not yet satisfy the full original specification. Remaining scope includes CSV scale metadata/normalization where source semantics are known; stronger Yandex event identity, pagination/completeness handling and anonymized response fixtures; full Paging for large datasets; broader time-series inference and Music Eras refinements; richer experiment scenarios; expanded rule action models; broader dashboard widget catalogue/layout; exported Room schema snapshots; deterministic injection of individual low-level filesystem failures; physical two-device backup/restore; and physical target-device validation. Notification delivery and background scheduling are implemented but still require TECNO CAMON 30 / CL6 Android 16 validation. Marker-linked insight overlays, explicit-period calendar overlays and the saved-insight dashboard preview are implemented; they are not remaining scope. See `docs/IMPLEMENTATION_STATUS.md` for the evidence-backed matrix.

For current repository HEAD, latest application/source SHA, CI run IDs and artifact evidence, use the canonical [Build and artifact runbook](docs/BUILD.md) and machine-readable [state snapshot](docs/state.json), then verify live GitHub before relying on them. This README intentionally does not duplicate a second operational CI ledger. The latest CI-verified repository SHA recorded in BUILD.md is `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`; current checks on that SHA were PR Runs #739/#740. Both produced Debug artifacts, not a signed production Release. Physical-device validation on TECNO CAMON 30 / TECNO CL6 remains outstanding.

## Build

Open the repository in Android Studio with JDK 17, Android SDK Platform 36 and Gradle 8.13. The repository currently has no Gradle wrapper JAR/scripts. GitHub Actions uses Gradle 8.13 on its runner. The workflow is [`.github/workflows/android.yml`](.github/workflows/android.yml). Do not treat the existence of the workflow as a passing build; check the current [Actions runs](https://github.com/CyberPososaka1988/MindsicTrakcer/actions).

## CSV import

In **More → Select CSV**, choose the official Mind Tracker export, inspect preview and confirm. Only mood, energy and stress are copied. The source file and all other columns are not stored. Identical re-imports are deduplicated by the row fingerprint. If a row is corrected, the importer updates it only when the same source filename, row number and local timestamp identify an existing row. If identity is ambiguous or the timestamp changed, the old record is preserved and a separate row is inserted. If a corrected row conflicts with an existing unique fingerprint, the prior row is retained and the conflict is counted as a duplicate; no row is deleted merely to satisfy the unique index. Automatic header matching and manual arbitrary-column mapping are available in the importer and More screen. Scale endpoints are not inferred from observed minimum/maximum values. Observed min/max are sample ranges, not declared scale boundaries.

## Yandex Music

The adapter is in `app/src/main/java/com/mindsictrakcer/app/data/yandex`. It validates `/account/status`, fetches `/music-history?fullModelsCount=200` and stores the token encrypted by Android Keystore. The API is unofficial, returns day-grouped history in the current implementation and can limit full models to 200. No pagination/completeness guarantee or automatic token refresh is claimed. Token credentials are never included in backups.

## Backup

**More → Create backup** creates a ZIP containing the SQLite database and manifest. Restore checks format version, SHA-256, bounded entry size and SQLite integrity before attempting replacement. Export applies the same 512 MiB database limit, so it cannot produce an archive that the matching Restore rejects solely for size. Room must open and validate the restored schema before the .previous rollback copy is discarded. Startup recovery copies .previous and retains the original until Room validates the copy; a partial copy can be retried. Normal startup remains lazy. The manifest includes the sync interval; older format-v1 manifests without that field preserve the current DataStore interval. Current backup format v1 supports Room schema v1–v2. Optional password encryption, a complete compatibility matrix and a verified cross-device restore are outstanding.

## Privacy

The inspected project contains no AI, advertising, external analytics or cloud SDK integration. `allowBackup=false`; use explicit backup/restore. Yandex token is sent only in the HTTPS Authorization header to `api.music.yandex.net`, never logged or placed in a URL.

## Development status

See [IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md) and [FINAL_AUDIT_AND_COMPLETION_PLAN.md](docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md). GitHub reports PR #2 as closed/merged; PR #17 (readable music correlations) and PR #18 (music fingerprint/diversity) remain open and unmerged. Main was not changed by this increment. No PR is merged automatically.

## Development continuity

AI agents and contributors must follow [AGENTS.md](AGENTS.md) and the [development continuity protocol](docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md). The protocol defines task completion and stop conditions, requires terminal verification of task-relevant CI, ties artifacts to exact commit SHAs, and provides a stop-report template. Current implementation evidence and next steps are maintained in [docs/IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md).
