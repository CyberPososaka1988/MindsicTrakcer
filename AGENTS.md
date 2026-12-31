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

## Session startup and selective report reading
- At the start of every session, read only `docs/state.json`; then verify live branch, PR and CI state before relying on the snapshot.
- Read `docs/agent_runs/*` only for the exact path named by `last_report` in `docs/state.json`. Never enumerate or bulk-read stop reports.
- Read other normative or technical files only when needed for the current authorized task; do not bulk-load audit history.

A state snapshot is a starting point, not a substitute for live GitHub evidence.

## Non-negotiable workflow
- Follow the verify → inspect → fix → re-run → document cycle in `docs/DEVELOPMENT_CONTINUITY_PROTOCOL.md`.
- Do not treat an intermediate response, commit, CI start, or first successful fix as task completion.
- When CI verification is required, verify the runs for the exact target SHA through terminal status and inspect required jobs/steps and artifacts. Do not poll repeatedly without a state change or reasonable interval.
- If CI is still running, continue independent authorized work where useful; otherwise wait for the result while the session/tools remain available.
- On tool/API failure, preserve the last confirmed state, recover through a safe alternative, and continue within scope. Never silently abandon unfinished work.
- Record the next concrete action and verified evidence in the existing status/handoff document when authorized; do not create a parallel backlog.
- Work incrementally on feature/yandex-music-history unless explicitly instructed otherwise.

### Preserved beta reference branch

- `beta/artist-mood-exploration` (currently `4f0eced97d931cd57a043f76deec6c1e4c31af39`) is a preserved beta/reference branch for the minimalist daily-use and presentation UI plus exploratory artist-to-mood correlations. It is not the active development branch.
- Its beta increment was already selectively merged into `feature/yandex-music-history` by PR #9 (merge commit `044e09647c7bd52db5d51465f242f7433b93fbcd`). Do not repeat that merge, cherry-pick the same increment, or assume the whole beta branch/UI is absent from the working branch.
- Keep the beta branch intact as a visual/behavioral reference. Do not push to it, reset, force-push, delete it, or use it as a merge base unless the user explicitly authorizes that specific operation.
- For future UI work, compare the reference with the current `feature/yandex-music-history` and selectively port only verified missing behavior. Do not wholesale-merge the separate, divergent `feature/full-ui-ux-redesign` branch.
- Keep PR #2 Open + Draft. Never merge it. Do not modify main, PR #1, or the base branch without explicit permission.
- Preserve the original specification, app architecture, data integrity, Room migrations, CSV semantics, and backup/restore guarantees.
- Do not claim a feature, test, build, device check, or artifact is complete without direct evidence.
- A response or completed subtask is not, by itself, a stop condition. Stop only under the protocol's explicit stop conditions.

## Scope discipline
Make the smallest compatible change that advances the original specification. Do not rewrite the application, introduce a parallel architecture, or weaken tests/data guarantees to obtain a green build. Treat the user's current file/path allowlist as a hard boundary. Do not expand scope to adjacent cleanup, formatting, dependency updates, documentation, or refactoring without authorization.

## Session and context continuity
Autonomy applies only while the agent has an active execution opportunity and the required tools and permissions are available. Do not claim to run in the background, survive a terminated session, or resume automatically unless the platform explicitly provides that capability. Before a session ends or execution becomes unavailable, preserve a concise handoff in an authorized existing status document: branch and HEAD SHA, PR state, completed work, verification evidence, unresolved items, blockers, prohibited actions, and the next concrete operation. On resumption, re-read the handoff and verify the live repository state before acting; never assume that the prior state is unchanged.


## Execution terminal gate

- Treat the task as an execution loop, not a sequence of isolated replies. After each completed step, update the acceptance checklist and continue with the next available, authorized action.
- Do not end a turn because an intermediate report was written, a commit was created, CI was started, or one check passed.
- Before stopping, verify that every acceptance criterion is either completed with evidence or blocked by a specific external dependency, missing authority, explicit user pause, or actual session/tool limit.
- If CI is queued or running, continue independent in-scope work. If no safe independent work remains, wait for a terminal result while execution remains available; then inspect jobs, steps and artifacts for the exact SHA.
- Treat cancelled runs for superseded SHAs as superseded, not as build failures. Verify the newest relevant SHA instead of retrying obsolete runs.
- A temporary API/tool error is a recovery event: preserve confirmed identifiers, use a safe alternate read endpoint or retry after conditions change, and continue. Never repeat an uncertain write without reading its target state first.
- Use the existing state snapshot and implementation-status document for handoff; do not create a parallel backlog. Record one concrete pending action and its evidence.
- Stop only for TASK_COMPLETE, REAL_BLOCKER, AUTHORIZATION_REQUIRED, EXPLICIT_PAUSE or SESSION_LIMIT as defined in the continuity protocol. POLICY is a process defect, never a legitimate stop reason.
- Before ending any work turn, create `docs/agent_runs/stop_<UTC-ISO>.json` from `docs/agent_runs/REPORT_TEMPLATE.json` and update `docs/state.json` with its exact path in `last_report`. If either write is not complete, the turn must not be treated as finished; preserve the blocker and continue when tools are available.
- Do not paste the stop report into chat. The only chat line identifying it is: `Stop report: docs/agent_runs/stop_<...>.json`.
- Documentation rules cannot create a background runner. Do not claim autonomous execution after the active session or its tools have ended.


## Mandatory branch identity and integration evidence gate

This section is mandatory for every agent status report, audit, merge plan, UI task, and branch-cleanup decision. It overrides any weaker inference elsewhere in this document.

### Keep repository objects separate

Never conflate:
- the UI/prototype/reference branch (a source of UI work or a historical reference);
- the branch or PR carrying functional application work (including PR #2);
- `main`, which is the integration target and must be evaluated from its own current HEAD.

An open PR, a divergent feature branch, or an old UI branch still existing on GitHub is not evidence that UI integration is incomplete. In particular, the state of PR #2 must never be used as a proxy for the state of UI integration.

### Required evidence before making an integration claim

Before saying that UI work is pending, incomplete, needs merging, or is blocking release, establish all of the following from live GitHub data:
1. Identify the exact branch names and current HEAD SHAs for the UI/reference branch, the relevant functional branch, and `main`.
2. Identify the exact PR (if any) that carried the UI integration, including its head, base, merged state, merge timestamp, and merge commit SHA.
3. Verify that the merge commit is reachable from the current target branch, or provide equally direct commit/tree evidence that the intended UI changes are present in current `main`.
4. If a UI test failed, identify the exact SHA and branch tested. A failure on a feature/reference branch is not a failure of current `main`; do not generalize it.
5. If any required evidence is unavailable, report the UI integration state as **unverified**, not incomplete, and do not propose repeating the integration.

### Completed integration versus branch cleanup

Treat these as separate lifecycle states:
- **Integration:** the intended changes are present in the target branch and the merge is verified.
- **Cleanup:** an obsolete source branch may be deleted after confirming its exact name, merged ancestry, absence of unique unmerged work, and that it is not a protected or intentionally preserved reference.

The continued existence of a merged UI branch is a cleanup item, not an unfinished integration. Never revive, re-merge, cherry-pick, or re-audit already integrated UI work merely because its source branch remains visible. Do not delete a branch until the exact branch and safety conditions are verified and the user has authorized the destructive operation.

### Mandatory report format

For any report that mentions UI or branch integration, state these separately:
- UI integration: **verified complete / verified incomplete / unverified**, with the exact evidence and target SHA.
- UI source branch: **active / preserved reference / merged and obsolete / unknown**.
- Functional branch and PR: exact name/number and independent status.
- `main`: exact HEAD SHA and whether the UI evidence applies to that SHA.
- Branch cleanup: **not needed / pending safe deletion / blocked**, separately from integration.

Do not use vague phrases such as "UI is still pending" without naming the exact missing change and showing evidence from current `main`. Do not make the user repeat a previously confirmed integration history; retrieve and verify it from GitHub.
