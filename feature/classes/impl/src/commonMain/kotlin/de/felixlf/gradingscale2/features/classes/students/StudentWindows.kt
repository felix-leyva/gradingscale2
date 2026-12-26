package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppModalBottomSheet

/**
 * The windows of All students, driven by the UIModel's state (no overlay state of its own). Phone: the student sheet,
 * whose body swaps to the delete confirmation (canvas); dismissing the confirmation returns to the student, dismissing
 * the student closes the sheet. The sheet is keyed by what it shows, because a dismissed ModalBottomSheet stays
 * hidden: after Cancel by scrim / Back a fresh sheet opens on the student again. Desktop: only the confirmation dialog
 * (480 dp, canvas); the student itself is the side panel.
 * [snackbarHost] is drawn over the lower edge of the student in the phone sheet, whose window hides the screen's host; a
 * caller that fills it must not host snackbars itself while the sheet is open. Not over the confirmation, where it would
 * cover both buttons: a snackbar waits there until the student or the screen is back.
 */
@Composable
internal fun StudentWindows(
    student: SelectedStudentState?,
    layout: AdaptiveLayout,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onCommand: (AllStudentsCommand) -> Unit,
    snackbarHost: @Composable () -> Unit = {},
) {
    student ?: return
    val confirmation = student.deleteConfirmation
    val cancelDelete = { onCommand(AllStudentsCommand.CancelDelete) }
    val confirmBody: @Composable () -> Unit = {
        confirmation?.let {
            DeleteStudentConfirm(
                confirmation = it,
                layout = layout,
                isDeleting = student.isDeleting,
                onConfirm = { onCommand(AllStudentsCommand.ConfirmDelete) },
                onCancel = cancelDelete,
            )
        }
    }
    when (layout) {
        AdaptiveLayout.Desktop -> if (confirmation != null) {
            AdaptiveModal(
                layout,
                cancelDelete,
                maxWidth = DIALOG_WIDTH,
                content = confirmBody,
            )
        }
        AdaptiveLayout.Phone -> key(student.studentId, confirmation != null) {
            val close = { onCommand(AllStudentsCommand.Select(null)) }
            AppModalBottomSheet(onDismissRequest = if (confirmation != null) cancelDelete else close) {
                if (confirmation != null) {
                    confirmBody()
                } else {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        StudentDetailsContent(
                            student = student,
                            layout = layout,
                            isAddToExpanded = isAddToExpanded,
                            onToggleAddTo = onToggleAddTo,
                            onCommand = onCommand,
                            onClose = close,
                        )
                        snackbarHost()
                    }
                }
            }
        }
    }
}

private val DIALOG_WIDTH = 480.dp
