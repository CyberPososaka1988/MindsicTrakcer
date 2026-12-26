# Targeted implementation-status correction — 2026-12-27

## Audit passport

- Repository: `CyberPososaka1988/MindsicTrakcer`.
- Branch: `feature/yandex-music-history`.
- Checked HEAD: `acaa9314b80c2a133b50af4159295df9a2f72c27`.
- PR #2: Open + Draft; not merged.
- PR #1 and `main`: not changed.
- Type: targeted implementation/documentation consistency audit.
- Scope: CSV column mapping, Insights/Music Eras, experiments, custom rules, notifications and saved reports.
- Method: GitHub source inspection, test inspection and CI result verification. No local checkout was available in the execution environment; no physical device was used.
- CI evidence: PR Run #447, ID `52010778343`, completed successfully on the checked HEAD. AAR metadata, AndroidX/Compose audit, unit tests, Debug APK assembly and artifact upload all succeeded.

## Summary

The current implementation-status document and the older completion audit contained several stale statements. The source tree already contains more functionality than those statements described. These are documentation mismatches, not newly discovered application defects.

The seven commits between code SHA `a842f6d1ad52acd72e0fd06d067b147104869eb7` and checked HEAD `acaa9314b80c2a133b50af4159295df9a2f72c27` changed documentation only; the application source was unchanged. The successful Run #447 therefore validates the source tree represented by the checked HEAD.

## Findings

### 1. Manual arbitrary-column CSV mapping

**Status:** Implemented; automated unit coverage passed.  
**Priority:** Informational — stale documentation, not a code defect.

Evidence:
- `app/src/main/java/com/mindsictrakcer/app/data/importer/MindTrackerCsvImporter.kt`: `CsvColumnMapping`, automatic header matching, `validateMapping`, arbitrary date/date-time/time and mood/energy/stress indexes, and ambiguous-header handling.
- `app/src/main/java/com/mindsictrakcer/app/ui/MindsicApp.kt`: `MoreScreen` exposes the column selectors; `onApplyColumnMapping` re-reads the selected URI with the chosen mapping before import.
- `app/src/test/java/com/mindsictrakcer/app/data/importer/MindTrackerCsvImporterTest.kt`: tests `unrecognizedHeadersReturnPreviewForManualMappingInsteadOfFailingImport`, `mapsArbitraryColumnsAfterUserSelection`, `duplicateAutomaticHeadersRequireManualDisambiguation`, and `rejectsReusingOneColumnForMultipleFields`.

Limits:
- Scale endpoints are not present in the CSV source model and are not inferred from observed min/max.
- Scale metadata/normalization remains outstanding.
- Full importer-to-Room round-trip and physical SAF interaction were not demonstrated by these unit tests.

### 2. Personal Baseline insights and Music Eras

**Status:** Partially implemented; stale “unimplemented” wording corrected.  
**Priority:** Informational — documentation mismatch.

Evidence:
- `PersonalBaselineInsightDetector.detect` in `app/src/main/java/com/mindsictrakcer/app/domain/analytics/PersonalBaselineInsightDetector.kt`.
- `MindsicApp.kt` observes mood entries, runs the detector, persists results via `InsightDao.insertIfAbsent`, and exposes dismissal through `updateStatus`.
- `MusicEraEngine.analyze` in `app/src/main/java/com/mindsictrakcer/app/domain/music/MusicEraEngine.kt` builds monthly artist profiles, detects transitions and creates era segments.
- `MusicScreen.kt` renders readiness, era segments and transitions.
- Unit tests exist in `PersonalBaselineInsightDetectorTest.kt` and `MusicEraEngineTest.kt`; Run #447 unit-test step passed.

Limits:
- This is not yet the complete cross-domain Insights Engine described by the product scope.
- Music Eras are descriptive monthly profiles constrained by day-based Yandex history; they do not imply listening duration, exact within-day sequence or causation.
- Broader insight provenance, stability handling and marker-linked comparisons remain incomplete.

### 3. Experiments

**Status:** Partially implemented; stale “Entity only/no runner” wording corrected.  
**Priority:** Informational — documentation mismatch.

Evidence:
- `ExperimentEngine.validate` and `ExperimentEngine.run` in `app/src/main/java/com/mindsictrakcer/app/domain/experiments/ExperimentEngine.kt`.
- `ExperimentSnapshotCodec` serializes versioned definitions/results.
- `MindsicApp.kt` wires create/edit/run/delete handlers; run results are persisted through `ExperimentDao.updateSnapshot`.
- `ExperimentEngineTest.kt` and `ExperimentSnapshotCodecTest.kt` exist; Run #447 unit-test step passed.

Limits:
- The current predictor/outcome set is bounded.
- No scheduled experiment runner or causal inference is claimed.
- Results remain descriptive and subject to sample-size/variability guards.

### 4. Custom rules

**Status:** Partially implemented; stale “no editor/serialization/persistence/scheduler” wording corrected.  
**Priority:** Informational — documentation mismatch.

Evidence:
- `RuleDefinitionValidator` and versioned `RuleDefinitionCodec` in `app/src/main/java/com/mindsictrakcer/app/domain/rules/RuleDefinitionCodec.kt`.
- `RuleExecutionEngine.buildContext/evaluate` in `RuleExecutionEngine.kt`.
- `MindsicApp.kt` wires save/delete/enable/manual-run operations and persists definitions through `CustomRuleDao`.
- `RuleEvaluationScheduler` and `RuleEvaluationWorker` provide periodic evaluation scheduling.
- Tests exist for codec, evaluator and execution engine; Run #447 unit-test step passed.

Limits:
- The current notification-oriented action model is not a general-purpose action automation framework.
- Physical scheduling behavior remains subject to Android constraints and has not been validated on TECNO CAMON 30.

### 5. Notifications

**Status:** Partially implemented; stale “no Android channel/delivery scheduler/inbox” wording corrected.  
**Priority:** Informational — documentation mismatch.

Evidence:
- `AndroidNotificationDispatcher` creates a notification channel and posts notifications when permitted.
- `RuleEvaluationScheduler`, `RuleEvaluationWorker` and `RuleNotificationService` implement periodic evaluation, deferred delivery, persistence and pending flush.
- `MindsicApp.kt` exposes recent notification history and permission/quiet-hour controls.
- Unit tests cover template rendering, time policy and notification limits; Run #447 unit-test step passed.

Limits:
- Successful code/CI checks do not establish real delivery on the target device.
- TECNO CAMON 30 background execution, permission behavior and OEM battery restrictions remain unverified.

### 6. Saved report snapshots

**Status:** Implemented at local persistence/UI level; broader reporting remains partial.  
**Priority:** Informational — stale documentation.

Evidence:
- `PeriodReportSnapshotCodec` provides versioned encode/decode.
- `MindsicApp.kt` persists snapshots using `SavedReportDao` and `SavedReportEntity`.
- `ReportsScreen` exposes saved report history and deletion.
- Snapshot codec and report engine/export tests passed in Run #447.

Limits:
- Scheduled reports and a portable report archive are not implemented.

## Confirmed defects

No new application-code defect was established within this targeted scope. The confirmed issue is documentation inconsistency: the live implementation was understated.

## Changes made in this audit increment

- Corrected the living implementation-status table and remaining-scope list.
- Added this dated audit without overwriting earlier audit records.
- Updated the audit registry.
- Added a push-only GitHub Actions job to publish the actual raw Debug APK as a versioned GitHub prerelease asset. PR-triggered workflows do not publish releases. This is intended to provide a direct `.apk` download URL instead of the ZIP wrapper produced by Actions artifacts.

## Verification and limitations

- Checked source HEAD: `acaa9314b80c2a133b50af4159295df9a2f72c27`.
- PR Run #447 (`52010778343`): success; all workflow stages passed, including `:app:testDebugUnitTest` and `:app:assembleDebug`.
- Debug artifact: ID `17936423890`, 19,938,722 bytes, retention through 2027-01-09. It is an Actions ZIP containing the APK.
- The new raw-APK release job is introduced after Run #447 and therefore remains unverified until the next successful push workflow on this branch.
- No Room instrumentation, end-to-end SAF test, emulator test or physical-device test was performed in this audit.

## Next work

Continue with remaining product scope rather than reimplementing functions already present. Highest-value follow-up areas include CSV scale metadata only where source semantics are known, stronger Yandex event identity/fixtures, full Room migration/restore instrumentation, richer Insights/marker comparisons, configurable Dashboard, and physical validation of notifications/backup/restore.
