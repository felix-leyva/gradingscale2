package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_with_subs_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_split_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Offers Undo after a deletion or a split. [pending] outlives a tab change, this controller and its snackbar do not. */
@Stable
internal class CriteriaTreeUndoController(
    private val state: CriteriaTreeState,
    private val snackbarHostState: SnackbarHostState,
    private val coroutineScope: CoroutineScope,
    private val pending: PendingUndos,
    private val getLatestCallbacks: () -> CriteriaTreeCallbacks,
) {
    private var undoSnackbarJob: Job? = null

    fun dismissIfExternalEdit(criteria: PersistentList<Criterion>) {
        val undo = pending.criteria
        if (undo != null && criteria != undo.updated) dismiss()
    }

    /** For the screen that comes back: its snackbar went with it, before it had ended. */
    fun offerAgain() {
        pending.criteria?.let(::offer)
    }

    /** While the screen was hidden, grades can have been given that Undo would delete without a question. */
    fun dismissIfItDeletesGrades() {
        if (pending.criteria?.removesGradableCriteria == true) dismiss()
    }

    fun handleDeleteResult(result: DeleteResult) = changeWithUndo(
        updatedCollapsedIds = result.updatedCollapsedIds,
        undo = CriteriaUndo(result.updatedCriteria, result.snapshot.previousCriteria, result.snapshot.previousCollapsedIds) {
            deletedMessage(result.snapshot.target)
        },
    )

    fun handleSplitResult(result: SplitResult) = changeWithUndo(
        updatedCollapsedIds = result.updatedCollapsedIds,
        undo = CriteriaUndo(result.updatedCriteria, result.previousCriteria, result.previousCollapsedIds) {
            getString(Res.string.rubric_criteria_split_snackbar, displayNameOf(result.splitCriterion))
        },
    )

    private fun changeWithUndo(updatedCollapsedIds: PersistentSet<String>, undo: CriteriaUndo) {
        state.collapsedIds = updatedCollapsedIds
        pending.criteria = undo
        getLatestCallbacks().onCriteriaChange(undo.updated)

        undoSnackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        offer(undo)
    }

    /** Only our own message, also while it waits: the one that is showing can be of another screen. */
    fun dismiss() {
        pending.criteria = null
        undoSnackbarJob?.cancel()
    }

    /** When the screen goes away, the job is cancelled at showUndoSnackbar, and [undo] stays pending. */
    private fun offer(undo: CriteriaUndo) {
        undoSnackbarJob = coroutineScope.launch {
            val snackbarResult = showUndoSnackbar(snackbarHostState, undo.resolveMessage())
            if (pending.criteria === undo) pending.criteria = null
            if (snackbarResult == SnackbarResult.ActionPerformed) {
                state.collapsedIds = undo.previousCollapsedIds
                getLatestCallbacks().onCriteriaChange(undo.previous)
            }
        }
    }
}

private suspend fun displayNameOf(criterion: Criterion): String =
    criterion.name.trim().ifEmpty { getString(Res.string.rubric_criteria_name_missing) }

private suspend fun deletedMessage(target: CriterionDeleteTarget): String {
    val displayName = displayNameOf(target.criterion)
    return if (target.isMain && target.subCriteriaCount > 0) {
        getPluralString(
            Res.plurals.rubric_criteria_deleted_with_subs_snackbar,
            target.subCriteriaCount,
            displayName,
            target.subCriteriaCount,
        )
    } else {
        getString(Res.string.rubric_criteria_deleted_snackbar, displayName)
    }
}

private suspend fun showUndoSnackbar(
    snackbarHostState: SnackbarHostState,
    message: String,
): SnackbarResult = snackbarHostState.showSnackbar(
    message = message,
    actionLabel = getString(Res.string.rubric_criteria_undo),
    duration = SnackbarDuration.Long,
)
