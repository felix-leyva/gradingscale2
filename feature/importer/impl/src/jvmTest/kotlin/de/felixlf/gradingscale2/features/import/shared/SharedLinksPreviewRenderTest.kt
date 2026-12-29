package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test

/** PNGs of the end of the shared list, where the sharing rules are linked (#298); renders only when PREVIEW_OUTPUT_DIR is set. */
class SharedLinksPreviewRenderTest {
    private val state = SharedScreenState(
        part = ImportPart.Rubrics,
        country = "DE",
        shared = SharedImportUIState(list = SharedListState.Results(SharedPreviewData.rubricEntries)),
    )

    /** The first row as tapped, while the rules are asked for. */
    private val waiting = state.copy(shared = state.shared.copy(awaitingRules = SharedPreviewData.rubricEntries.first().id))

    @Composable
    private fun Content(state: SharedScreenState, layout: AdaptiveLayout, dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            SharedImportContent(state = state, layout = layout, callbacks = SharedScreenCallbacks(onSharingRules = {}))
        }
    }

    @Test
    fun renderLinks() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "links") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                render(PreviewRenderConfig("phone-06-links-$theme.png", 390, 844, 2f)) {
                    Content(state, AdaptiveLayout.Phone, dark)
                }
                render(PreviewRenderConfig("desktop-13-links-$theme.png", 1200, 800, 1f)) {
                    Content(state, AdaptiveLayout.Desktop, dark)
                }
                render(PreviewRenderConfig("phone-waiting-$theme.png", 390, 844, 2f)) {
                    Content(waiting, AdaptiveLayout.Phone, dark)
                }
            }
            render(PreviewRenderConfig("font200-links.png", 320, 1400, 2f, fontScale = 2f)) {
                Content(state, AdaptiveLayout.Phone, false)
            }
        }
    }
}
