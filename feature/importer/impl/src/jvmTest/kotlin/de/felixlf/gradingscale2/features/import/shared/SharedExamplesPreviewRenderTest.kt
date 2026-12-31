package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExamplePreviewState
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.features.import.examples.EXAMPLE_PREVIEW_MAX_WIDTH
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricPreview
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

/** PNGs of the examples beside what teachers shared (#395), with the real texts; renders only when PREVIEW_OUTPUT_DIR is set. */
class SharedExamplesPreviewRenderTest {
    private val deviceLocale = Locale.getDefault()

    @AfterTest
    fun resetLanguage() = Locale.setDefault(deviceLocale)

    private fun examples(language: String): ExampleListState.Loaded {
        val file = generateSequence(File("").absoluteFile, File::getParentFile)
            .map { it.resolve("firebase/catalogue/exampleRubrics.v1.json") }
            .first(File::exists)
        val all: Map<String, Map<String, ExampleRubric>> = Json.decodeFromString(file.readText())
        return ExampleListState.Loaded(all.getValue(language).values.sortedBy { it.order }.toImmutableList())
    }

    private fun state(examples: ExampleListState, list: SharedListState = SharedListState.Results(SharedPreviewData.rubricEntries)) =
        SharedScreenState(ImportPart.Rubrics, "DE", SharedImportUIState(list = list), examples = examples)

    private fun preview(example: ExampleRubric, scale: String) = ExamplePreviewState(example, ExampleScaleState.Chosen("s", scale))

    /** [modal] by hand over the screen: windows do not render headlessly. */
    @Composable
    private fun Screen(state: SharedScreenState, layout: AdaptiveLayout, dark: Boolean, modal: ExamplePreviewState? = null) =
        AppTheme(darkTheme = dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                SharedImportContent(state, layout, SharedScreenCallbacks(onSharingRules = {}, onHiddenAndBlocked = {}))
                modal?.let { if (layout == AdaptiveLayout.Desktop) Dialog(it) else Sheet(it) }
            }
        }

    @Composable
    private fun Dialog(preview: ExamplePreviewState) = Scrim(Alignment.Center) {
        Surface(
            modifier = Modifier.padding(24.dp).widthIn(max = EXAMPLE_PREVIEW_MAX_WIDTH),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) { ExampleRubricPreview(preview, onCommand = {}) }
    }

    @Composable
    private fun Sheet(preview: ExamplePreviewState) = Scrim(Alignment.BottomCenter) {
        Surface(
            modifier = Modifier.padding(top = 56.dp).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) { Box(Modifier.padding(top = 24.dp)) { ExampleRubricPreview(preview, onCommand = {}) } }
    }

    @Composable
    private fun Scrim(alignment: Alignment, content: @Composable () -> Unit) = Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
        contentAlignment = alignment,
    ) { content() }

    @Test
    fun renderStates() {
        Locale.setDefault(Locale.ENGLISH)
        ComposePreviewRenderer.renderIfEnabled(subdir = "shared-examples") {
            val loaded = examples("en")
            val states = mapOf(
                "with-shared" to state(loaded),
                "none-shared" to state(loaded, SharedListState.Results(persistentListOf())),
                "failed" to state(ExampleListState.Failed),
                "loading" to state(ExampleListState.Loading),
            )
            val modal = preview(loaded.examples.first(), "German grades 1 to 6")
            listOf(false to "light", true to "dark").forEach { (dark, theme) ->
                states.forEach { (name, state) ->
                    render(PreviewRenderConfig("phone-$name-$theme.png", 390, 844, 2f)) { Screen(state, AdaptiveLayout.Phone, dark) }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1200, 800, 1f)) { Screen(state, AdaptiveLayout.Desktop, dark) }
                }
                render(PreviewRenderConfig("phone-modal-$theme.png", 390, 844, 2f)) {
                    Screen(states.getValue("with-shared"), AdaptiveLayout.Phone, dark, modal)
                }
                render(PreviewRenderConfig("desktop-modal-$theme.png", 1200, 800, 1f)) {
                    Screen(states.getValue("with-shared"), AdaptiveLayout.Desktop, dark, modal)
                }
            }
        }
    }

    /** Taller than a phone, so that the picture shows the whole list. */
    @Test
    fun renderGermanWithTheLargestText() {
        Locale.setDefault(Locale.GERMAN)
        ComposePreviewRenderer.renderIfEnabled(subdir = "shared-examples") {
            val loaded = examples("de")
            listOf("list" to loaded, "failed" to ExampleListState.Failed).forEach { (name, examples) ->
                render(PreviewRenderConfig("font200-de-$name.png", 360, 2000, 1.5f, fontScale = 2f)) {
                    Screen(state(examples), AdaptiveLayout.Phone, dark = false)
                }
            }
            render(PreviewRenderConfig("font200-de-modal.png", 360, 800, 2f, fontScale = 2f)) {
                Screen(state(loaded), AdaptiveLayout.Phone, dark = true, preview(loaded.examples.first(), "Schulnoten 1 bis 6"))
            }
        }
    }
}
