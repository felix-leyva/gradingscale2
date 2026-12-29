package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import kotlinx.collections.immutable.ImmutableList

/** Nothing stores the name of a level, so it is looked up in what still knows the key. */
internal object GradingLevelGoneNoteBuilder {
    /** [result] must be calculated from [grades]. Null while no level is gone. */
    fun build(
        rubric: Rubric,
        result: RubricResult,
        grades: ImmutableList<CriterionGrade>,
        storedScales: ImmutableList<GradeScale>,
    ): GradingLevelGoneNote? {
        val goneCriterionIds = result.mainCriteria.flatMap { it.leaves }.filter { it.isLevelGone }.map { it.criterionId }.toSet()
        if (goneCriterionIds.isEmpty()) return null
        val goneKeys = grades.filter { it.criterionId in goneCriterionIds }.map { it.levelKey }.toSet()
        return GradingLevelGoneNote(
            levelName = goneKeys.singleOrNull()?.let { levelName(it, rubric, storedScales) },
            gradeCount = goneCriterionIds.size,
        )
    }

    /**
     * By grade id only, in the stored scales and in the copy of a deleted one. A custom level id ("L1") matches no grade
     * and is not looked up in other rubrics: it is the same in every one and would name a wrong level.
     */
    private fun levelName(gradeId: String, rubric: Rubric, storedScales: ImmutableList<GradeScale>): String? =
        storedScales.flatMap { it.grades }.firstOrNull { it.uuid == gradeId }?.namedGrade
            ?: rubric.deletedScaleLevels.firstOrNull { it.id == gradeId }?.name
}
