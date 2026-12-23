package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

/** Step 1 after the scale of the rubric was deleted in Grades List. */
@OptIn(ExperimentalTestApi::class)
class WizardScaleDeletedTest {
    @Test
    fun `Says so and waits for another scale`() = onBothLayouts(WizardPreviewData.scaleDeleted()) {
        onNodeWithText(DELETED).assertIsDisplayed()
        onNodeWithText(NO_SCALE_YET).assertDoesNotExist()
        onNode(NEXT).assertIsNotEnabled()
        onNodeWithText("Save as draft").assertDoesNotExist()
    }

    @Test
    fun `Without any scale left it also says where to create one`() =
        onBothLayouts(WizardPreviewData.state(WizardStep.Basics, scales = persistentListOf())) {
            onNodeWithText(DELETED).assertIsDisplayed()
            onNodeWithText(NO_SCALE_YET).assertIsDisplayed()
            onNode(NEXT).assertIsNotEnabled()
        }

    @Test
    fun `An existing scale shows no message`() = onBothLayouts(WizardPreviewData.state(WizardStep.Basics)) {
        onNodeWithText(DELETED).assertDoesNotExist()
        onNodeWithText(NO_SCALE_YET).assertDoesNotExist()
        onNode(NEXT).assertIsEnabled()
    }

    private fun onBothLayouts(uiState: CreateRubricUIState, check: ComposeUiTest.() -> Unit) {
        mapOf(CriteriaTreeLayout.Phone to 400, CriteriaTreeLayout.Desktop to 1300).forEach { (layout, widthDp) ->
            runDesktopComposeUiTest(width = widthDp, height = 900) {
                setContent {
                    AppTheme {
                        CreateRubricContent(uiState = uiState, layout = layout, overlay = null, onCommand = {}, onOverlayChange = {})
                    }
                }
                waitForIdle()
                check()
            }
        }
    }

    private companion object {
        /** "Next" on the phone, "Next: Criteria" on wide screens. */
        val NEXT = hasText("Next", substring = true) and hasClickAction()
        const val DELETED = "The grading scale of this rubric was deleted. Choose another one."
        const val NO_SCALE_YET = "Add a grading scale first. You can create one under Grade scales."
    }
}
