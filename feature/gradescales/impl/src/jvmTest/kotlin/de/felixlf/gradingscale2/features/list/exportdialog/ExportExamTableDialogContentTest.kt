package de.felixlf.gradingscale2.features.list.exportdialog

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.export.ExportExamTableUIState
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExportExamTableDialogContentTest {
    private val loaded = ExportExamTablePreviewParameterProvider().values.first()
    private val taps = mutableListOf<String>()

    private fun onBothLayouts(uiState: ExportExamTableUIState, check: ComposeUiTest.() -> Unit) = AdaptiveLayout.entries.forEach { layout ->
        taps.clear()
        runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Phone) 400 else 760, height = 900) {
            setContent {
                AppTheme {
                    ExportExamTableDialogContent(
                        uiState = uiState,
                        layout = layout,
                        onTogglePercentage = { taps += PERCENTAGE },
                        onToggleRange = { taps += RANGE },
                        onToggleSortDescending = { taps += ORDER },
                        onCopyWord = { taps += WORD },
                        onCopyTsv = { taps += TEXT },
                        onSaveFile = { taps += SAVE },
                        onDismiss = { taps += CLOSE },
                    )
                }
            }
            waitForIdle()
            check()
        }
    }

    @Test
    fun everyOptionAndEveryWayOutIsThere() = onBothLayouts(loaded) {
        val all = listOf(PERCENTAGE, RANGE, ORDER, WORD, TEXT, SAVE, CLOSE)
        all.forEach { onNodeWithText(it).performScrollTo().performClick() }

        assertEquals(all, taps)
    }

    @Test
    fun whileTheSystemAsksForAPlace_onlyCloseIsLeft() = onBothLayouts(loaded.copy(isSaving = true)) {
        listOf(WORD, TEXT, SAVE).forEach { onNodeWithText(it).assertIsNotEnabled() }
        onNodeWithText(CLOSE).assertIsEnabled()
    }

    @Test
    fun aFailureIsTold_andSavingCanBeTriedAgain() =
        onBothLayouts(loaded.copy(saveFailure = ExportSaveResult.Stopped(ExportSaveStop.NoSpace))) {
            onNodeWithText("Not enough free space.", substring = true).assertExists()
            onNodeWithText(SAVE).assertIsEnabled()
        }

    private companion object {
        const val PERCENTAGE = "Include percentage"
        const val RANGE = "Show as range"
        const val ORDER = "Highest grade first"
        const val WORD = "Copy for Word / Docs"
        const val TEXT = "Copy as Text / TSV"
        const val SAVE = "Save file for Excel (CSV)"
        const val CLOSE = "Close"
    }
}
