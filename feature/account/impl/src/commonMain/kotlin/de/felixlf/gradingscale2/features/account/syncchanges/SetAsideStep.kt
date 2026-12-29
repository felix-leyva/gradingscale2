package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesCommand
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/**
 * The window while the set-aside grades are open: their list, or the question whether to delete them. A deletion names the
 * grades which the list showed, and goes back to it at once: what is left, or is new, stays to be asked about again.
 */
@Composable
internal fun SetAsideStep(
    setAside: SyncNotice.GradesSetAside,
    selection: SetAsideSelection,
    layout: AdaptiveLayout,
    contentPadding: PaddingValues,
    onCommand: (SyncChangesCommand) -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onKeep: () -> Unit,
) {
    if (selection.isAskingToDelete(setAside)) {
        SetAsideDeleteContent(
            gradeCount = setAside.grades.size,
            layout = layout,
            isConfirmEnabled = rememberIsConfirmArmed(),
            onConfirm = {
                selection.cancelDeletion()
                onCommand(SyncChangesCommand.DeleteGrades(setAside.id, setAside.grades.map { it.grade.key }.toSet()))
            },
            onCancel = selection::cancelDeletion,
        )
    } else {
        SetAsideContent(
            setAside = setAside,
            contentPadding = contentPadding,
            onOpenRubric = onOpenRubric,
            onKeep = onKeep,
            onDelete = { selection.askToDelete(setAside) },
        )
    }
}
