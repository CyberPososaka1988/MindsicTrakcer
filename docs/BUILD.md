# Build and artifact runbook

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

### Latest verified repository revision

Latest CI-verified application/source commit: `63f73cd127e6341702f82e5c571b67c72051f60f`.

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#584](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52099184725) | pull_request | success | ID `17972626332`, ZIP size 19,967,585 bytes, SHA-256 `5f0875fcec948d64dc61936ce4bff3f18acebf2cc10f4d6a22923bed0a998ead`; publication correctly skipped |
| [#583](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52099180126) | push | failure before tests | No APK artifact; `:app:javaPreCompileDebug` could not resolve dependencies because Maven Central returned HTTP 429 |
| [#573](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52096043241) | push | success on prior source SHA `16c3442d8e89046ddf770749c4adbd049e73238f` | Earlier APK publication and artifact evidence; not the current source revision |

PR Run #584 completed AAR metadata validation, AndroidX/Compose audit, JVM unit tests, Android 36 migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. The diagnostic artifact is ID `17972965732`, ZIP size 85,323 bytes, SHA-256 `ec1a19dc6fcd4996dcbd4cfb0b32bc8dbc2b9b9af2a26e3fcf0e67eef0503b76`. The push run failure is an external Maven Central rate limit and did not execute application tests.

### Last published raw APK evidence

- File: `app-debug.apk`
- Repository/application source commit: `e1b2ea856c11a6ca027f9f76b317ba00bc676bcd` (older than the latest CI-verified source revision; no raw APK has yet been published for `63f73cd127e6341702f82e5c571b67c72051f60f`)
- Release tag: `beta-e1b2ea856c11`
- Size: `20,768,542` bytes
- SHA-256: `29618efa81fac067f0ed093817ee1cf9cf64f16cdda5a93d5a6945d6e0e5a5ec`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-e1b2ea856c11/app-debug.apk)

This is a **Debug APK**, not a signed production Release APK. CI artifact ZIP size is not the APK file size. Do not substitute the artifact archive's size for the APK size.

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
