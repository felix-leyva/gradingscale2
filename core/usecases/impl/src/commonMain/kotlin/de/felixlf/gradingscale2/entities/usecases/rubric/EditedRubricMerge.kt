package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeReport
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** What becomes of the editor's copy, saved or still open, when the stored rubric may hold changes that the editor never saw. */
internal object EditedRubricMerge {
    private val NOTHING_NEW = RubricMergeReport(taken = persistentSetOf(), overruled = persistentSetOf())

    /**
     * As long as storage holds [base], [edited] is written as it is: nothing has to be combined, and the merge would bring
     * back a text that the editor dropped if it is on a level that no version can name.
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
    ): Rubric = combineAndReport(base, edited, stored, scales).merged

    /**
     * [combine] with what it took from [stored]. The report compares what was merged, so an old copy of levels is no news.
     * [beforeTyping]: see [CombineWithStoredRubricUseCase]. A save needs none, what it writes is unsaved.
     */
    fun combineAndReport(
        base: Rubric,
        edited: Rubric,
        stored: Rubric,
        scales: ImmutableList<GradeScale>,
        beforeTyping: Rubric = base,
    ): CombinedRubric {
        if (stored.holdsSameContentAs(base)) return CombinedRubric(stored, merged = edited, report = NOTHING_NEW)
        val storedScale = existingScaleOf(stored, scales)
        val comparableBase = base.asMeantByEditor(scales)
        val comparableStored = if (storedScale != null && !stored.hasLevelsCopyOf(storedScale)) stored.withoutLevelsCopy() else stored
        val merged = RubricThreeWayMerge.merge(
            base = beforeTyping.asMeantByEditor(scales),
            local = edited,
            server = comparableStored,
            gradeScales = scales,
        )
        return CombinedRubric(
            stored = stored,
            merged = merged,
            report = RubricMergeReport.of(comparableBase, local = edited, server = comparableStored, merged = merged, gradeScales = scales),
        )
    }

    private fun Rubric.asMeantByEditor(scales: ImmutableList<GradeScale>): Rubric =
        if (existingScaleOf(this, scales) != null) withoutLevelsCopy() else this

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
