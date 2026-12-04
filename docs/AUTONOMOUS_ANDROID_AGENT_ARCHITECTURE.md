# Wecandoit Autonomous Android Agent Architecture

## Purpose

Evolve Wecandoit from an AI-assisted source generator into an evidence-driven Android app engineering system. The target is a bounded agent loop that plans work, edits an independent project, runs real checks, diagnoses failures, repairs affected areas, and reports what is proven.

This is a design and implementation plan. It does not claim that OpenHands, the desktop Craft Anything agent runtime, or a complete autonomous Android validation engine is currently integrated.

## Product principles

1. User intent is the source of truth. Reference APK/DEX analysis is evidence, not a request to clone the original.
2. Separate model judgement from executable evidence. AI review is advisory; build, test, emulator and device results are recorded independently.
3. Every score must be traceable to requirements, checks and evidence.
4. Do not call a project complete while a critical requirement is failed or required validation is unknown.
5. Every agent action is bounded by time, token/cost, iteration and tool permissions.
6. Generated projects are clean-room outputs. Never execute the reference APK or copy its code/resources.
7. Secrets stay out of prompts, generated files, logs and artifacts.

## Craft Anything comparison and lessons

The upstream Craft Anything repository describes a Study → Build → Check → Refine workflow, a large CLI/MCP tool registry, evidence records with confidence/coverage/limitations, and real inspection tools. Its README says inspection does not require AI; a coding agent is used for building, while checks compare generated work against observed behavior.

Wecandoit should reuse the workflow and evidence-first discipline, not assume the desktop engine can simply be embedded in Android. The full desktop AI agent engine is currently not linked in this Android build. The Android implementation needs Android-native execution adapters and a separate coding-agent integration.

## Target architecture

### 1. Goal and requirement model

Convert the user's request into a versioned ProjectGoal containing:
- goal summary and project type;
- atomic requirements with stable IDs;
- priority: must, should, could;
- acceptance criteria written as observable behavior;
- weight (normalized to 100 across scored requirements);
- verification method and required evidence;
- dependencies and risk tags.

Keep reference-derived observations in a separate ReferenceEvidence collection. Each item records source, confidence, coverage, limitations and whether it is user-approved for use. Never silently turn an observation into a requirement.

### 2. Planner and model router

The Planner decomposes requirements into small tasks and a dependency graph. The Model Router selects a model by task:
- small/local model for classification, extraction, short summaries and low-risk triage;
- stronger coding model/agent for architecture, multi-file edits and difficult repairs;
- vision-capable model for screenshot interpretation;
- deterministic tools for parsing, builds, tests and measurements.

Gemma 4 E2B/E4B may be evaluated as local assistant/planner candidates, but must not be assumed sufficient as the only coding agent. Model selection must consider device memory, latency, context size, tool-call reliability and measured task success.

### 3. Coding agent adapter

Define a provider-neutral CodingAgent contract:
- plan(task, projectSnapshot, evidence);
- edit(task, allowedPaths, projectSnapshot);
- explainChange(diff);
- repair(failureBundle, projectSnapshot);
- cancel(runId).

OpenHands is a candidate server-side adapter, not a current integration. Keep the adapter boundary so another coding agent can be substituted. The Android app should orchestrate jobs and approvals; heavy coding execution should run in a disposable isolated workspace rather than inside the Android process.

### 4. Tool and execution layer

Expose narrowly scoped tools with typed inputs/outputs:
- project file read/write with path allowlists;
- static project/manifest/resource validation;
- Gradle build and unit-test execution;
- emulator create/start/install/launch;
- instrumentation and UI automation;
- logcat and Gradle failure collection;
- screenshot capture and comparison;
- artifact packaging and checksum generation.

Each tool returns a structured ToolResult: status, timestamps, duration, exit code, summary, evidence references, redacted logs and retryability. Never let the model invent a successful tool result.

### 5. Evidence and evaluation engine

Persist immutable evidence records for each run. Each record includes requirement ID, check ID, outcome (passed, failed, unknown, not_applicable), confidence, timestamp, environment and artifact reference.

Suggested default quality weights (project-specific weights may be adjusted during planning):

| Area | Weight | Evidence |
|---|---:|---|
| Required features | 30% | Requirement-linked acceptance tests |
| Core flows and state | 20% | UI automation, integration tests and state assertions |
| UI/UX and accessibility | 15% | Screenshot/layout/accessibility checks plus human review where needed |
| Architecture and maintainability | 15% | Static checks, dependency and code review |
| Error handling, empty states and security | 10% | Negative-path and security tests |
| Build and test readiness | 10% | Gradle build, unit and instrumentation test results |
| **Total** | **100%** | |

Score calculation:
- Score only evidence-backed outcomes.
- passed earns the check's defined points; failed earns zero for that check.
- unknown is not silently converted into a pass. Show both verified score and verification coverage.
- AI review can create review findings and suggest checks, but cannot award verified points by itself.
- Critical must requirements and safety/security gates are hard gates; a high weighted average cannot override their failure.
- Report at least: weighted verified score, verification coverage, required-gate status, AI review estimate, and unresolved unknowns.

A simple weighted formula for fully evaluated checks is:

weighted score = sum(requirement weight × evidence-backed attainment) / sum(scored requirement weights)

verification coverage = weight of requirements with sufficient evidence / total requirement weight

Do not compare projects using the score alone when their coverage differs.

### 6. Repair controller

After each check:
1. Group failures by root-cause hypothesis and affected requirement IDs.
2. Rank repairs by impact × confidence × cost, with critical gates first.
3. Give the coding agent the smallest relevant failure bundle and allowed file scope.
4. Apply changes in a checkpointed workspace.
5. Rerun affected tests first, then required regression suites.
6. Stop if the same failure repeats without new evidence, a budget is exhausted, a safety gate is hit, or the user cancels.

Use a bounded policy: maximum rounds, wall-clock deadline, model/tool budget, per-task timeout, cancellation and rollback to the last known-good checkpoint. A repair is not complete until the relevant checks are rerun.

## Completion states

- SOURCE_READY: source generated and structural checks passed.
- BUILD_VERIFIED: Gradle build passed.
- TESTS_VERIFIED: configured unit/instrumentation tests passed.
- EMULATOR_VERIFIED: app installed/launched and required emulator scenarios passed.
- DEVICE_VERIFIED: required physical-device scenarios passed.
- GOAL_MET: weighted verified score reached the user's target, all critical gates passed, and required verification coverage is met.
- NEEDS_REVIEW: unresolved unknowns, low-confidence evidence or human review remain.
- BLOCKED: safety, credentials, environment or repeated failure prevents progress.

These states must not be collapsed into a single AI percentage.

## Security and consent boundaries

- Reference APK/DEX is static-analysis input only; never install or execute it.
- Use clean-room generated source and do not copy protected source/resources.
- Execute generated build scripts only in a disposable isolated runner with restricted network, filesystem and secrets.
- Require explicit user approval before sending source to a third-party coding/build service.
- Redact tokens, signing credentials, personal data and secret-like strings from prompts and logs.
- Keep audit history for tool calls, file diffs, approvals, test results and artifact hashes.

## Delivery roadmap

### Phase A — Evidence-backed scoring
- [x] Add a deterministic Kotlin scoring core with requirement IDs, priority, weights, acceptance criteria and explicit evidence outcomes.
- [x] Calculate verified score separately from verification coverage; unknown/unexecuted checks do not earn points or coverage.
- [x] Treat missing/unknown/failed MUST requirements as hard-gate blockers; a partial score cannot pass a hard gate.
- [x] Define and validate the six default area weights (30/20/15/15/10/10).
- [x] Persist user-entered acceptance requirements and requirement-linked evidence in a separate local goal ledger, isolated from Rust-native workflow serialization.
- [x] Split explicit user request sentences/list items into individually weighted MUST requirements; add a separate build-validation requirement.
- [x] Connect completed GitHub Actions build/emulator result to the build-validation requirement and show verified score, coverage, unresolved requirements and hard-gate status in the creator UI.
- [ ] Generate dedicated executable acceptance tests for each user requirement and map test reports back to those requirement IDs.
- [ ] Connect all unit/instrumentation/UI test outcomes, screenshots and environment metadata to typed evidence.
- [ ] Add deterministic automated tests for weighting, unknowns, missing evidence and critical gates.

### Phase B — Android validation adapters
- Turn remote workflow output into typed build/test/emulator evidence.
- Collect test reports, failure logs, screenshots and environment metadata.
- Link each check to requirement IDs.
- Add artifact hashes and reproducible run summaries.

### Phase C — Failure-driven repair
- Add failure clustering and repair prioritization.
- Feed only redacted, relevant logs and failing acceptance criteria to the coding agent.
- Add checkpoint/rollback and regression reruns.
- Keep retry budgets and same-failure stop conditions.

### Phase D — Coding-agent integration
- Implement provider-neutral adapter and isolated workspace protocol.
- Evaluate OpenHands as one adapter through a proof-of-concept; do not hardwire it into the Android UI.
- Benchmark local Gemma candidates separately from the coding agent.
- Require approval and security review before enabling remote code execution.

### Phase E — Visual and physical-device validation
- Add screenshot capture, layout and accessibility checks.
- Use vision models for interpretation, not as the sole source of truth.
- Add Galaxy Z Fold cover/unfolded and other target-device test profiles.
- Keep human review for subjective visual quality.

## Current implementation boundary (2026-12-04)

The current Android branch has an experimental Study/Build/AI source-review/Refine loop, a target percentage control and a GitHub Actions remote build path. The latest Wecandoit Android CI run for PR #2 commit 12d97ff53f0906cf1b1d8b23e81baa515c987839 completed successfully. That CI validates the Wecandoit app build, not the generated project's remote workflow.

The app now keeps the AI source-review estimate separate from an evidence-backed goal panel. Explicit user request clauses are stored as MUST acceptance requirements; the remote GitHub Actions build/emulator result is recorded only against a separate build-validation requirement. Consequently a successful build may show a high score for the verified slice, but low coverage and unresolved user requirements keep GOAL_MET false. Dedicated feature acceptance tests and their mapping to requirement IDs are not implemented yet. The generated project's remote Gradle/emulator workflow requires a user-owned dedicated repository and PAT and has not been live-validated here. Requirement-linked feature acceptance tests, score-engine automated tests, OpenHands integration and Galaxy Z Fold physical-device verification remain future work.
