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

Repository commit: `6e35c83e1c5d2fd08293ce1d06207c8ea66d5745`. The last application/source commit before this documentation-only commit is `63f73cd127e6341702f82e5c571b67c72051f60f`.

| Run | Event | Terminal result | Debug artifact |
|---|---|---|---|
| [#585](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52100773919) | push | success | ID `17973635300`, ZIP size 19,967,583 bytes, SHA-256 `f10ae2944c4bce04c3bdb58a4804101ceba946a616dc475739262761940100a1` |
| [#586](https://github.com/CyberPososaka1988/MindsicTrakcer/actions/runs/52100779360) | pull_request | success | ID `17973201615`, ZIP size 19,967,589 bytes, SHA-256 `e9d7a916b01075cda40d6d4692f6fd8e059ebb09cc5cb9c5f9203e0af3bdeccb`; publication correctly skipped |

Both runs completed AAR metadata validation, AndroidX/Compose audit, JVM unit tests, Android 36 migration instrumentation, API 28 and API 26 backup/restore instrumentation, Debug APK assembly and artifact upload. Push Run #585 also published the raw Debug APK prerelease asset. Diagnostics artifacts: push ID `17973212309` (85,338 bytes, SHA-256 `4f26fbb6a262818e0de35751b2affaccfe624312fc3f19cfe0f7f24f179f4a97`); PR ID `17973475612` (85,254 bytes, SHA-256 `0083ce18701099d17744589a3ae1416c979568464689e37c3345d11aa648a454`).

### Published APK evidence

- File: `app-debug.apk`
- Repository build commit: `6e35c83e1c5d2fd08293ce1d06207c8ea66d5745`
- Application/source commit: `63f73cd127e6341702f82e5c571b67c72051f60f` (no application source changes in the build commit)
- Release tag: `beta-6e35c83e1c5d`
- Size: `20,768,542` bytes
- SHA-256: `02e13a5d676e000600008bd1fd47135a3085b3bf7936e6af5343f6f3fba1621e`
- Download: [app-debug.apk](https://github.com/CyberPososaka1988/MindsicTrakcer/releases/download/beta-6e35c83e1c5d/app-debug.apk)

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
