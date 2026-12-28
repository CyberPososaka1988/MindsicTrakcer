# Implementation status — audited scope

Last implementation follow-up: 2026-12-28. Latest CI-verified repository revision: `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`; PR Runs #739 (`52271997288`) and #740 (`52272000737`) both reached terminal success on this exact SHA. Latest application/source revision remains `06dcae0d88ab443a1fc34d758a437cc894f9b62f`; compare confirms the 21 commits after it changed workflow/agent/documentation files, not app source. Earlier source-level Runs #696/#697 also passed on `06dcae0d...`. Both latest runs are pull_request events; the push-only publication job was skipped, so no new raw APK release is claimed. Branch: `feature/yandex-music-history`. This status remains evidence-based; see BUILD.md for exact artifact evidence and the unified completion plan for scope and limitations.

## Current implementation

| Area | State | Evidence / limits |
|---|---|---|
| Android/Compose shell | Частично выполнено | New AppShell has four root destinations (Home, Music, Journal/Records, Analysis), nested Reports and tools/settings routes, unread-notification entry and responsive layout. Existing feature screens remain wired to the shell; full screen-by-screen UI redesign and all original-spec modules are not complete. The selective shell integration is included in application/source SHA `06dcae0...` and the repository revision passed PR Runs #739/#740. |
| Theme | Частично выполнено | Updated light/dark palettes, typography and shapes ported from the UI branch. Theme follows system appearance; no manual theme setting. The theme integration is included in application/source SHA `06dcae0...`; repository-level PR Runs #739/#740 passed. |
| Room | Частично выполнено | Schema v2; migration 1→2 preserves all legacy rows with colliding deduplication keys. Android 36 instrumentation executes MIGRATION_1_2 against real SQLite and checks row preservation, unique index and conflict behavior. `HistoricalMindsicDatabaseV1` reconstructs the original Room v1 entity model from repository commit `90c274110839331b0d44e761decb8c4c38a9092b`; the original and current Room compiler versions are both 2.8.5, and the only entity-model difference is the v2 unique index on `listening_events.deduplication_key`. Room opens the historical v1 database, migrates it and validates the resulting v2 identity hash. Exported Room schema snapshots remain outstanding. |
| CSV Mind Tracker | Частично выполнено | Share/OpenDocument, preview, supported encodings/delimiters/quoted fields, manual arbitrary-column mapping in importer and MoreScreen UI, automatic header matching and duplicate-header disambiguation. Only mood/energy/stress are persisted; nulls and import batch are retained. Identical re-import is deduplicated; correction uses filename + row number + local timestamp. If the corrected fingerprint collides with another row, the previous observation is retained and counted as a duplicate rather than deleted. Scale metadata/normalization remains absent; observed min/max are not treated as scale endpoints. An Android 36 instrumentation test now covers importer→repository→in-memory Room round-trip, idempotent re-import and correction conflict retention; file-backed/SAF interaction remains unverified. |
| CSV tests | Выполнено (JVM parser fixtures + Android Room integration) | JVM fixtures cover UTF-8/UTF-16/Windows-1251, delimiters, quoting, multiline fields, ambiguous headers, duplicate fingerprints and DST wall-clock preservation. `MoodImportRoomRoundTripInstrumentedTest` verifies Room-backed insert, re-import idempotency, successful correction, correction-key collision retention, timezone preservation and import-batch counters. File-backed/SAF interaction and scale metadata remain unverified. |
| Yandex token | Выполнено (storage/validation code) | AES-GCM Android Keystore vault, validation endpoint, user-confirmed real-token check in previous session. Token refresh absent. |
| Yandex history | Частично выполнено | Unofficial read-only HTTP adapter loads day tabs with fullModelsCount=200; unresolved track models with itemId.trackId/albumId are hydrated through POST /music-history/items in batches of 100 and joined back without collapsing repeated occurrences. Non-track items are filtered; unresolved tracks are counted; hasMore is unknown (null), not false. Manual sync into Room and prior user-confirmed sync remain. | No stable upstream play-event ID, no pagination or completeness guarantee, synthetic fixtures only (no new live response fixture), token refresh absent. |
| Sync/dedup | Частично выполнено | Transactional insert-ignore, unique key, received/inserted/duplicate counts and sync_history. Occurrence-derived key may be order-sensitive for same-track same-day occurrences. |
| Music dashboard/history | Частично выполнено | Room-backed counts, top artists/tracks, daily event counts, 50-row paging, date grouping and selectable 7/30/90-day or all-time analytics. Period filters apply to overview, rankings, daily activity and same-day mood/music associations; undated events are excluded from bounded periods. All-time chart explicitly shows only the latest 90 dated days while all-time totals/rankings use the archive. Instrumentation covers period boundaries, undated events and all-time counts. Album/genre rankings, music fingerprint and total played time remain absent. |
| Mood descriptive stats | Частично выполнено | Mean, median, observed min/max/latest and last-7-vs-previous-7 records. No scale normalization/time-period reports. |
| Correlation | Частично выполнено | Analytics screen now displays same-day Pearson and Spearman associations between imported music-event counts and daily mean mood/energy/stress. Coefficients are suppressed below n=8. Domain utility also implements day-lag alignment and BH adjustment; no p-values or significance claims. Day-only data cannot establish within-day ordering. |
| Insights/baseline/eras | Частично выполнено | PersonalBaselineEngine compares the last 7 calendar days with the preceding 30-day reference window, averages within each observed day, reports median/Q1/Q3 and requires at least 14 reference days plus 3 recent days. PersonalBaselineInsightDetector derives guarded outside-fence observations; MindsicApp persists them idempotently through InsightDao and Analytics UI supports dismissal. MusicEraEngine profiles monthly artist distributions, detects persistent transitions and builds era segments; MusicScreen displays readiness, eras and transitions. CrossDomainInsightsEngine is now implemented and displayed in Analytics: it evaluates daily music-event counts against daily mood/energy/stress means over a default 180-day window, aligns calendar-day lags 0–3 (positive lag means music precedes mood), and reports Pearson/Spearman coefficients with sample size, matched-day counts, source-day coverage and evidence level. Only explicitly dated music events are included; undated/malformed events are excluded, and unobserved days are not imputed as zero. Results are descriptive associations, not causal claims; no p-values or arbitrary effect-size cutoffs are presented. Music Eras remain descriptive and limited by day-based source history. |
| Markers | Частично выполнено | Records UI supports create/edit/delete of user-managed markers with title and local date/time validation; imported CSV observations remain separate. Monthly calendar day drilldown shows markers alongside imported mood entries and music-history events. Analytics compares equal-length 7/14/30-day calendar windows before and after each marker, excludes the marker date, equally weights observed daily mood means, reports observed-day coverage and counts only explicitly dated music events. Missing music dates are not interpreted as zero activity. `MarkerPeriodComparisonEngineTest` covers window boundaries, marker-day exclusion, daily weighting, missing values, undated events and invalid window lengths. Marker comparison cards now show active persisted insights whose explicit calendar periods overlap the before/after windows; the UI labels the relation as temporal context only. `MarkerInsightOverlayEngineTest` covers before/after/both-window overlap, ordering, dismissed insights and malformed/reversed dates. This overlay is derived at presentation time and does not change Room schema or insight lifecycle. |
| Experiments | Частично выполнено | ExperimentEngine validates and runs date-bounded predictor/outcome comparisons; versioned ExperimentSnapshotCodec persists results through ExperimentDao; MoreScreen supports create/edit/run/delete. Unit tests cover engine and snapshot codec. Limits: current predictor/outcome set only, no scheduled experiment runner or causal inference. |
| Custom rules | Частично выполнено | MoreScreen provides rule editing; RuleDefinitionValidator and versioned RuleDefinitionCodec validate/serialize definitions; CustomRuleDao persists them. RuleExecutionEngine builds evidence-aware contexts and evaluates stored rules; manual execution and periodic WorkManager scheduling are wired. The current action is evaluation/notification-oriented, not a general-purpose action automation system. |
| Notifications | Частично выполнено | AndroidNotificationDispatcher creates the channel and posts permitted system notifications; RuleEvaluationScheduler/Worker schedule periodic evaluation and deferred delivery; RuleNotificationService persists matches, applies quiet-hour/delivery policy and flushes pending items; MoreScreen exposes recent notification history/center and controls. Unit tests cover templates/time policy/limits. Actual delivery and background behavior on TECNO CAMON 30 remain unverified. |
| Reports | Частично выполнено | Reports destination supports arbitrary ISO date ranges, 7/30-day presets, date-bounded event/mood queries, summary, top artists/tracks and daily rows with explicit missing-day gaps; CSV export uses Android SAF and UTF-8 BOM. Saved report snapshots are versioned by PeriodReportSnapshotCodec, persisted through SavedReportDao, and exposed for deletion/history in ReportsScreen. No scheduled reports or archive bundle. |
| Calendar/dashboard config | Частично выполнено | Records screen has a month calendar with previous/next/today navigation, day activity counts and selected-day drilldown for mood entries, markers, dated music-history events and active persisted insights. Insight periods are mapped only from explicit periodStart/periodEnd dates: covered days receive a calendar marker and selecting a covered date shows the saved observation, its period, sample size and limitations. Dismissed, malformed and reversed periods are excluded; no event or insight date is inferred. Home dashboard supports local DataStore-backed widget enable/disable, reordering and reset-to-default for six cards (welcome/import, summary, latest emotional entry, source status, latest CSV import and saved insight preview). The insight card shows up to three active persisted descriptive observations and their explicit periods/sample sizes/limitations; the new widget is included in defaults while previously saved widget selections remain unchanged. `DashboardWidgetConfigTest` covers defaults, codec/order, unknown/duplicate IDs, toggle constraints and move boundaries. This is a working configurable dashboard foundation, not yet the full original-spec widget catalogue or a complete dashboard layout system. |
| Settings | Частично выполнено | Yandex, CSV and backup controls. DataStore-backed HH:MM:SS sync interval setting is now available; other settings are not implemented. |
| WorkManager | Частично выполнено | Added unique periodic Yandex worker with connected-network constraint, exponential retry, 24-hour default schedule and cancel on disconnect. User-configurable DataStore interval UI exists; physical device timing and battery behavior remain unverified. |
| Backup/restore | Частично выполнено | ZIP database v1, manifest, SHA-256, bounded extraction, SQLite integrity check and rollback. Export/Restore enforce the same 512 MiB DB limit; API 26–28 copy DB+WAL under a Room transaction and verify WAL frames plus integrity. Restore retains `.previous` until Room validates the replacement and backup-owned DataStore settings are committed. `restoreRecoversFromInjectedProcessDeathAtEveryDurableSwapBoundary` interrupts at five durable stages (marker staged, current moved to previous, replacement installed, Room validated, settings applied) and verifies restart recovery. `backupRestoresIntoAnIndependentApplicationDataSandbox` transfers a backup between separate DB/DataStore roots, verifies the source remains unchanged and restores target rows/settings. Push #614 and PR #615 pass on API 36/28/26. This is an isolated-sandbox simulation on one Android runtime, not a physical two-device test. Individual low-level rename/delete failures are not exhaustively injected; no password encryption. |
| Privacy | Частично выполнено | Local-first, Keystore token, allowBackup=false, no AI/ads/analytics SDK observed. Backup not encrypted; no complete security review. |
| CI / APK | Автоматически проверено | Текущие доказательства разделяют application/source и repository revisions; точные run IDs, артефакты и ограничения указаны в разделе CI Debug build ниже. Исторические #671/#672 на SHA `0a296116...` сохранены в BUILD.md как исторические, а не latest. Latest repository HEAD `3ba56e4d...` прошёл #739/#740; application/source SHA `06dcae0...` прошёл #696/#697. |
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
- docs/TECHNICAL_AUDIT_2026-12-27_IMPLEMENTATION_STATUS_CORRECTIONS.md — targeted verification correcting stale implementation claims for CSV mapping, Insights/Music Eras, experiments, rules, notifications and saved reports.
- docs/YANDEX_MUSIC_INTEGRATION.md — adapter and integration notes.
- docs/DATA_MODEL.md — current Room data model.

## Remaining scope

See the unified completion plan and the 2026-12-27 status-correction audit. Remaining work includes CSV scale metadata/normalization; stable Yandex event identity and API response fixtures; Paging for large datasets; more robust time-series inference; Music Eras refinements; richer experiment scenarios; expanded rule actions; notification/device delivery validation; exported Room schema snapshots; deterministic injection of individual low-level filesystem failures; physical two-device backup/restore and TECNO CL6 / Android 16 validation; full UI/load/device tests. The diagnostic report share flow still needs physical-device verification.

## Evidence-backed verification ledger

| Area | Status | Definition of done | Current evidence | Remaining limitation |
|---|---|---|---|---|
| CSV parser/import | Выполнено на уровне JVM fixtures и Android in-memory Room integration | Parser fixtures plus Room-backed repository test | Encodings, delimiters, quoting, multiline fields, duplicate headers, DST wall-clock behavior; Room instrumentation verifies insert, idempotent re-import, successful correction, conflict retention and batch counters | File-backed/SAF interaction and scale semantics remain unverified |
| Room migration | Частично проверено | Real SQLite-backed migration test plus authentic historical v1 Room model and full Room identity-hash validation; schema snapshot | Android 36 instrumentation executes `MIGRATION_1_2`, preserves all three legacy rows, verifies the unique index and constraint behavior. `HistoricalMindsicDatabaseV1` reproduces the v1 entities from commit `90c274110839331b0d44e761decb8c4c38a9092b`; Room opens and migrates that v1 database, then validates the v2 identity hash. Runs #614/#615 passed | Exported Room schema snapshots are not checked in |
| Backup/restore | Частично проверено | Export→restore round-trip, recovery after five durable interruption points, independent app-data roots on API 26–28/36 | `DatabaseBackupRoundTripInstrumentedTest` verifies tamper rejection, rows/settings restore, five deterministic interruption stages, restart recovery, source-sandbox preservation and target-sandbox restore. Push Run #614 and PR Run #615 passed on Android 36, 28 and 26 | Individual low-level filesystem failure injection and physical two-device transfer remain unverified |
| Yandex history | Частично проверено | Fixture-driven adapter behavior for model resolution, repeated occurrences and unknown completeness; no invented source events | Synthetic JVM fixtures cover inline and resolved models, optional response itemId, unresolved items, non-track filtering, repeated events and DAY_ONLY/UNKNOWN precision; CI Run #489 passed | No immutable play-event ID, event key remains occurrence/order-derived; no pagination or proven completeness; live anonymized account response and endpoint batch behavior remain unverified |
| CI Debug build | Успешно проверено | Source-level verification and latest repository-level verification are recorded separately. | Source SHA `06dcae0d88ab443a1fc34d758a437cc894f9b62f`: #696/#697 success, with raw Debug APK publication documented in BUILD.md. Latest repository HEAD `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`: PR Runs #739/#740 success; both build jobs passed AAR metadata, AndroidX/Compose audit, JVM tests, API 36 migration, API 28/26 backup/restore instrumentation, Debug APK assembly and artifact uploads. Artifacts: #739 `18042070434` (20,088,200-byte ZIP), #740 `18040607469` (20,088,200-byte ZIP). Both publish jobs were skipped because these were pull_request events; no raw APK release is claimed for `3ba56e4d...`. Debug only, not a signed production Release; physical-device behavior remains unverified. |
| Physical device | Не проверено | Install and exercise the app on TECNO CAMON 30 / TECNO CL6, Android 16, with recorded results | No device evidence in the current audit | Device validation remains outstanding |

## CSV fixture matrix — implemented in JVM parser tests

The following matrix is covered by `MindTrackerCsvImporterTest`; it validates parser behavior only and does not claim a full importer-to-Room round-trip:

| Fixture | Expected parser behavior | Required assertion |
|---|---|---|
| UTF-8 (with and without BOM) | Decode and parse without changing field values | Header/value round-trip |
| UTF-16 LE/BE with BOM | Detect BOM and decode correctly | Cyrillic headers and values preserved |
| Windows-1251 | Decode using the supported fallback | Cyrillic text preserved |
| Comma, semicolon and tab | Select the actual delimiter without splitting quoted values | Stable column count |
| Quoted fields with embedded delimiters/quotes | Apply CSV escaping rules | Exact field content |
| Multiline quoted field | Keep embedded newline inside one cell | One logical record |
| Duplicate/ambiguous headers | Preserve source columns and require disambiguation where needed | No silent wrong-column mapping |
| Identical rows / repeated import | Preserve current SHA-256 fingerprint semantics | Deterministic duplicate classification |

Required test layers: pure JVM parser fixtures first; importer/repository/Room round-trip separately. Keep expected outputs explicit. Do not change import semantics or the existing conservative correction policy merely to satisfy a fixture.

## Validation state

Latest CI-verified repository SHA: `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`; latest application/source SHA: `06dcae0d88ab443a1fc34d758a437cc894f9b62f`. PR Runs #739 (`52271997288`) and #740 (`52272000737`) both reached terminal `success` on the repository SHA. Their build jobs passed AAR metadata, AndroidX/Compose audit, JVM unit tests, Android 36 migration instrumentation, API 28/26 backup/restore instrumentation, Debug APK assembly and artifact upload. Debug artifact ZIPs: #739 ID `18042070434` (20,088,200 bytes), #740 ID `18040607469` (20,088,200 bytes). Both publish jobs were skipped for pull_request events; no raw APK release is claimed for this repository SHA. Earlier source-level runs #696/#697 passed on `06dcae0...`, and #696 published the raw Debug APK recorded in BUILD.md. These checks do not prove a signed Release build, physical-device behavior, physical two-device transfer, exhaustive low-level filesystem failure injection or checked-in Room schema snapshots.


## Development continuity

- Mandatory agent workflow: [docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md](DEVELOPMENT_CONTINUITY_PROTOCOL.md).
- Repository-level agent instructions: [AGENTS.md](../AGENTS.md).
- Latest CI-verified repository SHA: `3ba56e4d3a794b16a3b77ff5551291e09e8639c8` by PR Runs #739/#740; application/source SHA: `06dcae0d88ab443a1fc34d758a437cc894f9b62f`. Documentation-only commits after that SHA have not triggered Android CI due to workflow path filters. Exact artifacts and limitations are in BUILD.md. PR #2 remains Open + Draft. PR #5 is diverged from the current base; check the live compare before any integration. It is not merged or modified and must not be merged as-is.
- PR #2 remains Open + Draft. Do not merge. `main`, PR #1 and the base branch remain untouched.


## Marker timeline overlay follow-up

- Added a date-aligned daily metric timeline for mood, energy and stress in Analytics. User markers within the observed date range are rendered as vertical overlays; missing metric dates remain gaps and are not interpolated.
- Daily values are averaged per calendar day before plotting. Null and non-finite metric values are excluded. Markers outside the observed date range are not shown.
- Added JVM tests for daily aggregation, missing-date gaps, marker positioning, out-of-range markers and empty/non-finite input.
- Source change `e4c6941bf195d295b1e69307ab1ae2b8512ce5bb` added the date-aligned marker timeline and its JVM tests without changing persistence, database schema, imported observations or marker comparison semantics. This source revision is included in the later application/source revision `06dcae0d88ab443a1fc34d758a437cc894f9b62f`, which passed Runs #696/#697; the later repository HEAD `3ba56e4d3a794b16a3b77ff5551291e09e8639c8` passed #739/#740. The earlier statement that CI was pending on `e4c6941...` is historical and superseded.

## Marker-period comparison follow-up

The comparison is descriptive, not causal. It uses complete calendar-day windows of equal length immediately before and after the marker and excludes the marker's own calendar day because the imported observations do not support reliable cross-source within-day ordering. Mood/energy/stress values are averaged within each observed day first, then observed days receive equal weight. The UI reports the number of observed days on each side; a missing metric remains missing. Music output reports counts and distinct dates only for events with an explicit `occurredDate`; it does not infer zero listening on dates without imported events. No database migration or persistence contract change was required.

## UI integration and audit follow-up — 2026-12-28

The current UI integration is intentionally selective. Navigation.kt, theme/Theme.kt and the MindsicApp routing adaptation are in the functional branch. Existing Yandex, analytics, import, report, rules, notification and backup/restore flows remain the active implementations. Reports are reachable from Analytics; settings/tools and notification center are reachable from the AppShell actions. The old UI branch is diverged from the functional branch; always check the live compare before integration. Its app/music orchestration is not safe to merge wholesale. The remaining standalone UI screens are not yet ported. See FINAL_AUDIT_AND_COMPLETION_PLAN.md for the file-level decision and open risks.

The CSV correction identity still uses source filename + row number + local timestamp. Same-basename file collisions remain a P1 risk requiring a stable source-file identity design and likely a Room persistence migration; no schema or import semantics were changed in this pass. Yandex history still has no guaranteed pagination/completeness signal or immutable play-event ID. Collection-wide observeAll() usage remains a scaling risk without a large-dataset benchmark.

## Development continuity remediation — 2026-12-28

### Метрики до изменений

- Эпизоды преждевременной остановки: **6**; распределение: **6 POLICY**.
- Устаревший SHA в state.json на baseline 2026-12-28 08:42 UTC: **0a29611659ebe4c3dc029660b7c0aae6a9f62a6a**; live HEAD на момент того baseline был **06dcae0d88ab443a1fc34d758a437cc894f9b62f**. Это историческая метрика до последующих documentation-only commits.
- Обязательное стартовое чтение (AGENTS.md, docs/state.json, DEVELOPMENT_CONTINUITY_PROTOCOL.md, IMPLEMENTATION_STATUS.md): **≈14 130 токенов** по оценке размера текста (56 514 символов / 4); это оценка, не точный tokenizer count.
- Cancelled runs среди последних 100 на baseline: **60/100** (35 success, 5 failure).

### Результат этой итерации

- Добавлены явный terminal gate, асинхронный CI-цикл, восстановление после временных API-ошибок и дифференциальные проверки; схема handoff будет отражена в state.json.
- Workflow пропускает Android build для изменений только в документации/Markdown; изменения workflow по-прежнему запускают проверку. Существующая concurrency-группировка по workflow + event + ref сохранена, чтобы push/pull_request и их publish semantics не отменяли друг друга.
- Исторические показатели 6 POLICY и 60 cancelled/100 не меняются задним числом. Снижение частоты остановок и cancelled runs можно измерить только на последующих рабочих сессиях и новых 100 runs.
- Документационный terminal gate не является внешним фоновым оркестратором; непрерывное выполнение после окончания активной сессии остаётся вне scope репозитория.


### Terminal-gate replay: historical episode #696/#697

- **Next execution step:** confirm terminal status for both runs on SHA `06dcae0d88ab443a1fc34d758a437cc894f9b62f`, inspect the build job's terminal steps and the push-run artifacts, then continue the already authorized next product task/handoff. The live evidence shows both runs completed successfully; push published the Debug APK, while PR publication was correctly skipped.
- **What prevented progress:** nothing technical or permission-related. CI was active when the historical agent ended its turn; polling/reading job steps and artifact metadata were available.
- **Stop class:** `POLICY`.
- **Was stopping legitimate:** **NO**. A known, authorized next action remained.
- **Did the answer change versus the audit episode:** **NO**. The documentation now states the correct terminal-gate behavior and makes the illegitimacy explicit, but it does not mechanically force a chat agent or keep a session alive. This replay confirms the documentation contract, not an external orchestrator.
- **External runner:** true background continuation after the active session ends remains outside repository scope and requires a separately deployed orchestrator.


## Three-day minimum-data warning — 2026-12-28

- Analytics now counts distinct local calendar dates that contain at least one finite mood, energy or stress observation. Multiple records on one date count as one observed day; malformed dates, rows with no metric values and non-finite-only rows are excluded.
- The Analytics screen displays a small red conversational warning at the bottom when fewer than 3 distinct observed days are available. It reports the current `n`, asks for at least 3 days, and says the result may be inaccurate.
- The warning is advisory only: existing descriptive calculations and the screen remain available so the user can test the app without entering mood data every day.
- The separate cross-domain correlation rule remains unchanged: Pearson/Spearman coefficients are still suppressed below 8 matched dates. The 3-day threshold is a general minimum-data warning, not a claim that a 3-point correlation is statistically reliable.
- Added `DescriptiveAnalyticsTest.countsDistinctCalendarDaysWithAtLeastOneFiniteObservation` for duplicate dates, empty values, malformed dates and non-finite values.
- Source/test commit: `f6096f868cfcaa4ef4855bd571a9ce81f6c7d623`. Push Run #794 and PR Runs #795/#796 were queued/in progress when this note was written; do not treat CI as passed until all applicable runs reach terminal success on the exact source SHA.


## UI branch divergence remediation — 2026-12-28

### Verified live Git state

- Repository default branch: `main` (`b33fe5cbfb1019e053cc94fdef91d0f80040afe8`).
- Functional working branch at diagnosis: `feature/yandex-music-history` — `c5bbe30c9879139a06169e9b10618d5ff4b6c7da`.
- UI branch: `feature/full-ui-ux-redesign` — `83b7426b8627255dfc392cc9326ce4eb7a367dd6`.
- Merge base: `a021c4a118d7b6dfaba2178d34ca61a4e65127d9`.
- Relative to the functional working branch, the UI branch is **3 commits ahead and 113 commits behind**. The three UI-only commits are:
  - `b73dd71fc4668a1eb2ba2dd38a2cd5cf37a9ef52` — palettes/typography and isolated UI review workflow.
  - `dfcd06b8e5c60fd5b3d44c3f7482907dd9c7e691` — new screen files, navigation/UI flows, MusicScreen rewrite, manifest/resources and emulator review.
  - `83b7426b8627255dfc392cc9326ce4eb7a367dd6` — rule-editor baseline reference and UI-review accessibility targeting.
- Live PR state: PR #2 Open + Draft (head `feature/yandex-music-history`, base `fix/androidx-api36-aar-metadata`); PR #5 Open, not merged; PR #6 Open, not merged. No PR was merged or retargeted.
- Current exact-SHA PR workflow runs #820 (`52296289950`) and #821 (`52296293269`) both completed successfully on `c5bbe30c9879139a06169e9b10618d5ff4b6c7da`. Verified steps include AAR metadata, AndroidX/Compose audit, JVM unit tests, API 36 Room migration instrumentation, API 28/API 26 backup-restore instrumentation, Debug APK assembly and artifact upload. The beta publication job was skipped for PR events.

### Classification of UI-only changes

- **Visual/theme:** `Theme.kt` changes the palette/typography, but the live blob SHA is identical in both branches; this part is already present in the working branch.
- **Navigation:** `Navigation.kt` is part of the prior selective integration and the working branch already contains the navigation shell; no duplicate transplant is needed.
- **Manifest/resources:** the live `AndroidManifest.xml` is byte-identical in both branches. UI branch launcher/style resource additions are coupled to that existing setup and were not independently transplanted.
- **Screen/UI orchestration:** UI branch adds `Analysis.kt`, `Components.kt`, `Home.kt`, `Journal.kt`, `Reports.kt`, `Settings.kt`, and `Tools.kt`; it also substantially rewrites `MindsicApp.kt` and `MusicScreen.kt`. These are an alternate split-screen/orchestration implementation. The working branch's `MindsicApp.kt` is 4,013 lines versus 691 lines on the UI branch and contains later business flows; replacing it would remove or regress current functionality. The UI branch's MusicScreen is also a divergent implementation and was not accepted wholesale.
- **Business logic/data:** no Room schema or migration file is among the UI branch's unique changed paths. Some screen code does orchestrate history queries, analytics and marker workflows, but its integration points are coupled to the alternate UI implementation and were not proven drop-in compatible.
- **CI/test tooling:** `.github/workflows/android.yml`, `.github/scripts/ui-review.py`, `.github/scripts/ui-review.sh`, and `HistoryQueryTest.kt` add UI-branch-only emulator review behavior. These changes were not copied because they modify CI behavior and require separate compatibility review.
- **Already integrated / superseded:** theme, manifest and navigation foundations are present in the working tree; `MindsicApp.kt` has a selective adaptation, not a wholesale replacement. No additional UI-only change was proven safe for direct transfer from the three unique commits.

### Integration decision and result

- Rejected full merge, rebase and wholesale cherry-pick: the branch is 113 commits behind and has large, overlapping application/CI changes; these approaches risk reverting newer business logic and disrupting PR history.
- Rejected cherry-picking the three commits as a unit: commit 2 contains the large alternate screen implementation and workflow changes; commit 3 depends on files from that alternate structure.
- Chosen method: preserve the functional branch as the source of truth; retain the already integrated shared UI foundations; defer only the screen-level redesign to future file-by-file adaptation after API compatibility review.
- Created a fresh integration branch from the exact current functional HEAD: `integration/ui-divergence-2026-12-28-r2`, based on `c5bbe30c9879139a06169e9b10618d5ff4b6c7da`. The earlier `integration/ui-divergence-2026-12-28` branch was not reused: it has a separate stale history (6 ahead / 12 behind the working branch) and only documentation-level tree differences in the live compare.
- No application source, database schema, migrations, data contracts, original branches, `main`, PR #1/#2/#5/#6, or repository settings were changed. No force-push, destructive operation, or PR merge was performed.
- The new integration branch is a safe current-base checkpoint. It intentionally contains no wholesale UI import; no empty PR was opened.

### Residual work and risk

The remaining screen redesign is not complete. Future work must adapt the UI-only screens to current repositories/ViewModels and preserve the current Yandex, analytics, import, reports, rules, notifications and backup/restore flows. This branch-divergence task does not claim completion of the full UI redesign or product readiness.
