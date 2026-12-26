package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/**
 * Effective scale: the rubric's own one, else a proposal (last selected in the preferences, else the first). Null for an
 * own scale that was deleted, because another one would silently hide everything written for it.
 */
internal object GradeScaleResolver {
    /** [ownScaleCopy] is the last known state of the own scale, null when only its id is known. */
    fun resolve(
        scales: ImmutableList<GradeScale>,
        ownScaleId: String?,
        ownScaleCopy: GradeScale?,
        lastSelectedId: String?,
    ): GradeScale? = if (ownScaleId != null) {
        scales.firstOrNull { it.id == ownScaleId }?.takeUnless { it.replaces(ownScaleCopy) }
    } else {
        scales.firstOrNull { it.id == lastSelectedId } ?: scales.firstOrNull()
    }

    /**
     * In versions before #97, after all scales were deleted the shipped ones were created again with their old ids but new
     * grade ids. Descriptors belong to grade ids, so that is another scale; editing a scale keeps the ids of its grades.
     */
    private fun GradeScale.replaces(copy: GradeScale?): Boolean {
        if (copy == null || copy.grades.isEmpty()) return false
        val gradeIds = grades.map { it.uuid }.toSet()
        return copy.grades.none { it.uuid in gradeIds }
    }
}
