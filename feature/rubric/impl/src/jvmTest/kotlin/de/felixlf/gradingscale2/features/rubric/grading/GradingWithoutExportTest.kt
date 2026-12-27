package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopHeader
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test

/** Version 2.0 ships without export, so no button may offer it (#282). */
@OptIn(ExperimentalTestApi::class)
class GradingWithoutExportTest {
    @Test
    fun `The header of a graded student offers no export`() = runDesktopComposeUiTest(width = 1280, height = 400) {
        setContent {
            AppTheme { GradingDesktopHeader(uiState = GradingDesktopPreviewData.anna, onCommand = {}, onBack = {}) }
        }

        // The buttons beside which it stood are there, so the row is drawn.
        onNodeWithText("Swap axes").assertExists()
        onNodeWithText("Export").assertDoesNotExist()
    }
}
