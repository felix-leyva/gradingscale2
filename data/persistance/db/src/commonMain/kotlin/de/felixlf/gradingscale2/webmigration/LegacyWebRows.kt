package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.store.StoredEvaluation
import kotlinx.collections.immutable.ImmutableList

/**
 * Everything to write, in stored order. [skippedItems] stay in localStorage only; [damagedItems] are copied but differ
 * from what is stored: no model can be built from them (their unknown JSON fields are dropped), or a value was replaced.
 */
internal data class LegacyWebRows(
    val gradeScales: ImmutableList<LegacyGradeScale>,
    val weightedGrades: ImmutableList<WeightedGrade>,
    val students: ImmutableList<Student>,
    val classes: ImmutableList<SchoolClass>,
    val rubrics: ImmutableList<LegacyRubric>,
    val evaluations: ImmutableList<StoredEvaluation>,
    val criterionGrades: ImmutableList<CriterionGrade>,
    val skippedItems: Int,
    val damagedItems: Int,
)
