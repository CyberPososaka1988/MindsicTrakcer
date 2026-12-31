# Archived compatibility bundle notice

**Status: obsolete; retained for historical reference only.**

This file is not a supported installer or a current build guide. At the audited repository revision `3ba56e4d3a794b16a3b77ff5551291e09e8639c8`, the referenced workflow, installer, audit script and compatibility document were absent from the repository. The Compose BOM stated below also differs from the current version catalog (`2026.06.01`).

Do not execute the installer or apply this bundle to the current project.

Use the current instructions instead:
- [Project README](README.md)
- [Build and artifact runbook](docs/BUILD.md)

## Preserved historical bundle description

The original file described a “Gradle/AAR compatibility fix bundle” containing:

- `.github/workflows/android-debug-apk.yml`
- `tools/apply_gradle_fix.py`
- `tools/audit-androidx-compose.sh`
- `docs/BUILD_COMPATIBILITY_FIX.md`

It expected AGP 8.13.2, compileSdk 36 and Compose BOM `2026.09.00`. These are historical details, not instructions for the current branch.
