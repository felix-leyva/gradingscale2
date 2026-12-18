package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown

/**
 * Resolved highlight. Resolving against the breakdown drops stale ids (criterion deleted while the pie is
 * open), so the UI never highlights something that is gone.
 */
@Immutable
internal data class GradeShareSelection(val selected: CriterionShare?) {

    /** Selected main ⇒ it and its own subs stay emphasised; selected sub ⇒ only that sub (OQ-4). */
    fun isEmphasized(share: CriterionShare): Boolean = when (selected) {
        null -> true
        is CriterionShare.Main -> share.id == selected.id || (share is CriterionShare.Sub && share.parentId == selected.id)
        is CriterionShare.Sub -> share.id == selected.id
    }

    /** Tapping the selected slice again, the hole, or outside the pie clears the highlight (OQ-4). */
    fun toggle(tappedId: String?): String? = tappedId?.takeIf { it != selected?.id }

    companion object {
        val None: GradeShareSelection = GradeShareSelection(selected = null)

        fun resolve(breakdown: GradeShareBreakdown, selectedId: String?): GradeShareSelection =
            GradeShareSelection(selected = breakdown.shareById(selectedId))
    }
}
