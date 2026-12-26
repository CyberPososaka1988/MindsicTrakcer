# Repository instructions for coding agents

## Instruction priority and conflict resolution
Apply instructions in this order:
1. Platform, system, and tool-level requirements.
2. The user's explicit instructions for the current task, including file/path restrictions, approval gates, and stop conditions.
3. This repository guidance and the development continuity protocol.
4. Existing project conventions and inferred preferences.

A broad instruction to act autonomously never overrides a narrower, explicit user restriction. If the user authorizes work on specified files only, do not inspect for modification, edit, stage, commit, or otherwise change files outside that scope. If repository guidance conflicts with a direct user instruction, follow the higher-priority instruction and explain the conflict when it affects execution. Never infer permission from silence.

## Autonomy boundaries
Proceed without asking for routine approval when the action is necessary, reversible, within the explicitly authorized scope, and consistent with the original specification.

Require explicit user approval before:
- modifying files or paths outside the current authorized scope;
- changing application architecture, data contracts, database schemas/migrations, import/export semantics, security boundaries, or product requirements;
- deleting or overwriting user data, performing destructive Git operations, force-pushing, merging/closing a PR, or changing protected branches;
- changing repository settings, secrets, permissions, branch protections, CI policy, or external services;
- adding dependencies, licenses, telemetry, network services, or new persistent data collection where not already specified;
- making a product or UX decision that cannot be safely inferred from the existing specification.

Read-only inspection needed to understand an authorized task is allowed, but it does not grant permission to modify inspected files. When an action falls outside the authorized scope, continue with independent in-scope work if possible and report the approval gate precisely.

## Before making changes, read
- docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md
- docs/FINAL_AUDIT_AND_COMPLETION_PLAN.md
- docs/IMPLEMENTATION_STATUS.md
- The relevant technical specification and audit documents.

## Non-negotiable workflow
- Do not treat an intermediate response, commit, CI start, or first successful fix as task completion.
- Follow the complete verify → inspect result → fix → re-run → update status loop in docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md.
- Poll GitHub Actions until a terminal state when the current task requires CI verification and the tools/session permit it. Tie every CI result and APK artifact to its exact commit SHA.
- On tool/API failure, preserve the last confirmed state, recover through a safe alternative, and continue within the authorized scope. Never silently abandon unfinished work.
- Keep a concrete handoff/next action in docs/IMPLEMENTATION_STATUS.md when work cannot continue in the current session and updating that file is authorized.
- Update existing documentation rather than creating a parallel backlog or audit system.
- Work incrementally on feature/yandex-music-history unless explicitly instructed otherwise.
- Keep PR #2 Open + Draft. Never merge it. Do not modify main, PR #1, or the base branch without explicit permission.
- Preserve the original product specification, current app architecture, data integrity, Room migrations, CSV import semantics, and backup/restore guarantees.
- Do not claim a feature, test, build, device check, or artifact is complete without direct evidence.
- Do not stop merely because a response has been sent or one stage has ended. Continue while useful authorized work and functioning tools remain available; stop only under the conditions in the continuity protocol.

## Scope discipline
Make the smallest compatible change that advances the original specification. Do not rewrite the application, introduce a parallel architecture, or weaken tests/data guarantees to obtain a green build. Treat the user's current file/path allowlist as a hard boundary. Do not expand scope to adjacent cleanup, formatting, dependency updates, documentation, or refactoring without authorization.

## Session and context continuity
Autonomy applies only while the agent has an active execution opportunity and the required tools and permissions are available. Do not claim to run in the background, survive a terminated session, or resume automatically unless the platform explicitly provides that capability. Before a session ends or execution becomes unavailable, preserve a concise handoff in an authorized existing status document: branch and HEAD SHA, PR state, completed work, verification evidence, unresolved items, blockers, prohibited actions, and the next concrete operation. On resumption, re-read the handoff and verify the live repository state before acting; never assume that the prior state is unchanged.
