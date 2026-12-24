# Mindsic Trakcer — Android project

**Version:** 0.2.0 (Yandex Music integration increment)  
**Application ID:** `com.mindsictrakcer.app`  
**Platform:** Android 8.0+ (API 26+), compile/target SDK 36  
**Language/UI:** Kotlin 2.2.21, Jetpack Compose, Material 3  
**Local storage:** Room / SQLite

This repository is the beginning of the implementation described in the supplied technical specification. It is not yet a feature-complete release and it does not contain a verified APK.

## Implemented in this increment

- Android Gradle project structure and Compose entry point.
- Light and dark themes based on the specified palette.
- Four initial navigation areas: Home, Records, Analytics, More.
- Room schema for mood entries, listening events, import/sync batches, insights, rules, notification data, markers, experiments, settings and saved reports.
- CSV import flow via Android Storage Access Framework and Android `SEND` share intent.
- Preview before commit; only mood, energy and stress are copied from Mind Tracker CSV.
- CSV decoder for UTF-8, UTF-16LE/BE BOM and Windows-1251 fallback; comma/semicolon/tab delimiters; quoted commas, escaped quotes and multiline fields.
- Date/time parsing for the formats documented in the importer.
- Missing target values are kept as `null`; rows with all three target metrics blank are skipped.
- Duplicate key uses timestamp + mood + energy + stress. Different ratings at the same timestamp are preserved.
- Descriptive summaries (count, mean, median, observed min/max and comparison of the latest seven records with the preceding seven).
- Local database backup/restore ZIP with manifest and SHA-256 integrity verification, bounded archive extraction and rollback to the previous DB if restore fails.
- AES-GCM token vault backed by Android Keystore (not yet connected to a live Yandex authorization flow).
- Yandex Music read-only HTTP adapter for `/account/status` and `/music-history` using `Authorization: OAuth`.
- Token entry, validation, encrypted local storage through the existing Android Keystore vault, status display and disconnect action.
- Import of day-grouped Yandex Music history into the existing Room `listening_events` table.
- Stable local deduplication keys for repeated syncs and a Room 1→2 migration adding a unique listening-event key.
- Explicit `DAY_ONLY` precision: no invented per-track playback timestamps.
- Sync interval value parser with WorkManager's 15-minute periodic minimum accounted for.
- Unit tests for importer edge cases and descriptive analytics.

## Build in Android Studio

1. Install Android Studio with Android SDK Platform 36 and a JDK 17+ runtime.
2. Open this directory (`MindsicTrakcer`) as an existing Gradle project.
3. Use Gradle 8.13 or a compatible Gradle distribution selected by Android Studio.
4. Allow Android Studio to resolve the plugins and dependencies from Google Maven and Maven Central.
5. Run the `app` configuration on an Android 8.0+ emulator or device. For the stated target, use the TECNO CAMON 30 with its current supported Android version.

The project currently does not include the Gradle wrapper JAR/scripts. They could not be generated in this environment because Gradle and the Android SDK are not installed and outbound package downloads are unavailable. Android Studio can open the project using a locally installed Gradle distribution; alternatively, generate a wrapper from Android Studio/Gradle after the first successful sync.

## Data import

From the app, open **More → Select CSV**, choose the Mind Tracker export, inspect the preview and confirm import. The importer stores only:

- `Настроение` / `Mood`
- `Энергия` / `Energy`
- `Стресс` / `Stress`

All other CSV columns are ignored and are not mapped into Room entities. The source file itself is not copied into the app's database. Re-imports are deduplicated by the source fingerprint described above.

No scale endpoints are guessed. Observed min/max values shown in preview and analytics are descriptive values found in the imported file, not declared scale boundaries.

## Backup and restore

Use **More → Create backup** to create a ZIP archive. Restore validates the manifest, SHA-256 hash and SQLite integrity before replacing the active DB. A previous DB file is retained during the swap and restored if opening the new DB fails. Yandex credentials are not included.

The current backup format is version 1 and supports the current Room schema version 2. Password-based archive encryption and cross-version schema migration are not implemented yet.

## Yandex Music status

The data-source contract is isolated in `data/yandex`. It is intentionally not connected to a live undocumented API yet. The available reverse-engineered history model groups history by calendar day and does not guarantee per-play timestamps. The app therefore does not estimate exact listening times or populate synthetic playback events. A real account-level integration test and reliable event-level data contract are prerequisites for enabling synchronization.

## Validation performed in this environment

The pure Kotlin CSV parser and sync interval parser were compiled with the locally available Kotlin compiler and run against the uploaded CSV:

- 169 data rows; 169 accepted; 0 skipped.
- Mood: 169 values, observed range 1–6.
- Energy: 169 values, observed range 1–7.
- Stress: 162 values, observed range 1–6; 7 missing values remain null.
- Data period: 2026-01-18 18:40 through 2026-12-24 22:31.
- Two timestamp groups contain multiple different ratings; all rows are retained.
- `01:00:00` interval parses to 3,600,000 ms; intervals below 15 minutes are flagged as system-limited for periodic WorkManager scheduling.

**Not yet validated:** live account authentication and real API response parsing against the user's account, runtime behavior on a physical phone, successful history import on a device, scheduled work, Android notifications and restore on a second device. GitHub Actions is required to validate Android compilation, KSP/Room code generation and APK packaging for this branch. This environment has no installed Gradle executable or Android SDK, and cannot download them. Do not treat this source archive as an installable APK.

## Next implementation increments

1. Test the new Yandex integration with a real token and verify response field mapping, date coverage and repeat-sync deduplication.
2. Add manual CSV column mapping and a user-visible import report.
3. Add DataStore-backed settings, WorkManager workers and notification scheduling.
4. Implement paginated listening history and music statistics.
5. Implement correlation methods with sample-size, time-window and confidence constraints from the specification.
6. Add report/calendar/marker/experiment/rule screens.
7. Add password-encrypted backups and database migrations.
8. Run the 30 specified scenarios on the target device and produce a signed/release APK after successful builds.

## Privacy notes

There are no advertising, external analytics or AI SDKs in this project. The manifest has `allowBackup=false`; use the app's explicit ZIP backup/restore functions instead. The Yandex adapter sends the token only in the HTTPS Authorization header to `api.music.yandex.net`; it is never logged or placed in a URL. The API is unofficial and may change without notice.

## Build APK from a phone with GitHub Actions

This repository includes `.github/workflows/android-apk.yml`. After uploading the project to a GitHub repository:

1. Open the repository in a browser and select **Actions**.
2. Select **Build Android APK** in the workflow list.
3. Press **Run workflow**, select the `main` (or `master`) branch, then press the green **Run workflow** button.
4. Open the started run. Wait until the job finishes successfully.
5. In **Artifacts** at the bottom of the run page, download `MindsicTrakcer-debug-apk`.
6. Extract the downloaded ZIP on the phone and install `app-debug.apk`. If Android asks, allow the browser or file manager to install unknown apps.

A push to `main` or `master` also starts a build automatically. The workflow runs unit tests before assembling the debug APK. This is a debug build, not a Play Store release build. The first run may take several minutes while Gradle and Android dependencies are downloaded.
