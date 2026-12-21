package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Fixture: Lena is a member of 9b and the club, graded in e1 (9b) and e3 (left 8a, archived), ungraded on e2's roster;
 * Anna's grades come first in e2 (distractor). Mia is ungraded everywhere.
 */
class StudentUseCasesTest {

    private val club = schoolClass("class-club", "Club", lena)
    private val eightA = schoolClass("class-8a", "8a", anna, archived = true)
    private val nineB = schoolClass("class-9b", "9b", anna, lena, mia)

    private fun ClassesTestHarness.seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(anna, lena, mia, zoe),
            classes = persistentListOf(club, eightA, nineB),
            evaluations = persistentListOf(
                evaluation("e1", nineB.id, RosterStudent(anna), RosterStudent(lena), RosterStudent(mia)),
                evaluation("e2", nineB.id, RosterStudent(anna), RosterStudent(lena), RosterStudent(mia)),
                evaluation("e3", eightA.id, RosterStudent(anna), RosterStudent(lena, leftClass = true)),
            ),
            grades = persistentListOf(grade("e2", anna), grade("e1", lena), grade("e1", lena, "c2"), grade("e3", lena)),
        )
    }

    private fun TestScope.seeded() = ClassesTestHarness(this).apply { seed() }

    @Test
    fun rename_student_everywhere_and_skip_unchanged() = runTest {
        val harness = seeded()

        assertEquals(Some(Unit), harness.renameStudent(lena.id, "Lena H. "))

        assertEquals("Lena H. ", harness.storedEvaluation("e3").students[1].student.name)
        assertEquals(listOf("upsertStudents"), harness.state.writes)
        assertEquals(Some(Unit), harness.renameStudent(lena.id, "Lena H. "))
        assertEquals(listOf("upsertStudents"), harness.state.writes, "unchanged → no write")
        assertEquals(None, harness.renameStudent("missing", "X"))

        harness.state.shouldFail = true
        assertEquals(None, harness.renameStudent(lena.id, "Other"))
        assertEquals("Lena H. ", harness.state.snapshot.value.students[1].name)
    }

    @Test
    fun delete_student_needs_confirmation_then_deletes() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value

        assertEquals(Either.Left(DeleteStudentError.NeedsConfirmation(2)), harness.deleteStudent(lena.id, confirmedGradedEvaluations = 0))
        assertEquals(Either.Left(DeleteStudentError.NeedsConfirmation(2)), harness.deleteStudent(lena.id, confirmedGradedEvaluations = 1))
        assertEquals(before, harness.state.snapshot.value)
        assertTrue(harness.state.writes.isEmpty())

        val deleted = assertNotNull(harness.deleteStudent(lena.id, confirmedGradedEvaluations = 2).getOrNull())
        assertEquals(2, deleted.gradedEvaluationCount)
        assertEquals(
            DeletedStudent(
                student = lena,
                classIds = persistentListOf("class-club", "class-9b"),
                rosterEntries = persistentListOf(
                    DeletedRosterEntry("e1", false),
                    DeletedRosterEntry("e2", false),
                    DeletedRosterEntry("e3", true),
                ),
                grades = persistentListOf(grade("e1", lena), grade("e1", lena, "c2"), grade("e3", lena)),
            ),
            deleted,
        )
        assertEquals(listOf(anna, mia, zoe), harness.state.snapshot.value.students)
        assertEquals(listOf(grade("e2", anna)), harness.state.snapshot.value.grades)
    }

    @Test
    fun delete_ungraded_unknown_and_failing_students() = runTest {
        val harness = seeded()
        assertEquals(mia, harness.deleteStudent(mia.id, confirmedGradedEvaluations = 0).getOrNull()?.student)
        assertEquals(zoe, harness.deleteStudent(zoe.id, confirmedGradedEvaluations = 0).getOrNull()?.student, "on no roster at all")
        assertEquals(Either.Left(DeleteStudentError.NotFound), harness.deleteStudent("missing", confirmedGradedEvaluations = 5))

        harness.state.shouldFail = true
        assertEquals(Either.Left(DeleteStudentError.WriteFailed), harness.deleteStudent(lena.id, confirmedGradedEvaluations = 2))
        assertEquals(listOf(anna, lena), harness.state.snapshot.value.students)
    }

    @Test
    fun delete_student_count_read_is_capped() = runTest {
        val harness = ClassesTestHarness(
            this,
            wrapGrades = { real ->
                object : CriterionGradeRepository by real {
                    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> =
                        flow { awaitCancellation() }
                }
            },
        ).apply { seed() }

        val result = async { harness.deleteStudent(lena.id, confirmedGradedEvaluations = 99) }
        advanceTimeBy(ReadCap.TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()

        assertEquals(Either.Left(DeleteStudentError.NotFound), result.await())
        assertTrue(harness.state.writes.isEmpty())
        assertTrue(lena in harness.state.snapshot.value.students)
    }

    @Test
    fun delete_and_restore_student_round_trip() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value

        harness.getStudentDetails(lena.id).test {
            val detailsBefore = assertNotNull(awaitItem())
            val deleted = assertNotNull(harness.deleteStudent(lena.id, confirmedGradedEvaluations = 2).getOrNull())
            awaitUntil { it == null }

            assertEquals(Some(Unit), harness.restoreStudent(deleted))

            assertEquals(detailsBefore, awaitUntil { it == detailsBefore })
            cancelAndIgnoreRemainingEvents()
        }
        val after = harness.state.snapshot.value
        assertEquals(before.classes.map { it.id to it.studentIds.toSet() }, after.classes.map { it.id to it.studentIds.toSet() })
        assertEquals(rosterSets(before.evaluations), rosterSets(after.evaluations))
        assertEquals(before.grades.toSet(), after.grades.toSet())
        assertEquals(listOf(anna, mia, zoe, lena), after.students, "appended (OQ-12 B)")
    }

    @Test
    fun restore_skips_what_no_longer_exists_and_refuses_an_existing_id() = runTest {
        val harness = seeded()
        val deleted = assertNotNull(harness.deleteStudent(lena.id, confirmedGradedEvaluations = 2).getOrNull())
        val withoutSpeaking = oralRubric.copy(criteria = persistentListOf(Criterion("c2", "Listening", 1.0)))
        harness.state.snapshot.value = harness.state.snapshot.value.copy(
            rubrics = persistentListOf(withoutSpeaking),
            classes = harness.state.snapshot.value.classes.filterNot { it.id == club.id }.let { persistentListOf(*it.toTypedArray()) },
            evaluations = persistentListOf(
                *harness.state.snapshot.value.evaluations.filterNot { it.id == "e2" }.toTypedArray(),
                Evaluation("e9", "r1", "Created since", nineB.id, students = persistentListOf(RosterStudent(anna), RosterStudent(mia))),
            ),
            grades = persistentListOf(*harness.state.snapshot.value.grades.filterNot { it.evaluationId == "e2" }.toTypedArray()),
        )

        assertEquals(Some(Unit), harness.restoreStudent(deleted))

        val after = harness.state.snapshot.value
        assertEquals(
            listOf("class-8a" to listOf("anna"), "class-9b" to listOf("anna", "mia", "lena")),
            after.classes.map {
                it.id to it.studentIds.toList()
            },
        )
        assertEquals(listOf(RosterStudent(anna), RosterStudent(mia), RosterStudent(lena)), harness.storedEvaluation("e1").students)
        assertEquals(listOf(RosterStudent(anna)), harness.storedEvaluation("e3").students, "its only grade was on c1")
        assertEquals(listOf(RosterStudent(anna), RosterStudent(mia), RosterStudent(lena)), harness.storedEvaluation("e9").students)
        assertEquals(listOf(grade("e1", lena, "c2")), after.grades, "c1 was removed from the rubric, e2 was deleted")

        assertEquals(None, harness.restoreStudent(deleted), "the id exists again")
        assertEquals(after, harness.state.snapshot.value)
    }

    private fun rosterSets(evaluations: List<Evaluation>) =
        evaluations.associate { evaluation -> evaluation.id to evaluation.students.toSet() }
}
