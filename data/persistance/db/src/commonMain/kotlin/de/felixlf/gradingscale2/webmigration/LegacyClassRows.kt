package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.StoredEvaluation

/** The classes half of the rubric document: students, classes, evaluations with rosters, grades. */
internal data class LegacyClassRows(
    val students: LegacyFiltered<Student>,
    val classes: LegacyFiltered<SchoolClass>,
    val evaluations: LegacyFiltered<StoredEvaluation>,
    val criterionGrades: LegacyFiltered<CriterionGrade>,
)
