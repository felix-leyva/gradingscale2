package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * Plan §6 fixture: German 1–6 scale, flat rubric with two leaf mains of 0.5 / 0.5, class 9b in order Anna (0.9, 0.854 →
 * 87.7 %, grade 2), Jonas (0.742 × 2 → 74.2 %, grade 3), Lena (0.88, — → 1 of 2 graded), Paul (not started) → 2 of 4 done.
 */
internal object EvaluationTestFixtures {
    const val EVALUATION_ID = "e1"

    val germanScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = listOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.50, "5" to 0.30, "6" to 0.0).map { (name, start) ->
            Grade(namedGrade = name, percentage = start, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-$name")
        }.toPersistentList(),
    )

    val rubric = Rubric(
        id = "r1",
        name = "Oral exam, year 9",
        gradeScaleId = "de",
        criteria = persistentListOf(Criterion("speaking", "Speaking", 0.5), Criterion("writing", "Writing", 0.5)),
    )

    val anna = Student("s1", "Anna Becker")
    val jonas = Student("s2", "Jonas Weber")
    val lena = Student("s3", "Lena Hoffmann")
    val paul = Student("s4", "Paul Schneider")

    val evaluation = Evaluation(
        id = EVALUATION_ID,
        rubricId = "r1",
        name = "Spanish oral exam",
        classId = "class-9b",
        className = "9b",
        students = rosterOf(anna, jonas, lena, paul),
    )

    fun rosterOf(vararg students: Student) = students.map(::RosterStudent).toPersistentList()

    fun grade(studentId: String, criterionId: String, exact: Double, evaluationId: String = EVALUATION_ID) =
        CriterionGrade(
            evaluationId = evaluationId,
            studentId = studentId,
            criterionId = criterionId,
            levelKey = "de-1",
            exactPercent = exact,
        )

    val classGrades: List<CriterionGrade> = listOf(
        grade("s1", "speaking", 0.9),
        grade("s1", "writing", 0.854),
        grade("s2", "speaking", 0.742),
        grade("s2", "writing", 0.742),
        grade("s3", "speaking", 0.88),
    )

    /** Real RubricCalculator results, as GetEvaluationResultsUseCase builds them, for [evaluation]'s students. */
    fun results(evaluation: Evaluation = this.evaluation, grades: List<CriterionGrade> = classGrades): EvaluationResults =
        EvaluationResults(
            evaluation = evaluation,
            rubric = rubric,
            gradeScale = germanScale,
            studentResults = evaluation.students.map { roster ->
                val student = roster.student
                val studentGrades = grades.filter { it.studentId == student.id }.map {
                    it.copy(
                        evaluationId = evaluation.id,
                    )
                }.toImmutableList()
                StudentEvaluationResult(student, studentGrades, RubricCalculator.calculate(rubric, germanScale, studentGrades))
            }.toImmutableList(),
        )
}
