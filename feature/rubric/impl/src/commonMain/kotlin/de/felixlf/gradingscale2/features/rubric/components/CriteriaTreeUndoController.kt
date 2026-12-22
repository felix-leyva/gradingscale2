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

@Stable
internal class CriteriaTreeUndoController(
    private val state: CriteriaTreeState,
    private val snackbarHostState: SnackbarHostState,
    private val coroutineScope: CoroutineScope,
    private val getLatestCallbacks: () -> CriteriaTreeCallbacks,
) {
    private var undoSnackbarJob: Job? = null
    private var pendingUndoCriteria: PersistentList<Criterion>? = null

    fun dismissIfExternalEdit(criteria: PersistentList<Criterion>) {
        val pending = pendingUndoCriteria
        if (pending != null && criteria !== pending) {
            pendingUndoCriteria = null
            undoSnackbarJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    fun handleDeleteResult(result: DeleteResult) = changeWithUndo(
        updatedCriteria = result.updatedCriteria,
        updatedCollapsedIds = result.updatedCollapsedIds,
        resolveMessage = { deletedMessage(result.snapshot.target) },
        undo = { applyUndoSnapshot(state, result.snapshot, getLatestCallbacks()) },
    )

    fun handleSplitResult(result: SplitResult) = changeWithUndo(
        updatedCriteria = result.updatedCriteria,
        updatedCollapsedIds = result.updatedCollapsedIds,
        resolveMessage = { getString(Res.string.rubric_criteria_split_snackbar, displayNameOf(result.splitCriterion)) },
        undo = {
            state.collapsedIds = result.previousCollapsedIds
            getLatestCallbacks().onCriteriaChange(result.previousCriteria)
        },
    )

    private fun changeWithUndo(
        updatedCriteria: PersistentList<Criterion>,
        updatedCollapsedIds: PersistentSet<String>,
        resolveMessage: suspend () -> String,
        undo: () -> Unit,
    ) {
        state.collapsedIds = updatedCollapsedIds
        pendingUndoCriteria = updatedCriteria
        getLatestCallbacks().onCriteriaChange(updatedCriteria)

        undoSnackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        undoSnackbarJob = coroutineScope.launch {
            try {
                val snackbarResult = showUndoSnackbar(snackbarHostState, resolveMessage())
                if (snackbarResult == SnackbarResult.ActionPerformed) {
                    pendingUndoCriteria = null
                    undo()
                }
            } finally {
                if (pendingUndoCriteria === updatedCriteria) {
                    pendingUndoCriteria = null
                }
            }
        }
    }
}

private fun applyUndoSnapshot(
    state: CriteriaTreeState,
    snapshot: DeletedCriterionSnapshot,
    callbacks: CriteriaTreeCallbacks,
) {
    state.collapsedIds = snapshot.previousCollapsedIds
    val onUndo = callbacks.onUndoDelete
    if (onUndo != null) {
        onUndo(snapshot)
    } else {
        callbacks.onCriteriaChange(snapshot.previousCriteria)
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
