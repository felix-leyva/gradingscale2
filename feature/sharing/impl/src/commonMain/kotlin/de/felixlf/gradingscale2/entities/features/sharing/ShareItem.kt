package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric as StoredRubric

/** The item as it is stored now. */
internal sealed interface ShareItem {
    val name: String

    data class Scale(val scale: GradeScale) : ShareItem {
        override val name: String = scale.gradeScaleName
    }

    /** [scale] is null when the rubric's scale no longer exists. */
    data class Rubric(val rubric: StoredRubric, val scale: GradeScale?) : ShareItem {
        override val name: String = rubric.name
    }
}
