package de.felixlf.gradingscale2.features.dataexport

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
import de.felixlf.gradingscale2.entities.features.dataexport.ExportFailure
import de.felixlf.gradingscale2.entities.features.dataexport.ExportStep
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIState
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test

/** PNGs of the export window's states; renders only when PREVIEW_OUTPUT_DIR is set. */
class ExportPreviewRenderTest {
    private val form = ExportUIState(summary = ExportPreviewData.summary)

    private val states: Map<String, ExportUIState> = mapOf(
        "44-form" to form,
        "form-nothing-chosen" to form.copy(selected = persistentSetOf()),
        "form-busy" to form.copy(isBusy = true),
        "form-uncounted" to form.copy(summary = null),
        "45-saved" to at(ExportPreviewData.saved(SavedPlace.Chosen)),
        "49-saved-folder" to at(ExportPreviewData.saved(SavedPlace.Folder("file"))),
        "saved-partly" to at(ExportPreviewData.partlySaved),
        "saved-browser" to at(ExportPreviewData.saved(SavedPlace.Downloads)),
        "saved-ios" to at(ExportPreviewData.saved(SavedPlace.Shared)),
        "46-failed-space" to at(ExportPreviewData.failed(ExportFailure.NoSpace)),
        "failed-permission-after-one" to at(ExportPreviewData.failedAfterOne),
        "failed-browser-after-one" to at(ExportPreviewData.failedAfterOne(SavedPlace.Downloads)),
        "failed-ios-after-one" to at(ExportPreviewData.failedAfterOne(SavedPlace.Shared)),
        "failed-read" to at(ExportPreviewData.failed(ExportFailure.ReadFailed)),
        "failed-general" to at(ExportPreviewData.failed(ExportFailure.Other)),
    )

    private fun at(step: ExportStep) = form.copy(step = step)

    @Test
    fun renderWindow() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "export") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-$theme.png")) { Phone(dark, state) }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", widthDp = 1000, heightDp = 700, density = 1f)) {
                        Desktop(dark, state)
                    }
                }
                render(phone("small-320-font200-$name.png").copy(widthDp = 320, heightDp = 1700, fontScale = 2f)) { Phone(false, state) }
            }
        }
    }

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 844, density = 1.5f)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: ExportUIState) = Scrim(dark, Alignment.BottomCenter) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ExportContent(state, AdaptiveLayout.Phone)
        }
    }

    @Composable
    private fun Desktop(dark: Boolean, state: ExportUIState) = Scrim(dark, Alignment.Center) {
        Surface(
            modifier = Modifier.padding(24.dp).widthIn(max = 520.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            ExportContent(state, AdaptiveLayout.Desktop)
        }
    }

    @Composable
    private fun Scrim(dark: Boolean, alignment: Alignment, content: @Composable () -> Unit) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                contentAlignment = alignment,
            ) {
                content()
            }
        }
    }
}
