# Mindsic Trakcer — Android

**Application ID:** `com.mindsictrakcer.app` · **Android:** API 26+ · **Compile/Target SDK:** 36 · **Kotlin/Compose/Material 3** · **Storage:** local Room/SQLite.

This is an active, incomplete implementation of the original 29-section specification. It is not a feature-complete release. The authoritative implementation traceability, 30-case test matrix, known defects and completion plan are in [docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md](docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md). The clarified technical specification is [docs/TECHNICAL_SPECIFICATION_V2.md](docs/TECHNICAL_SPECIFICATION_V2.md).

## Verified implementation scope

- Compose app with Home, Music, Records, Analytics and More destinations.
- Room schema v2, indexes and migration 1→2. Migration preserves rows with colliding legacy deduplication keys by assigning a deterministic migration suffix before creating the unique index.
- Mind Tracker CSV share/open flow, preview, parsing of UTF-8/UTF-16 BOM and Windows-1251 fallback, comma/semicolon/tab delimiters, quoted/multiline fields, date parsing, and storage of only mood, energy and stress. Missing values remain null.
- Import batch audit, idempotent repeat-import detection, and conservative correction of an existing row when the same source filename, row number and local timestamp are found. If a corrected fingerprint collides with another row, the previous observation is retained and counted as a duplicate rather than deleted. Ambiguous/changed timestamps are retained as separate rows rather than overwritten.
- AES-GCM Yandex token storage using Android Keystore.
- Read-only Yandex Music adapter for account status and day-based music history. User confirmed a real-token validation and successful history sync in an earlier session. A transient API validation failure preserves the stored token and allows retry/manual sync. The API is unofficial and subject to change.
- Manual sync into Room, sync audit counters, unique local deduplication key.
- Music overview, unique track/artist counts, top artists/tracks, daily event counts and history paging (50 rows).
- Same-calendar-day music/emotion association is displayed on the Analytics screen using the number of imported history events and daily mean mood/energy/stress. Pearson and Spearman are suppressed below 8 matched days. Results are descriptive associations, not causation; no p-values or significance claims are made. Whole-day lag alignment and Benjamini–Hochberg utility are available in the domain layer, but no inferential time-series model is claimed.
- Descriptive mood/energy/stress summaries.
- User-managed markers in Records: create, edit and delete local markers. Imported CSV observations remain separate and are not edited through the marker form; timeline and period-comparison integration remain outstanding.
- Pure notification template variable renderer with safe missing-value fallback/omission and unit tests; Android notification delivery is not implemented.
- Typed local rule evaluator for AND/OR/NOT, numeric comparisons, percent changes and personal-baseline comparisons, with unit tests; rule editor/persistence/scheduling are not implemented.
- Date-bounded report aggregation from Room records with event counts, unique tracks/artists, top lists and daily mood/energy/stress, preserving missing-day gaps; UI, saved reports and export remain outstanding.
- ZIP database backup v1 with manifest, SHA-256 integrity verification and SQLite integrity checks. Export and Restore enforce the same 512 MiB database limit. Android 10+ uses `VACUUM INTO` for a consistent live database snapshot; API 26–28 copy the database and WAL under a Room transaction while retaining the read cursor, then checkpoint and validate the private snapshot. Restore and startup recovery retain `.previous` until Room opens and validates the replacement schema; interrupted recovery copies can be retried. Ordinary startup remains lazy. A legacy manifest without `syncInterval` preserves the current DataStore value. Password encryption is not implemented.

**Important semantics:** music counts are imported history events, not verified completed plays. Yandex history currently provides calendar-day precision; exact playback time, played duration, within-day order and sessions are not inferred. Track duration is not played duration. A successful prior sync does not prove that the token remains valid today.

- A user-facing diagnostic report action is available under **More → Отчёт об ошибке**. It shares app version, device/Android version, record counts and latest sync status; it excludes token, track titles/artists and emotional values. The user chooses the receiving app and can add an error description.

## Not implemented / not verified

The project does not yet satisfy the full original specification. Outstanding work includes remaining DataStore settings; Android notification channel/delivery pipeline/Notification Center; Insights Engine and Music Eras; marker period comparisons; experiment UI/runner; complete custom-rule editor, persistence and execution scheduling; saved report snapshots; configurable dashboards; arbitrary CSV column mapping and scale metadata; stronger Yandex event identity/pagination and response fixtures; full Paging for large datasets; password-encrypted backup; migration/restore instrumentation, crash-injection and cross-device tests; and physical target-device validation. WorkManager Yandex sync scheduling, Reports UI/CSV export, calendar drilldown and Personal Baseline UI are present but remain subject to the limits recorded in the implementation status.

Latest CI-verified application/source SHA: `e1b2ea856c11a6ca027f9f76b317ba00bc676bcd`. Push Run [#548](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52088675603) and PR Run [#549](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52088681702) both reached terminal success on this SHA. The workflow file is `.github/workflows/android.yml` (not `android-apk.yml`). The push run published [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-e1b2ea856c11/app-debug.apk) (20,768,542 bytes; SHA-256 `29618efa81fac067f0ed093817ee1cf9cf64f16cdda5a93d5a6945d6e0e5a5ec`). This is a Debug APK, not a signed production Release. Physical-device validation on TECNO CAMON 30 / TECNO CL6 with Android 16 remains outstanding.

## Build

Open the repository in Android Studio with JDK 17, Android SDK Platform 36 and Gradle 8.13. The repository currently has no Gradle wrapper JAR/scripts. GitHub Actions uses Gradle 8.13 on its runner. The workflow is [\.github/workflows/android.yml](.github/workflows/android.yml); do not look for the obsolete filename `android-apk.yml`. Do not treat the existence of the workflow as a passing build; check the current [Actions runs](https://github.com/CyberPososaka1988/MindsicTrakcer/actions).

## CSV import

In **More → Select CSV**, choose the official Mind Tracker export, inspect preview and confirm. Only mood, energy and stress are copied. The source file and all other columns are not stored. Identical re-imports are deduplicated by the row fingerprint. If a row is corrected, the importer updates it only when the same source filename, row number and local timestamp identify an existing row. If identity is ambiguous or the timestamp changed, the old record is preserved and a separate row is inserted. If a corrected row conflicts with an existing unique fingerprint, the prior row is retained and the conflict is counted as a duplicate; no row is deleted merely to satisfy the unique index. Automatic column mapping is implemented for known headers; manual mapping for arbitrary headers is not yet available. Observed min/max are sample ranges, not declared scale boundaries.

## Yandex Music

The adapter is in `app/src/main/java/com/mindsictrakcer/app/data/yandex`. It validates `/account/status`, fetches `/music-history?fullModelsCount=200` and stores the token encrypted by Android Keystore. The API is unofficial, returns day-grouped history in the current implementation and can limit full models to 200. No pagination/completeness guarantee or automatic token refresh is claimed. Token credentials are never included in backups.

## Backup

**More → Create backup** creates a ZIP containing the SQLite database and manifest. Restore checks format version, SHA-256, bounded entry size and SQLite integrity before attempting replacement. Export applies the same 512 MiB database limit, so it cannot produce an archive that the matching Restore rejects solely for size. Room must open and validate the restored schema before the .previous rollback copy is discarded. Startup recovery copies .previous and retains the original until Room validates the copy; a partial copy can be retried. Normal startup remains lazy. The manifest includes the sync interval; older format-v1 manifests without that field preserve the current DataStore interval. Current backup format v1 supports Room schema v1–v2. Optional password encryption, a complete compatibility matrix and a verified cross-device restore are outstanding.

## Privacy

The inspected project contains no AI, advertising, external analytics or cloud SDK integration. `allowBackup=false`; use explicit backup/restore. Yandex token is sent only in the HTTPS Authorization header to `api.music.yandex.net`, never logged or placed in a URL.

## Development status

See [IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md) and [FINAL_AUDIT_AND_COMPLETION_PLAN.md](docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md). PR #2 remains a draft against `fix/androidx-api36-aar-metadata`; PR #1 is unchanged. No PR is merged automatically.

## Development continuity

AI agents and contributors must follow [AGENTS.md](AGENTS.md) and the [development continuity protocol](docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md). The protocol defines task completion and stop conditions, requires terminal verification of task-relevant CI, ties artifacts to exact commit SHAs, and provides a stop-report template. Current implementation evidence and next steps are maintained in [docs/IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md).
