package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** What a share holds. There is no place for classes, pupils or their grades. */
sealed interface SharedContent {
    val type: SharedType
    val scale: GradeScale

    data class Scale(override val scale: GradeScale) : SharedContent {
        override val type: SharedType = SharedType.GradeScales
    }

    /** A rubric is unusable without its scale, so it travels inside. */
    data class RubricWithScale(
        val rubric: Rubric,
        override val scale: GradeScale,
        val scaleShareId: ShareId? = null,
    ) : SharedContent {
        override val type: SharedType = SharedType.Rubrics
    }
}
