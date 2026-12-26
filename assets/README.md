# WECANDOG state animation assets

Keep these three GIF files in the repository's `assets/` directory:

- `WECANDOG_01_LOADING.gif` — shown while AI orchestration or remote Android build is running.
- `WECANDOG_02_SUCCESS.gif` — shown when the remote build produced a downloadable APK.
- `WECANDOG_03_ERROR_MATCHED.gif` — shown when the workflow reports a failed/error state.

During the Android workflow, `scripts/patch_android_wecandog_loading.py` copies them to:

`app/src/main/assets/wecandog/WECANDOG_01_LOADING.gif`
`app/src/main/assets/wecandog/WECANDOG_02_SUCCESS.gif`
`app/src/main/assets/wecandog/WECANDOG_03_ERROR_MATCHED.gif`

The Compose project-builder screen selects the matching GIF from the current busy, APK, and error state. The installer fails early if any required animation is missing or empty, so the APK cannot silently ship without the requested animation assets.
