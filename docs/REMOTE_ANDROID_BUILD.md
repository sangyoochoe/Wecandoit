# Remote Android build and emulator validation

## Current implementation

The app creator now includes an optional GitHub Actions build path:

1. Generate and structurally preflight an Android project locally.
2. Ask the user for a dedicated, empty GitHub repository and a GitHub Personal Access Token (PAT).
3. Upload project files using the GitHub Contents API. The workflow file is uploaded last.
4. Dispatch `.github/workflows/android.yml` using the GitHub Actions workflow-dispatch API.
5. Poll the run, collect failed job/step summaries, and on success download the validation artifact.
6. Extract the APK from the artifact and let the user save it through Android's document picker.

The generated workflow runs Gradle unit tests, builds the debug APK, starts an Android Emulator, runs connected instrumentation tests, installs and launches the app, captures a smoke-test screenshot, and uploads the APK plus screenshots.

## Security boundaries

- The user supplies their own GitHub PAT. It is kept only in the current Compose screen state and cleared after the remote operation; it is not written to app preferences or project files.
- Recommended fine-grained token permissions: Contents read/write, Actions read/write, Workflows write, and Metadata read. A classic PAT generally needs `repo` and `workflow` scopes.
- Use a dedicated empty repository. The app refuses a repository whose root already contains files; it does not overwrite existing repository contents.
- The repository may be private. The PAT must have access to it.
- The generated project is sent to GitHub. The user must choose a repository they control and understand that source code and build logs will be processed by GitHub Actions.
- GitHub Actions logs and artifacts can contain source/build output. Do not put secrets in generated source code.
- The token is cleared from the screen state after the attempt. Do not paste a PAT into chat or commit it to source.

## What is and is not proven

A successful run proves that the project passed the configured Gradle tasks and the configured emulator smoke/instrumentation tests in GitHub's emulator environment. The launch screenshot proves only that the launcher activity started; it does not prove every requested feature works or that the UI is visually correct. A successful CI emulator run is not a Galaxy Z Fold real-device test.

The app collects run status, failed job/step summaries and bounded failure-log excerpts. On a completed failed run, the creator sends the project plus the captured failure details to the configured AI provider, saves the returned full-project revision, and retries the remote build. The current policy is at most three total build attempts (initial attempt plus up to two AI repair attempts). This is log-driven source repair, not yet requirement-linked repair: the app does not persist typed failure evidence against individual acceptance criteria, cluster recurring root causes, checkpoint/rollback to a last-known-good source revision, or prove each requested feature through dedicated acceptance tests.

The generated workflow's successful emulator smoke launch is still only a launch check. The app records the completed remote run against the dedicated `android_build_validation` requirement. It does not mark individual user feature requirements as passed: those remain unresolved until requirement-specific acceptance tests are created, executed and mapped to their IDs. The creator UI shows the verified score for evaluated requirements, verification coverage, and hard-gate/unresolved status separately. A real user-owned repository/PAT end-to-end run is still required before calling the remote path live-verified.
