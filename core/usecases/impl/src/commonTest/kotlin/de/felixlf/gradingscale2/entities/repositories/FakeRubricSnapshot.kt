package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Evaluations keep their roster (ids + leftClass) in [Evaluation.students]; reads re-join current names from [students]
 * and [classes] like the real DAOs. Tests may seed evaluations directly without students/classes: the stored names
 * are then used as they are.
 */
internal data class FakeRubricSnapshot(
    val rubrics: ImmutableList<Rubric> = persistentListOf(),
    val evaluations: ImmutableList<Evaluation> = persistentListOf(),
    val grades: ImmutableList<CriterionGrade> = persistentListOf(),
    val students: ImmutableList<Student> = persistentListOf(),
    val classes: ImmutableList<SchoolClass> = persistentListOf(),
)
