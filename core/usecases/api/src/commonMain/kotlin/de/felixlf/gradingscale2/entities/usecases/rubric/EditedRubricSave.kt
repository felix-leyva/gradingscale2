package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.ImmutableList

/**
 * Outcome of a written edit. [removed] = grades this write deleted (the caller keeps them for Undo).
 * [notRestored] = grades of the requested restore whose re-insert was refused, e.g. their evaluation was deleted or the
 * student is no longer enrolled, or the write failed; the caller drops them, because retrying cannot fix them.
 */
data class EditedRubricSave(
    val removed: ImmutableList<CriterionGrade>,
    val notRestored: ImmutableList<CriterionGrade>,
)
