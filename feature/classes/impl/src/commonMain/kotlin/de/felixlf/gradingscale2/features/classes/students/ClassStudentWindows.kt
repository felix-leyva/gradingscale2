package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/**
 * The student opened from a class (#403): a sheet or a dialog, both with [snackbarHost] inside, so the host of the class
 * must be silent while a student is selected. Which student is open is the UIModel's selection, never a second state here;
 * this holds only the "Add to a class" expansion, reset for each student as in All students.
 */
@Composable
internal fun ClassStudentWindows(
    uiState: AllStudentsUIState,
    layout: AdaptiveLayout,
    onCommand: (AllStudentsCommand) -> Unit,
    snackbarHost: @Composable () -> Unit,
) {
    var isAddToExpanded by rememberSaveable(uiState.selectedStudentId) { mutableStateOf(false) }
    StudentWindows(
        student = uiState.selected,
        layout = layout,
        isAddToExpanded = isAddToExpanded,
        onToggleAddTo = { isAddToExpanded = !isAddToExpanded },
        onCommand = onCommand,
        snackbarHost = snackbarHost,
        showsStudentDialog = true,
    )
}
