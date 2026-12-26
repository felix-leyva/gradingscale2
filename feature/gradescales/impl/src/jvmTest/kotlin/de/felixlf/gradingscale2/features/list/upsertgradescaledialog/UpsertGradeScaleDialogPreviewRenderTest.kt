package de.felixlf.gradingscale2.features.list.upsertgradescaledialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewFormFactor
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

/** Opt-in (`PREVIEW_OUTPUT_DIR`): the scale dialog after a failed save. Its window is framed by hand. */
class UpsertGradeScaleDialogPreviewRenderTest {

    @Test
    fun renderPreviews() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-181") {
            listOf(PreviewFormFactor.Phone, PreviewFormFactor.Desktop).forEach { formFactor ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render("scale-save-failed-${formFactor.name.lowercase()}-$theme.png", formFactor) { Dialog(dark) }
                }
            }
            val largeFont = PreviewRenderConfig.forFormFactor("scale-save-failed-phone-light-font130.png", PreviewFormFactor.Phone)
            render(largeFont.copy(fontScale = 1.3f)) { Dialog(dark = false) }
        }
    }

    @Composable
    private fun Dialog(dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                UpsertGradeScaleDialogContent(
                    uiState = UpsertGradeScaleUIState(
                        existingGradeScaleNames = persistentListOf(),
                        newName = "Oral exams",
                        state = UpsertGradeScaleUIState.State.Loaded(UpsertGradeScaleUIState.State.Operation.Insert),
                        saveFailed = true,
                    ),
                )
            }
        }
    }
}
