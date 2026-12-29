package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Names a grade after the [rubric] as it was while it had the criterion, null if that one is damaged. [scale] is null if it is
 * not stored. Pure.
 */
internal class LostGradeNames(private val rubric: Rubric?, scale: GradeScale?) {
    private val criterionNames: Map<String, String> = rubric?.allCriteria.orEmpty().associate { it.id to it.name }
    private val levels: ImmutableList<RubricLevel> = rubric?.let { levelsOf(it, scale) } ?: persistentListOf()

    /** Whether this version of the rubric has the criterion of [grade]. */
    fun knows(grade: SyncItem.CriterionGrade): Boolean = grade.criterionId in criterionNames

    fun nameGrade(grade: SyncItem.CriterionGrade, rubricId: String, evaluationName: String, studentName: String) = SetAsideGrade(
        grade = grade,
        rubricId = rubricId,
        rubricName = rubric?.name,
        evaluationName = evaluationName,
        studentName = studentName,
        criterionName = criterionNames[grade.criterionId],
        levelName = levels.firstOrNull { it.key == grade.levelKey }?.name,
        percent = RubricCalculator.leafValue(
            CriterionGrade(grade.evaluationId, grade.studentId, grade.criterionId, grade.levelKey, grade.exactPercent),
            levels,
        ),
        levelText = writtenText(grade),
    )

    private fun writtenText(grade: SyncItem.CriterionGrade): String? = rubric?.descriptors
        ?.firstOrNull { it.criterionId == grade.criterionId && it.levelKey == grade.levelKey && it.text.isNotBlank() }
        ?.text

    /** The copy too: the scale may be gone, or stored again without the level of the grade. */
    private fun levelsOf(rubric: Rubric, scale: GradeScale?): ImmutableList<RubricLevel> = when (val mode = rubric.levelMode) {
        is LevelMode.Custom -> Levels.forCustomLevels(mode.levels)
        LevelMode.OnePerGrade -> {
            val ofScale = scale?.let(Levels::forGradeScale).orEmpty()
            (ofScale + Levels.forCustomLevels(rubric.deletedScaleLevels)).toImmutableList()
        }
    }
}
