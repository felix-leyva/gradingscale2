package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.shared.OwnCopy
import de.felixlf.gradingscale2.entities.features.shared.SharedCopyState
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test

/** PNGs of a preview with "Report"; renders only when PREVIEW_OUTPUT_DIR is set. */
class SharedReportPreviewRenderTest {
    private fun state(copy: SharedCopyState) = SharedScreenState(
        part = ImportPart.Rubrics,
        country = "DE",
        shared = SharedImportUIState(
            query = "oral",
            list = SharedListState.Results(SharedPreviewData.rubricEntries),
            preview = SharedPreviewState.Shown(SharedPreviewData.rubricEntries.first().id, SharedPreviewData.rubric, copy = copy),
        ),
    )

    @Composable
    private fun Content(state: SharedScreenState, layout: AdaptiveLayout, dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            SharedImportContent(state = state, layout = layout, callbacks = SharedScreenCallbacks(onReport = {}))
        }
    }

    @Test
    fun renderReportAction() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "report") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                render(PreviewRenderConfig("phone-28-report-$theme.png", 390, 780, 2f)) {
                    Content(state(SharedCopyState(reusesScale = true)), AdaptiveLayout.Phone, dark)
                }
                render(PreviewRenderConfig("desktop-38-report-$theme.png", 1200, 800, 1f)) {
                    Content(state(SharedCopyState(reusesScale = true)), AdaptiveLayout.Desktop, dark)
                }
            }
            render(PreviewRenderConfig("font200-30-report.png", 320, 700, 2f, fontScale = 2f)) {
                Content(state(SharedCopyState(own = OwnCopy("r", 1_797_000_000_000))), AdaptiveLayout.Phone, false)
            }
        }
    }
}
