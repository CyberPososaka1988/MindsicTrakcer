# Known failures, cancellations and validation gaps

Last reviewed: 2026-12-31

This register separates confirmed build failures from cancelled runs, tool/API failures and work that has not yet been validated. It intentionally does not invent stderr excerpts.

## Resolved instrumentation-test failure — backup destination URI

| Run | Source SHA | Event | Terminal result | Evidence |
|---|---|---|---|---|
| [#522](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52066280028) | `fadd5fe6d475f0014a714caa1f05aac09a445a5c` | push | failure | SQLite migration instrumentation step failed in the backup round-trip test. |
| [#523](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52066284090) | `fadd5fe6d475f0014a714caa1f05aac09a445a5c` | pull_request | failure | Job `160990515220`, step `Run SQLite migration instrumentation tests`. |

Exact assertion from the PR job log:

```
java.lang.AssertionError: Export did not create the provider backup file: /data/user/0/com.mindsictrakcer.app.test/cache/mindsic-backup-instrumentation.zip
```

Cause: the test asserted that the archive existed under the instrumentation APK's cache directory. Export writes through a destination content URI; the provider owns its cache context, so the test inspected the wrong app-private path. This was a test-environment assumption, not evidence that the production export algorithm failed.

Correction: commit `2950037f0c60615dd3c4970047d97e084f99dc7f` changed the test to read the exported bytes through `ContentResolver.openInputStream(backupUri)` and delete the test archive through the provider URI. Push Run #526 and PR Run #527 passed on `53d76f4f80ba857c0da24d138ab03c989308db9d`. Runs #530/#531 passed the strengthened tamper-rejection and CSV Room round-trip tests on application source SHA `660f398b2ac765541679583a33e473a1524c6566`; latest repository-level confirmation is Runs #534/#535 on documentation-only SHA `8e72a603d723d493f6f5df9f8f83c521230e2908`.

## Resolved Kotlin compilation failure — marker comparison collection receiver

| Run | Source SHA | Event | Terminal result | Job / step |
|---|---|---|---|---|
| [#632](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52156678513) | `168c85e74156e30cbf65049f775b62bc967a5896` | push | failure | Job `161279857515`, step `Run unit tests`; `:app:compileDebugKotlin` failed. |
| [#633](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52156682764) | `168c85e74156e30cbf65049f775b62bc967a5896` | pull_request | failure | Job `161279871522`, step `Run unit tests`; `:app:compileDebugKotlin` failed. |

Exact compiler excerpt from the job logs:

```
e: file:///home/runner/work/MindsicTrakcer/MindsicTrakcer/app/src/main/java/com/mindsictrakcer/app/domain/markers/MarkerPeriodComparisonEngine.kt:78:40 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
fun List<Double>.averageOrNull(): Double?
e: file:///home/runner/work/MindsicTrakcer/MindsicTrakcer/app/src/main/java/com/mindsictrakcer/app/domain/markers/MarkerPeriodComparisonEngine.kt:79:38 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
fun List<Double>.averageOrNull(): Double?
```

Cause: `filterKeys(...).values` is a `Collection<Double>`, while the helper extension accepted only `List<Double>`. This prevented Kotlin compilation before tests could run.

Correction: commit `499783400a2473cabaf6320af93b6852f146aab2` changed the helper receiver to `Collection<Double>`. Verification: push Run #634 and PR Run #635 both passed the complete workflow, including JVM unit tests, Android 36 migration instrumentation, API 28/26 backup/restore instrumentation and Debug APK assembly. This failure is resolved.

## Observed CI cancellations

| Run | Source SHA | Event | Terminal result | Evidence / interpretation |
|---|---|---|---|---|
| [#455](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014797615) | `c0a2a64b91591f946c8e4af6ee5d5896e3d3cd74` | pull_request | cancelled | Run ended as cancelled; no build-failure stderr is recorded in the available run metadata. |
| [#456](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014808123) | `49e791a63da44637bd7842c743d0e67db0a196ad` | pull_request | cancelled | Run ended as cancelled; do not classify as a failed compilation. |
| [#457](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52014813532) | `49e791a63da44637bd7842c743d0e67db0a196ad` | pull_request | cancelled | Run ended as cancelled; do not classify as a failed compilation. |
| [#528](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52068263592) | `26cf813ae7676a5d0b58c23b54757c30ba88e8c3` | push | cancelled | Superseded by newer source commit `660f398b2ac765541679583a33e473a1524c6566`; not a build failure. |
| [#529](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52068271387) | `26cf813ae7676a5d0b58c23b54757c30ba88e8c3` | pull_request | cancelled | Superseded by newer source commit `660f398b2ac765541679583a33e473a1524c6566`; not a build failure. |
| [#532](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52069760380) | `af844fa96855ac31daa92a5fffc7d61d1aa230cd` | push | cancelled | Superseded by documentation-only commit `8e72a603d723d493f6f5df9f8f83c521230e2908`; not a build failure. |
| [#533](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52069765297) | `af844fa96855ac31daa92a5fffc7d61d1aa230cd` | pull_request | cancelled | Superseded by documentation-only commit `8e72a603d723d493f6f5df9f8f83c521230e2908`; not a build failure. |

The workflow declares `concurrency.cancel-in-progress: true`. That setting can cancel an earlier run when a newer run in the same concurrency group starts. The metadata is consistent with superseded runs, but the exact cancellation actor/reason and stderr are not asserted here.

## Current successful comparison

For repository SHA `8e72a603d723d493f6f5df9f8f83c521230e2908` (documentation-only follow-up; application source unchanged from `660f398b2ac765541679583a33e473a1524c6566`), [push run #534](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52069856602) and [PR run #535](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52069861065) both completed successfully. Both passed AAR metadata validation, AndroidX/Compose audit, JVM unit tests, Android 36 emulator instrumentation (3 tests), Debug APK assembly and artifact upload; the push run also published the direct beta APK. See [BUILD.md](BUILD.md).

## Known validation gaps (not CI failures)

- No Gradle Wrapper is present; local reproducibility requires a separately installed Gradle 8.13/JDK 17/Android SDK 36.
- Real SQLite migration instrumentation is now passing; full Room v1 schema/identity-hash validation and exported schema snapshots remain outstanding.
- Android 36 backup export→restore, tamper rejection and interrupted-swap recovery are instrumented; exhaustive crash injection, API 26–28 runtime and cross-device restore remain unverified.
- Physical installation and behavior on TECNO CAMON 30 / TECNO CL6 with Android 16 are not verified.
- Yandex history is sourced from an unofficial API; stable event identity, pagination/completeness and exact playback timestamps are not guaranteed.
- JVM CSV parser fixtures and an Android in-memory Room import/re-import/correction integration test are evidenced; physical SAF/file-backed import interaction remains unverified. See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md).

## Logging rule for future failures

When a genuine failed job occurs, add a dated entry with:
- exact branch and commit SHA;
- workflow/run/job/step IDs and URL;
- runner/toolchain versions;
- exact stderr excerpt or log link (do not paraphrase inside quotation marks);
- expected versus observed behavior;
- attempted fix and its result;
- terminal status after retry.

If logs are unavailable, state that explicitly. Never invent an error message, root cause, environment value or attempted fix.

## Open audit risks — 2026-12-28

### CSV source-file identity ambiguity — P1, unresolved

MoodImportRepository resolves a possible correction using the import batch display filename, source row number and matching local timestamp. A filename is not a unique file identity. Two distinct CSV documents with the same basename and matching row/timestamp can be treated as the same observation, allowing a changed fingerprint to update the earlier row. The existing unique source_key conflict guard protects a different case (the corrected fingerprint already belongs to another row); it does not establish source-file identity. No production data-loss incident was reproduced in this audit. A robust correction requires a stable file identity that survives legitimate row corrections and re-imports, likely a Room schema/persistence-contract change. Do not claim this is fixed until that design and migration are approved and tested.

### Yandex history identity and completeness — source limitation

The unofficial API response does not establish an immutable play-event identifier, exact playback timestamp, or complete pagination signal. Local occurrence-derived IDs are deterministic for a stable response composition but are not upstream IDs. hasMore = null must remain unknown; the app must not claim complete history or infer exact event times. No synthetic event, track duration-as-play-duration or fabricated timestamp may be added.

### Large-dataset performance — P1 validation gap

Mood entries, markers, insights, reports, rules, experiments and import batches include collection-wide `observeAll()` subscriptions in the app orchestration. Music history is page-based (50 rows). Android instrumentation now seeds 10,000 synthetic mood rows in both in-memory and file-backed Room databases, verifies the complete history and a bounded single-day query, and checks stable date/source-row ordering. Push Run #1188 and PR Run #1189 passed; API 26 push timings (insert/full-history/single-day) were 2,919/152/2 ms in-memory and 3,128/99/2 ms file-backed; PR reproduced 3,275/150/2 ms and 2,947/98/2 ms. The 28-row single-day query took 2 ms in each run. This is a DAO-level baseline only: it does not measure Compose recomposition, process memory, cold-start behavior or real user datasets. It has no timing threshold and does not prove the UI remains responsive on real user datasets. This is a scaling risk, not a reproduced crash. Any Paging/aggregate-query redesign should be separately scoped and preserve current analytics semantics.

### UI integration scope

At the last recorded comparison, the UI redesign branch was substantially behind and 3 commits ahead; verify the live compare before any integration. It has overlapping changes in MindsicApp.kt and MusicScreen.kt. Only compatible navigation/theme code was ported. Remaining screen modules are deferred for incremental adaptation; they are not treated as merged or validated on the current functional branch.

### Historical candidate CI — superseded

PR Run #688 was recorded while source candidate `ab627dcad711c1417393cdc251f3e2a96d41768f` was still running. That note is historical and must not be read as the current CI state. The later application/source revision `06dcae0d88ab443a1fc34d758a437cc894f9b62f` passed Runs #696/#697. Repository HEAD at that verification, `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`, passed PR Runs [#739](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52271997288) and [#740](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52272000737); both build jobs passed all required audit, unit-test, instrumentation, Debug APK assembly and artifact-upload steps. Their publish jobs were skipped because they were pull_request events. Physical-device validation remains outstanding.

### Resolved Kotlin compilation failure — TimelineGapPolicy (2026-12-29)

- Initial application/source SHA: 797228ea47a61687bf4c2de02d59e1faf4a73ea7.
- Push Run #1055 (ID 52620657517, job 162834094561) and PR Run #1056 (ID 52620668469, job 162834075679) both failed during the Run unit tests step at Kotlin compilation. No tests or instrumentation were run on that SHA.
- Exact compiler diagnostics:
  - TimelineGapPolicy.kt:10:17 'val' cannot be reassigned.
  - Assignment type mismatch: actual type is 'List<MutableList<Pair<Int, Double>>>', but 'MutableList<MutableList<Pair<Int, Double>>>' was expected.
- Cause: segments += mutableListOf() resolved through list addition/reassignment rather than mutable insertion.
- Correction: commit 61b37b48ae136aa4945d425c381d24678a953564 uses explicit segments.add(mutableListOf()).
- Exact-SHA verification after correction: Push Run #1057 and PR Run #1058 both completed successfully with 175 JVM tests (0 failures/ignored), 17 Android instrumentation tests (0 failures/errors/skips), API 36 migration, API 28/26 backup/restore, Debug APK assembly and artifact upload. Push also published the beta Debug APK.
- This failure is resolved; do not treat the intermediate failed SHA as the current branch state.


### Resolved documentation branch-targeting error (2026-12-29)

- A single contents-API update of docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md omitted the explicit branch argument and therefore targeted the repository default branch (main), creating docs-only commit 4384637bc7ce05eac19b06d28ed2b8d07f7a7744.
- The error was detected immediately. The file was restored byte-for-byte to its pre-update content (blob SHA 58873c6be3d5046f29d02fbb6b4e0e991343c36d) on main by revert commit 07baeb50c4d02fd3046b55863b016ed5b7e222f1. The updated audit follow-up was then committed to feature/yandex-music-history in commit 4e900670a6fe1e6803d4b807d483b6e6a43c0cb2.
- No application code, Room schema, release artifact, PR merge or force-push touched main. Main history now contains the accidental docs-only commit and its corrective revert; its audit-plan content is restored. Do not describe main's commit history as unchanged, and do not rewrite it without explicit authorization.
- Process correction: always pass an explicit branch argument to every GitHub contents-API create/update operation, then verify both main and feature refs and the target file blob before proceeding.


## Historical UI navigation instrumentation failure — later exact-SHA validation passed (2026-12-31)

| Run | Source SHA | Job | Result |
|---|---|---|---|
| [#1131](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52717658415) | `73abcf672af8e86e9b8a633354ba7a7b76e74162` | `163153806646` (`build`) | failure |
| [#1132](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52750426055) | `d72370ba851258a537baee9615d36030532ed777` | `163265710334` (`build`) | failure |

Both runs failed in the workflow step **Run SQLite migration instrumentation tests (API 36)** while executing `UiNavigationSmokeTest.launchesAndNavigatesPrimaryScreensAndAutomation`. Exact assertion from Run #1132:

```
java.lang.AssertionError: Не найден доступный элемент: Версия и диагностика
```

The same assertion is present in Run #1131. The run logs show 16 of 17 instrumentation tests completed without failures before this single failure. AAR metadata verification, AndroidX/Compose dependency audit and JVM unit tests passed. The later API 28/26 instrumentation steps and Debug APK build/upload were skipped because the API 36 instrumentation step failed. Therefore these runs do not provide a new APK artifact or complete validation.

Current source inspection at PR head `d72370ba851258a537baee9615d36030532ed777` confirms:
- `MindsicApp.kt` Settings screen contains `Jump(Page.ABOUT, "Версия и диагностика")` inside the lower “Данные и помощь” section.
- `Components.kt` implements `Feed` with a `LazyColumn`.
- `UiNavigationSmokeTest.kt` searches the accessibility tree for the exact label and attempts to click it without an explicit scroll-to-item operation.

**Classification:** confirmed failing UI instrumentation assertion; root cause not yet established. The text exists in source, so a simple obsolete-label mismatch is not supported by current evidence. A viewport/scroll/accessibility-tree issue is a plausible hypothesis, not yet proven. Do not mark resolved until a targeted test or UI adjustment passes on an exact SHA.

**Later verification:** PR Run #1181 on repository HEAD `d18861e29866c59fdf19e151d5de01f1843f729e` completed successfully, and the same test `UiNavigationSmokeTest.launchesAndNavigatesPrimaryScreensAndAutomation` is reported as passed in the Android instrumentation report. The historical assertion is therefore no longer a current failing check. No root cause is assigned retroactively; the later passing run is sufficient to mark the observed failure as superseded, not to claim a specific code correction.

## CI environment observation — emulator startup (Run #1131)

Run #1131 logs contain transient `adb: device offline` messages during emulator startup, followed by successful test execution on the emulator. The terminal failure was the UI navigation assertion documented above, not an independently established emulator-startup failure. Do not classify the transient startup messages as the root cause.

## Analytics chart rendering integrity — P1; code correction verified, visual acceptance pending (2026-12-31)

**Impact:** the Analysis area is a core user-facing feature. Distorted or misleading chart geometry can cause users to misread the direction, spacing or timing of mood/energy/stress observations. Track as a high-priority analytics correctness/UX defect; do not label it a confirmed crash or data-corruption issue.

**Code-level findings on `feature/yandex-music-history`:**
- `MindsicApp.kt / MarkerOverlayTimelineChart` computes horizontal positions from calendar-day offsets and a date span, while rendering observed values only. The visual continuity rule connects points only when dates are exactly one day apart. This needs explicit tests for sparse dates, single-day ranges and values at both date boundaries.
- `MindsicApp.kt / Sparkline` maps the observed value range into a fixed 48 dp canvas. Constant-valued series use a fallback span of 1.0, placing all points at the lower edge rather than centering a flat series. The chart also needs bounds tests for one-point segments and narrow/tall layouts.
- `MindsicApp.kt / DashboardMetricTimeline` uses list indices for the x-axis rather than the supplied dates. This is only correct if the input list is strictly chronological and contains one slot for every calendar day; that invariant is not enforced in the composable itself. Gaps and unsorted input can therefore misrepresent temporal spacing.
- The three implementations duplicate coordinate normalization and have no shared tested plotting contract. The existing JVM tests for `TimelineGapPolicy` cover segmentation at gaps/non-finite values, but do not verify pixel-coordinate bounds or date-axis geometry.

**Classification:** P1 (high priority), because visual distortion undermines interpretation of core analytics. The exact user-reported visual failure has not yet been reproduced on a physical device or isolated to one chart. The findings above are confirmed by source inspection; they are candidate contributing causes, not a proven single root cause.

**Required resolution evidence:** add focused geometry/series tests for constant values, one point, null/non-finite gaps, sparse and unsorted dates, one-day ranges, and chart bounds; correct the affected rendering without changing the data model or storage architecture; then run the Android UI/instrumentation workflow and inspect screenshots at representative screen sizes. Do not mark resolved on JVM/CI success alone; retain physical/UI visual verification as a separate acceptance check.

**Source-level correction and CI verification — 2026-12-31:**

- Added the shared pure geometry contract `TimelineChartGeometry` in `TimelineGapPolicy.kt`. It maps values to finite normalized coordinates in [0, 1], centers constant-valued series, centers a single index/date in a one-point domain, and rejects out-of-range dates.
- `Sparkline` now renders isolated points as well as line segments and retains index gaps for null/non-finite observations. `MarkerOverlayTimelineChart` and `DashboardMetricTimeline` now use date-based normalized geometry; date inputs are sorted, sparse calendar gaps are not connected, and marker dates are clipped to the selected range.
- Added five JVM geometry tests in `TimelineGapPolicyTest.kt`: constant/single-point centering, null/non-finite index gaps and bounds, unordered/sparse date series, one-day date ranges, and sorted/clipped marker dates.
- Exact source SHA `64e0b23f41a2252f024af9c8bde4e5eb1b60b57c`: push Run [#1174](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52908779450) completed successfully. Verified 194 JVM tests (0 failures, 0 ignored), 17 API 36 instrumentation tests (0 failures/errors/skips), API 28 and API 26 backup/restore instrumentation steps, Debug APK assembly and artifact upload. The push-only beta publication also succeeded.
- PR Run [#1175](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52908784028) was still in progress at the time of this documentation update; do not claim the PR event has completed.
- Debug artifact ID `18307009044`, ZIP size 20,415,638 bytes, SHA-256 `ecf479827a22ebf33ab3f6802b9ccf01a76509b11450ce58bacb380d3e78ba01`. Extracted `app-debug.apk`: 21,212,660 bytes, Android package archive, SHA-256 `4436b3dcc9c2e3f5f6fdb393214c2ece835ca91710b20814ff4d955878319f5f`. Published prerelease tag `beta-64e0b23f41a2`: [release](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-64e0b23f41a2), [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-64e0b23f41a2/app-debug.apk). This is a Debug build, not a production-signed Release.

**Acceptance status:** the code-level geometry defects and their regression tests are verified by the exact-SHA push CI. The current Android workflow does not produce chart screenshots, and no multi-size visual inspection or physical-device chart review was performed. Keep this P1 item open until screenshots at representative screen sizes are inspected; do not equate successful CI with visual acceptance.

**PR CI follow-up — 2026-12-31:** PR Run #1175 attempt 1 failed at the API 28 backup/restore instrumentation step before any tests started. The log reports emulator-console startup failure and ddmlib `Failed to install split APK(s)` / `Failed to install-write all apks`; the diagnostics artifact confirms zero tests were started. This is an emulator/device-install infrastructure failure, not a test assertion or application behavior failure. The same source SHA passed the API 28 step in push Run #1174. Only the failed PR build job was rerun; Run #1175 attempt 2 was in progress at handoff. Do not change application code to mask this environment failure.

**Latest PR-side CI state — 2026-12-31:** The API 28 emulator install failure from PR Run #1175 attempt 1 was retried, but attempt 2 was cancelled during unit-test startup by overlapping PR-run concurrency. A newer PR run #1179 on the current documentation head `bddbd271790994a74ace16845e8657979c133b60` is in progress; its Gradle setup step is marked cancelled while the AndroidX/Compose audit step is still running, and the remaining steps have not completed. Older PR runs #1176–#1178 were cancelled/superseded. The authoritative exact-application-source push Run #1174 remains fully successful, including API 28 and API 26 instrumentation. Do not change app code to address the emulator install error or concurrency cancellations; wait for a clean terminal PR run once the queue settles.

## Resolved test-harness defect — MoodEntryDaoScaleInstrumentedTest return type (2026-12-31)

- Commit `e54a6093dac256bd3ee90cb07ad3f472472eed4b` introduced an expression-bodied JUnit test using `= runBlocking { ... Log.i(...) }`. Because `Log.i` returns `Int`, Kotlin inferred an Int return type; JUnit 4 requires a void/Unit test method.
- Push Run #1183 and PR Run #1184 failed at API 36 with `InvalidTestClassError`: `Method fullHistoryAndSingleDayQueriesReturnExpectedRowsAtTenThousandEntries() should be void`. The test body did not execute; this was not an app/Room defect.
- Commit `8b9a8758f9f2b44d97ecbad3f5aa6c85f2d11303` changed the test to a block-bodied Unit method. Push Run #1185 and PR Run #1186 both passed; the 10,000-row test executed and logged timings. No application source, Room schema, CI workflow or persistent contract changed.

## Latest PR-side CI verification — 2026-12-31

- Push [Run #1185](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52918598992) (`52918598992`) and PR [Run #1186](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52918604507) (`52918604507`) both completed successfully on repository/test HEAD `8b9a8758f9f2b44d97ecbad3f5aa6c85f2d11303`; application source SHA remains `64e0b23f41a2252f024af9c8bde4e5eb1b60b57c`.
- Both build jobs passed AAR metadata, AndroidX/Compose audit, 194 JVM tests, 18 API 36 instrumentation tests, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Push beta publication succeeded; PR publication was skipped as expected.
- The 10,000-row in-memory Room scale smoke test passed. API 26 diagnostic log: insert 3,282 ms; full-history query 145 ms; 28-row single-day query 2 ms. This is not a file-backed/UI performance benchmark; keep the large-dataset risk open.
- Push APK: 21,212,660 bytes, SHA-256 `adb62de22afbb0a519049c0e867739dd8d89e00730b432f77e28788dd1923011`; beta asset `beta-8b9a8758f9f2`. PR APK SHA-256 `ccd1e4a5d7676001be40401ffee2316b6920b5ada37e000952bb02b59019dedf`.
- Chart screenshot visual acceptance remains open because no screenshots were generated or inspected. CI success does not establish pixel-level visual correctness.


## File-backed mood-history scale verification — 2026-12-31

- Commit `9e57df2a1de9d70245eed261c4f3036bf371eadc` extended the 10,000-row DAO test to exercise a temporary file-backed Room/SQLite database as well as the in-memory database. The test closes and deletes its temporary database; production schema and data contracts are unchanged.
- Push Run [#1188](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52922730424) and PR Run [#1189](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52922737964) both completed successfully. Each passed 194 JVM tests, 19 API 36 instrumentation tests, API 28/26 backup/restore steps, Debug APK build and upload. Push beta publication succeeded; PR publication was skipped.
- API 26 test report: 19 tests, 0 failures, 0 skipped. Both scale scenarios passed. Push timings (insert/full-history/single-day): in-memory 2,919/152/2 ms; file-backed 3,128/99/2 ms. PR timings: 3,275/150/2 ms and 2,947/98/2 ms. Timings are diagnostic and have no threshold.
- File-backed DAO validation is now complete for this synthetic fixture. UI recomposition, process memory, cold-start, physical-device and real-dataset performance remain unverified; keep the P1 scaling risk open.
