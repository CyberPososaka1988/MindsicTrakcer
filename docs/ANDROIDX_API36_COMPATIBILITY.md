# AndroidX compatibility fix for API 36

## Root cause (verified against GitHub Actions job 159717535491)

The failed run at commit `457d1554475287ec014e2473c35e5195e07a3ac6` reported exactly 26 AAR metadata issues:

- 11 Compose AAR coordinates at `1.12.1`, each reporting both minimum compile SDK 37 and minimum AGP 9.1.0: 22 issues.
- 2 Lifecycle Compose AAR coordinates at `2.11.0`, each reporting both minimum compile SDK 37 and minimum AGP 9.1.0: 4 issues.

The 11 Compose coordinates from the job log are:

1. `androidx.compose.animation:animation-core-android`
2. `androidx.compose.material:material-ripple-android`
3. `androidx.compose.animation:animation-android`
4. `androidx.compose.foundation:foundation-layout-android`
5. `androidx.compose.foundation:foundation-android`
6. `androidx.compose.ui:ui-tooling-data-android`
7. `androidx.compose.ui:ui-tooling-android`
8. `androidx.compose.ui:ui-graphics-android`
9. `androidx.compose.ui:ui-text-android`
10. `androidx.compose.runtime:runtime-saveable-android`
11. `androidx.compose.ui:ui-android`

The two Lifecycle coordinates are:

1. `androidx.lifecycle:lifecycle-runtime-compose-android`
2. `androidx.lifecycle:lifecycle-viewmodel-compose-android`

## Version changes

| Dependency family | Before | After | Reason |
|---|---:|---:|---|
| Compose BOM | 2026.09.00 | 2026.06.01 | BOM 2026.06.01 manages Compose 1.11.4 instead of 1.12.1 |
| Lifecycle | 2.11.0 | 2.10.0 | Lifecycle 2.11.0 introduced Compose build-tool requirements not supported by AGP 8.13.2 / compileSdk 36 |

Compose BOM 2026.06.01 maps Animation, Foundation, Runtime and UI to 1.11.4. This is confirmed by the BOM dependency listing and Google's stable release page (July 1, 2026). Lifecycle 2.10.0 is the preceding stable line; its release notes declare minSdk 23, below this project's unchanged minSdk 26.

The project keeps:
- AGP 8.13.2
- Gradle 8.13
- compileSdk 36
- minSdk 26
- targetSdk 36
- Kotlin 2.2.21
- KSP 2.2.21-2.0.4
- all unrelated library versions

The Compose BOM is applied with `enforcedPlatform` so a future higher transitive Compose request cannot silently override the chosen API-36-compatible family.

## CI changes

The existing workflow has been updated to:
1. Run `:app:checkDebugAarMetadata` explicitly.
2. Collect both debug compile/runtime dependency graphs even if a build step fails.
3. Save dependencyInsight reports for all 13 affected coordinates.
4. Fail if Compose 1.12.1 or Lifecycle 2.11.0 reappears in the resolved graph.
5. Run `:app:assembleDebug`.
6. Upload diagnostics on every run and upload the Debug APK only after a successful build.

No application source, UI, business logic, minSdk, or targetSdk was changed.

## Verification status

This branch is prepared to run the updated GitHub Actions workflow. The new APK is not considered built until that Actions run completes successfully and its `MindsicTrakcer-debug` artifact is present.
