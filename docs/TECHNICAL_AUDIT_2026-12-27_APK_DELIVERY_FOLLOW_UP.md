# Follow-up: direct APK release publication — 2026-12-27

## Audit passport

- Repository: `CyberPososaka1988/MindsicTrakcer`.
- Branch: `feature/yandex-music-history`.
- Checked workflow/source HEAD: `0cdd52f6cfa3d88ee25cb693f72e97b573654115`.
- PR #2: Open + Draft; not merged.
- Scope: first execution of the push-only raw APK publication job.
- Type: targeted CI delivery follow-up.

## Result

**Confirmed CI defect — publication job only; Android build is unaffected.**

GitHub Actions Run #448 (`52011459115`) completed the build job successfully:
- AAR metadata validation: success.
- AndroidX/Compose dependency audit: success.
- `:app:testDebugUnitTest`: success.
- `:app:assembleDebug`: success.
- Debug APK artifact upload: success.

The second job downloaded the artifact successfully, then failed at `gh release create` with:

```
failed to run git: fatal: not a git repository (or any of the parent directories): .git
```

Cause: the publication job intentionally did not check out source; GitHub CLI therefore had no local git remote from which to infer the repository. No GitHub Release was created.

## Correction

The release command now passes the explicit repository selector:

```bash
gh release create "$tag" "$apk" \
  --target "$GITHUB_SHA" \
  --title "Mindsic Tracker Beta ${short_sha}" \
  --notes "Debug APK built by GitHub Actions from commit ${GITHUB_SHA}. This is a debug build, not a signed production release." \
  --prerelease \
  --repo CyberPososaka1988/MindsicTrakcer
```

This keeps the publication job minimal and avoids an unnecessary checkout. It does not change app source, app architecture, build configuration or PR merge state.

## Verification

- Run #448 build job: success.
- Run #448 publication job: failure, cause confirmed from job log.
- APK artifact from Run #448: ID `17936752391`, ZIP artifact containing the Debug APK.
- Corrected workflow commit: pending.
- A successful corrected push run and an actual GitHub Release asset are still required before publishing a direct APK link to the user.

## Remaining limitations

The published file will be a Debug APK, not a signed production Release APK. No physical installation or TECNO CAMON 30 validation is implied. PR-triggered runs do not publish release assets; only pushes to `feature/yandex-music-history` run the release job.
