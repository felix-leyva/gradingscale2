package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Grades exist only in their scale, so a rubric with one level per grade needs a copy of them when the scale goes: without
 * their order its texts could not be carried over to another scale. One rule for the teacher's deletion and for one that
 * arrives by sync.
 */
object DeletedScaleLevels {
    /**
     * [rubric] with a copy of the levels of [gradeScale], which replaces an older copy. Null if it does not have its levels
     * from there: own levels, another scale, or an older scale with the same id, whose texts are on other grades.
     */
    fun keepIn(rubric: Rubric, gradeScale: GradeScale): Rubric? = rubric
        .takeIf { hasLevelsOf(it, gradeScale) }
        ?.copy(deletedScaleLevels = Levels.copyOf(gradeScale))

    private fun hasLevelsOf(rubric: Rubric, gradeScale: GradeScale): Boolean =
        rubric.gradeScaleId == gradeScale.id &&
            rubric.levelMode == LevelMode.OnePerGrade &&
            RubricScaleRule.belongsTo(rubric, gradeScale)
}
