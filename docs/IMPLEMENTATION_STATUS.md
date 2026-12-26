# Implementation status — audited scope

Last implementation follow-up: 2026-12-26, code SHA 8496f1c4eda3732cb814e2dc5cf96b6f24897309. Branch: feature/yandex-music-history. This status is intentionally conservative; the source tree and tests, not the presence of entities or dependencies, determine completion. See TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md.

## Current implementation

| Area | State | Evidence / limits |
|---|---|---|
| Android/Compose shell | Частично выполнено | Kotlin, Compose, Material 3, five destinations. No full navigation from original spec. |
| Theme | Частично выполнено | Palette and system light/dark theme. No manual theme setting. |
| Room | Частично выполнено | Schema v2, migration 1→2 now preserves all legacy rows with colliding deduplication keys by assigning deterministic suffixes before the unique index is created. If .previous remains after an interrupted restore, startup opens Room on IO and validates the schema before deleting the rollback copy; normal startup remains lazy. MindsicDatabaseMigrationTest verifies emitted migration SQL, not a real Room/SQLite migration. Migration instrumentation tests and schema snapshots remain outstanding. |
| CSV Mind Tracker | Частично выполнено | Share/OpenDocument, preview, supported encoding/delimiters/quoted fields, only mood/energy/stress persisted, nulls and import batch. Identical re-import is deduplicated; correction uses filename + row number + local timestamp. If the corrected fingerprint collides with another row, the previous observation is retained and counted as a duplicate rather than deleted. Ambiguous rows are preserved rather than overwritten. No manual column mapping or known-scale normalization. |
| CSV tests | Выполнено (ограниченные unit-сценарии) | Parser tests cover headers, nulls, multiline quotes, delimiters, UTF-16LE BOM, fingerprints and preservation of offsetless wall-clock values through DST gap/overlap dates. MoodImportRepositoryTest verifies the DAO correction-conflict policy with a proxy: no delete call occurs when UPDATE IGNORE reports a unique-key conflict. Full importer/Room round-trip is not tested. |
| Yandex token | Выполнено (storage/validation code) | AES-GCM Android Keystore vault, validation endpoint, user-confirmed real-token check in previous session. Token refresh absent. |
| Yandex history | Частично выполнено | Unofficial HTTP adapter, day tabs, fullModelsCount=200, mapping and manual sync into Room. User-confirmed successful sync. No stable server event ID guarantee, pagination/completeness or current live revalidation in this audit. Transient API validation failure no longer prompts token re-entry; saved token can be rechecked or used for manual sync. |
| Sync/dedup | Частично выполнено | Transactional insert-ignore, unique key, received/inserted/duplicate counts and sync_history. Occurrence-derived key may be order-sensitive for same-track same-day occurrences. |
| Music dashboard/history | Частично выполнено | Room-backed counts, top artists/tracks, daily event counts, 50-row paging, date grouping. No period filters, album/genre rankings, music fingerprint or total played time. |
| Mood descriptive stats | Частично выполнено | Mean, median, observed min/max/latest and last-7-vs-previous-7 records. No scale normalization/time-period reports. |
| Correlation | Частично выполнено | Analytics screen now displays same-day Pearson and Spearman associations between imported music-event counts and daily mean mood/energy/stress. Coefficients are suppressed below n=8. Domain utility also implements day-lag alignment and BH adjustment; no p-values or significance claims. Day-only data cannot establish within-day ordering. |
| Insights/baseline/eras | Не выполнено | Entity exists for insights; no detector/baseline/eras engine or full UI. |
| Markers | Частично выполнено | Entity and basic DAO observe/insert only; no CRUD UI/timeline integration. |
| Experiments | Не выполнено | Entity only; no runner/config validation/results UI. |
| Custom rules | Частично выполнено | Typed AND/OR/NOT AST evaluator with numeric, percent-change and personal-baseline predicates plus unit tests; no editor, serialization, persistence or execution scheduler. |
| Notifications | Частично выполнено | Pure template renderer with variable whitelist/fallback behavior and unit tests; no Android channel/delivery scheduler, quiet hours, dedup/rate policy or 25-item inbox. |
| Reports | Частично выполнено | Date-bounded pure report aggregation for events, unique tracks/artists, top lists and daily mood/energy/stress with explicit missing-day gaps; unit tests. No report UI, persistence, export or period presets. |
| Calendar/dashboard config | Не выполнено | Date fields exist; no calendar/custom dashboard workflow. |
| Settings | Частично выполнено | Yandex, CSV and backup controls. DataStore-backed HH:MM:SS sync interval setting is now available; other settings are not implemented. |
| WorkManager | Частично выполнено | Added unique periodic Yandex worker with connected-network constraint, exponential retry, 24-hour default schedule and cancel on disconnect. User-configurable DataStore interval UI exists; physical device timing and battery behavior remain unverified. |
| Backup/restore | Частично выполнено | ZIP database, manifest, SHA-256, bounded extraction, SQLite integrity check and rollback. Android 10+ uses VACUUM INTO; API 26–28 copy DB+WAL under a Room transaction, establish a read snapshot, checkpoint only the private copy and verify all WAL frames plus integrity_check. Restore keeps .previous until Room validates the restored schema. Legacy manifests without syncInterval preserve the current DataStore value. No password encryption, crash-injection round-trip or proven cross-device restore. |
| Privacy | Частично выполнено | Local-first, Keystore token, allowBackup=false, no AI/ads/analytics SDK observed. Backup not encrypted; no complete security review. |
| CI / APK | Автоматически проверено на code SHA 8496f1c | Push Run #218 and PR Run #219 both succeeded: AAR metadata, AndroidX/Compose audit, unit tests, Debug APK assembly and artifact upload. MindsicTrakcer-debug artifact ID 17928067017, size 19,562,385 bytes, expires 2027-01-09. No Gradle wrapper. Debug CI artifact is not a signed release APK. |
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
- docs/TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md — post-fix verification for time handling, CSV identity, Room migration and backup/restore.
- docs/YANDEX_MUSIC_INTEGRATION.md — adapter and integration notes.
- docs/DATA_MODEL.md — current Room data model.

## Remaining scope

See the unified completion plan. Major outstanding work includes Other DataStore settings and notification scheduling; manual CSV mapping/scale metadata; stable Yandex event identity and API response fixtures; Paging for all large datasets; period-based music and emotional analytics; defensible time-series inference; Insights Engine/Personal Baseline/Music Eras; marker CRUD; experiment runner; typed rule editor/serialization/persistence; local notification pipeline and 25-item Notification Center; reports and exports; calendar; configurable dashboards; password-encrypted backups and tested restore; full UI/instrumentation/load/device tests. The diagnostic report share action is now present but still needs a device-level share-flow check.

## Validation state

Unit tests cover CSV parsing (including offsetless DST dates), CSV correction-conflict handling at the DAO boundary, migration SQL preservation behavior, descriptive analytics, Pearson, StatisticalAnalysis, sync interval validation, notification template rendering, typed rule evaluator and period report engine. On code SHA 8496f1c4eda3732cb814e2dc5cf96b6f24897309, GitHub Actions push Run #218 and PR Run #219 both passed, including Debug APK assembly and uploads. The APK is an Actions artifact, not a signed release. Neither these unit tests nor CI replace Room instrumentation, backup/restore crash tests or physical-device validation.
