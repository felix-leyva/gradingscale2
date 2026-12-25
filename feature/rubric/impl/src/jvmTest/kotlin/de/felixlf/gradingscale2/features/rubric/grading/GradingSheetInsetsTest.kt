package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSheet
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WINDOW_WIDTH = 640
private const val WINDOW_HEIGHT = 320
private const val STATUS_BAR = 24
private const val SYSTEM_BUTTONS = 48

/** The system buttons take the taps on a phone on its side: with × under them a tap left the app. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class GradingSheetInsetsTest {
    private val sheets = listOf(
        GradingPreviewData.levelSheet("conj"),
        GradingPreviewData.state("s3", GradingSheet.Students),
        GradingPreviewData.state("s3", GradingSheet.Calculation),
    )

    @Test
    fun `With the buttons on the right the × and all controls of a grading sheet lie beside them`() = sheets.forEach { uiState ->
        runSheet(uiState, PlatformInsets(top = STATUS_BAR, right = SYSTEM_BUTTONS)) {
            assertControlsBetween(left = 0, right = WINDOW_WIDTH - SYSTEM_BUTTONS)
        }
    }

    @Test
    fun `With the buttons on the left all controls of a grading sheet lie beside them`() = sheets.forEach { uiState ->
        runSheet(uiState, PlatformInsets(left = SYSTEM_BUTTONS, top = STATUS_BAR)) {
            assertControlsBetween(left = SYSTEM_BUTTONS, right = WINDOW_WIDTH)
        }
    }

    private fun runSheet(uiState: GradeStudentUIState, buttons: PlatformInsets, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = WINDOW_WIDTH, height = WINDOW_HEIGHT) {
            val insets = object : PlatformWindowInsets {
                override val statusBars = PlatformInsets(top = STATUS_BAR)
                override val systemBars = buttons
            }
            setContent {
                CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f, fontScale = 2f)) {
                    AppTheme { GradingSheets(uiState = uiState, onCommand = {}) }
                }
            }
            waitForIdle()
            check()
        }

    /** Only controls in the sheet: the scrim is clickable too, but fills the window. */
    private fun ComposeUiTest.assertControlsBetween(left: Int, right: Int) {
        val isInSheet = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        onNode(hasContentDescription("Close") and hasClickAction() and isInSheet).assertIsDisplayed()
        // Not boundsInRoot: that is empty for a control the sheet still has to scroll to.
        val controls = onAllNodes(hasClickAction() and isInSheet).fetchSemanticsNodes().map { Rect(it.positionInRoot, it.size.toSize()) }
        assertTrue(controls.size > 1, "Only × was found")
        assertEquals(emptyList(), controls.filter { it.left < left || it.right > right })
    }
}
