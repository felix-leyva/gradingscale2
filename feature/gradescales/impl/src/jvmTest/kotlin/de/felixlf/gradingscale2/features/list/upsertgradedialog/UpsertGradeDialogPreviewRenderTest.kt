package de.felixlf.gradingscale2.features.list.upsertgradedialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewFormFactor
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

class UpsertGradeDialogPreviewRenderTest {

    private val gradeA = Grade(namedGrade = "A", percentage = 0.57, idOfGradeScale = "s", nameOfScale = "S", uuid = "a")
    private val gradeB = Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = "s", nameOfScale = "S", uuid = "b")

    @Test
    fun renderPreviews() {
        val saveFailed = state("C", "70").copy(saveFailed = true)
        val states = mapOf("prefill" to state("A", "57"), "errors" to state("B", "80"), "save-failed" to saveFailed)
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-151") {
            states.forEach { (stateName, uiState) ->
                listOf(PreviewFormFactor.Phone, PreviewFormFactor.Desktop).forEach { formFactor ->
                    listOf(false, true).forEach { dark ->
                        val theme = if (dark) "dark" else "light"
                        render("$stateName-${formFactor.name.lowercase()}-$theme.png", formFactor) {
                            Modal(uiState, formFactor, dark)
                        }
                    }
                }
            }
            val largeFont = PreviewRenderConfig.forFormFactor("save-failed-phone-light-font130.png", PreviewFormFactor.Phone)
            render(largeFont.copy(fontScale = 1.3f)) { Modal(saveFailed, PreviewFormFactor.Phone, dark = false) }
        }
    }

    @Composable
    private fun Modal(uiState: UpsertGradeUIState, formFactor: PreviewFormFactor, dark: Boolean) {
        AppTheme(darkTheme = dark) { ModalFrame(formFactor) { UpsertGradeDialogContent(uiState) } }
    }

    /** Windows do not render in previews: the sheet or dialog that [AdaptiveModal] would open, drawn by hand. */
    @Composable
    private fun ModalFrame(formFactor: PreviewFormFactor, content: @Composable () -> Unit) {
        val isSheet = formFactor == PreviewFormFactor.Phone
        val colors = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Box(contentAlignment = if (isSheet) Alignment.BottomCenter else Alignment.Center) {
                Surface(
                    modifier = if (isSheet) Modifier.fillMaxWidth() else Modifier.width(AppSheetDefaults.DialogMaxWidth),
                    shape = RoundedCornerShape(28.dp),
                    color = if (isSheet) colors.surfaceContainerLow else colors.surfaceContainerHigh,
                    content = content,
                )
            }
        }
    }

    private fun state(name: String, percentage: String) = UpsertGradeUIState(
        name = name,
        percentage = percentage,
        grade = gradeA,
        gradeScale = GradeScale("s", "S", 10.0, persistentListOf(gradeA, gradeB)),
        selectedGrade = gradeA,
    )
}
