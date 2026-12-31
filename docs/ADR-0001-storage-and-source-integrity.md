# ADR-0001: Storage and source-integrity decisions

- Status: Accepted as a record of the current implementation
- Date: 2026-12-27
- Scope: documentation of existing choices; no architecture change is proposed

## Context

The current Android application persists local user data in SQLite through Room. The repository uses Room entities/DAOs, KSP schema processing and an explicit v1→v2 migration. CSV import and unofficial Yandex Music history have different identity guarantees and must not be conflated.

This record describes the observed implementation and its constraints. It does not claim that a historical formal comparison of Room and SQLDelight was performed.

## Decision 1 — Room remains the current persistence layer

**Current decision:** retain Room/SQLite and the existing schema/migration path.

**Observed basis:**
- Room is already integrated in the app module and version catalog.
- Data access is expressed through Room entities, DAOs and transactions.
- Schema versioning and the v1→v2 migration are part of the existing data-preservation contract.
- No SQLDelight plugin/runtime or parallel persistence layer is present in the current version catalog.

**Consequences:**
- Do not introduce SQLDelight or migrate persistence as part of routine feature work.
- Any future persistence replacement requires separate explicit approval, migration design, data-preservation proof and a dedicated ADR.
- The current Room migration SQL unit test is not equivalent to a real instrumentation migration test.

## Decision 2 — CSV row identity uses a SHA-256 fingerprint as a fallback

**Current decision:** the CSV import fingerprint is derived from the local timestamp and the three persisted metrics (mood, energy, stress), as documented in [DATA_MODEL.md](DATA_MODEL.md).

**Consequences:**
- Exact equal fingerprints are treated as duplicates by the unique index.
- The fingerprint is a fallback identity, not a source-provided record ID.
- Corrections are applied only when the existing conservative identity tuple (source filename, original row number and unchanged local timestamp) matches.
- Ambiguous identity or changed timestamps must not trigger speculative overwrites.
- SHA-256 does not remove ambiguity when two genuinely distinct observations have identical persisted fields.

The music-history deduplication key is a separate source-specific mechanism. This ADR does not assert that Yandex events use the CSV fingerprint or that the upstream API supplies a stable event ID.

## Decision 3 — Never fabricate Yandex Music history events

**Current decision:** store and analyze only events actually returned by the source adapter. Missing event time, duration, album, genre, stable ID or pagination data remain unknown; they are not synthesized.

**Consequences:**
- Day-only timestamps remain day-only; no within-day ordering or exact play time is inferred.
- Track catalog duration is not interpreted as played duration.
- Imported history-event counts are not relabeled as verified completed plays.
- No mock/synthetic event is inserted into production user history to fill gaps or make analytics appear complete.
- Tests may use clearly isolated fixtures, but fixture rows must never enter production persistence as real user events.

## Revisit conditions

Revisit this ADR only when a separately authorized change introduces a materially different persistence requirement, the upstream source provides stronger identity/time guarantees, or current data-integrity constraints cannot be met. Any revision must preserve existing user data and explain migration/rollback behavior.
