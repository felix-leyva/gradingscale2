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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The editor says that its scale is gone, and only what the teacher can do about it. */
@OptIn(ExperimentalTestApi::class)
class EditorScaleDeletedTest {
    private val commands = mutableListOf<EditRubricCommand>()

    @Test
    fun `Without grades another scale can be chosen`() = onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = false)) {
        onNodeWithText(CHOOSE_ANOTHER).assertIsDisplayed()
        onNodeWithText(DUPLICATE_IT, substring = true).assertDoesNotExist()
        onNode(hasText("No grading scale") and isEnabled()).assertIsDisplayed()
        onNodeWithText(RESTORE).assertDoesNotExist()
    }

    @Test
    fun `A known scale can be restored, named after the rubric`() = listOf(false, true).forEach { isInUse ->
        onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = isInUse, isRestorable = true)) {
            onNodeWithText("Restore it", substring = true).assertIsDisplayed()
            onNodeWithText(RESTORE).performClick()
            assertEquals(listOf<EditRubricCommand>(EditRubricCommand.RestoreScale("Restored scale (Oral exam, year 9)")), commands)
        }
    }

    @Test
    fun `Without a name of the rubric the restored scale has one`() =
        onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = true, isRestorable = true).copy(name = " ")) {
            onNodeWithText(RESTORE).performClick()
            assertEquals(listOf<EditRubricCommand>(EditRubricCommand.RestoreScale("Restored scale")), commands)
        }

    @Test
    fun `While the scale is restored the button waits`() =
        onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = true, isRestorable = true).copy(isBusy = true)) {
            onNodeWithText(RESTORE).assertIsNotEnabled()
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
        commands.clear()
        runDesktopComposeUiTest(width = 400, height = 800) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    AppTheme {
                        Column {
                            EditRubricBasics(
                                uiState = uiState,
                                showsMenu = layout == CriteriaTreeLayout.Desktop,
                                isScalePickerOpen = false,
                                callbacks = EditRubricCallbacks(onCommand = commands::add),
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
        const val RESTORE = "Restore the scale"
        const val CHOOSE_ANOTHER = "The grading scale of this rubric was deleted. Choose another one."
        const val DUPLICATE_IT = "duplicate the rubric"
        const val LOCKED =
            "The grading scale of this rubric was deleted, and grades already use it. To use another scale, duplicate the rubric."
    }
}
