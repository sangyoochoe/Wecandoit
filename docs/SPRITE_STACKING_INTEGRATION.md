# Sprite Stacking in Wecandoit

Wecandoit's Browser 3D Game screen includes a first, native Android implementation of the four-view visual-hull workflow inspired by [danielwh2/sprite-stacking](https://github.com/danielwh2/sprite-stacking).

## Workflow

1. Prepare one PNG with four equal-width panels in this order: TOP, SIDE, FRONT, BACK.
2. Use a transparent or near-white background. Keep the same orthographic scale across views.
3. In Wecandoit → Browser Game → Sprite Stacking 에셋 변환, import the PNG.
4. The app intersects the TOP footprint, SIDE height/length silhouette and FRONT/BACK width silhouettes to produce a horizontal PNG strip named sprite-stack.png, one tile per vertical slice.
5. The generated sprite-stack-viewer.html previews the stack with a rotatable Canvas 2D turntable. The PNG, metadata and viewer are included in the Browser Game ZIP export.

## Current implementation limits

- The current in-app converter is a lightweight visual-hull intersection, not a port of the upstream Python/Pillow/NumPy slicer.
- Input is a single 1×4 equal-width horizontal sheet. Each panel is cropped by its non-white/non-transparent bounding box.
- Image limit: 4096 px per axis and 16 megapixels; output volume is limited to 4 million voxels and 256 px per axis.
- The converter currently uses TOP-view colours for visible voxels. It does not yet implement automatic view-order detection, palette quantization, outline stripping, round carving, bevel, normal/emissive maps, articulated rigs, or the upstream full scene/play viewer.
- This is 2.5D sprite stacking, not a general-purpose polygonal 3D mesh, physics engine or GTA-scale world.
- The viewer offers rotation, camera pitch, zoom, lighting and background controls. The runtime helper exposes `window.WecandoitSpriteStack.mount(container)`, plus rotation and zoom setters for embedding the asset in a generated game page.
- Browser preview should be served over HTTP(S); local file restrictions vary by browser.

## Upstream attribution

The technique and reference workflow are based on Daniel White's MIT-licensed Sprite Stacking project: https://github.com/danielwh2/sprite-stacking. The upstream MIT license is preserved at third_party/sprite-stacking/LICENSE. The Android converter and compact viewer in Wecandoit are an independent, limited implementation and do not copy the upstream viewer or Python implementation.


## Validation status

CI runs source-contract tests for safety limits, four-view intersection and project asset preservation, then compiles the Android app, builds a Debug APK, installs it in an Android API 35 emulator, launches the app and captures a screenshot. The contract tests do not execute the Bitmap conversion algorithm; the emulator smoke test does not yet automate image-picker import, conversion output review, ZIP export, or real-device GPU/touch behavior.
