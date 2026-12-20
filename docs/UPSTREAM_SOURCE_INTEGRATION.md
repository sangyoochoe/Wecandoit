# Upstream source integrations

Wecandoit remains a continuation of **Craft Anything**: understand an existing website, app, game or file; study it with evidence; build a new project in the requested stack; check the result; and refine it until it works. The repositories below are complete upstream source trees pinned as Git submodules, not copied snippets. Their original history and license files remain in each submodule.

## Pinned sources

| Path | Upstream | Pinned revision | Intended role | License / integration note |
|---|---|---|---|---|
| `vendor/craft-anything` | https://github.com/storytold/craft-anything | `63801a686eaa66ea91f8a252025088d6a54992e3` | Product foundation and canonical Study → Build → Check → Refine workflow. This matches the upstream revision currently pinned by the Android CI workflow. | MIT OR Apache-2.0. Preserve both license files, NOTICE and attribution. |
| `vendor/vibeapp` | https://github.com/Skykai521/VibeApp | `4f1b516d61efe806b5cb8bdca68a2b8e08c3cd29` | Candidate Android-native code generation, build validation, APK packaging and bounded crash-repair engine. | GPL-3.0. Keep isolated until distribution and copyleft compatibility are explicitly reviewed. |
| `vendor/composeflow` | https://github.com/ComposeFlow/ComposeFlow | `3347013354285e6103a9a693aff5f77b74e37912` | Candidate visual Compose app builder, component/state model, live preview and project export. | Apache-2.0. Retain LICENSE and NOTICE. |
| `vendor/dyad` | https://github.com/dyad-sh/dyad | `ca3dce0861ec211ab7f0c1782ed6d5262a35cd0e` | Candidate local AI coding workspace, project lifecycle, agent orchestration and file-change workflow. | Root Apache-2.0; `src/pro` has a separate Functional Source License. Do not treat the whole tree as Apache-2.0. |
| `vendor/bolt.diy` | https://github.com/stackblitz-labs/bolt.diy | `5b1f276f26c0f116c88833ecf9d36c54a7f1135d` | Candidate browser/web app creation engine and multi-provider LLM workflow. | MIT. Check any separately licensed runtime/service dependencies before deployment. |
| `vendor/openhands-sdk` | https://github.com/OpenHands/software-agent-sdk | `e677905b39d15d3a112caa5f046aa98a39c72a1a` | Candidate host-side coding-agent SDK, workspace/file tools, terminal tools and Agent Server API. Use as a remote/local execution service behind a Wecandoit adapter, not as Android in-process code. | MIT. Preserve LICENSE and attribution; audit Python runtime and tool permissions before deployment. |
| `vendor/mcp-kotlin-sdk` | https://github.com/modelcontextprotocol/kotlin-sdk | `59fa923f3c7dc77f1e7162a370fe4fe8f59562aa` | Candidate Kotlin MCP client/server protocol layer for connecting tools, resources and prompts. | Mixed licensing transition: new/relicensed code Apache-2.0; some existing contributions remain MIT. Preserve upstream LICENSE and inspect file-level notices before redistribution. |
| `vendor/pty4j` | https://github.com/JetBrains/pty4j | `77314d8459911ac52dcce5388235f02a4546afe2` | Candidate pseudo-terminal for desktop/server JVM execution workers. It can support interactive host-side commands, but is not an Android terminal backend. | EPL-1.0. Keep isolated and review EPL obligations before bundling or modifying. |
| `vendor/appium` | https://github.com/appium/appium | `36a70490d3194dc7c08dec848e9fa64aec232f85` | Host-side mobile automation runner. The opt-in emulator workflow now starts Appium 2 + the compatible UiAutomator2 4.x driver, creates WebDriver sessions against both the built Wecandoit APK and the generated Android acceptance fixture, and captures per-package UI hierarchy and screenshot evidence. It is not a runtime dependency of the Android APK. | Apache-2.0. Preserve LICENSE and NOTICE; provision Appium drivers and Android test infrastructure separately. |

## Evaluated but not pinned

- Continue (`continuedev/continue`) was reviewed but intentionally not added: its upstream README states that the repository is read-only and no longer actively maintained. Prefer actively maintained agent/tooling projects for new integration work.

## Implemented connection slice

- Appium is connected to the opt-in `emulator-smoke` GitHub Actions job as a host-side UiAutomator2 WebDriver runner. `scripts/appium_android_smoke.mjs` launches the installed app, retrieves the real accessibility hierarchy and screenshot, and fails the job if the session or evidence is missing. The first integration run built both APKs successfully; its emulator step exposed a shell-line splitting issue in the readiness loop, which has been corrected and is being revalidated.
- The integration branch runs the Android workflow on pushes so Kotlin compilation, Rust tests, generated-app fixture builds, and source-contract tests can validate changes. The Appium device run remains opt-in through the `[emulator-smoke]` commit marker. The first device run booted the emulator and installed both main APKs, but Android's `cmd package resolve-activity` returned no launcher component despite the APK manifest declaring one. The workflow now reads package and launcher activity metadata directly from each APK using Android `aapt`; this replacement is awaiting device-run validation.
- MCP Kotlin SDK 0.16.0 now powers `host/mcp-bridge`, a separate JVM service using Streamable HTTP. The Android project builder has an explicit bridge client to list allowlisted tools and invoke a user-selected tool. Tools are deny-by-default; write tools require a second approval token, and service credentials are not persisted by the Android UI. OpenHands SDK and PTY4J remain source-only pending a sandboxed agent worker and supported host execution target. Their presence in `vendor/` is not proof of runtime integration.

## Host MCP bridge deployment

The Android app talks to `host/mcp-bridge`, not directly to MCP server processes. Approved tool output can be explicitly added to the Study reference notes, so the user controls which remote evidence enters the app-generation prompt. Build the bridge independently with JDK 17 and Gradle 8.14.3+. Configure `WECANDOIT_API_TOKEN`, `MCP_SERVER_URL`, `MCP_SERVER_TOKEN` (optional), `MCP_ALLOWED_TOOLS` and `MCP_WRITE_TOOLS`; if write tools are enabled, configure a separate `WECANDOIT_APPROVAL_TOKEN`. The allowlist defaults to empty. Put the service behind HTTPS/TLS and keep both tokens out of source control and APK resources. The Android screen holds entered credentials only in transient Compose state and requires the user to press the tool-call button; tool calls are not yet autonomous or model-driven.

## Integration rules

1. Craft Anything remains the product architecture and source of truth for target understanding, evidence, user approvals, workflow state, checking and refinement. These submodules are supporting engines, not replacements for that mission.
2. Do not merge any upstream application wholesale into the Android APK. First map its runtime, build system, platform assumptions, backend dependencies, data model and license obligations.
3. Keep each upstream repository intact and pinned. Update a pin only with a reviewed commit and recorded compatibility results.
4. Prefer process/service boundaries or adapters where stacks differ. The Android app, desktop workbench and browser builder can share project/run contracts without forcing all code into one runtime.
5. Do not import VibeApp GPL-3.0 code into a differently licensed distributable until the licensing implications have been resolved.
6. Do not import Dyad's `src/pro` into the Apache-licensed portion without separately complying with its license.
7. Preserve upstream copyright, license, NOTICE and attribution files. Record all local modifications explicitly.
8. Treat OpenHands SDK and PTY4J as host-side execution components. Never assume their process/native dependencies run inside Android.
9. Treat Appium as a separate test-host service. Keep existing Android instrumentation tests as the baseline and add Appium only when a reproducible test-host workflow is available.
10. MCP Kotlin SDK's license is transitioning; preserve the full upstream source and review individual notices before copying or redistributing any source files.

## Checkout

Clone with `--recurse-submodules`, or run `git submodule update --init --recursive` after cloning. The normal Android build does not yet depend on these submodules; existing CI remains the compatibility baseline while each engine is evaluated and integrated behind explicit adapters.

## Integration sequence

- [ ] Verify the pinned Craft Anything source against the Android workflow and complete a device-run validation of `aapt` launcher resolution plus per-package Appium screenshot/hierarchy evidence.
- [ ] Map Craft Anything's Rust agent/rebuild runtime and Android platform gaps; keep the Study → Build → Check → Refine event contract.
- [ ] Evaluate ComposeFlow as a separately built visual editor and define project interchange with Craft Anything.
- [ ] Evaluate VibeApp in an isolated GPL-3.0 sandbox; compare its build/repair pipeline against the current Android generator.
- [x] Implement an MCP Kotlin SDK host client adapter, deny-by-default allowlist, separate write-tool approval token, and explicit Android tool-selection UI. Host-service build and CI validation are in progress.
- [ ] Prototype OpenHands SDK behind a host-side service boundary with workspace isolation and explicit command/file permissions.
- [ ] Evaluate PTY4J only on supported host OS targets; do not wire it into Android app runtime.
- [x] Add Appium host-side smoke tests with emulator provisioning, UiAutomator2 driver installation, stable package identification and captured UI evidence.
- [ ] Connect approved MCP tool results to the Study/Build/Check/Refine coordinator after host-service validation and a reviewed approval UX.
- [ ] Prototype the OpenHands SDK behind a host-side service boundary with workspace isolation and explicit command/file permissions; connect Android only through an authenticated remote API.
- [ ] Integrate PTY4J into a separately built desktop/JVM worker only after a desktop target exists; do not include it in the Android APK.
- [ ] Evaluate Dyad and bolt.diy as desktop/web workspaces, not as replacements for native Android generation.
- [ ] Add end-to-end acceptance tests before connecting any engine to the main user flow.

No upstream engine is claimed as integrated into the running Wecandoit app merely because its source is present here.
