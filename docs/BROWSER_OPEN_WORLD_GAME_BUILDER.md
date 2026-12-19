# Browser Open-World Game Builder

## Goal

Add a new project type to Wecandoit that generates locally executed browser 3D games. This is a sibling workflow to Android app creation, not a replacement for it.

The first supported target is an original, small open-world driving prototype that runs in Chromium. It must use original or properly licensed assets and must not copy GTA V/RAGE source code, proprietary assets, executable files, or game data.

## Product behavior

The project creation flow will offer at least:

- Android application
- Browser 3D game

Selecting Browser 3D game changes the project specification, source generator, validation pipeline, and deliverables. The generated project is a web application (HTML/CSS/TypeScript plus optional Rust/C++ WebAssembly modules), not an Android APK.

## Runtime architecture

```text
Wecandoit Android creator
  └─ Browser game project specification
       ├─ requirements + acceptance criteria
       ├─ asset manifest + license/provenance metadata
       └─ generated web project
            ├─ TypeScript application shell
            ├─ WebGPU renderer (WebGL2 fallback where feasible)
            ├─ WebAssembly simulation/gameplay module (optional initially)
            ├─ worker-based streaming and background tasks
            ├─ IndexedDB / OPFS asset cache
            └─ chunk/region manifest + HTTP range or file fetch loader
                   │
                   ▼
            browser build + automated validation
              ├─ TypeScript/lint/unit tests
              ├─ production web build
              ├─ Chromium launch and interaction smoke tests
              ├─ WebGPU capability report
              ├─ frame-time/memory/network measurements
              └─ screenshots, logs, test reports, build artifact
```

## Technical decisions

### Rendering

- Use WebGPU as the primary renderer where supported.
- Prefer a WebGPU-native renderer and explicit resource/shader abstraction. Do not assume a DirectX 11 interception shim can transparently translate a proprietary engine.
- Provide a WebGL2 fallback only for features that can be supported with equivalent behavior.
- Detect adapter/device limits and report unsupported capabilities rather than promising universal compatibility.

### WebAssembly and memory

- Start with the broadly deployable WebAssembly 32-bit baseline and keep the game data/asset system independent of a single linear-memory allocation.
- Treat wasm64 / WebAssembly memory64 as an optional capability, not a universal browser baseline. Gate it on actual browser support and test it separately.
- Use workers for asset decode, procedural generation, and non-render-thread simulation tasks. Use SharedArrayBuffer only when cross-origin isolation requirements are configured and verified.
- Avoid claiming that WebAssembly alone makes a native AAA engine portable; graphics APIs, OS services, audio, threading, file I/O, and engine dependencies require deliberate ports.

### World and asset streaming

- Split the world into independently addressable regions with a manifest describing bounds, dependencies, sizes, hashes, and license/provenance.
- Load nearby regions first; prioritize visible and predicted movement regions.
- Cache verified asset blobs in IndexedDB or OPFS with quota-aware eviction and cache versioning.
- Do not claim a fixed 1 GB cache can contain a complete AAA game. Initial download size, total optional content, cache quota, and network use must be displayed separately.
- Support resumable/range requests only when the hosting server supports them; otherwise use ordinary fetches per chunk.

### Controls and audio

- Support keyboard/mouse, Gamepad API, and mobile touch controls.
- Use Pointer Lock only where available and user-activated.
- Use Web Audio / AudioWorklet where supported, with a graceful fallback.
- Make input mapping configurable and include touch-safe UI layouts.

## Generated project baseline

The first vertical slice should create a small original city block with:

1. A controllable third-person camera and player controller.
2. One drivable vehicle with basic acceleration, steering, braking, and collision.
3. A small streamed scene split into at least two regions.
4. A settings panel showing renderer, adapter, memory, and cache diagnostics.
5. A local asset cache with version/hash validation.
6. A production web build that can be hosted as static files.

Do not start with GTA-scale world size, photorealistic assets, advanced ragdoll simulation, or a full proprietary-engine compatibility layer.

## Requirement and evidence model

Each user requirement receives a stable requirement ID. Each acceptance test receives a stable test ID and maps to one or more requirement IDs.

Evidence must distinguish:
- source generation / static checks,
- successful web production build,
- browser launch smoke test,
- functional interaction test,
- WebGPU capability test,
- performance measurement,
- manual device validation.

A browser launch is not proof that driving, streaming, physics, or touch controls work. A WebGPU availability check is not proof of stable frame rate. Unexecuted tests remain UNKNOWN and cannot increase verified goal attainment.

## Validation and repair loop

1. Generate the project and acceptance-test plan.
2. Validate manifest paths, dependency versions, asset licenses, and test-to-requirement mappings.
3. Install dependencies with a lockfile and build in an isolated CI job.
4. Run unit tests and browser automation in Chromium.
5. Collect JUnit/Playwright reports, console errors, screenshots, network failures, and performance samples.
6. Map executed results to requirement evidence.
7. Send only the relevant source files and bounded failure evidence to the selected AI provider.
8. Apply bounded repairs and rerun the failed tests plus regression suite.

A passing build or smoke test must never mark all feature requirements as passed.

## Device compatibility

- Desktop Chromium is the initial CI target.
- Android Chrome is a separate compatibility target, not inferred from desktop success.
- Record browser version, OS, GPU adapter/vendor, WebGPU feature/limit support, viewport, memory estimates, and measured frame times.
- Provide a low/medium/high graphics preset and a non-WebGPU fallback experience where possible.
- Physical-device results must be reported separately from emulator and desktop CI results.

## Security and licensing

- Treat generated code, project dependencies, downloaded assets, and user prompts as untrusted inputs.
- Pin dependencies and produce a dependency/license inventory.
- Never download or execute proprietary GTA V binaries or extracted game assets.
- Keep provider API keys out of generated web bundles and browser storage.
- Require explicit user consent before uploading source, logs, prompts, or analysis evidence to external services.
- Use content hashes and bounded file sizes for streamed assets; validate paths before extraction or caching.

## Phased implementation

### Phase 1 — Project-type foundation
- Add Browser 3D game as a project type.
- Define browser-game project schema and generation prompt.
- Add generated-project manifest and validation independent of Android-specific checks.

### Phase 2 — Minimal playable vertical slice
- Generate a TypeScript/WebGPU project with a small original scene.
- Add player movement, camera, one vehicle, and keyboard/gamepad/touch input.
- Add WebGL2 fallback or a clear unsupported-device experience.

### Phase 3 — Streaming and persistence
- Add region manifest, asynchronous region loading, IndexedDB/OPFS cache, hashes, and eviction.
- Test offline cache reuse and interrupted downloads.

### Phase 4 — Browser CI and evidence scoring
- Add production build, Chromium tests, screenshots, console/network capture, and requirement-linked evidence.
- Add separate Android Chrome device test reporting.

### Phase 5 — Performance and scale
- Add profiling, adaptive quality, worker scheduling, asset compression, and optional WebAssembly simulation.
- Consider memory64 only after real browser/device support is verified.

## Explicit non-goals for the first release

- Porting Rockstar's RAGE engine.
- Running an unmodified GTA V build in a browser.
- Reproducing GTA V assets, missions, characters, or proprietary code.
- Guaranteeing 60 FPS on all devices.
- Claiming 1 GB is sufficient for a full AAA open world.
- Treating desktop Chromium CI as proof of Android phone compatibility.
