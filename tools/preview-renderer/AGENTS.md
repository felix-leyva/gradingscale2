# :tools:preview-renderer — headless Compose screenshots

## Purpose
Test-only JVM library that renders composables to PNG with Skiko, so UI can be inspected without an emulator or display (PR previews).

## Public surface
- `ComposePreviewRenderer.renderIfEnabled(subdir) { render(...) }` — the normal entry; `renderToPng(file, config, content)` renders unconditionally.
- `PreviewRenderScope.render(filename, formFactor)` or `render(config)`.
- `PreviewFormFactor`: `Phone` 411×891, `Foldable` 673×841, `Tablet` 1280×800, `Desktop` 1920×1080 dp.
- `assertFixedTestFonts()` (#385): fails unless the test JVM draws with `/gradle/test-fonts` only (Linux; does nothing elsewhere). `FixedTestFontsTest` calls it in `:core:ui`, `:composeApp` and the `:impl` modules of calculator, classes and rubric; the other modules have the same fonts but no check.
- `PreviewRenderConfig` (size, density, `fontScale`, frame timing); `PreviewOutputResolver`.

## How it works
- `renderIfEnabled` returns an empty list without doing anything unless an output directory is set: system property `preview.outputDir`, else env `PREVIEW_OUTPUT_DIR`. So render tests cost nothing in CI.
- `renderToPng` steps an `ImageComposeScene` through `warmupFrames` (default 40, with real sleeps) before capture, so transitions settle.
- `fontScale` scales linearly, stricter than Android 14's non-linear scaling.
- On Linux, renders started by Gradle show the DejaVu fonts of `/gradle/test-fonts`, not those of the device.
- To render: write a `*PreviewRenderTest` in the module's `jvmTest`, then run `/scripts/render-previews.sh <module> "<test filter>" [outputDir]`.
- `/scripts/publish-pr-previews.sh` pushes the PNGs to a `pr-previews/<slug>` branch; see `/scripts/README.md`.

## Depends on / used by
- Depends on Compose runtime, UI and desktop only (no project modules).
- Used in `jvmTest` by `:composeApp` and by every module on the `kmp-compose-feature-impl` plugin (feature `:impl` modules and `:core:ui`).

## Verify
- `./gradlew :tools:preview-renderer:test` — a plain `kotlin("jvm")` module, so CI's `jvmTest testAndroidHostTest assembleDebug` compiles it but never runs `src/test`.

## Gotchas and open work
- Use the env var from Gradle: no build script forwards `-Dpreview.outputDir` to the test JVM.
- Setting the env var does not make Gradle rerun an up-to-date test; the script passes `--rerun-tasks`.
- Windows (dialogs) may not render: the `:feature:classes:impl` render tests note this and frame dialog bodies by hand.
