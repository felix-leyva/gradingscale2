package de.felixlf.gradingscale2.features.rubric

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.features.rubric.a11y.RubricA11yWeightsStates
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorPreviewData
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorSheet
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricCallbacks
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricContent
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricPreviewData
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationFormContent
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.GradingSheets
import de.felixlf.gradingscale2.features.rubric.weights.WeightsEditorModalContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The rubric sheets and the editor on a phone on its side. The wizard has its own test. */
@OptIn(ExperimentalTestApi::class)
class RubricKeyboardTest {
    private fun assertSeesFields(content: @Composable () -> Unit, fields: List<SemanticsMatcher>, closed: ComposeUiTest.() -> Unit) =
        KeyboardTestPhone.sideways.forEach { phone ->
            fields.forEach { field ->
                phone.run(content) {
                    with(phone) {
                        focusField(field)
                        slideKeyboardTo()
                        assertSeesField()
                        slideKeyboardTo(0)
                        closed()
                    }
                }
            }
        }

    @Test
    fun `The descriptor sheet shows the field of the first and of the last level`() = assertSeesFields(
        content = {
            DescriptorSheet(
                model = DescriptorPreviewData.germanModel,
                criterionId = DescriptorPreviewData.ACCENTS_ID,
                onDescriptorChange = {},
                onNextCriterion = {},
                onDismiss = {},
            )
        },
        fields = listOf(FIRST_LEVEL, LAST_LEVEL),
        closed = { onNodeWithText("Done").assertIsDisplayed() },
    )

    @Test
    fun `The weights sheet shows its fields`() = assertSeesFields(
        content = { WeightsEditorModalContent(RubricA11yWeightsStates.normal, CriteriaTreeLayout.Phone) },
        fields = listOf(FIRST_WEIGHT, LAST_WEIGHT),
        closed = {},
    )

    @Test
    fun `New evaluation shows the name`() = assertSeesFields(
        content = {
            AdaptiveModal(AdaptiveLayout.Phone, onDismissRequest = {}) {
                NewEvaluationFormContent(
                    nameState = rememberTextFieldState("Spanish oral exam"),
                    uiState = NewEvaluationPreviewData.fixedRubric(),
                    selectedRubricId = null,
                    selectedClassId = "9b",
                    layout = AdaptiveLayout.Phone,
                    openMenu = null,
                    onOpenMenuChange = {},
                    onSelectRubric = {},
                    onSelectClass = {},
                    onNewClass = {},
                    onStartGrading = {},
                    onClose = {},
                )
            }
        },
        fields = listOf(hasSetTextAction()),
        closed = {
            onNodeWithText("New evaluation").assertIsDisplayed()
            onNodeWithText("Start grading").assertIsDisplayed()
        },
    )

    @Composable
    private fun Editor() = EditRubricContent(
        uiState = EditRubricPreviewData.state(),
        layout = CriteriaTreeLayout.Phone,
        isDescriptorMode = false,
        isEditingDescriptors = false,
        openCriterionId = null,
        isScalePickerOpen = false,
        canUseForEvaluation = true,
        callbacks = EditRubricCallbacks(),
        snackbarHostState = remember { SnackbarHostState() },
        treeState = remember { CriteriaTreeState() },
    )

    @Test
    fun `The editor shows the name and the last criterion`() = assertSeesFields(
        content = { Editor() },
        fields = listOf(hasSetTextAction() and hasText("Oral exam, year 9"), hasSetTextAction() and hasText("Execution")),
        closed = { onNodeWithText("Editing rubric", substring = true).assertIsDisplayed() },
    )

    @Test
    fun `A tap beside a field of the editor closes the keyboard`() = KeyboardTestPhone(640, 360, keyboard = 170).run {
        run({ Editor() }) {
            focusField(hasSetTextAction() and hasText("Oral exam, year 9"))
            slideKeyboardTo()
            tapCenterOf(onNodeWithText("Rubric name").fetchSemanticsNode())
            assertEquals(0, focusedFields())
        }
    }

    /** Its box ends below the keyboard, as before #82; the number itself must be readable. */
    @Test
    fun `The exact percentage of a grade keeps its line of text in view`() = KeyboardTestPhone.sideways.forEach { phone ->
        phone.run({ GradingSheets(GradingPreviewData.levelSheet("accents", "72"), onCommand = {}) }) {
            with(phone) {
                val handle = onNode(hasContentDescription("Drag handle", ignoreCase = true))
                handle.assertExists()
                focusField(hasSetTextAction())
                slideKeyboardTo()
                handle.assertDoesNotExist()
                val visible = focusedField().boundsInRoot
                val hidden = focusedField().size.height - visible.height
                assertTrue(hidden <= PERCENTAGE_PADDING, "$hidden dp are hidden on $phone")
            }
        }
    }

    private companion object {
        val FIRST_LEVEL = hasSetTextAction() and hasContentDescription("1 ·", substring = true)
        val LAST_LEVEL = hasSetTextAction() and hasContentDescription("6 ·", substring = true)
        val FIRST_WEIGHT = hasContentDescription("Weight percentage for Vocabulary")
        val LAST_WEIGHT = hasContentDescription("Weight percentage for Grammar")

        /** Below the number, with the descenders of its line. */
        const val PERCENTAGE_PADDING = 16f
    }
}
