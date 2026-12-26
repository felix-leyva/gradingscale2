package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What the editor's save writes, when the stored rubric may hold changes that the editor never saw. */
internal object EditedRubricMerge {
    /**
     * As long as storage holds [base], [edited] is written as it is: nothing has to be combined, and the merge would keep
     * texts that the editor dropped when it does not know the old levels.
     *
     * Otherwise both older versions are first brought to what the editor means by them, or a kept copy of deleted levels
     * would count as a change of the levels and drop texts. [base]: the editor's working copy never has a copy while the
     * scale exists. [stored]: a copy with other grades than the existing scale belongs to an earlier scale of that id,
     * while one with the same grades stays, because the deletion of the scale stores it just before it deletes.
     */
    fun combine(
        base: Rubric,
        edited: Rubric,
        stored: Rubric,
        scales: ImmutableList<GradeScale>,
    ): Rubric {
        if (stored.holdsSameContentAs(base)) return edited
        val baseScale = existingScaleOf(base, scales)
        val storedScale = existingScaleOf(stored, scales)
        return RubricThreeWayMerge.merge(
            base = if (baseScale != null) base.withoutLevelsCopy() else base,
            local = edited,
            server = if (storedScale != null && !stored.hasLevelsCopyOf(storedScale)) stored.withoutLevelsCopy() else stored,
            gradeScales = scales,
        )
    }

    /** The order of the descriptors says nothing, and texts of criteria that are not graded are never stored. */
    private fun Rubric.holdsSameContentAs(other: Rubric): Boolean =
        copy(descriptors = persistentListOf()) == other.copy(descriptors = persistentListOf()) &&
            gradedDescriptors() == other.gradedDescriptors()

    private fun Rubric.gradedDescriptors(): Set<Descriptor> = descriptors.filter { it.criterionId in leafCriterionIds }.toSet()

    private fun existingScaleOf(rubric: Rubric, scales: ImmutableList<GradeScale>): GradeScale? = scales
        .firstOrNull { it.id == rubric.gradeScaleId }
        ?.takeIf { RubricScaleRule.belongsTo(rubric, it) }

    private fun Rubric.hasLevelsCopyOf(scale: GradeScale): Boolean =
        deletedScaleLevels.map { it.id }.toSet() == scale.grades.map { it.uuid }.toSet()

    private fun Rubric.withoutLevelsCopy(): Rubric = copy(deletedScaleLevels = persistentListOf())
}
