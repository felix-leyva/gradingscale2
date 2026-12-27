package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator

/** Applied before publishing and after reading, because anyone can write a payload past this app. Also asked by the share form. */
object SharedContentValidator {
    fun problem(content: SharedContent): ShareProblem? = when {
        !isValid(content.scale) -> ShareProblem.Scale
        content is SharedContent.RubricWithScale && !isValid(content.rubric, content.scale) -> ShareProblem.Rubric
        else -> null
    }

    private fun isValid(scale: GradeScale): Boolean {
        val gradeIds = scale.grades.map { it.uuid }
        return gradeIds.isNotEmpty() && gradeIds.none { it.isBlank() } && gradeIds.toSet().size == gradeIds.size
    }

    private fun isValid(rubric: Rubric, scale: GradeScale): Boolean =
        !rubric.isDraft &&
            rubric.criteria.isNotEmpty() &&
            rubric.gradeScaleId == scale.id &&
            rubric.deletedScaleLevels.isEmpty() &&
            RubricStructureValidator.isValid(rubric) &&
            hasValidLevels(rubric, scale) &&
            RubricScaleRule.belongsTo(rubric, scale)

    private fun hasValidLevels(rubric: Rubric, scale: GradeScale): Boolean = when (val levelMode = rubric.levelMode) {
        LevelMode.OnePerGrade -> true
        is LevelMode.Custom -> Levels.validateCustomLevels(levelMode.levels, scale).isValid
    }
}
