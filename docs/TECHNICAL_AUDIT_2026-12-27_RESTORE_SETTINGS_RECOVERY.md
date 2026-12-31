# Follow-up audit: crash-safe backup settings recovery

Date: 2026-12-27  
Repository: CyberPososaka1988/MindsicTrakcer  
Branch: `feature/yandex-music-history`  
Verified application/source SHA: `63f73cd127e6341702f82e5c571b67c72051f60f`  
PR #2: Open + Draft, not merged; base: `fix/androidx-api36-aar-metadata`.

## Scope

Targeted P0 follow-up of the backup/restore crash-recovery path. This is not a full product audit and does not claim physical-device validation.

Reviewed:
- `app/src/main/java/com/mindsictrakcer/app/data/backup/DatabaseBackupManager.kt`
- `app/src/main/java/com/mindsictrakcer/app/data/db/MindsicDatabase.kt`
- `app/src/androidTest/java/com/mindsictrakcer/app/data/backup/DatabaseBackupRoundTripInstrumentedTest.kt`
- `.github/workflows/android.yml`
- Existing implementation status, state snapshot, build runbook and previous backup/restore audits.

## Confirmed finding before the fix

The restore flow replaced the live SQLite database, opened and validated the replacement through Room, and only then committed backup-owned DataStore settings. A process death after Room validation but before the DataStore edit left a valid replacement database and a `.previous` rollback copy. On the next startup, the old recovery path could accept the valid current database and delete `.previous` without having the backup settings payload available. The restored database and settings could therefore represent different backup states.

This was a concrete control-flow gap in `DatabaseBackupManager.restore()` and `MindsicDatabase.get()`; it did not demonstrate an already observed user-data loss.

## Changes present on the verified SHA

1. `DatabaseBackupManager.kt` stages a durable, versioned restore-settings marker before the file swap. The marker includes the validated sync interval, optional dashboard widget configuration and whether a database existed before restore. It is written to a temporary file, flushed with `fd.sync()`, and renamed into place.
2. Startup recovery checks the marker and the SQLite/Room state. A current database is accepted only when the marker is valid; if Room rejects it or the marker is invalid, recovery falls back to the retained `.previous` database.
3. After Room validates a replacement, `completeRestoreRecovery()` replays the backup-owned DataStore edit before deleting `.previous`. Reapplying the same settings edit is idempotent if the process is interrupted again before cleanup.
4. The fresh-install path is distinguished from an interrupted pre-swap operation so a marker is replayed only when the replacement database has actually been installed.
5. No Room schema, entity, database version, backup archive format or user-data contract was changed.

Relevant implementation commits:
- `7c19da7f320bb81c4f93506301ea9c296b0a1727` — durable settings marker and recovery completion.
- `493a6d7d8dcc51b7214b57a2ca1f858cf4d1d4d6` — startup validation and recovery integration.
- `aafcb70795d513f40858c384c004acf772080c24` — instrumentation scenario for process interruption before DataStore commit.
- `6c84e7317c619c782bfeaf9f1e8396ac677c0015` — marker validation and temporary marker cleanup.
- `63f73cd127e6341702f82e5c571b67c72051f60f` — fail-safe fallback when the durable marker is invalid.

## Verification

PR workflow Run #584: [52099184725](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52099184725)  
Event: `pull_request`  
Head SHA: `63f73cd127e6341702f82e5c571b67c72051f60f`  
Result: **completed / success**.

All configured jobs/steps passed:
- AAR metadata validation;
- AndroidX/Compose dependency audit;
- JVM unit tests;
- Android 36 Room migration instrumentation;
- Android 28 backup/restore instrumentation using the legacy DB+WAL snapshot path;
- Android 26 backup/restore instrumentation using the legacy DB+WAL snapshot path;
- Debug APK assembly;
- diagnostics and APK artifact upload.

The instrumentation test `exportRestorePreservesRowsAndSettingsAndRecoversInterruptedSwap` now additionally simulates interruption after Room validation but before the backup-owned DataStore preferences are committed. It verifies that startup replays the expected sync interval and dashboard configuration and removes the rollback file only after recovery.

PR artifacts:
- Debug APK archive: artifact ID `17972626332`, 19,967,585 bytes, SHA-256 `5f0875fcec948d64dc61936ce4bff3f18acebf2cc10f4d6a22923bed0a998ead`.
- Diagnostics archive: artifact ID `17972965732`, 85,323 bytes, SHA-256 `ec1a19dc6fcd4996dcbd4cfb0b32bc8dbc2b9b9af2a26e3fcf0e67eef0503b76`.

Push workflow Run #583: [52099180126](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52099180126)  
Result: **completed / failure before application tests**. Gradle task `:app:javaPreCompileDebug` could not resolve dependencies because Maven Central returned HTTP 429 for multiple dependency POM requests, including `com.google.auto:auto-common:1.2.1`. This is an external dependency-host rate-limit failure, not a Kotlin/compiler/test failure. The push run did not build or publish a raw APK for this SHA.

## Findings and remaining limits

### Fixed and verified
- The specific interruption window between Room validation and DataStore settings commit is now covered by instrumentation and passed on Android 36, 28 and 26.
- Existing backup/restore round-trip, tamper rejection, invalid Room schema rollback and legacy WAL snapshot tests passed in the same PR run.

### Remaining risks / unverified
- **Medium:** Process-death injection at every individual file operation boundary (marker creation, each rename/copy, Room open, DataStore commit and cleanup) is not exhaustive.
- **Medium:** Cross-device restore has not been demonstrated.
- **Medium:** Authentic archived Room v1 schema/identity-hash fixture and exported schema snapshots remain outstanding.
- **Informational:** Physical installation and behavior on TECNO CAMON 30 / TECNO CL6 Android 16 remain unverified.
- **Build delivery:** A raw direct beta APK for SHA `63f73cd127e6341702f82e5c571b67c72051f60f` is not yet published because the push workflow hit Maven Central HTTP 429 before build. The successful PR run provides an Actions artifact ZIP, not a direct release APK.

## Conclusion

The targeted crash-recovery gap is fixed on the verified source SHA and passed the configured CI instrumentation matrix for API 36, 28 and 26. This closes the specific Room-validation/DataStore-commit interruption scenario; it does not establish exhaustive crash safety, cross-device compatibility, production signing or physical-device behavior.
