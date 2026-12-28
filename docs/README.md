# Documentation index

This folder contains the current engineering evidence, specification clarifications and development procedures. The original product specification remains authoritative; audit and process documents must not silently change product requirements.

## Start here

For a new work session, read only:

1. [Repository agent instructions](../AGENTS.md) — authority and scope boundaries.
2. [State snapshot](state.json) — last recorded branch, CI and artifact evidence; verify live GitHub state before relying on it.
3. [Development continuity protocol](DEVELOPMENT_CONTINUITY_PROTOCOL.md) — the single normative workflow and stop-report format.

## Read by task

- [Implementation status](IMPLEMENTATION_STATUS.md) — when deciding feature scope or the next product task.
- [Build runbook](BUILD.md) — when building, testing or verifying CI/APK delivery.
- [Technical specification v2](TECHNICAL_SPECIFICATION_V2.md) and the original specification — when requirements or acceptance criteria are involved. The canonical original specification is [docs/ORIGINAL_TECHNICAL_SPECIFICATION.md on main](https://github.com/CyberPososaka1988/MindsicTrakcer/blob/b33fe5cbfb1019e053cc94fdef91d0f80040afe8/docs/ORIGINAL_TECHNICAL_SPECIFICATION.md) at commit `b33fe5cbfb1019e053cc94fdef91d0f80040afe8`; it is not copied into every feature branch.
- [Data model](DATA_MODEL.md) — when changing Room, CSV identity or time interpretation.
- [Yandex Music integration](YANDEX_MUSIC_INTEGRATION.md) — when changing the adapter or sync behavior.
- [Architecture decision record](ADR-0001-storage-and-source-integrity.md) — when a task touches the recorded Room/storage decision.
- [Known failures and limitations](KNOWN_FAILURES.md) — when diagnosing a previously observed failure.
- [Final audit and completion plan](FINAL_AUDIT_AND_COMPLETION_PLAN.md) — when tracing original-spec coverage or reviewing the full acceptance matrix.

## Audit and technical references

- [2026-12-26 technical audit](TECHNICAL_AUDIT_2026-12-26.md)
- [Data-integrity follow-up](TECHNICAL_AUDIT_2026-12-26_DATA_INTEGRITY_FOLLOW_UP.md)
- [Backup/restore follow-up](TECHNICAL_AUDIT_2026-12-26_BACKUP_RESTORE_FOLLOW_UP.md)
- [Implementation-status corrections](TECHNICAL_AUDIT_2026-12-27_IMPLEMENTATION_STATUS_CORRECTIONS.md)
- [APK delivery follow-up](TECHNICAL_AUDIT_2026-12-27_APK_DELIVERY_FOLLOW_UP.md)
- [Yandex Music integration](YANDEX_MUSIC_INTEGRATION.md)
- [AndroidX API 36 compatibility](ANDROIDX_API36_COMPATIBILITY.md)
- [Audit history](AUDIT_HISTORY.md)

## Document authority

- The original user-provided specification is the source of product requirements.
- `TECHNICAL_SPECIFICATION_V2.md` clarifies implementation semantics; it does not reduce scope.
- `IMPLEMENTATION_STATUS.md` records feature implementation evidence, limitations and product next steps.
- `state.json` is the single machine-readable snapshot of the last verified operational state; it is not a live API and must be refreshed after a newly verified application build.
- `BUILD.md` is the canonical build/toolchain runbook and records the latest verified build evidence. Do not duplicate the full live-state snapshot in other prose documents.
- ADRs document the current implementation choices and their constraints; they do not authorize architecture changes.
- `DEVELOPMENT_CONTINUITY_PROTOCOL.md` is the single normative workflow document. `AGENTS.md` is the short repository entry point and scope guard; it must not duplicate the detailed protocol.

Do not create duplicate status ledgers or treat a snapshot as more authoritative than the live GitHub branch, PR and Actions records.
