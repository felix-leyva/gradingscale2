package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * §5.5: an evaluation uses its class's students and follows every later change of the class. Fixture: distractor class 9c
 * (Zoe) listed first, then 9b (Mia, Jonas, Anna, in that stored order).
 */
class EvaluationsFollowClassTest {

    private fun TestScope.seeded() = ClassesTestHarness(this).apply {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(zoe, anna, jonas, mia),
            classes = persistentListOf(schoolClass("class-9c", "9c", zoe), schoolClass("class-9b", "9b", mia, jonas, anna)),
        )
    }

    /** What "Start grading" does: a blank id, so the use case creates it. */
    private suspend fun ClassesTestHarness.createFor(classId: String): String =
        assertNotNull(upsertEvaluation(Evaluation(id = "", rubricId = "r1", name = "Oral exam", classId = classId)).getOrNull())

    private suspend fun ClassesTestHarness.results(evaluationId: String) = assertNotNull(getResults(evaluationId).first())

    private suspend fun ClassesTestHarness.statusOf(evaluationId: String, student: Student): StudentGradingStatus =
        StudentGradingStatus.of(assertNotNull(results(evaluationId).resultForStudent(student.id)).result)

    private suspend fun ClassesTestHarness.gradeCompletely(evaluationId: String, student: Student) = listOf("c1", "c2").forEach {
        assertTrue(gradeRepository.upsertCriterionGrade(grade(evaluationId, student, it)).isSome())
    }

    @Test
    fun evaluation_created_for_a_class_lists_exactly_its_students() = runTest {
        val harness = seeded()
        val distractorId = harness.createFor("class-9c")
        val id = harness.createFor("class-9b")

        assertEquals(listOf("gen-1", "gen-2"), listOf(distractorId, id))
        val evaluation = harness.results(id).evaluation
        assertEquals("9b", evaluation.className)
        assertEquals(listOf(mia, jonas, anna).map { RosterStudent(it) }, evaluation.students, "stored class order")
        assertEquals(listOf(RosterStudent(zoe)), harness.results(distractorId).evaluation.students)
    }

    @Test
    fun student_added_to_the_class_later_is_not_started() = runTest {
        val harness = seeded()
        val distractorId = harness.createFor("class-9c")
        val id = harness.createFor("class-9b")
        harness.gradeCompletely(id, mia)

        assertTrue(harness.addMembers("class-9b", emptyList(), listOf("Cem Aydin")).isSome())

        val added = harness.results(id).evaluation.students.last()
        assertEquals("Cem Aydin", added.student.name)
        assertEquals(StudentGradingStatus.NotStarted, harness.statusOf(id, added.student))
        assertIs<StudentGradingStatus.Complete>(harness.statusOf(id, mia))
        assertEquals(listOf(RosterStudent(zoe)), harness.results(distractorId).evaluation.students)
    }

    @Test
    fun graded_student_removed_from_the_class_keeps_grades_and_result() = runTest {
        val harness = seeded()
        val id = harness.createFor("class-9b")
        harness.gradeCompletely(id, mia)
        val gradesBefore = harness.state.snapshot.value.grades
        val statusBefore = assertIs<StudentGradingStatus.Complete>(harness.statusOf(id, mia))
        assertEquals("1", statusBefore.grade?.namedGrade)

        assertTrue(harness.removeMember("class-9b", mia.id).isSome())

        assertEquals(
            listOf(RosterStudent(mia, leftClass = true), RosterStudent(jonas), RosterStudent(anna)),
            harness.results(id).evaluation.students,
        )
        assertEquals(gradesBefore, harness.state.snapshot.value.grades)
        assertEquals(statusBefore, harness.statusOf(id, mia))
    }

    @Test
    fun ungraded_student_removed_from_the_class_is_gone() = runTest {
        val harness = seeded()
        val id = harness.createFor("class-9b")

        assertTrue(harness.removeMember("class-9b", jonas.id).isSome())

        assertEquals(listOf(RosterStudent(mia), RosterStudent(anna)), harness.results(id).evaluation.students)
        assertNull(harness.results(id).resultForStudent(jonas.id))
    }

    @Test
    fun renamed_class_and_student_show_up_in_the_evaluation() = runTest {
        val harness = seeded()
        val id = harness.createFor("class-9b")

        assertTrue(harness.renameClass("class-9b", "10b").isSome())
        assertTrue(harness.renameStudent(anna.id, "Anna Becker-Klein").isSome())

        val evaluation = harness.results(id).evaluation
        assertEquals("10b", evaluation.className)
        assertEquals(listOf("Mia Schulz", "Jonas Weber", "Anna Becker-Klein"), evaluation.students.map { it.student.name })
    }
}
