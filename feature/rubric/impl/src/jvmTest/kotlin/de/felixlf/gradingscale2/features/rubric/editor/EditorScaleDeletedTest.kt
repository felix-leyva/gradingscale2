package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test

/** The editor says that its scale is gone, and only what the teacher can do about it. */
@OptIn(ExperimentalTestApi::class)
class EditorScaleDeletedTest {
    @Test
    fun `Without grades another scale can be chosen`() = onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = false)) {
        onNodeWithText(CHOOSE_ANOTHER).assertIsDisplayed()
        onNodeWithText(DUPLICATE_IT, substring = true).assertDoesNotExist()
        onNode(hasText("No grading scale") and isEnabled()).assertIsDisplayed()
    }

    @Test
    fun `With grades the scale is locked and only a duplicate helps`() = onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = true)) {
        onNodeWithText(LOCKED).assertIsDisplayed()
        onNodeWithText(CHOOSE_ANOTHER).assertDoesNotExist()
        onNodeWithText("Locked:", substring = true).assertDoesNotExist()
        onNodeWithText("No grading scale").assertIsNotEnabled()
    }

    @Test
    fun `A rubric with its scale says nothing about it`() = onBothLayouts(EditRubricPreviewData.state(isInUse = true)) {
        onNodeWithText("was deleted", substring = true).assertDoesNotExist()
        onNodeWithText("Locked:", substring = true).assertIsDisplayed()
    }

    private fun onBothLayouts(uiState: EditRubricUIState, check: ComposeUiTest.() -> Unit) = CriteriaTreeLayout.entries.forEach { layout ->
        runDesktopComposeUiTest(width = 400, height = 800) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    AppTheme {
                        Column {
                            EditRubricBasics(
                                uiState = uiState,
                                showsMenu = layout == CriteriaTreeLayout.Desktop,
                                isScalePickerOpen = false,
                                callbacks = EditRubricCallbacks(),
                            )
                        }
                    }
                }
            }
            waitForIdle()
            check()
        }
    }

    private companion object {
        const val CHOOSE_ANOTHER = "The grading scale of this rubric was deleted. Choose another one."
        const val DUPLICATE_IT = "duplicate the rubric"
        const val LOCKED =
            "The grading scale of this rubric was deleted, and grades already use it. To use another scale, duplicate the rubric."
    }
}
