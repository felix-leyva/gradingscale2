package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.minus
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.plus
import kotlinx.collections.immutable.toImmutableList

/**
 * Grades deleted by earlier saves in this editor session. Any save restores the ones whose criterion is a leaf again,
 * which makes the tree's Undo (same ids back) lossless without a separate Undo command. It is only touched inside the
 * auto-saver's serialised write, so it needs no lock of its own.
 */
internal data class RemovedGradesStash(
    val grades: PersistentMap<GradeKey, CriterionGrade> = persistentMapOf(),
) {
    fun restorableFor(leafCriterionIds: Set<String>): ImmutableList<CriterionGrade> =
        grades.values.filter { it.criterionId in leafCriterionIds }.toImmutableList()

    /**
     * Drops every grade in [attempted] (restored, or refused and dropped because retrying cannot fix it), then adds
     * [EditedRubricSave.removed]; on the same key the newly removed grade wins.
     */
    fun afterSave(attempted: ImmutableList<CriterionGrade>, save: EditedRubricSave): RemovedGradesStash = copy(
        grades = (grades - attempted.map(GradeKey::of)) + save.removed.associateBy(GradeKey::of),
    )
}
