package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradeStudentDesktopContent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.tools.preview.PreviewRenderScope
import kotlin.test.Test
import kotlin.test.assertTrue

/** v2 18 "a level no longer exists" (#122). Renders only with `PREVIEW_OUTPUT_DIR` set. */
class LevelGonePreviewRenderTest {

    @Test
    fun renderLevelGone() {
        val rendered = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-122-level-gone") {
            listOf(false to "light", true to "dark").forEach { (dark, theme) ->
                screen("phone-$theme.png", 390, 844, dark) { Phone(GradingPreviewData.levelGone) }
                screen("desktop-$theme.png", 1440, 1040, dark) { Desktop(GradingPreviewData.levelGone) }
                screen("level-sheet-$theme.png", 390, 760, dark) { LevelSheet() }
                screen("calculation-sheet-$theme.png", 390, 560, dark) { CalculationSheet() }
            }
            screen("phone-320-font200.png", 320, 640, darkTheme = false, fontScale = 2f) { Phone(GradingPreviewData.levelGone) }
            screen("phone-320-font200-whole-list.png", 320, 2400, darkTheme = false, fontScale = 2f) {
                Phone(GradingPreviewData.levelGone)
            }
            screen("desktop-1000-font130.png", 1000, 900, darkTheme = false, fontScale = 1.3f) { Desktop(GradingPreviewData.levelGone) }
        }

        assertTrue(rendered.all { it.length() > 0L })
    }

    private fun PreviewRenderScope.screen(
        filename: String,
        widthDp: Int,
        heightDp: Int,
        darkTheme: Boolean,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        render(PreviewRenderConfig(filename, widthDp, heightDp, density = if (widthDp > 500) 1f else 2f, fontScale = fontScale)) {
            AppTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
    }

    @Composable
    private fun Phone(uiState: GradeStudentUIState) =
        GradeStudentPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, snackbarHostState = remember { SnackbarHostState() })

    @Composable
    private fun Desktop(uiState: GradeStudentUIState) =
        GradeStudentDesktopContent(
            uiState = uiState,
            onCommand = {},
            onBack = {},
            onExport = {},
            snackbarHostState = remember { SnackbarHostState() },
        )

    @Composable
    private fun LevelSheet() = Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingPreviewData.levelGoneSheet().levelSheet?.let {
            GradingLevelSheetContent(levelSheet = it, autoAdvance = true, onCommand = {})
        }
    }

    @Composable
    private fun CalculationSheet() = Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingCalculationSheetContent(uiState = GradingPreviewData.levelGone, onCommand = {})
    }
}
