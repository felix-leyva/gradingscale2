package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/** Effective scale = draft's id ∨ last selected (preferences) ∨ first; resolved per emission, never written back. */
internal object GradeScaleResolver {
    fun resolve(
        scales: ImmutableList<GradeScale>,
        draftScaleId: String,
        lastSelectedId: String?,
    ): GradeScale? = scales.firstOrNull { it.id == draftScaleId }
        ?: scales.firstOrNull { it.id == lastSelectedId }
        ?: scales.firstOrNull()
}
