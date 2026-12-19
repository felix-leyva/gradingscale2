package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorReducer
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIState
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewFormFactor
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderScope
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeightsEditorPreviewRenderTest {

    @Test
    fun renderIssue15FormFactorPreviews() {
        val mainState = createMainState(inUseWarning = null)
        val inUseState = createMainState(inUseWarning = IN_USE_WARNING)
        val validationWarningState = createValidationWarningState()
        val soleUnlockedState = createSoleUnlockedState()

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-15") {
            renderModal("phone-light.png", PreviewFormFactor.Phone, darkTheme = false, CriteriaTreeLayout.Phone, mainState)
            renderModal("phone-dark.png", PreviewFormFactor.Phone, darkTheme = true, CriteriaTreeLayout.Phone, inUseState)
            renderModal(
                filename = "phone-validation-warning.png",
                formFactor = PreviewFormFactor.Phone,
                darkTheme = false,
                layout = CriteriaTreeLayout.Phone,
                uiState = validationWarningState,
            )
            renderModal(
                filename = "foldable-light.png",
                formFactor = PreviewFormFactor.Foldable,
                darkTheme = false,
                layout = CriteriaTreeLayout.Phone,
                uiState = mainState,
            )
            renderModal("tablet-light.png", PreviewFormFactor.Tablet, darkTheme = false, CriteriaTreeLayout.Desktop, mainState)
            renderModal("tablet-dark.png", PreviewFormFactor.Tablet, darkTheme = true, CriteriaTreeLayout.Desktop, soleUnlockedState)
            renderModal(
                filename = "desktop-light.png",
                formFactor = PreviewFormFactor.Desktop,
                darkTheme = false,
                layout = CriteriaTreeLayout.Desktop,
                uiState = validationWarningState,
            )
        }

        if (PreviewOutputResolver.resolve() != null) {
            assertEquals(7, renderedFiles.size)
            assertTrue(renderedFiles.all { it.exists() && it.length() > 0L })
        } else {
            assertTrue(renderedFiles.isEmpty())
        }
    }

    private fun PreviewRenderScope.renderModal(
        filename: String,
        formFactor: PreviewFormFactor,
        darkTheme: Boolean,
        layout: CriteriaTreeLayout,
        uiState: WeightsEditorUIState,
    ) {
        render(filename = filename, formFactor = formFactor) {
            AppTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    WeightsEditorModalContent(
                        uiState = uiState,
                        layout = layout,
                    )
                }
            }
        }
    }

    private fun createMainState(inUseWarning: String?): WeightsEditorUIState {
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = sampleCriteriaTree(),
            request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 1),
            inUseWarning = inUseWarning,
        )
        draft = WeightsEditorReducer.toggleLock(draft, index = 2)
        return WeightsEditorReducer.toUIState(draft)
    }

    private fun createValidationWarningState(): WeightsEditorUIState {
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = sampleCriteriaTree(),
            request = WeightEditRequest.SubCriteria(
                parentCriterionId = "grammar",
                parentIndex = 1,
                focusedIndex = 1,
            ),
            inUseWarning = IN_USE_WARNING,
        )
        draft = WeightsEditorReducer.toggleLock(draft, index = 0)
        draft = WeightsEditorReducer.evaluateFieldInput(draft, index = 1, rawText = "95")
        return WeightsEditorReducer.toUIState(draft)
    }

    private fun createSoleUnlockedState(): WeightsEditorUIState {
        var draft = WeightsEditorReducer.createInitialDraft(
            criteria = sampleCriteriaTree(),
            request = WeightEditRequest.SubCriteria(
                parentCriterionId = "grammar",
                parentIndex = 1,
                focusedIndex = 1,
            ),
            inUseWarning = IN_USE_WARNING,
        )
        draft = WeightsEditorReducer.toggleLock(draft, index = 0)
        draft = WeightsEditorReducer.toggleLock(draft, index = 2)
        return WeightsEditorReducer.toUIState(draft)
    }

    private fun sampleCriteriaTree(): PersistentList<Criterion> = persistentListOf(
        Criterion(id = "vocab", name = "Vocabulary", weight = 0.30),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.40,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 0.25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
                Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
            ),
        ),
        Criterion(id = "exec", name = "Execution", weight = 0.30),
    )

    private companion object {
        const val IN_USE_WARNING =
            "In use: applying recalculates the final grades of 34 students in 2 evaluations."
    }
}
