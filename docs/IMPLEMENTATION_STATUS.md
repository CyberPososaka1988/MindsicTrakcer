# Implementation status — audited scope

Last implementation follow-up: 2026-12-26, code SHA d3e2048a2de1ff28d3d2d99bafee9434c113063a. Branch: feature/yandex-music-history. This status is intentionally conservative; the source tree and tests, not the presence of entities or dependencies, determine completion. See TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md and TECHNICAL_AUDIT_2026-12-26_BACKUP_RESTORE_FOLLOW_UP.md.

## Current implementation

| Area | State | Evidence / limits |
|---|---|---|
| Android/Compose shell | Частично выполнено | Kotlin, Compose, Material 3, five destinations. No full navigation from original spec. |
| Theme | Частично выполнено | Palette and system light/dark theme. No manual theme setting. |
| Room | Частично выполнено | Schema v2, migration 1→2 preserves all legacy rows with colliding deduplication keys by assigning deterministic suffixes before creating the unique index. If .previous remains after interrupted restore, startup copies it when needed, opens Room on IO and validates the replacement before deleting the original rollback copy; a partial recovery copy is retryable. Normal startup remains lazy. MindsicDatabaseMigrationTest verifies emitted SQL, not a real Room/SQLite migration. Migration instrumentation tests and schema snapshots remain outstanding. |
| CSV Mind Tracker | Частично выполнено | Share/OpenDocument, preview, supported encoding/delimiters/quoted fields, only mood/energy/stress persisted, nulls and import batch. Identical re-import is deduplicated; correction uses filename + row number + local timestamp. If the corrected fingerprint collides with another row, the previous observation is retained and counted as a duplicate rather than deleted. Ambiguous rows are preserved rather than overwritten. No manual column mapping or known-scale normalization. |
| CSV tests | Выполнено (ограниченные unit-сценарии) | Parser tests cover headers, nulls, multiline quotes, delimiters, UTF-16LE BOM, fingerprints and preservation of offsetless wall-clock values through DST gap/overlap dates. MoodImportRepositoryTest verifies the DAO correction-conflict policy with a proxy: no delete call occurs when UPDATE IGNORE reports a unique-key conflict. Full importer/Room round-trip is not tested. |
| Yandex token | Выполнено (storage/validation code) | AES-GCM Android Keystore vault, validation endpoint, user-confirmed real-token check in previous session. Token refresh absent. |
| Yandex history | Частично выполнено | Unofficial HTTP adapter, day tabs, fullModelsCount=200, mapping and manual sync into Room. User-confirmed successful sync. No stable server event ID guarantee, pagination/completeness or current live revalidation in this audit. Transient API validation failure no longer prompts token re-entry; saved token can be rechecked or used for manual sync. |
| Sync/dedup | Частично выполнено | Transactional insert-ignore, unique key, received/inserted/duplicate counts and sync_history. Occurrence-derived key may be order-sensitive for same-track same-day occurrences. |
| Music dashboard/history | Частично выполнено | Room-backed counts, top artists/tracks, daily event counts, 50-row paging, date grouping. No period filters, album/genre rankings, music fingerprint or total played time. |
| Mood descriptive stats | Частично выполнено | Mean, median, observed min/max/latest and last-7-vs-previous-7 records. No scale normalization/time-period reports. |
| Correlation | Частично выполнено | Analytics screen now displays same-day Pearson and Spearman associations between imported music-event counts and daily mean mood/energy/stress. Coefficients are suppressed below n=8. Domain utility also implements day-lag alignment and BH adjustment; no p-values or significance claims. Day-only data cannot establish within-day ordering. |
| Insights/baseline/eras | Не выполнено | Entity exists for insights; no detector/baseline/eras engine or full UI. |
| Markers | Частично выполнено | Records UI now supports create/edit/delete of user-managed markers with title and local date/time validation; imported CSV observations remain separate. Unit tests cover the validator. Timeline integration, period comparison and broader marker insights remain outstanding. |
| Experiments | Не выполнено | Entity only; no runner/config validation/results UI. |
| Custom rules | Частично выполнено | Typed AND/OR/NOT AST evaluator with numeric, percent-change and personal-baseline predicates plus unit tests; no editor, serialization, persistence or execution scheduler. |
| Notifications | Частично выполнено | Pure template renderer with variable whitelist/fallback behavior and unit tests; no Android channel/delivery scheduler, quiet hours, dedup/rate policy or 25-item inbox. |
| Reports | Частично выполнено | Date-bounded pure report aggregation for events, unique tracks/artists, top lists and daily mood/energy/stress with explicit missing-day gaps; unit tests. No report UI, persistence, export or period presets. |
| Calendar/dashboard config | Не выполнено | Date fields exist; no calendar/custom dashboard workflow. |
| Settings | Частично выполнено | Yandex, CSV and backup controls. DataStore-backed HH:MM:SS sync interval setting is now available; other settings are not implemented. |
| WorkManager | Частично выполнено | Added unique periodic Yandex worker with connected-network constraint, exponential retry, 24-hour default schedule and cancel on disconnect. User-configurable DataStore interval UI exists; physical device timing and battery behavior remain unverified. |
| Backup/restore | Частично выполнено | ZIP database v1, manifest, SHA-256, bounded extraction, SQLite integrity check and rollback. Export and Restore enforce the same 512 MiB DB limit; `DatabaseBackupManagerTest` covers under-limit, over-limit and empty snapshots. Android 10+ uses VACUUM INTO; API 26–28 copy DB+WAL under a Room transaction while retaining the read cursor, checkpoint only the private copy and verify all WAL frames plus integrity_check. Restore/recovery copy .previous and retain the original until Room validates the replacement. Legacy manifests without syncInterval preserve the current DataStore value. No password encryption, crash-injection round-trip or proven cross-device restore. |
| Privacy | Частично выполнено | Local-first, Keystore token, allowBackup=false, no AI/ads/analytics SDK observed. Backup not encrypted; no complete security review. |
| CI / APK | Автоматически проверено на code SHA d3e2048 | Push Run #228 and PR Run #229 succeeded: AAR metadata, AndroidX/Compose audit, unit tests, Debug APK assembly and artifact upload. Push Debug artifact ID 17929356157, size 19,584,771 bytes; PR artifact ID 17928549589, size 19,584,773 bytes; both expire 2027-01-09. No Gradle wrapper. Debug CI artifacts are not signed release APKs. |
| Diagnostic report | Частично выполнено | More screen provides a share action and optional user description. The report includes app/device/Android version, record counts and latest sync status; token, track metadata and emotional values are excluded. No automatic crash-log collection or remote submission. |
| Device validation | Не подтверждено | No physical TECNO CL6 / Android 16 test evidence. |

## Statistical changes in this audit increment

- Added StatisticalAnalysis: Pearson and Spearman with tied-rank average ranks.
- Enforced the source-spec evidence threshold: fewer than 8 matched observations returns no coefficient.
- Labels 8–19 as preliminary, 20–29 as exploratory analysis, and 30+ as eligible for additional stability assessment.
- Added explicit daily lag alignment where positive lag means music precedes mood by complete calendar days; negative lag means mood precedes music. Missing dates are omitted, never interpolated.
- Added Benjamini–Hochberg adjusted p-value utility. The current UI does not claim p-values or significance because a suitable time-series inference model has not been implemented.
- Added focused tests for sample thresholds, Spearman, ties, daily lag alignment, BH order and invalid p-values.

## Documents

- docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md — original 29-section traceability, 30-case matrix, defects, dependencies and final implementation plan.
- docs/TECHNICAL_SPECIFICATION_V2.md — clarified technical semantics and acceptance criteria; no original scope removed.
- docs/TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md — post-fix verification for time handling, CSV identity and Room migration.
- docs/TECHNICAL_AUDIT_2026-12-26_BACKUP_RESTORE_FOLLOW_UP.md — follow-up on rollback recovery and symmetric 512 MiB backup limits.
- docs/YANDEX_MUSIC_INTEGRATION.md — adapter and integration notes.
- docs/DATA_MODEL.md — current Room data model.

## Remaining scope

See the unified completion plan. Major outstanding work includes Other DataStore settings and notification scheduling; manual CSV mapping/scale metadata; stable Yandex event identity and API response fixtures; Paging for all large datasets; period-based music and emotional analytics; defensible time-series inference; Insights Engine/Personal Baseline/Music Eras; marker timeline/period integration; experiment runner; typed rule editor/serialization/persistence; local notification pipeline and 25-item Notification Center; reports and exports; calendar; configurable dashboards; password-encrypted backups and tested restore; full UI/instrumentation/load/device tests. The diagnostic report share action is now present but still needs a device-level share-flow check.

## Validation state

Unit tests cover CSV parsing (including offsetless DST dates), CSV correction-conflict handling at the DAO boundary, migration SQL preservation behavior, marker input validation, bounded backup snapshot sizes, descriptive analytics, Pearson, StatisticalAnalysis, sync interval validation, notification template rendering, typed rule evaluator and period report engine. On code SHA d3e2048a2de1ff28d3d2d99bafee9434c113063a, GitHub Actions push Run #228 and PR Run #229 both passed, including Debug APK assembly and uploads. The APK is an Actions artifact, not a signed release. Neither these unit tests nor CI replace Room instrumentation, backup/restore crash tests or physical-device validation.
