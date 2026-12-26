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

Workflow: [MindsicTrakcer Android Build](../.github/workflows/android.yml)

The workflow runs AAR metadata validation, AndroidX/Compose dependency audit, `:app:testDebugUnitTest`, `:app:assembleDebug`, and uploads the Debug APK artifact. A push to `feature/yandex-music-history` also publishes the raw Debug APK as a prerelease asset. Pull-request runs do not execute the publish job.

### Latest verified source revision

Source commit: `6983cd40c3c27df2b40182f9bc66d516efe33da1`

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#488](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52017770758) | push | success | ID `17939482711`, ZIP size 19,942,243 bytes; expires 2027-01-09 22:31:22 UTC |
| [#489](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52017774833) | pull_request | success | ID `17939591179`, ZIP size 19,942,244 bytes; expires 2027-01-09 22:29:21 UTC |

Both runs completed the AAR audit, AndroidX/Compose audit, unit tests, Debug APK assembly and artifact upload. The push run also completed direct beta publication.

### Published APK evidence

- File: `app-debug.apk`
- Source commit: `6983cd40c3c27df2b40182f9bc66d516efe33da1`
- Release tag: `beta-6983cd40c3c2`
- Asset ID: `948970018`
- Size: `20,735,774` bytes
- SHA-256: `920422f6a6b2d8467b4988ac3e19b91f62ae848c138fb4f28449b4e15f7afa8d`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-6983cd40c3c2/app-debug.apk)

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
