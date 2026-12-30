# Repository instructions for coding agents

## Instruction priority and conflict resolution
Apply instructions in this order:
1. Platform, system, and tool-level requirements.
2. The user's explicit instructions for the current task, including file/path restrictions, approval gates, and stop conditions.
3. This repository guidance and the development continuity protocol.
4. Existing project conventions and inferred preferences.

A broad instruction to act autonomously never overrides a narrower, explicit user restriction. If the user authorizes work on specified files only, do not inspect for modification, edit, stage, commit, or otherwise change files outside that scope. If repository guidance conflicts with a direct user instruction, follow the higher-priority instruction and explain the conflict when it affects execution. Never infer permission from silence.

Authorization already given for the current task remains valid. If the user authorizes a goal or category without an exact path allowlist, derive the smallest necessary path set within that scope. Do not ask for repeated permission for routine in-scope work; an explicit allowlist remains a hard boundary.

Permission to edit process documentation must never be used to shrink the original specification, relax acceptance criteria, delete an unresolved finding, disable a test or declare unfinished work complete. A substantive requirement change needs the user's explicit decision about that requirement.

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
- Read this file and the relevant protocol sections once per unchanged version, then `docs/state.json`. Verify live branch, PR and task-relevant CI state. Reuse already-read content at the same blob SHA; do not restart a full audit after a conversational interruption.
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
- Update the existing handoff once at completion or a real suspension of an authorized work package when the resumable state has materially changed and documentation writes are in scope. Use `REPORT_TEMPLATE.json` and `state.json.last_report`; do not create a report for every progress message, read-only answer or interruption. A read-only audit does not acquire write permission from this rule.
- Batch related handoff edits into one commit. Record the observed parent SHA explicitly; never create follow-up commits merely to make a snapshot contain its own commit SHA. If handoff writes are forbidden or unavailable, report the actual state in chat without claiming a successful write.
- Keep progress concise and honor requests for quiet work. In the final answer, report the result, evidence and remaining limits; do not paste the machine report.
- Documentation rules cannot create a background runner. Do not claim autonomous execution after the active session or its tools have ended.

## Result quality and proportional verification

- Define a small, reviewable work package by a user-visible scenario and its acceptance criteria. Complete it before expanding scope; do not replace the user's goal with a smaller goal to report success.
- Before claiming completion, check the relevant scenario, terminal results of required checks, and the artifact's source SHA. A failed or pending required check means the implementation is not verified. Unrelated pre-existing failures remain recorded without blocking an otherwise complete documentation-only task.
- Read the failing test/log before assigning a cause: distinguish product defect, test defect, environment/tool failure and unknown cause. Never infer a database failure merely from a job name. Do not delete, skip or weaken a failing check to obtain green CI.
- For changed UI, verify the affected route, back navigation and meaningful action on a narrow screen, including scrolling, clipped labels and accessible controls where relevant. For changed data paths, verify source identity, same-name distinct documents, repeated import, conflicting correction and interruption recovery as applicable. Existing tests can supply this evidence; do not run an unrelated full audit.
- Group one coherent change before expensive CI; reuse active required runs and wait for their result. Documentation-only changes that cannot affect application/build inputs need diff, structure and reference checks, not a manually triggered Android build. Record the last verified application SHA separately; never label the new documentation HEAD as CI-passed without evidence. Existing required checks and CI policy remain binding.
- Use `docs/TECHNICAL_AUDIT_TEMPLATE.md` to distinguish static code evidence, runtime reproduction, unmeasured risk and missing functionality. Assess progress by completed scenarios and remaining work over the observed period, not commit, run or report counts.
