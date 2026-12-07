package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor

/**
 * Identifies a criterion within a specific rubric when grouping or preserving descriptors.
 */
internal data class CriterionScope(
    private val rubricId: String,
    private val criterionId: String,
) {
    companion object {
        fun from(descriptor: Descriptor): CriterionScope = CriterionScope(
            rubricId = descriptor.rubricId,
            criterionId = descriptor.criterionId,
        )
    }
}
