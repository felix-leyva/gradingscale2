package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import kotlin.test.Test
import kotlin.test.assertTrue

/** The editor gets its two panes from the width beside the navigation, whatever the window is. */
@OptIn(ExperimentalTestApi::class)
class EditorPanesTest {
    @Test
    fun `Two panes from 1152 dp beside the rail`() = runEditor(contentWidth = 1152.dp) {
        val name = onNode(hasSetTextAction() and hasText("Oral exam", substring = true)).getUnclippedBoundsInRoot()
        val descriptors = onNodeWithText("Level descriptors").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(descriptors.left > name.right, "$descriptors beside $name")
    }

    /** With six grades: narrower columns would break every longer word. */
    @Test
    fun `Beside the criteria the table starts at 1328 dp and is a list below`() {
        runEditor(contentWidth = 1328.dp) {
            onNodeWithText(EDIT_DESCRIPTORS).assertIsDisplayed()
            onAllNodes(LIST_ROW).assertCountEquals(0)
        }
        runEditor(contentWidth = 1327.dp) {
            onNodeWithText(EDIT_DESCRIPTORS).assertDoesNotExist()
            onNodeWithText("Level descriptors").assertIsDisplayed()
            onAllNodes(LIST_ROW).onFirst().performClick()
            waitForIdle()
            onNode(isDialog()).assertExists()
            onNodeWithText("Done").assertIsDisplayed()
        }
    }

    @Test
    fun `One pane at 1151 dp although the window has room for two`() = runEditor(contentWidth = 1151.dp) {
        onNode(hasScrollToKeyAction()).performScrollToKey("descriptors")
        onNodeWithText(EDIT_DESCRIPTORS).assertExists()
    }

    @Test
    fun `Phone layout at 839 dp and desktop at 840 dp`() {
        runEditor(contentWidth = 839.dp) { onNodeWithText(PHONE_ONLY).assertExists() }
        runEditor(contentWidth = 840.dp) { onNodeWithText(PHONE_ONLY).assertDoesNotExist() }
    }

    private fun runEditor(contentWidth: Dp, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = WINDOW_WIDTH, height = 1000) {
            setContent {
                CompositionLocalProvider(LocalContentWidth provides contentWidth) {
                    AppTheme {
                        EditRubricContent(
                            uiState = EditRubricPreviewData.state(),
                            layout = currentCriteriaTreeLayout(),
                            isDescriptorMode = false,
                            isEditingDescriptors = false,
                            openCriterionId = null,
                            isScalePickerOpen = false,
                            canUseForEvaluation = true,
                            callbacks = EditRubricCallbacks(),
                            snackbarHostState = remember { SnackbarHostState() },
                            treeState = remember { CriteriaTreeState() },
                            modifier = Modifier.requiredWidth(contentWidth),
                        )
                    }
                }
            }
            waitForIdle()
            block()
        }

    private companion object {
        const val WINDOW_WIDTH = 1400
        const val EDIT_DESCRIPTORS = "Edit descriptors"

        /** One criterion of the list that replaces a too narrow table. */
        val LIST_ROW = hasContentDescription("Edit level descriptors of", substring = true)

        /** The footer button's phone text; desktop says "Use for an evaluation". */
        const val PHONE_ONLY = "Use for evaluation"
    }
}
