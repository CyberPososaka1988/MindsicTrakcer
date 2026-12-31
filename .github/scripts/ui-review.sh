#!/usr/bin/env bash
# Only run on the API 36 GitHub Actions emulator with a clean installation.
set -eu
test "${GITHUB_ACTIONS:-}" = true
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
mkdir -p build/ui-review
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.mindsictrakcer.app/.MainActivity
python3 .github/scripts/ui-review.py

