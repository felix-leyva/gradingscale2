package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Plan §6 roster in a storage order that mixes members and leavers: Anna is complete, Lena (left) complete, Mia (left) in
 * progress, Ben left without a grade, the other members are not started. Usable with both rubrics of the rubric tests.
 */
internal object RosterTestFixtures {
    const val ANNA = "anna"
    const val EMRE = "emre"
    const val MAX_2 = "max2"
    const val MAX_10 = "max10"
    const val PAUL = "paul"
    const val LENA = "lena"
    const val MIA = "mia"
    const val BEN = "ben"

    val roster: PersistentList<RosterStudent> = persistentListOf(
        RosterStudent(Student(PAUL, "Paul Schneider")),
        RosterStudent(Student(MIA, "Mia Koch"), leftClass = true),
        RosterStudent(Student(EMRE, "emre Yilmaz")),
        RosterStudent(Student(BEN, "Ben Wolf"), leftClass = true),
        RosterStudent(Student(ANNA, "Anna Becker")),
        RosterStudent(Student(MAX_10, "Max 10")),
        RosterStudent(Student(MAX_2, "Max 2")),
        RosterStudent(Student(LENA, "Lena Hoffmann"), leftClass = true),
    )

    /** Members A–Z, then the leavers with grades A–Z. */
    val listedIds = listOf(ANNA, EMRE, MAX_2, MAX_10, PAUL, LENA, MIA)
    val listedIdsWithBen = listOf(ANNA, EMRE, MAX_2, MAX_10, PAUL, BEN, LENA, MIA)

    val evaluation: Evaluation = EvaluationTestFixtures.evaluation.copy(students = roster)

    /** Only Ben is stored: hidden, so the evaluation has no students to show. */
    val onlyHiddenLeaver: Evaluation = evaluation.copy(students = roster.filter { it.student.id == BEN }.toPersistentList())

    /** On EvaluationTestFixtures' rubric with two criteria. */
    val grades: List<CriterionGrade> = listOf(
        EvaluationTestFixtures.grade(ANNA, "speaking", 0.9),
        EvaluationTestFixtures.grade(ANNA, "writing", 0.9),
        EvaluationTestFixtures.grade(LENA, "speaking", 0.7),
        EvaluationTestFixtures.grade(LENA, "writing", 0.7),
        EvaluationTestFixtures.grade(MIA, "speaking", 0.8),
    )

    /** The same picture on GradingTestFixtures' board rubric with six criteria. */
    val boardGrades: List<CriterionGrade> = GradingTestFixtures.annaGrades.map { it.copy(studentId = ANNA) } +
        GradingTestFixtures.jonasGrades.map { it.copy(studentId = LENA) } +
        GradingTestFixtures.grade(MIA, "conj", "de-2")

    fun results(evaluation: Evaluation = this.evaluation, grades: List<CriterionGrade> = this.grades) =
        EvaluationTestFixtures.results(evaluation, grades)
}
