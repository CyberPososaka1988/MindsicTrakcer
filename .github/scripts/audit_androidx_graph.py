#!/usr/bin/env python3
"""Verify the exact AndroidX modules involved in the original 26 AAR metadata failures."""
from __future__ import annotations

import re
import sys
from pathlib import Path

COMPOSE_ARTIFACTS = {
    "animation-core-android": "androidx.compose.animation",
    "material-ripple-android": "androidx.compose.material",
    "animation-android": "androidx.compose.animation",
    "foundation-layout-android": "androidx.compose.foundation",
    "foundation-android": "androidx.compose.foundation",
    "ui-tooling-data-android": "androidx.compose.ui",
    "ui-graphics-android": "androidx.compose.ui",
    "ui-text-android": "androidx.compose.ui",
    "ui-tooling-android": "androidx.compose.ui",
    "runtime-saveable-android": "androidx.compose.runtime",
    "ui-android": "androidx.compose.ui",
}
LIFECYCLE_ARTIFACTS = {
    "lifecycle-runtime-compose-android": "androidx.lifecycle",
    "lifecycle-viewmodel-compose-android": "androidx.lifecycle",
}
EXPECTED = {**COMPOSE_ARTIFACTS, **LIFECYCLE_ARTIFACTS}
EXPECTED_VERSION = {
    **{name: "1.11.4" for name in COMPOSE_ARTIFACTS},
    **{name: "2.10.0" for name in LIFECYCLE_ARTIFACTS},
}

def module_names(artifact: str) -> set[str]:
    # The AAR metadata failures name the published *-android coordinates.
    # Do not merge these with distinct multiplatform root artifacts.
    return {artifact}

def selected_versions(text: str, group: str, artifacts: set[str]) -> set[str]:
    versions: set[str] = set()
    for artifact in artifacts:
        pattern = re.compile(
            rf"(?<![A-Za-z0-9_.-]){re.escape(group)}:{re.escape(artifact)}:"
            rf"([0-9][A-Za-z0-9_.+-]*)(?:\s+->\s+([0-9][A-Za-z0-9_.+-]*))?"
        )
        for match in pattern.finditer(text):
            versions.add(match.group(2) or match.group(1))
    return versions

def main() -> int:
    root = Path(sys.argv[1] if len(sys.argv) > 1 else "build/ci-audit")
    reports = [
        root / "debugCompileClasspath.txt",
        root / "debugRuntimeClasspath.txt",
    ]
    missing_reports = [str(path) for path in reports if not path.is_file()]
    if missing_reports:
        print("ERROR: missing dependency reports: " + ", ".join(missing_reports))
        return 2

    graphs = [path.read_text(encoding="utf-8", errors="replace") for path in reports]
    combined = "\n".join(graphs)
    failures: list[str] = []
    print("AndroidX AAR metadata compatibility audit")
    print("Resolved coordinates from debugCompileClasspath + debugRuntimeClasspath:")
    for artifact, group in EXPECTED.items():
        found: set[str] = set()
        for graph in graphs:
            found |= selected_versions(graph, group, module_names(artifact))
        expected = EXPECTED_VERSION[artifact]
        if not found:
            failures.append(f"{group}:{artifact}: not present in either resolved graph")
            print(f"  MISSING  {group}:{artifact} (expected {expected})")
        elif found != {expected}:
            failures.append(f"{group}:{artifact}: expected {expected}, resolved {sorted(found)}")
            print(f"  FAIL     {group}:{artifact}: {', '.join(sorted(found))} (expected {expected})")
        else:
            print(f"  PASS     {group}:{artifact}:{expected}")

    bad_compose = re.findall(
        r"(androidx\.compose(?:\.[A-Za-z0-9_.-]+)?:[A-Za-z0-9_.-]+:1\.12\.1)",
        combined,
    )
    bad_lifecycle = re.findall(
        r"(androidx\.lifecycle:[A-Za-z0-9_.-]+:2\.11\.0)",
        combined,
    )
    if bad_compose:
        failures.append("Compose 1.12.1 remains in the resolved app graph: " + ", ".join(sorted(set(bad_compose))))
    if bad_lifecycle:
        failures.append("Lifecycle 2.11.0 remains in the resolved app graph: " + ", ".join(sorted(set(bad_lifecycle))))

    if failures:
        print("\nAUDIT FAILED:")
        for failure in failures:
            print(" - " + failure)
        return 1

    print("\nPASS: all 13 affected AAR coordinates resolved to API-36-compatible versions.")
    print("PASS: Compose 1.12.1 and Lifecycle 2.11.0 are absent.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
