package de.felixlf.gradingscale2.features.list.upsertgradedialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewFormFactor
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

class UpsertGradeDialogPreviewRenderTest {

    private val gradeA = Grade(namedGrade = "A", percentage = 0.57, idOfGradeScale = "s", nameOfScale = "S", uuid = "a")
    private val gradeB = Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = "s", nameOfScale = "S", uuid = "b")

    @Test
    fun renderPreviews() {
        val states = mapOf("prefill" to state("A", "57"), "errors" to state("B", "80"))
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-151") {
            states.forEach { (stateName, uiState) ->
                listOf(PreviewFormFactor.Phone, PreviewFormFactor.Desktop).forEach { formFactor ->
                    listOf(false, true).forEach { dark ->
                        val theme = if (dark) "dark" else "light"
                        render("$stateName-${formFactor.name.lowercase()}-$theme.png", formFactor) {
                            AppTheme(darkTheme = dark) {
                                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                    Box(contentAlignment = Alignment.Center) { UpsertGradeDialogContent(uiState) }
                                }
                            }
                        }
                    }
                }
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
