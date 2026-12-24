package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState

/** Which tap opens which overlay; an edit that would delete grades asks first, any other one is made at once. */
internal fun editorOverlayCallbacks(uiState: EditRubricUIState, openOverlay: (EditorOverlay) -> Unit) = EditRubricCallbacks(
    onWeightClick = { openOverlay(EditorOverlay.Weights(it)) },
    onPieClick = { openOverlay(EditorOverlay.SharePie) },
    confirmDelete = { target, proceed ->
        uiState.deleteImpactFor(target.criterion.id)?.let { openOverlay(EditorOverlay.ConfirmDelete(target, it, proceed)) } ?: proceed()
    },
    confirmSplit = { split, proceed ->
        val impact = uiState.deleteImpactFor(split.criterion.id)
        if (impact != null) openOverlay(EditorOverlay.ConfirmSplit(split, impact, proceed))
        impact != null
    },
)
