package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/** How the working copy goes on after a [CombinedRubric]. "edited" is the working copy as the editor would save it. */
internal object IntakeRule {
    /**
     * A save leaves out what the draft only remembers: custom levels while each grade is a level, and texts of levels or
     * criteria that are not there now. It stays remembered, unless the levels themselves are other ones.
     * While the scale is deleted nothing is left out, so the texts of a criterion that is not graded in [edited] are still in it
     * and must not count as handled, or the Undo of a deletion would bring the criterion back without them.
     */
    fun draftOf(draft: RubricDraft, edited: Rubric, merged: Rubric): RubricDraft {
        if (hasOtherLevels(edited, merged)) return RubricDraft.fromRubric(merged)
        val gradedHere = edited.descriptors.filter { it.criterionId in edited.leafCriterionIds }
        val knownCells = (gradedHere + merged.descriptors).map { it.cell() }.toSet()
        val remembered = draft.rubric.descriptors.filterNot { it.cell() in knownCells }
        return draft.copy(rubric = merged.copy(descriptors = (merged.descriptors + remembered).toPersistentList()))
    }

    /**
     * What the teacher is told. The copy that a deleted scale leaves in the rubric is no news about the levels: they are the
     * same, and the editor says by itself that the scale is gone.
     */
    fun partsToTell(edited: Rubric, combined: CombinedRubric): ImmutableSet<RubricPart> = combined.report.taken
        .filter { it != RubricPart.Levels || hasOtherLevels(edited, combined.merged) }
        .toImmutableSet()

    private fun hasOtherLevels(edited: Rubric, merged: Rubric): Boolean =
        edited.gradeScaleId != merged.gradeScaleId || edited.levelMode != merged.levelMode

    private fun Descriptor.cell() = DescriptorCell(criterionId, levelKey)
}
