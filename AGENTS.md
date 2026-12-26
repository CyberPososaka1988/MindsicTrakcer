# Repository instructions for coding agents

Before making changes, read:
- docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md
- docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md
- docs/IMPLEMENTATION_STATUS.md
- The relevant technical specification and audit documents.

## Non-negotiable workflow
- Do not treat an intermediate response, commit, CI start, or first successful fix as task completion.
- Follow the complete verify → inspect result → fix → re-run → update status loop in docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md.
- Poll GitHub Actions until a terminal state. Tie every CI result and APK artifact to its exact commit SHA.
- On tool/API failure, preserve the last confirmed state, recover through a safe alternative, and continue. Never silently abandon unfinished work.
- Keep a concrete handoff/next action in docs/IMPLEMENTATION_STATUS.md when work cannot continue in the current session.
- Update existing documentation rather than creating a parallel backlog or audit system.
- Work incrementally on feature/yandex-music-history unless explicitly instructed otherwise.
- Keep PR #2 Open + Draft. Never merge it. Do not modify main, PR #1, or the base branch without explicit permission.
- Preserve the original product specification, current app architecture, data integrity, Room migrations, CSV import semantics, and backup/restore guarantees.
- Do not claim a feature, test, build, device check, or artifact is complete without direct evidence.
- Do not stop merely because a response has been sent or one stage has ended. Stop only under the conditions in the continuity protocol.

## Scope discipline
Make the smallest compatible change that advances the original specification. Do not rewrite the application, introduce a parallel architecture, or weaken tests/data guarantees to obtain a green build.