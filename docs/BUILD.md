## Latest repository verification — Push Run #1185 and PR Run #1186 (2026-12-31)

- Tested branch: `feature/yandex-music-history`; repository/test HEAD: `8b9a8758f9f2b44d97ecbad3f5aa6c85f2d11303`. Application source remains `64e0b23f41a2252f024af9c8bde4e5eb1b60b57c`; the increment adds only the instrumentation scale test and its JUnit return-type correction.
- Push [Run #1185](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52918598992), ID `52918598992`, and PR [Run #1186](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52918604507), ID `52918604507`, both completed with terminal conclusion `success`.
- Both build jobs passed AAR metadata, AndroidX/Compose audit, 194 JVM tests (0 failures, 0 ignored), the API 36 instrumentation suite (18 tests, 0 failures/errors/skips), API 28 and API 26 backup/restore instrumentation steps, Debug APK assembly and artifact upload. PR beta publication was skipped as expected; push beta publication succeeded.
- Added `MoodEntryDaoScaleInstrumentedTest`: 10,000 synthetic mood rows in an in-memory Room database; verifies full-history and single-day query result counts and date ordering. API 26 diagnostic log measured insert `3,282 ms`, full `observeAll().first()` query `145 ms`, and single-day query `2 ms` for 28 rows. This is a DAO/in-memory diagnostic baseline, not a file-backed or UI memory benchmark and has no timing pass/fail threshold.
- Push Debug artifact: ID `18309589889`, ZIP size `20,415,636` bytes. Extracted `app-debug.apk`: `21,212,660` bytes; SHA-256 `adb62de22afbb0a519049c0e867739dd8d89e00730b432f77e28788dd1923011`.
- Published Debug beta [`beta-8b9a8758f9f2`](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-8b9a8758f9f2), asset ID `976519095`; [direct APK](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-8b9a8758f9f2/app-debug.apk). This is not a production-signed Release.
- PR Debug artifact: ID `18311411010`, ZIP size `20,415,638` bytes. Extracted APK: `21,212,660` bytes; SHA-256 `ccd1e4a5d7676001be40401ffee2316b6920b5ada37e000952bb02b59019dedf`. Pull-request event did not publish a beta release.
- Earlier Runs #1183/#1184 failed because the new JUnit test method was expression-bodied and inferred `Int` from the final `Log.i` call; JUnit requires a void/Unit test method. The exact `InvalidTestClassError` was corrected by a block-bodied test in `8b9a8758f9f2b44d97ecbad3f5aa6c85f2d11303`; both later exact-SHA runs passed. No application source, Room schema, CI workflow or persistent contract changed.
- Chart screenshot-based visual acceptance remains outstanding: the current workflow does not produce chart screenshots. Do not treat successful instrumentation as pixel-level visual acceptance.

## Latest verified source increment — analytics chart geometry (2026-12-31)

- Application/source SHA: `64e0b23f41a2252f024af9c8bde4e5eb1b60b57c`.
- Push workflow: [Run #1174](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52908779450), ID `52908779450`, terminal result `success`.
- PR workflow: [Run #1175](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52908784028) was still in progress at the time of this documentation update; no terminal result is claimed.
- Verified push steps: AAR metadata, AndroidX/Compose dependency audit, 194 JVM unit tests (0 failures, 0 ignored), API 36 instrumentation (17 tests, 0 failures/errors/skips), API 28 backup/restore, API 26 backup/restore, Debug APK assembly and artifact upload. Push-only beta publication succeeded.
- Debug artifact: ID `18307009044`, name `MindsicTrakcer-debug`, ZIP size 20,415,638 bytes, SHA-256 `ecf479827a22ebf33ab3f6802b9ccf01a76509b11450ce58bacb380d3e78ba01`.
- Diagnostics artifact: ID `18306738095`, ZIP size 137,583 bytes.
- Extracted `app-debug.apk`: 21,212,660 bytes; file type Android package archive; SHA-256 `4436b3dcc9c2e3f5f6fdb393214c2ece835ca91710b20814ff4d955878319f5f`.
- Beta release: [beta-64e0b23f41a2](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-64e0b23f41a2); direct Debug APK [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-64e0b23f41a2/app-debug.apk), asset ID `976200972`. Not a production-signed Release.
- Implemented normalized shared chart geometry for Sparkline, MarkerOverlayTimelineChart and DashboardMetricTimeline; added five JVM geometry regression tests.
- Screenshot-based visual acceptance at representative screen sizes remains unverified; the current Android workflow uploads diagnostics and APK but no chart screenshots.

## Latest verified source increment — CSV and analytics integrity (2026-12-30)

- Application/source SHA: 61b37b48ae136aa4945d425c381d24678a953564.
- Push workflow: Run #1057, ID 52620994315, terminal result success: https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52620994315.
- PR workflow: Run #1058, ID 52621003377, terminal result success: https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52621003377.
- Verified steps on both runs: AAR metadata, AndroidX/Compose audit, 175 JVM unit tests, 17 Android instrumentation tests, API 36 Room migration, API 28/API 26 backup/restore, Debug APK assembly and artifact upload. Push also completed direct beta publication.
- JVM tests: 175; failures: 0; ignored: 0. Android instrumentation: 17; failures: 0; errors: 0; skipped: 0.
- Push Debug artifact: ID 18187052845, ZIP size 20,395,580 bytes, SHA-256 6f605d61f8b4b93b2b251e350a90dae974ee4bb966abe499c613c3104e8cba95.
- Push diagnostics artifact: ID 18187488176, ZIP size 132,147 bytes, SHA-256 33dc6d6fd4c9735cb6a7fd86f81ec6e33440c00a77ca739e5bfdc79dbb221a28.
- Extracted app-debug.apk: 21,196,276 bytes, SHA-256 0d76f65a90ae714d45c255a94c07e3eba3cedc759657d36c3955aec57242348a.
- Beta release: beta-61b37b48ae13, release page https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-61b37b48ae13; direct Debug APK https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-61b37b48ae13/app-debug.apk, asset ID 967729884. Not a production-signed Release.
- Implemented: strict CSV quote validation; preview replacement confirmation for OpenDocument/share intent while retaining the old preview on parse failure; deterministic history pagination tie-breaker; Sparkline segmentation at null/non-finite observations.
- Intermediate compile failure on SHA 797228ea47a61687bf4c2de02d59e1faf4a73ea7 was corrected in 61b37b48ae136aa4945d425c381d24678a953564; see docs/KNOWN_FAILURES.md. It is not the current branch state.

# Build and artifact runbook


## Verified source increment — finite-value analytics guard (2026-12-29)

- Application/source SHA: `613c2666fb422e66a70d0ca86f98c32feee0500d`.
- Workflow: [Push Run #1032](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52593784066), run ID `52593784066`, terminal result `success`.
- Verified steps: AAR metadata, AndroidX/Compose dependency audit, JVM unit tests, API 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly, diagnostics/APK artifact upload and push-only beta publication.
- JVM tests: 164; failures: 0; ignored: 0. Android instrumentation: 16; failures: 0; errors: 0; skipped: 0.
- Diagnostics artifact: ID `18177085421`, ZIP size 122,931 bytes, SHA-256 `5af5eeb3996e76dd21288178abccdd773cc771c60c97e23de5ac260401ac33f3`.
- Debug APK artifact: ID `18175767820`, ZIP size 20,391,957 bytes, SHA-256 `3e3c34f7a12b12d892c874c57cef29a6200c5f8e074b9db4a632bd28b13edd9b`.
- Extracted `app-debug.apk`: 21,196,276 bytes, SHA-256 `de3ff35d220c8c6ae65434048fa40954f1a7cbe47335bfe759ffee0ed4f1f7d9`. This is a Debug APK, not a production-signed Release.

## Verified source increment — artist-analysis sample count (2026-12-29)

- Application/source SHA: `c169fda5a3d5ce11f132ded1b8e0b6d6b113b2c5`.
- Workflow: [Push Run #1040](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52599726945), run ID `52599726945`, terminal result `success`.
- Verified steps: AAR metadata, AndroidX/Compose dependency audit, JVM unit tests, API 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly, diagnostics/APK artifact upload and push-only beta publication.
- JVM tests: 165; failures: 0; ignored: 0. Android instrumentation: 16; failures: 0; errors: 0; skipped: 0.
- Diagnostics artifact: ID `18178676596`, ZIP size 123,356 bytes, SHA-256 `f7b26ff3d6e36e6e722e5f35be335dca29cf4e75953488f461f07809c961164a`.
- Debug APK artifact: ID `18179460285`, ZIP size 20,391,939 bytes, SHA-256 `d4c9ede374f05f1868e711dacb788264e5f8868a98db29a77b6e1b02d103e7f6`.
- Extracted `app-debug.apk`: 21,196,276 bytes, SHA-256 `4d6def6633cb6353bd742bacc7220cff19100f0e2b622ff4ae890be45c8e93b7`. This is a Debug APK, not a production-signed Release.
- PR Run #1041 (`52599734286`) was cancelled before build/test execution; exact-source validation is supplied by the successful push Run #1040.


## Latest verified incremental build — SAF folder CSV auto-detection (2026-12-29)

- Branch: `feature/yandex-music-history`
- Application/source SHA: `0a403fedeebe8f006ee6cff9a9b6bc5821715db8`
- Workflow: [Run #980](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52569442266), event `pull_request`, terminal result `success`
- Verified steps: AAR metadata, AndroidX/Compose dependency audit, JVM unit tests, Android API 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK build and artifact upload.
- JVM tests: 146; failures: 0.
- Debug APK artifact: ID `18165827023`, archive size 20,364,288 bytes, expires 2027-01-12.
- Extracted APK: `app-debug.apk`, 21,163,508 bytes, SHA-256 `eb4ed679b570a61b7152c4196aa3b62c91c15de2677f83a1e0ddccb7d7b68c95`.
- Diagnostics artifact: ID `18166416699`, archive size 116,347 bytes.
- This is a CI Debug APK, not a signed production Release. The PR workflow does not publish a raw beta release; physical-device installation and SAF provider behavior are not verified.

## Pinned toolchain (repository configuration)

| Component | Version / value | Source |
|---|---:|---|
| JDK | 17 (Temurin in CI) | `.github/workflows/android.yml` |
| Gradle | 8.13 | CI setup-gradle step |
| Android Gradle Plugin | 8.13.2 | `gradle/libs.versions.toml` |
| Kotlin | 2.2.21 | `gradle/libs.versions.toml` |
| KSP | 2.2.21-2.0.4 | `gradle/libs.versions.toml` |
| Compose BOM | 2026.06.01 | `gradle/libs.versions.toml` |
| compileSdk / targetSdk | 36 / 36 | `app/build.gradle.kts` |
| minSdk | 26 | `app/build.gradle.kts` |
| Android SDK platform | android-36 | CI workflow |
| Android build-tools | 36.0.0 | CI workflow |

The repository has **no Gradle Wrapper scripts or wrapper JAR**. Do not use `./gradlew` unless a wrapper is added in a separately authorized change. CI installs Gradle 8.13 directly. A local build therefore requires a locally installed Gradle 8.13, JDK 17 and Android SDK 36.

## Local commands

Run from the repository root:

```bash
java -version
gradle --version
gradle --no-daemon --stacktrace --console=plain :app:checkDebugAarMetadata
gradle --no-daemon --stacktrace --console=plain :app:testDebugUnitTest
gradle --no-daemon --stacktrace --console=plain :app:assembleDebug
```

Expected Debug APK path after a successful assemble:

```text
app/build/outputs/apk/debug/app-debug.apk
```

These commands are the repository's current Gradle task interface; no local execution is claimed by this document. CI is the currently evidenced build environment.

## CI workflow

Workflow file: [`.github/workflows/android.yml`](../.github/workflows/android.yml).

The workflow runs AAR metadata validation, AndroidX/Compose dependency audit, `:app:testDebugUnitTest`, Android 36 migration instrumentation, API 28 and API 26 backup/restore instrumentation via `:app:connectedDebugAndroidTest`, `:app:assembleDebug`, and uploads the Debug APK artifact. A push to `feature/yandex-music-history` also publishes the raw Debug APK as a prerelease asset. Pull-request runs do not execute the publish job.

### Latest verified repository revision — 2026-12-28

Latest CI-verified repository SHA: `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`. Latest application/source SHA: `06dcae0d88ab443a1fc34d758a437cc894f9b62f`. A compare of these exact commits shows 21 intervening commits limited to workflow, agent instructions and documentation; no `app/` source changed.

| Run | Event | Exact repository SHA | Terminal result | Debug artifact |
|---|---|---|---|---|
| [#739](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52271997288) | pull_request | `3ba56e4d...` | success | ID `18042070434`, ZIP size 20,088,200 bytes |
| [#740](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52272000737) | pull_request | `3ba56e4d...` | success | ID `18040607469`, ZIP size 20,088,200 bytes |

Both build jobs passed AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests, Android 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly, diagnostics upload and APK upload. The publish job was skipped for both runs because they were pull-request events. No raw prerelease APK is claimed for this repository SHA. The artifacts are Debug APK ZIP archives, not proof of a signed production Release or physical-device validation. No push-triggered run was returned for this exact SHA.

### Historical verified repository revision

Repository commit: `861f438b7d6a251f9c72214a6f42cc7c18204db9`. The last application/source commit is `a2180f7f670acb7a6d3fa464086dd94005517f32`; later commits add instrumentation coverage only.

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#614](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52135697944) | push | success | ID `17986513321`, ZIP size 19,971,706 bytes, SHA-256 `2bf5212703a17d72c8ef6546a2b05781a3f9eea9ef89e4f9414d57d75798c79c` |
| [#615](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52135704098) | pull_request | success | ID `17986997024`, ZIP size 19,971,705 bytes, SHA-256 `f110bda19a54fb442e963f2f662e63fb9aaee4fc6e394ae5c9e8939a7c099aa0`; publication correctly skipped |

Both runs completed AAR metadata validation, AndroidX/Compose audit, JVM unit tests, Android 36 migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. The backup/restore instrumentation includes the five-stage interruption/recovery test and independent app-data sandbox transfer test. Push Run #614 also published the raw Debug APK prerelease asset. Diagnostics artifacts: push ID `17986164420` (93,814 bytes, SHA-256 `7e3cde60910d5a0ba07dde6c0e062d212d4134fe269b37b06da13764f1625e25`); PR ID `17987455580` (94,043 bytes, SHA-256 `536f2d3084bab5c7ad62cd2a45eaf2ad1cea32fbf72d7c9f443812ba7dfe8f92`).

### Published APK evidence

- File: `app-debug.apk`
- Repository build commit: `861f438b7d6a251f9c72214a6f42cc7c18204db9`
- Application/source commit: `a2180f7f670acb7a6d3fa464086dd94005517f32` (later commits add instrumentation tests only)
- Release tag: `beta-861f438b7d6a`
- Size: `20,768,542` bytes
- SHA-256: `6aea4732d327b5195c252eb524fb39ec3f5f804bb9755e5787b91219e6edce28`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-861f438b7d6a/app-debug.apk)

This is a **Debug APK**, not a signed production Release APK. CI artifact ZIP size is not the APK file size. Do not substitute the artifact archive's size for the APK size.

### Historical verified repository revision — Marker-linked insights and calendar overlays

Repository commit: `0a29611659ebe4c3dc029660b7c0aae6a9f62a6a`.

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#671](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52233193712) | push | success | ID `18025436826`, ZIP size 20,033,496 bytes, SHA-256 `9d3b3462e6297c2caa89790c90415b6a8a54497bf0d0304811cd3504034df8f6` |
| [#672](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52233199167) | pull_request | success | ID `18026265438`, ZIP size 20,033,496 bytes, SHA-256 `ccdf6c01fbea69cc251b32dba2ef2a8791b7b91374af0ced3104180fad2389fe` |

Both runs passed AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests, Android 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Push Run #671 also published the raw beta APK.

### Published APK evidence — Marker-linked insights and calendar overlays

- File: `app-debug.apk`
- Build/source commit: `0a29611659ebe4c3dc029660b7c0aae6a9f62a6a`
- Release tag: `beta-0a29611659eb`
- Size: `20,834,078` bytes
- SHA-256: `06800e3e89a547f9d42745853306868e2a4c43721b75d2451ba5348ed3c9ef56`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-0a29611659eb/app-debug.apk)

CI artifact ZIP ID `18025436826`, size 20,033,496 bytes, SHA-256 `9d3b3462e6297c2caa89790c90415b6a8a54497bf0d0304811cd3504034df8f6`. The raw release asset digest is confirmed by GitHub release metadata. This is a Debug APK, not a signed production Release APK. Physical-device installation is not verified.

### Historical verified repository revision — Cross-domain Insights

Repository commit: `4cb4bf85a69089edcaa99ce2f942218b6546eca7`; later documentation-only commits record this evidence without changing application source.

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#640](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52182165674) | push | success | ID `18006230163`, ZIP size 20,013,160 bytes |
| [#641](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52182171749) | pull_request | success | APK build and upload passed; publication correctly skipped |

Both runs passed AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests, Android 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, and Debug APK assembly. Push Run #640 published the raw beta APK.

### Published APK evidence — Cross-domain Insights

- File: `app-debug.apk`
- Build/source commit: `4cb4bf85a69089edcaa99ce2f942218b6546eca7`
- Release tag: `beta-4cb4bf85a690`
- Size: `20,817,694` bytes
- SHA-256: `93a8eb2c7b1cd9bba44f9d774c936c6d6c6f1bb494acef85fd33f6a212afaba3`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-4cb4bf85a690/app-debug.apk)

CI artifact ZIP ID `18006230163`, size 20,013,160 bytes, SHA-256 `3e17f3bbd3ccb623a12bf43211de81524d7b0e49dbec003c2792218c0d8f46e4`. The extracted APK hash matches the published release asset digest. This is a Debug APK, not a signed production Release APK. Physical-device installation is not verified.

## Recording a future build

For every build claimed as verified, record all available fields:

- branch and exact source commit SHA;
- workflow name, run ID/URL, event and terminal conclusion;
- relevant job/step conclusions;
- artifact ID, artifact name, archive size and expiry;
- for a raw APK: exact asset URL, byte size and SHA-256;
- build variant (Debug or Release) and signing status;
- physical-device validation separately, with device/OS and observed result.

Calculate a locally downloaded APK digest with:

```bash
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

Never infer a successful build from a queued/running/cancelled run, a green unrelated commit, or the mere existence of an APK from an older SHA. A CI Debug build does not prove production signing or device behavior.


## Historical verified revision — 2026-12-27 follow-up

The current branch HEAD is `d5790c1958ad4d95b8fc6891a7c001744d970a9b`. Both workflow runs for this exact SHA reached terminal success:

| Run | Event | Run ID | Result | Evidence |
|---|---|---:|---|---|
| #628 | push | 52137944636 | success | AAR metadata, AndroidX/Compose audit, JVM unit tests, API 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly, artifact upload and raw APK publication |
| #629 | pull_request | 52137949969 | success | Same build/test workflow; publication correctly skipped for pull-request event |

Push artifact: ID `17987709434`, ZIP size 19,978,363 bytes, SHA-256 `7609c28cc94388945a71ba3f6aeef799b24790d3eaff929caa635410a39b4c2a`. Diagnostics artifact: ID `17987863530`, 96,547 bytes.

### Direct APK published for this revision

- Build commit: `d5790c1958ad4d95b8fc6891a7c001744d970a9b`
- Release tag: `beta-d5790c1958ad`
- File: `app-debug.apk`
- Size: 20,784,926 bytes
- SHA-256: `3e92d316d5916653e09753e28b093922958f943d75492e9636d16a771f997ca3`
- Direct download: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-d5790c1958ad/app-debug.apk
- Release asset ID: `953297427`

This remains a Debug APK, not a signed production Release. No physical-device validation is implied. The older Run #614/#615 and `beta-861f438b7d6a` records above are historical and remain preserved.


## Historical verified revision — marker period comparisons

The application/source revision `499783400a2473cabaf6320af93b6852f146aab2` was verified by both workflow events:

| Run | Event | Run ID | Result |
|---|---|---:|---|
| #634 | push | 52156987916 | success |
| #635 | pull_request | 52156994031 | success |

Both passed AAR metadata validation, AndroidX/Compose dependency audit, JVM unit tests (including `MarkerPeriodComparisonEngineTest`), Android 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Push Run #634 additionally published the direct beta APK.

Push artifacts:
- `MindsicTrakcer-debug`: artifact ID `17995316730`, archive size 19,999,739 bytes.
- `MindsicTrakcer-build-diagnostics`: artifact ID `17995422776`, archive size 97,510 bytes.

PR artifacts:
- `MindsicTrakcer-debug`: artifact ID `17995156755`, archive size 19,999,737 bytes.
- `MindsicTrakcer-build-diagnostics`: artifact ID `17994648038`, archive size 99,259 bytes.

### Direct APK published for this revision

- Build commit: `499783400a2473cabaf6320af93b6852f146aab2`
- Release tag: `beta-499783400a24`
- File: `app-debug.apk`
- Size: 20,801,310 bytes
- SHA-256: `1dce928d7cb5d7ca22c11aa7c836a786a3aa6b802eb1c8a046fd14532f2d6ab6`
- Direct download: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-499783400a24/app-debug.apk

This is a Debug APK, not a signed production Release. Physical-device installation and behavior on TECNO CAMON 30 / TECNO CL6 are not verified.

## Historical UI-integration candidate — superseded candidate

Application/source candidate `ab627dcad711c1417393cdc251f3e2a96d41768f` and PR Run #688 are historical intermediate evidence only. At the time of the original note, the run had not reached a terminal result; this document does not retroactively claim success for it. The candidate was superseded by application/source SHA `06dcae0d88ab443a1fc34d758a437cc894f9b62f` (source-level Runs #696/#697 success) and repository HEAD `3ba56e4d3a794b16a3b77ff5551291e09e8639c8` (PR Runs #739/#740 success). See the current verification block above.

The UI redesign branch separate Run #607 passed its full CI including emulator UI review, but that artifact was built from the older UI branch SHA 83b7426b8627255dfc392cc9326ce4eb7a367dd6, not the current functional branch.

## Verified SAF permission recovery build — 2026-12-29

Application/source SHA: `afe78283fbf5a3bfb71bf7fcc3d158ed4bff1d62`.

| Run | Event | Run ID | Result |
|---|---|---:|---|
| [#986](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52575257138) | push | 52575257138 | success |
| [#987](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52575266478) | pull_request | 52575266478 | success |

Both exact-SHA runs passed AAR metadata validation, AndroidX/Compose audit, 147 JVM tests (0 failures), Android API 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. The push run also published the direct beta asset.

- Debug artifact ID: `18169460436`, archive size 20,367,859 bytes, archive SHA-256 `2cdd2707d7a1f33142192864097854262aa0b42b172a740f2c4275356143576b`.
- Diagnostics artifact ID: `18167028431`, archive size 118,011 bytes.
- Direct APK: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-afe78283fbf5/app-debug.apk), 21,163,508 bytes.
- Release tag: `beta-afe78283fbf5`.

The instrumentation report in the diagnostics artifact contains 16 tests, 0 failures, 0 errors and 0 skipped. The APK is a Debug build, not a production-signed Release. Physical-device validation is not claimed.


## Verified Yandex history coverage diagnostics — 2026-12-29

Application/source and repository HEAD: `bf13f756c94a42f1784c851f40b2826610d20f37`.

| Run | Event | Run ID | Terminal result |
|---|---|---:|---|
| [#1001](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52583298786) | push | 52583298786 | success |
| [#1002](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52583310166) | pull_request | 52583310166 | success |

Both exact-SHA runs passed AAR metadata verification, AndroidX/Compose dependency audit, JVM unit tests, Android 36 Room migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Each instrumentation environment completed 16 tests with 0 failures and 0 skipped. The JVM unit-test Gradle task completed successfully. Push Run #1001 additionally published the direct beta Debug APK; the PR run correctly skipped the push-only publication job.

Push artifacts:
- Debug artifact ID `18170778843`, archive size 20,369,907 bytes, SHA-256 `2b1d9e8ece3ae4ee547d42ad86908fb9fe9dcf54d06602c08038ae0f5fd9f612`.
- Diagnostics artifact ID `18171887989`, archive size 121,018 bytes, SHA-256 `9def5aeb87d06cd52911e5e83f9325fe83b9686e87a7b09b4d1a47bb1923143c`.

Pull-request artifacts:
- Debug artifact ID `18171961718`, archive size 20,369,909 bytes, SHA-256 `c6387b5121415de9b28d4c6196965da64b7ccc18985509f6d09ef800207c7baf`.
- Diagnostics artifact ID `18171818266`, archive size 120,969 bytes, SHA-256 `9d2cbc5ff15deee1ddb629b775b0812b0276e6229aed8a976ef3a1dff449ad99`.

### Direct beta Debug APK

- Build/source SHA: `bf13f756c94a42f1784c851f40b2826610d20f37`
- Release tag: `beta-bf13f756c94a`
- File: `app-debug.apk`
- Size: 21,163,508 bytes
- SHA-256: `a24496bda51ced241a9e62d09fe17c2578aa5231a46b3c904472f9195a314512`
- Direct download: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-bf13f756c94a/app-debug.apk
- Release page: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-bf13f756c94a
- Release asset ID: `966743917`

This is a Debug APK, not a production-signed Release. Physical-device validation is not implied. The PR #2 remains Open + Draft and was not merged.


## Verified Yandex archive overlap guard — 2026-12-29

Application/source SHA: `3168838acc194c9f708ff92e1ffc0bf0c9224ee1`. Repository/PR head at verification: `aa00578b9877a85246e80533e536e4671666515d` (documentation-only successor to the application/source SHA).

| Run | Event | Run ID | Exact head | Result |
|---|---|---:|---|---|
| [#1024](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52590320830) | push | 52590320830 | `3168838acc194c9f708ff92e1ffc0bf0c9224ee1` | success |
| [#1026](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52590501799) | pull_request | 52590501799 | `aa00578b9877a85246e80533e536e4671666515d` | success |

Both runs passed AAR metadata validation, AndroidX/Compose dependency audit, 163 JVM unit tests (0 failures/ignored), 16 Android instrumentation tests (0 failures/errors/skipped), API 36 Room migration, API 28/26 backup/restore, Debug APK assembly and artifact upload. The push run published the direct beta Debug APK.

Push artifacts:
- Debug artifact ID `18174338815`, archive size 20,391,494 bytes, archive SHA-256 `2fd92ac971a776111407edfdb098b505a652c69e4ef2cbc9d10fa3e9c3ac33b0`.
- Diagnostics artifact ID `18174503262`, archive size 125,063 bytes, archive SHA-256 `3ed910c82a3574ab25469a8ae1eecafecc0fec0e24b0849d138d5a2c61447c46`.

PR artifacts:
- Debug artifact ID `18175740284`, archive size 20,391,494 bytes, archive SHA-256 `4af0a88b3bae3072b73d5a2610f22a51ca9074547a85ccd47a53b40ccf541abc`.
- Diagnostics artifact ID `18173453620`, archive size 123,247 bytes, archive SHA-256 `845fbb3dd40a5b923b653e02d791ca93c9ca9732e67d2f094d478fbe691203c9`.

### Direct beta Debug APK

- Build/source SHA: `3168838acc194c9f708ff92e1ffc0bf0c9224ee1`
- Release tag: `beta-3168838acc19`
- File: `app-debug.apk`
- Size: 21,196,276 bytes
- SHA-256: `81f14375f00d24fa2bf037630a8d3b7ae6b1677a60b6fdf48693022f9f13c44f`
- Direct download: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-3168838acc19/app-debug.apk
- Release page: https://github.com/CyberPososaka1988/MindsicTrakcer/releases/tag/beta-3168838acc19
- Release asset ID: `966918756`

This is a Debug APK, not a production-signed Release. Physical-device validation is not implied. PR #2 remains Open + Draft and was not merged.
### PR Run #1175 retry status

- Attempt 1 failed before API 28 instrumentation tests started: emulator console startup failure and ddmlib `Failed to install split APK(s)`. Diagnostics artifact `18307356428` confirms zero tests started. This is an emulator/device-install infrastructure failure.
- The same source SHA passed the API 28 instrumentation step in push Run #1174. The failed PR build job was rerun as attempt 2; its terminal result was pending at handoff.
- The successful push build and published Debug APK remain valid evidence for source SHA `64e0b23f41a2252f024af9c8bde4e5eb1b60b57c`; do not classify the PR emulator install failure as an application-code regression.

**Latest PR-side CI state — 2026-12-31:** The API 28 emulator install failure from PR Run #1175 attempt 1 was retried, but attempt 2 was cancelled during unit-test startup by overlapping PR-run concurrency. A newer PR run #1179 on the current documentation head `bddbd271790994a74ace16845e8657979c133b60` is in progress; its Gradle setup step is marked cancelled while the AndroidX/Compose audit step is still running, and the remaining steps have not completed. Older PR runs #1176–#1178 were cancelled/superseded. The authoritative exact-application-source push Run #1174 remains fully successful, including API 28 and API 26 instrumentation. Do not change app code to address the emulator install error or concurrency cancellations; wait for a clean terminal PR run once the queue settles.
