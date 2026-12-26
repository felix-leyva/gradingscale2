package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList

/** The fields of a rubric that define its levels, so that [RubricThreeWayMerge] never takes them from different devices. */
internal data class RubricLevelsPart(
    val gradeScaleId: String,
    val levelMode: LevelMode,
    val deletedScaleLevels: PersistentList<CustomLevel>,
) {
    companion object {
        fun of(rubric: Rubric): RubricLevelsPart =
            RubricLevelsPart(rubric.gradeScaleId, rubric.levelMode, rubric.deletedScaleLevels)
    }
}
