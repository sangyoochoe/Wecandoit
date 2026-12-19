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

## Integration rules

1. Craft Anything remains the product architecture and source of truth for target understanding, evidence, user approvals, workflow state, checking and refinement. These submodules are supporting engines, not replacements for that mission.
2. Do not merge any upstream application wholesale into the Android APK. First map its runtime, build system, platform assumptions, backend dependencies, data model and license obligations.
3. Keep each upstream repository intact and pinned. Update a pin only with a reviewed commit and recorded compatibility results.
4. Prefer process/service boundaries or adapters where stacks differ. The Android app, desktop workbench and browser builder can share project/run contracts without forcing all code into one runtime.
5. Do not import VibeApp GPL-3.0 code into a differently licensed distributable until the licensing implications have been resolved.
6. Do not import Dyad's `src/pro` into the Apache-licensed portion without separately complying with its license.
7. Preserve upstream copyright, license, NOTICE and attribution files. Record all local modifications explicitly.

## Checkout

Clone with `--recurse-submodules`, or run `git submodule update --init --recursive` after cloning. The normal Android build does not yet depend on these submodules; existing CI remains the compatibility baseline while each engine is evaluated and integrated behind explicit adapters.

## First integration sequence

- [ ] Verify the pinned Craft Anything source against the Android workflow and restore the failing emulator launch/diagnostics test.
- [ ] Map Craft Anything's Rust agent/rebuild runtime and Android platform gaps; keep the Study → Build → Check → Refine event contract.
- [ ] Evaluate ComposeFlow as a separately built visual editor and define project interchange with Craft Anything.
- [ ] Evaluate VibeApp in an isolated GPL-3.0 sandbox; compare its build/repair pipeline against the current Android generator.
- [ ] Evaluate Dyad and bolt.diy as desktop/web workspaces, not as replacements for native Android generation.
- [ ] Add end-to-end acceptance tests before connecting any engine to the main user flow.

No upstream engine is claimed as integrated into the running Wecandoit app merely because its source is present here.
