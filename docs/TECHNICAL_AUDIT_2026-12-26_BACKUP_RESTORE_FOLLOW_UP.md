# Follow-up: backup/restore integrity and bounded export

Date: 2026-12-26  
Repository: CyberPososaka1988/MindsicTrakcer  
Branch: feature/yandex-music-history  
Verified code SHA: d3e2048a2de1ff28d3d2d99bafee9434c113063a  
PR #2: Open, Draft, not merged; base fix/androidx-api36-aar-metadata.

This report supplements TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md. The previous audit and follow-up are preserved unchanged.

## 1. Rollback recovery

In MindsicDatabase.kt, startup recovery and the fallback after a failed Room open now copy .previous to the current database path instead of consuming the rollback file with rename. The original .previous remains available until Room opens and validates the copied schema. If the process is interrupted during copying, the partial current file can be discarded and the copy retried on the next launch. Normal startup without .previous remains lazy.

This is a code-level correction. No Android instrumentation test currently injects process termination during each copy/rename boundary; that runtime guarantee remains unverified on a device.

## 2. Consistent API 26–28 backup snapshot

For Android 8–9, snapshotLegacyDatabase captures the main SQLite file and WAL inside a Room transaction. The SELECT cursor is held open during both file copies, retaining the WAL reader end mark. The copied WAL is checkpointed only in the private snapshot; code checks checkpoint busy status, frame completion, residual WAL length and PRAGMA integrity_check before returning its bytes.

The live database is not switched to the temporary copy. Android 10+ continues to use VACUUM INTO. The implementation is covered by CI compilation/unit suites, not by runtime testing on API 26–28 devices or emulator.

SQLite WAL reference: https://www.sqlite.org/wal.html.

## 3. Export/Restore size symmetry

Both Export snapshot paths now call readSnapshotBounded before reading the snapshot into memory:
- API 29+ after VACUUM INTO;
- API 26–28 after the private DB+WAL snapshot is checkpointed and validated.

The reader checks that the file exists, is non-empty and is at most the same 512 MiB limit that Restore enforces on the ZIP database entry. After readBytes it verifies that the observed byte count still matches the pre-read file length and remains within the limit. Export therefore cannot create a database archive that the app's own Restore rejects solely because Export failed to apply the Restore size limit.

Added DatabaseBackupManagerTest:
- boundedSnapshotReaderAcceptsDatabaseWithinLimit;
- boundedSnapshotReaderRejectsOversizedDatabaseBeforeReading;
- boundedSnapshotReaderRejectsEmptyDatabase.

These use small temporary files and a small injected limit; no large test file or new test dependency is needed.

## 4. CI and Debug artifact

On code SHA d3e2048a2de1ff28d3d2d99bafee9434c113063a:
- push Run #228: Success;
- PR Run #229: Success.

Both runs completed AAR metadata validation, AndroidX/Compose dependency audit, unit tests, Debug APK assembly and upload.

Push #228 artifacts:
- MindsicTrakcer-debug, ID 17929356157, 19,584,771 bytes, expires 2027-01-09;
- MindsicTrakcer-build-diagnostics, ID 17929785040, 10,674 bytes, expires 2027-01-09.

PR #229 artifacts:
- MindsicTrakcer-debug, ID 17928549589, 19,584,773 bytes, expires 2027-01-09;
- MindsicTrakcer-build-diagnostics, ID 17929346667, 10,674 bytes, expires 2027-01-09.

Push run: https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/51992063441  
PR run: https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/51992068824

These are Debug artifacts from CI, not signed Release APKs. No physical-device validation is claimed.

## 5. Marker feature already added to this branch

Commit cadce3832a90887e0d356720a81fcaa9770e4a82 adds basic user-managed marker CRUD in Records UI, input validation and unit tests. Imported CSV observations remain separate and are not editable as markers. The marker feature is partially complete: timeline integration, calendar overlays and period comparison remain outstanding.

## 6. Remaining limits

- No Room migration/restore instrumentation matrix.
- No process crash injection during restore/recovery.
- No runtime confirmation on Android API 26–28.
- No proven cross-device backup round-trip.
- ZIP format v1 has no password encryption.
- Physical TECNO CAMON 30 / Android 16 sessions are not performed by this CI.
- Original full user-provided technical specification is not present in the current Git tree; this update preserves its existing traceability and does not infer missing requirements.

## Commits

- e0597c8c5cc4a95c67c93d0ff76f38a9939f783c — preserve .previous until Room validates recovery copy.
- cadce3832a90887e0d356720a81fcaa9770e4a82 — add user-managed event markers.
- d3e2048a2de1ff28d3d2d99bafee9434c113063a — apply matching size limit to backup export snapshots.
