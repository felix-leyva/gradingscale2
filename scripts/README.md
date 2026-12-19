# Headless PR Preview Scripts

Generate and publish form-factor Compose PNG screenshots without touching the production app artifacts or your working git branch.

## 1. Write a `*PreviewRenderTest` in `jvmTest`

Feature `:impl` modules automatically receive `:tools:preview-renderer` and `compose.desktop.currentOs` in `jvmTest` only (zero leak into Android, iOS, WasmJS, or JVM production builds).

```kotlin
class MyFeaturePreviewRenderTest {
    @Test
    fun renderPreviews() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-42") {
            render("phone-light.png", PreviewFormFactor.Phone) {
                AppTheme(darkTheme = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        MyScreenContent(uiState = sampleState)
                    }
                }
            }
            render("desktop-light.png", PreviewFormFactor.Desktop) {
                AppTheme(darkTheme = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        MyScreenContent(uiState = sampleState)
                    }
                }
            }
        }
    }
}
```

When neither `-Dpreview.outputDir` nor `PREVIEW_OUTPUT_DIR` is set, `renderIfEnabled` returns `emptyList()` immediately without allocating a Skiko scene, so CI `jvmTest` pays zero cost.

Reference example: `feature/rubric/impl/src/jvmTest/kotlin/de/felixlf/gradingscale2/features/rubric/weights/WeightsEditorPreviewRenderTest.kt`.

## 2. Render PNGs and visually inspect them

```bash
./scripts/render-previews.sh :feature:rubric:impl "*WeightsEditorPreviewRenderTest*"
```

Optionally pass a custom output directory as the 3rd argument (defaults to `<repo>/build/pr-previews`). If your environment uses a Gradle init script, export `GRADLE_INIT_SCRIPT=/path/to/init.gradle.kts`. Open the generated PNGs and verify layout, contrast, clipping, and responsive breakpoints.

## 3. Publish to an orphan branch and embed in the PR

```bash
# Preview the output locally without pushing
./scripts/publish-pr-previews.sh --dry-run issue-15 build/pr-previews/issue-15

# Push to origin branch pr-previews/issue-15
./scripts/publish-pr-previews.sh issue-15 build/pr-previews/issue-15
```

This creates a temporary orphan git repository (leaving your current branch and worktree untouched), commits only the `*.png` files under `previews/<slug>/`, pushes `pr-previews/<slug>`, and prints pinned raw GitHub `<img>` tags tied to the commit SHA for pasting into the PR description.
