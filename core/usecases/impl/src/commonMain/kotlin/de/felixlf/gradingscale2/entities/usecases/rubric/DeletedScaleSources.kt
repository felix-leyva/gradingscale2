package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DeletedScaleRestore
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

/** Everything that is still known about the scale of [rubric]. */
internal data class DeletedScaleSources(
    private val rubric: Rubric,
    private val rubrics: ImmutableList<Rubric>,
    private val shipped: ImmutableList<GradeScale>,
    private val gradedLevelKeys: ImmutableSet<String>,
) {
    fun rebuild(fallbackName: String): RestorableScale? =
        DeletedScaleRestore.scaleFor(rubric, siblings = rubrics, shipped, fallbackName, gradedLevelKeys)
}
