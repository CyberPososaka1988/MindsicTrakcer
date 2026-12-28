# Follow-up: Room migration and backup/restore instrumentation

Date: 2026-12-27  
Repository: CyberPososaka1988/MindsicTrakcer  
Branch: `feature/yandex-music-history`  
Verified application/source SHA: `f73ea95b40f7317f4fdd2bf41e2f34614e38f48d`  
PR #2: Open + Draft, not merged; base: `fix/androidx-api36-aar-metadata`.

## Scope and method

Targeted follow-up of the data-integrity work. Reviewed the current migration implementation, Android instrumentation tests, backup manager and CI workflow; checked the exact push and pull-request runs and their job/step conclusions. This is not a full product audit and does not claim physical-device validation.

Relevant source:
- `app/src/main/java/com/mindsictrakcer/app/data/db/MindsicDatabase.kt`
- `app/src/androidTest/java/com/mindsictrakcer/app/data/db/MindsicDatabaseMigrationInstrumentedTest.kt`
- `app/src/main/java/com/mindsictrakcer/app/data/backup/DatabaseBackupManager.kt`
- `app/src/androidTest/java/com/mindsictrakcer/app/data/backup/DatabaseBackupRoundTripInstrumentedTest.kt`
- `.github/workflows/android.yml`

## Results

### 1. Room migration — verified on Android 36 emulator

The migration preserves rows with colliding legacy deduplication keys by retaining the first key and suffixing subsequent keys with their legacy rowid before creating the unique index. No destructive migration is present.

The instrumentation suite includes:
- Direct execution of `MIGRATION_1_2` against SQLite, verifying all legacy rows remain, collision keys become unique, the unique index exists, conflicting inserts fail and fresh inserts succeed.
- A Room-mediated upgrade test that creates the current schema, removes the v2 unique index, inserts colliding legacy rows, sets `user_version=1`, then opens Room with `MIGRATION_1_2`. It verifies v2 opens successfully, all rows survive and the unique index exists.

The successful Room open exercises Room's post-migration schema validation. Limitation: the fixture is synthesized by downgrading a current-schema database; it is not an archived database produced by the historical v1 application with its original Room identity hash. Exported Room schema snapshots are also not present in the repository. This is a remaining evidence gap, not a demonstrated migration failure.

### 2. Backup/restore round-trip — verified on Android 36 emulator

`DatabaseBackupRoundTripInstrumentedTest.exportRestorePreservesRowsAndSettingsAndRecoversInterruptedSwap` uses the test ContentProvider and a real Room database. It verifies:
- backup export is readable and non-empty;
- restore refuses to overwrite an existing rollback file and leaves live rows and rollback bytes unchanged;
- a database payload modified without updating the manifest SHA-256 is rejected before the live database is replaced;
- restoring the original archive returns the exported database row and sync interval;
- a simulated interrupted swap (valid `.previous` plus invalid active database file) is recovered on the next database open, and the rollback file is removed only after Room opens the recovered database.

This verifies the covered round-trip and recovery scenarios. It does not inject process death at every filesystem boundary or establish behavior on all Android API levels.

### 3. CI evidence

Both runs used the exact source SHA above and reached terminal success:

| Run | Event | Run ID | Result |
|---|---|---:|---|
| [#540](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52081995898) | push | `52081995898` | success |
| [#541](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52082000856) | pull_request | `52082000856` | success |

Run #540's build job passed AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests, Android 36 emulator instrumentation, Debug APK assembly, diagnostics upload and APK upload. The push-only publication job also passed. Run #541's build/test job passed; its publication job was correctly skipped for a pull-request event.

Push artifact:
- Actions artifact ID: `17965342452`
- Name: `MindsicTrakcer-debug`
- Archive size: `19,942,417` bytes
- Expiry: `2027-01-10T08:41:12Z`

Published raw Debug APK:
- Release tag: `beta-f73ea95b40f7`
- Asset ID: `950781944`
- Size: `20,735,774` bytes
- SHA-256: `a43f59f5fb0358b9e8d0d80c8dcd4fbdb94959ce3cb2990d32cdaedeb149e063`
- URL: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-f73ea95b40f7/app-debug.apk

This is a Debug APK, not a signed production Release. CI success does not prove installation or behavior on TECNO CAMON 30.

## Findings and limitations

### Confirmed defects
No new application-code defect was reproduced in this targeted follow-up.

### Potential risks / evidence gaps
- **Medium:** No archived authentic v1 Room schema/identity-hash fixture or exported schema snapshots. The current instrumentation validates Room opening the migrated v2 schema but starts from a synthesized downgrade of a v2 database.
- **Medium:** Restore recovery has a simulated interrupted-swap test, but not process-death injection at each copy/rename/validation boundary.
- **Medium:** API 26–28 DB+WAL snapshot path has not been exercised on an API 26–28 emulator/device.
- **Medium:** Cross-device backup restore has not been demonstrated.
- **Informational:** Physical target-device checks, including background restrictions and notification delivery, remain outstanding.

These are verification gaps, not proof that the corresponding functions are broken.

## Changes and commits

No application source or test code was changed by this audit. The reviewed implementation includes:
- `18e5bf45e850323bad7f92fa9673d15650318335` — Room-mediated v1→v2 migration validation test.
- `f73ea95b40f7317f4fdd2bf41e2f34614e38f48d` — instrumentation test warning cleanup.

The audit and status/build metadata are recorded separately in a documentation-only commit following this report. No changes are made to `main`, PR #1 or the PR #2 base branch; PR #2 remains Open + Draft.
