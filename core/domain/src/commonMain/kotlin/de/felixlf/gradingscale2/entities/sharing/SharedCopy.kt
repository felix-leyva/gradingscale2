package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** Everything one import writes. */
data class SharedCopy(
    val scale: CopyScale,
    /** Null for a shared grade scale. */
    val rubric: Rubric?,
    val origin: ShareOrigin,
) {
    val type: SharedType = if (rubric == null) SharedType.GradeScales else SharedType.Rubrics
    val itemId: String = rubric?.id ?: scale.scaleId
}
