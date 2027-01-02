# WECANDOG

**YOU DREAM. AI BUILDS.**

WECANDOG is the Android project in this repository: an AI-assisted Android creation and analysis workspace, built as a native Kotlin + Jetpack Compose application. The longer-term product direction combines an autonomous development agent with an end-to-end app creation workflow.

> Branding and visual implementation rules: [WECANDOG Brand Guidelines](docs/WECANDOG_BRAND_GUIDELINES.md).

## Current verified Android capabilities

- Kotlin + Jetpack Compose Android application
- Rust JNI bridge for Android arm64-v8a and x86_64
- APK/DEX/manifest/resource analysis UI and tools
- AI provider configuration and Android Keystore-backed credential storage
- Experimental target-driven Study → Build → AI review → Refine loop
- Optional GitHub Actions remote Android build path

The repository currently contains the WECANDOG Android creator/analysis project. It does not currently contain the MyTube video app source, so MyTube screens and features must not be assumed to exist here or be replaced by this project.

## Build

Pull requests and pushes to `main` run parser/native tests and Kotlin compilation only; they do not create APK artifacts. A manually dispatched final-build workflow creates one debug APK artifact, retained for one day. No intermediate APKs or extracted-source artifacts are uploaded.

The workflow checks out the upstream parser source at a fixed commit so the same source revision is used for repeatable builds. It runs the upstream craft-anything-formats library tests before compiling the Android JNI libraries.

## Autonomous agent architecture and status

The verified upstream workflow contract, Android blockers, and implementation/test gates are documented in [docs/ANDROID_ENGINE_PORT_STATUS.md](docs/ANDROID_ENGINE_PORT_STATUS.md). The remote path uploads a project to a dedicated empty repository, dispatches Gradle/emulator validation, and retrieves the APK artifact. The percentage remains an AI source-review estimate, not a verified APK quality score.

The next-stage autonomous Android agent architecture is documented in [docs/AUTONOMOUS_ANDROID_AGENT_ARCHITECTURE.md](docs/AUTONOMOUS_ANDROID_AGENT_ARCHITECTURE.md). It defines requirement modeling, model routing, a provider-neutral coding-agent adapter, evidence-backed weighted scoring, hard completion gates, bounded repair, security boundaries and a phased implementation roadmap. The deterministic Kotlin scoring engine is connected to a local goal ledger and creator UI. User-request clauses are stored as MUST acceptance requirements; completed GitHub Actions build/emulator results are recorded against a separate build-validation requirement. Verified score and verification coverage are shown separately, and unresolved feature requirements keep the goal incomplete until requirement-specific acceptance tests are implemented and pass.

OpenHands and the full desktop Craft Anything agent runtime are not currently integrated into the Android app. Desktop process/PTY backends still need Android-specific implementations (CRAFT_ANDROID_WITH_UPSTREAM_ENGINE=0).

See also [docs/OBJECTIVE_DRIVEN_IMPROVEMENT_LOOP.md](docs/OBJECTIVE_DRIVEN_IMPROVEMENT_LOOP.md) and [docs/REMOTE_ANDROID_BUILD.md](docs/REMOTE_ANDROID_BUILD.md).

## Known limitations

- A successful CI build and parser unit tests do not prove that every file type works on a physical device. Device-level test coverage is still required.
- The CI release APK is currently unsigned. Sign it with a separately managed Android release keystore before distributing it. Never commit keystore files or passwords to this repository.

## Install and first use

Download the debug APK from the latest successful Android APK workflow run's Artifacts section. Install it on a compatible Android device, choose a file with 파일 변경, then tap 기기에서 분석하기. The app reads the selected file for analysis; it does not execute the selected file.

For AI-assisted questions, configure a provider and API key in Settings. AI requests may transmit the selected analysis context to the provider you choose; do not submit confidential files unless you are comfortable with that provider's data handling.
