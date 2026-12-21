package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSheet
import de.felixlf.gradingscale2.features.rubric.components.RubricModalBottomSheet

/**
 * The window host of the phone sheets: one ModalBottomSheet for [GradeStudentUIState.sheet] (a level sheet whose leaf
 * was deleted shows none). Scrim, drag and system back all send CloseSheet. Auto-advance keeps the same window and
 * swaps the body. Windows do not render in previews: the three bodies have their own.
 */
@Composable
internal fun GradingSheets(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
) {
    val sheet = uiState.sheet ?: return
    val levelSheet = uiState.levelSheet
    if (sheet is GradingSheet.Level && levelSheet == null) return
    RubricModalBottomSheet(onDismissRequest = { onCommand(GradeStudentCommand.CloseSheet) }) {
        when (sheet) {
            is GradingSheet.Level -> levelSheet?.let {
                GradingLevelSheetContent(
                    levelSheet = it,
                    autoAdvance = uiState.autoAdvance,
                    onCommand = onCommand,
                    modifier = Modifier.imePadding(),
                )
            }
            GradingSheet.Students -> GradingStudentSheetContent(uiState = uiState, onCommand = onCommand)
            GradingSheet.Calculation -> GradingCalculationSheetContent(uiState = uiState, onCommand = onCommand)
        }
    }
}
