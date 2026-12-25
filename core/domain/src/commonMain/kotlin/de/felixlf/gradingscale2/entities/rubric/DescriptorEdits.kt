package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.toPersistentList

/** Pure descriptor-edit rule (spec §5.5) shared by wizard and editor so both persist identical lists. */
object DescriptorEdits {
    /**
     * Sets the cell ([DescriptorEdit.criterionId], [DescriptorEdit.levelKey]) to [DescriptorEdit.text].
     *
     * All existing entries for that cell collapse into one at the first match's index (else appended), so a stale
     * duplicate cannot shadow the edit in [DescriptorResolver.resolve]. Text is stored verbatim. Blank text is kept,
     * not removed, which preserves the "intentionally empty" cell that [DescriptorMapper.mergeMappedDescriptors]
     * restores with the other texts of its criterion when a scale is switched back.
     *
     * Only leaf criteria carry descriptors and the UI only offers leaf cells, so any other id is a programmer error.
     */
    fun applyTo(rubric: Rubric, edit: DescriptorEdit): Rubric {
        require(edit.criterionId in rubric.leafCriterionIds) {
            "Descriptors belong to leaf criteria only; ${edit.criterionId} is not a leaf of rubric ${rubric.id}"
        }
        val updated = Descriptor(
            rubricId = rubric.id,
            criterionId = edit.criterionId,
            levelKey = edit.levelKey,
            text = edit.text,
        )
        val firstMatchIndex = rubric.descriptors.indexOfFirst { it.isCellOf(edit) }
        // Every match sits at or after the first one, so removing them all leaves that index pointing at the right slot.
        val withoutCell = rubric.descriptors.filterNot { it.isCellOf(edit) }.toPersistentList()
        val insertIndex = if (firstMatchIndex < 0) withoutCell.size else firstMatchIndex
        return rubric.copy(descriptors = withoutCell.add(insertIndex, updated))
    }

    private fun Descriptor.isCellOf(edit: DescriptorEdit): Boolean = criterionId == edit.criterionId && levelKey == edit.levelKey
}
