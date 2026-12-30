package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExamplePreviewState
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

/** PNGs of the example rubrics in Import (#350); renders only when PREVIEW_OUTPUT_DIR is set. */
class ExampleRubricsPreviewRenderTest {
    private val deviceLocale = Locale.getDefault()
    private val lists = mapOf(
        "list" to ExampleListState.Loaded(ExamplePreviewData.examples),
        "empty" to ExampleListState.Empty,
        "failed" to ExampleListState.Failed,
    )
    private val ready = ExamplePreviewState(ExamplePreviewData.oralPresentation, ExampleScaleState.Chosen("s", "German grades 1 to 6"))

    @AfterTest
    fun resetLanguage() = Locale.setDefault(deviceLocale)

    @Composable
    private fun Screen(list: ExampleListState, dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PublicImportScreen(
                part = ImportPart.Rubrics,
                onSelectPart = {},
                gradeScales = {},
                rubrics = { ExampleRubricsContent(list, onCommand = {}) },
            )
        }
    }

    /** Windows do not render: this is the body of the sheet or dialog on the colour of its container. */
    @Composable
    private fun Preview(preview: ExamplePreviewState, dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column { ExampleRubricPreview(preview, onCommand = {}) }
        }
    }

    @Test
    fun renderExamples() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "examples") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                lists.forEach { (name, list) ->
                    render(PreviewRenderConfig("phone-$name-$theme.png", 390, 844, 2f)) { Screen(list, dark) }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1200, 800, 1f)) { Screen(list, dark) }
                }
                render(PreviewRenderConfig("phone-preview-$theme.png", 390, 820, 2f)) { Preview(ready, dark) }
                render(PreviewRenderConfig("desktop-preview-$theme.png", 640, 752, 1f)) { Preview(ready, dark) }
            }
            render(PreviewRenderConfig("phone-landscape-list.png", 800, 360, 2f)) { Screen(lists.getValue("list"), false) }
            render(PreviewRenderConfig("phone-landscape-preview.png", 640, 312, 2f)) { Preview(ready, false) }
        }
    }

    @Test
    fun renderGermanWithTheLargestText() {
        Locale.setDefault(Locale.GERMAN)
        ComposePreviewRenderer.renderIfEnabled(subdir = "examples") {
            render(PreviewRenderConfig("font200-de-list.png", 320, 740, 2f, fontScale = 2f)) { Screen(lists.getValue("list"), false) }
            render(PreviewRenderConfig("font200-de-preview.png", 320, 716, 2f, fontScale = 2f)) {
                Preview(ready.copy(error = ImportExampleError.NotSaved), false)
            }
        }
    }
}
