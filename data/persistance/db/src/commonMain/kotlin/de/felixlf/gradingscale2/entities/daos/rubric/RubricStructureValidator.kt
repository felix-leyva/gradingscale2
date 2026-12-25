package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Persistence-level identity checks shared by the SQL and KStore backends so both reject the same rubrics.
 *
 * Criterion and custom-level IDs become primary keys (and descriptor/grade references), so blank or
 * duplicated IDs would silently merge rows instead of failing like a constraint violation.
 */
internal object RubricStructureValidator {
    fun isValid(rubric: Rubric): Boolean =
        hasUniqueNonBlankIds(rubric.allCriteria.map { it.id }) && hasValidLevelIds(rubric)

    private fun hasValidLevelIds(rubric: Rubric): Boolean = when (val levelMode = rubric.levelMode) {
        LevelMode.OnePerGrade -> hasUniqueNonBlankIds(rubric.deletedScaleLevels.map { it.id })
        is LevelMode.Custom -> hasUniqueNonBlankIds(levelMode.levels.map { it.id })
    }

    private fun hasUniqueNonBlankIds(ids: List<String>): Boolean =
        ids.none { it.isBlank() } && ids.toSet().size == ids.size
}
