MindsicTrakcer Gradle/AAR compatibility fix bundle

Contents:
- .github/workflows/android-debug-apk.yml : GitHub Actions Debug build + APK/diagnostic artifacts
- tools/apply_gradle_fix.py              : safe project patch installer
- tools/audit-androidx-compose.sh        : local resolved dependency report
- docs/BUILD_COMPATIBILITY_FIX.md        : rationale, exact changes, checks and limitations

Apply from the Android project's root:
  python3 /path/to/this-bundle/tools/apply_gradle_fix.py .

The installer expects the previous project baseline (AGP 8.13.2, compileSdk 36,
Compose BOM 2026.09.00) and does not change application source code.
