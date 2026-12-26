# Documentation index

This folder contains the current engineering evidence, specification clarifications and development procedures. The original product specification remains authoritative; audit and process documents must not silently change product requirements.

## Recommended reading order

1. [Implementation status](IMPLEMENTATION_STATUS.md) — current feature status, evidence, limits and next work.
2. [Build runbook](BUILD.md) — pinned toolchain, commands, CI runs and APK evidence.
3. [Development continuity protocol](DEVELOPMENT_CONTINUITY_PROTOCOL.md) — scope, permissions, verification and handoff rules.
4. [Final audit and completion plan](FINAL_AUDIT_AND_COMPLETION_PLAN.md) — traceability to the original 29 sections and 30 scenarios.
5. [Technical specification v2](TECHNICAL_SPECIFICATION_V2.md) — clarified data/time/statistical semantics; does not replace the original specification.
6. [Data model](DATA_MODEL.md) — Room entities, CSV identity and time interpretation.
7. [Architecture decision record](ADR-0001-storage-and-source-integrity.md) — current recorded choices and constraints.
8. [Known failures and limitations](KNOWN_FAILURES.md) — observed CI cancellations, unresolved validation gaps and evidence policy.
9. [State snapshot](state.json) — machine-readable snapshot tied to its stated source commit.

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
- `IMPLEMENTATION_STATUS.md` records implementation evidence and limitations.
- `BUILD.md` and `state.json` record verifiable build/repository state, not product requirements.
- ADRs document the current implementation choices and their constraints; they do not authorize architecture changes.
- The continuity protocol and `AGENTS.md` govern agent workflow subject to the user's current explicit instructions.

Do not create duplicate status ledgers or treat a snapshot as more authoritative than the live GitHub branch, PR and Actions records.
