package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The results of an evaluation can be taken along from its page when there are any. */
@OptIn(ExperimentalTestApi::class)
class ExportResultsButtonTest {
    private var taps = 0

    @Test
    fun `The button asks for the window`() {
        onBothLayouts(EvaluationPreviewData.evaluation()) {
            assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(AdaptiveLayout.entries.size, taps)
    }

    @Test
    fun `Finished evaluations are exported too`() = onBothLayouts(EvaluationPreviewData.allDone) { assertExists() }

    @Test
    fun `Without a table there is no button`() = listOf(
        EvaluationPreviewData.evaluation(students = persistentListOf()),
        EvaluationPreviewData.unavailable,
        EvaluationPreviewData.evaluationMissing,
        EvaluationUIState(isLoading = true),
    ).forEach { uiState -> onBothLayouts(uiState) { assertDoesNotExist() } }

    private fun onBothLayouts(uiState: EvaluationUIState, check: SemanticsNodeInteraction.() -> Unit) =
        AdaptiveLayout.entries.forEach { layout ->
            runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Phone) 400 else 1000, height = 800) {
                setContent {
                    AppTheme {
                        EvaluationContent(
                            uiState = uiState,
                            layout = layout,
                            callbacks = EvaluationCallbacks(onExport = { taps++ }),
                            snackbarHostState = remember { SnackbarHostState() },
                        )
                    }
                }
                waitForIdle()
                onNodeWithContentDescription("Export results").check()
            }
        }
}
