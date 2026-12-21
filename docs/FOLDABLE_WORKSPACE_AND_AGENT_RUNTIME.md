# Wecandoit Foldable Workspace and Persistent Agent Runtime

## Product decision

Wecandoit uses one project workspace with two presentations, not two separate app screens with separate state:

- **Compact mode (folded):** prompt, project identity, current task, progress, latest preview and actionable alerts.
- **Workspace mode (expanded):** task timeline, file tree, editor, build/test console, emulator preview, screenshots and evidence.

The same project and run state backs both modes. Expanding or collapsing the UI must never create, restart, cancel or reset a backend run.

## Folded / expanded interaction

### Compact mode

Show only:
1. Project name and connection/run status.
2. A single natural-language request composer.
3. Current task summary and determinate progress when available.
4. A preview/result card.
5. A persistent bottom status strip for active work.

The status strip opens Workspace mode. It must remain useful on a narrow cover display and avoid showing sensitive logs or credentials.

### Expanded workspace

Use a draggable bottom sheet or adaptive navigation layout with these destinations:
- **Agent:** plan, current step, approval requests and concise explanation.
- **Files:** generated project tree, changed-file markers and read-only diff review.
- **Preview:** emulator/device preview, launch state and captured screenshots.
- **Build & Test:** Gradle output, instrumentation results and failure excerpts.
- **Evidence:** requirement-linked checks, verified score, coverage and unresolved gates.

On a narrow unfolded/portrait layout, these destinations are tabs or stacked panels. On a wide/folded landscape layout, use a two-pane layout (navigation/files on the left, active content on the right). Do not assume a specific hinge posture from screen width alone; use Android window size classes and folding-feature posture when available.

### State continuity

Persist the selected project, active run ID, last known run snapshot, current panel and scroll-independent task state. On process recreation, reload the run snapshot and reconnect to its event stream. A UI collapse is presentation-only. Explicit Cancel is the only user action that requests cancellation.

## Backend runtime contract

The Android process is a client, not the build executor. Long-running work belongs to a remote job service and isolated disposable workspace.

Suggested components:
- **API gateway:** authentication, project/run endpoints and event-stream authorization.
- **Run coordinator:** owns run lifecycle, idempotency, deadlines, budgets, cancellation and retries.
- **Planner/model router:** turns the goal into a dependency-aware plan and selects model capability.
- **Coding-agent adapter:** provider-neutral interface for plan/edit/repair; OpenHands is only a candidate adapter, not assumed installed.
- **Workspace manager:** per-run isolated checkout, path allowlists, checkpoints and cleanup.
- **Tool workers:** Gradle, unit/instrumentation tests, emulator, logcat, screenshot and artifact tools.
- **Evidence store:** immutable requirement-linked results, environment metadata and artifact hashes.
- **Event broker:** publishes run snapshots and ordered events to Android clients.

The existing host MCP bridge remains a separate, explicitly configured tool gateway. It is not itself the coding-agent runtime or a safe arbitrary shell executor.

## Run state machine

A run has a server-owned state:
`QUEUED → PLANNING → WAITING_FOR_APPROVAL → EXECUTING → BUILDING → TESTING → REPAIRING → PACKAGING → SUCCEEDED`

Terminal alternatives are `FAILED`, `CANCELLED`, `BLOCKED` and `EXPIRED`. Not every run uses every intermediate state. Each transition records timestamp, actor, reason and sequence number. Retries create attempt records under the same run; they do not rewrite prior evidence.

A `RunSnapshot` should include:
- `runId`, `projectId`, `state`, `phase`, `progress` (nullable), `message`;
- `createdAt`, `updatedAt`, `startedAt`, `finishedAt`;
- `attempt`, `budgetRemaining`, `cancellable`;
- `approvalRequest` (nullable);
- latest build/test summaries and artifact references;
- `lastEventSequence` for reconnecting without losing events.

Progress is indeterminate when the worker cannot report a meaningful denominator. Never fabricate percentages from elapsed time.

## API and event behavior

Minimum API surface:
- `POST /v1/projects` — create project metadata.
- `POST /v1/projects/{projectId}/runs` — create a run with an idempotency key and user goal.
- `GET /v1/runs/{runId}` — fetch authoritative snapshot after launch/reconnect.
- `GET /v1/runs/{runId}/events` — ordered SSE event stream (WebSocket may be added later).
- `POST /v1/runs/{runId}/cancel` — request cancellation.
- `POST /v1/runs/{runId}/approvals/{approvalId}` — record explicit approval/denial.
- `GET /v1/runs/{runId}/artifacts` — list artifacts with hashes and expiry.

Events include `run.updated`, `step.started`, `step.completed`, `log.appended`, `approval.required`, `artifact.ready` and `run.completed`. Events are append-only and sequence-numbered. The Android client must periodically refetch the snapshot so a dropped stream cannot leave the UI stale.

## Execution and security boundaries

- Run Gradle and generated scripts only in disposable isolated workers, never in the Android app process or MCP HTTP service.
- Give each run a scoped filesystem and short-lived credentials; no host filesystem or Docker socket access.
- Default-deny network egress; allow only required dependency mirrors and explicitly approved model endpoints.
- Keep signing keys and long-lived provider secrets out of project workspaces, prompts, logs and downloadable artifacts.
- Require explicit user approval before source leaves the device for a third-party service, before privileged/write tools, and before publishing or distributing an APK.
- Redact logs and attach bounded excerpts to repair prompts.
- Enforce wall-clock, token/cost, tool-call, retry and storage budgets; support cancellation and cleanup.
- Keep AI review estimates separate from deterministic build/test/emulator evidence.

## Acceptance gates

1. Folded and expanded modes show the same active run ID and server state.
2. Collapse/expand during a build does not restart or cancel the run.
3. Backgrounding and process recreation restore the latest snapshot and reconnect to events.
4. Duplicate run submissions with the same idempotency key do not create duplicate jobs.
5. Cancel reaches the coordinator and stops worker activity within a documented timeout.
6. Lost events are recovered from the last event sequence plus snapshot refresh.
7. An unknown progress value renders an indeterminate indicator, not a guessed percentage.
8. Build/test failures remain visible with a link to bounded logs; no failure is rendered as success.
9. A successful APK is shown only after artifact checksum verification and required validation gates.
10. Approval prompts identify the exact action, data exposure and permissions before the user accepts.

## Delivery sequence

1. **UI state foundation:** define a single `ProjectWorkspaceState` and compact/expanded presentations; add Compose previews and posture-aware layout tests.
2. **Run API foundation:** add typed `RunSnapshot`, event DTOs, idempotent run creation, snapshot refresh and SSE reconnect.
3. **Persistent jobs:** move remote build orchestration behind a coordinator with durable run records and cancellation.
4. **Isolated agent workers:** add workspace lifecycle, tool allowlists, budgets, checkpoints and provider-neutral coding-agent adapter.
5. **Evidence and repair:** connect requirement-linked test results, screenshots, logs and artifact hashes; permit bounded repair only from real failures.
6. **Foldable device validation:** test compact cover layout, unfolded two-pane layout, hinge occlusion, rotation, background/restore and external display.

## Current implementation boundary

This document defines the target contract, not a claim that it is already implemented. The Android app currently has a creator UI and an optional GitHub Actions remote build path. The host MCP bridge provides explicit allowlisted tool calls. A durable run coordinator, SSE event protocol, independent coding-agent worker and fully persistent fold/unfold workspace state still need implementation.