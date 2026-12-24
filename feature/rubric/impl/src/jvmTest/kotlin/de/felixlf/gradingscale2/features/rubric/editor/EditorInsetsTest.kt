package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertTrue

/** The navigation leaves the top and side insets to the editor: only the title's colour may lie under the bars. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class EditorInsetsTest {
    private val insets = object : PlatformWindowInsets {
        override val systemBars: PlatformInsets = PlatformInsets(left = 48, top = 24, right = 20)
    }

    @Test
    fun `On the phone arrow, content and snackbar stay clear of the bars`() = assertClear(CriteriaTreeLayout.Phone, width = 640)

    @Test
    fun `On the desktop arrow, content and snackbar stay clear of the bars`() = assertClear(CriteriaTreeLayout.Desktop, width = 900)

    private fun assertClear(layout: CriteriaTreeLayout, width: Int) = runDesktopComposeUiTest(width = width, height = 800) {
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                AppTheme {
                    val snackbarHostState = remember { SnackbarHostState() }
                    EditRubricContent(
                        uiState = EditRubricPreviewData.state(),
                        layout = layout,
                        isDescriptorMode = false,
                        isEditingDescriptors = false,
                        openCriterionId = null,
                        isScalePickerOpen = false,
                        canUseForEvaluation = true,
                        callbacks = EditRubricCallbacks(),
                        snackbarHostState = snackbarHostState,
                        treeState = remember { CriteriaTreeState() },
                    )
                    LaunchedEffect(Unit) { snackbarHostState.showSnackbar(MESSAGE) }
                }
            }
        }
        mainClock.advanceTimeBy(500)
        val arrow = onNodeWithContentDescription("Back to rubrics").getUnclippedBoundsInRoot()
        assertTrue(arrow.left >= 48.dp && arrow.top >= 24.dp, "The arrow is at $arrow")
        listOf("Rubric name", MESSAGE).forEach { text ->
            val left = onNodeWithText(text).getUnclippedBoundsInRoot().left
            assertTrue(left >= (48 + 16).dp, "$text starts at $left")
        }
    }

    private companion object {
        const val MESSAGE = "Couldn't save"
    }
}
