package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_with_subs_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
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

    fun handleDeleteResult(result: DeleteResult) {
        state.collapsedIds = result.updatedCollapsedIds
        pendingUndoCriteria = result.updatedCriteria
        getLatestCallbacks().onCriteriaChange(result.updatedCriteria)

        undoSnackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        undoSnackbarJob = coroutineScope.launch {
            try {
                val snackbarResult = showUndoSnackbar(snackbarHostState, result.snapshot.target)
                if (snackbarResult == SnackbarResult.ActionPerformed) {
                    pendingUndoCriteria = null
                    applyUndoSnapshot(state, result.snapshot, getLatestCallbacks())
                }
            } finally {
                if (pendingUndoCriteria === result.updatedCriteria) {
                    pendingUndoCriteria = null
                }
            }
        }
    }
}

@Composable
internal fun TreeOverlaySnackbarHost(
    layout: CriteriaTreeLayout,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier
            .padding(16.dp)
            .then(
                if (layout == CriteriaTreeLayout.Desktop) {
                    Modifier.widthIn(max = 560.dp)
                } else {
                    Modifier.fillMaxWidth()
                },
            ),
    ) { snackbarData ->
        Snackbar(
            snackbarData = snackbarData,
            containerColor = colorScheme.inverseSurface,
            contentColor = colorScheme.inverseOnSurface,
            actionColor = colorScheme.inversePrimary,
        )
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

private suspend fun showUndoSnackbar(
    snackbarHostState: SnackbarHostState,
    target: CriterionDeleteTarget,
): SnackbarResult {
    val displayName = target.criterion.name.trim().ifEmpty {
        getString(Res.string.rubric_criteria_name_missing)
    }
    val message = if (target.isMain && target.subCriteriaCount > 0) {
        getPluralString(
            Res.plurals.rubric_criteria_deleted_with_subs_snackbar,
            target.subCriteriaCount,
            displayName,
            target.subCriteriaCount,
        )
    } else {
        getString(Res.string.rubric_criteria_deleted_snackbar, displayName)
    }
    return snackbarHostState.showSnackbar(
        message = message,
        actionLabel = getString(Res.string.rubric_criteria_undo),
        duration = SnackbarDuration.Long,
    )
}
