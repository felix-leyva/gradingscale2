package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSheet

/** Board: the sheets stop 24 dp below the top so the screen behind stays recognisable. */
private val SHEET_TOP_INSET = 24.dp

/**
 * The window host of the phone sheets: one ModalBottomSheet for [GradeStudentUIState.sheet] (a level sheet whose leaf
 * was deleted shows none). Scrim, drag and system back all send CloseSheet. Auto-advance keeps the same window and
 * swaps the body. Windows do not render in previews: the three bodies have their own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradingSheets(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
) {
    val sheet = uiState.sheet ?: return
    val levelSheet = uiState.levelSheet
    if (sheet is GradingSheet.Level && levelSheet == null) return
    ModalBottomSheet(
        onDismissRequest = { onCommand(GradeStudentCommand.CloseSheet) },
        modifier = Modifier.padding(top = SHEET_TOP_INSET),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    ) {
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
