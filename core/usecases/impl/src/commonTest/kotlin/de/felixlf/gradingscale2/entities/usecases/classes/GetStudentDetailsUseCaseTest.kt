package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.toPointedGrade
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.noScaleRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GetStudentDetailsUseCaseTest {

    private val club = schoolClass("class-club", "Spanish club", lena)
    private val eightA = schoolClass("class-8a", "8a", anna, archived = true)
    private val nineB = schoolClass("class-9b", "9b", anna, lena)
    private val tenA = schoolClass("class-10a", "10a", anna)

    private fun seed(harness: ClassesTestHarness) {
        harness.state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric, noScaleRubric),
            students = persistentListOf(anna, lena, zoe),
            classes = persistentListOf(club, eightA, nineB, tenA),
            evaluations = persistentListOf(
                evaluation("e0", tenA.id, RosterStudent(anna)),
                evaluation("e1", nineB.id, RosterStudent(anna), RosterStudent(lena)),
                evaluation("e2", nineB.id, RosterStudent(anna), RosterStudent(lena)),
                evaluation("e3", eightA.id, RosterStudent(anna), RosterStudent(lena, leftClass = true)),
                evaluation("e4", nineB.id, RosterStudent(anna), RosterStudent(lena), rubricId = noScaleRubric.id),
            ),
            grades = persistentListOf(
                grade("e0", anna),
                grade("e1", lena),
                grade("e1", lena, "c2"),
                grade("e2", anna),
                grade("e2", anna, "c2"),
                grade("e3", lena),
            ),
        )
    }

    @Test
    fun student_details_evaluations_and_grade_count() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)

        harness.getStudentDetails(lena.id).test {
            val details = assertNotNull(awaitItem())
            assertEquals(lena, details.student)
            assertEquals(listOf(ClassRef("class-9b", "9b", false), ClassRef("class-club", "Spanish club", false)), details.classes)
            assertEquals(listOf("e1", "e2", "e3", "e4"), details.evaluations.map { it.evaluationId })
            assertEquals(2, details.gradedEvaluationCount)

            val (complete, notStarted, leaver, noScale) = details.evaluations
            assertEquals(
                StudentEvaluationSummary(
                    evaluationId = "e1",
                    evaluationName = "Evaluation e1",
                    classId = "class-9b",
                    className = "9b",
                    rubricName = "Oral exam, year 9",
                    leftClass = false,
                    hasGrades = true,
                    status = StudentGradingStatus.Complete(0.95, ClassesTestHarness.germanScale.grades[0].toPointedGrade(100.0)),
                    gradeScale = ClassesTestHarness.germanScale,
                ),
                complete,
            )
            assertEquals(StudentGradingStatus.NotStarted, notStarted.status)
            assertEquals(false, notStarted.hasGrades)
            assertEquals(false, notStarted.leftClass)
            assertEquals(StudentGradingStatus.InProgress(gradedCount = 1, totalCount = 2), leaver.status)
            assertEquals(true, leaver.leftClass)
            assertEquals(true, leaver.hasGrades)
            assertEquals("8a", leaver.className)
            assertEquals("Essay", noScale.rubricName)
            assertNull(noScale.status)
            assertNull(noScale.gradeScale)
            assertEquals(false, noScale.hasGrades)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun student_details_skip_evaluation_left_without_grades() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)
        harness.state.snapshot.update { current ->
            current.copy(
                evaluations = persistentListOf(
                    evaluation("ungraded-leaver", nineB.id, RosterStudent(anna), RosterStudent(lena, leftClass = true)),
                    evaluation("graded-leaver", nineB.id, RosterStudent(lena, leftClass = true)),
                    evaluation("unknown-leaver", nineB.id, RosterStudent(lena, leftClass = true), rubricId = noScaleRubric.id),
                    evaluation("ungraded-member", nineB.id, RosterStudent(lena)),
                ),
                grades = persistentListOf(grade("ungraded-leaver", anna), grade("graded-leaver", lena)),
            )
        }

        harness.getStudentDetails(lena.id).test {
            val details = assertNotNull(awaitItem())
            assertEquals(listOf("graded-leaver", "unknown-leaver", "ungraded-member"), details.evaluations.map { it.evaluationId })
            assertEquals(1, details.gradedEvaluationCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun unknown_student_is_null_and_a_deleted_student_emits_null() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)
        harness.getStudentDetails("missing").test {
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        harness.getStudentDetails(zoe.id).test {
            assertNotNull(awaitItem())
            assertEquals(true, harness.deleteStudent(zoe.id, confirmedGradedEvaluations = 0).isRight())
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun student_in_no_class_and_no_evaluation_emits() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)

        harness.getStudentDetails(zoe.id).test {
            assertEquals(StudentDetails(zoe, persistentListOf(), persistentListOf()), awaitItem())
            assertEquals(0, StudentDetails(zoe, persistentListOf(), persistentListOf()).gradedEvaluationCount)

            assertEquals(true, harness.addMembers(tenA.id, listOf(zoe.id), emptyList()).isSome())
            val joined = assertNotNull(awaitUntil { it?.evaluations?.isNotEmpty() == true && it.classes.isNotEmpty() })
            assertEquals(listOf(ClassRef("class-10a", "10a", false)), joined.classes)
            val summary = joined.evaluations.single()
            assertEquals("e0", summary.evaluationId)
            assertIs<StudentGradingStatus.NotStarted>(summary.status)
            assertEquals(0, joined.gradedEvaluationCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun a_damaged_grade_makes_the_status_unreadable() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)
        harness.state.snapshot.update { current ->
            current.copy(grades = (current.grades + grade("e2", lena, "c2").copy(exactPercent = -0.5)).toImmutableList())
        }

        harness.getStudentDetails(lena.id).test {
            val details = assertNotNull(awaitItem())
            val damaged = details.evaluations.single { it.evaluationId == "e2" }
            assertEquals(StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 0, totalCount = 2), damaged.status)
            assertEquals(true, damaged.hasGrades)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
