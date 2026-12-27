package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeleteClassUseCaseTest {

    private val club = schoolClass("class-club", "Club", zoe)
    private val nineB = schoolClass("class-9b", "9b", lena, anna)
    private val unused = schoolClass("class-old", "8a", mia, anna, lena, archived = true)

    private fun ClassesTestHarness.seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(zoe, lena, anna, mia),
            classes = persistentListOf(club, nineB, unused),
            evaluations = persistentListOf(
                evaluation("e0", club.id, RosterStudent(zoe)),
                evaluation("e1", nineB.id, RosterStudent(lena), RosterStudent(anna)),
                evaluation("e2", nineB.id, RosterStudent(lena), RosterStudent(anna)),
            ),
        )
    }

    private fun TestScope.seeded() = ClassesTestHarness(this).apply { seed() }

    @Test
    fun delete_class_refused_while_used() = runTest {
        val harness = seeded()

        assertEquals(Either.Left(DeleteClassError.UsedByEvaluations(2)), harness.deleteClass(nineB.id))
        assertEquals(Either.Left(DeleteClassError.UsedByEvaluations(1)), harness.deleteClass(club.id))
        assertEquals(nineB, harness.schoolClass(nineB.id))
        assertTrue(harness.state.writes.isEmpty())
    }

    @Test
    fun delete_unused_class_returns_it_and_keeps_students() = runTest {
        val harness = seeded()

        assertEquals(Either.Right(unused), harness.deleteClass(unused.id))

        assertNull(harness.schoolClass(unused.id))
        assertEquals(listOf(zoe, lena, anna, mia), harness.state.snapshot.value.students)
        assertEquals(listOf("deleteClass"), harness.state.writes)
    }

    @Test
    fun delete_unknown_or_failing_class() = runTest {
        val harness = seeded()
        assertEquals(Either.Left(DeleteClassError.NotFound), harness.deleteClass("missing"))
        assertTrue(harness.state.writes.isEmpty())

        harness.state.shouldFail = true
        assertEquals(Either.Left(DeleteClassError.WriteFailed), harness.deleteClass(unused.id))
        assertEquals(unused, harness.schoolClass(unused.id))
    }

    @Test
    fun evaluation_count_read_that_never_answers_is_NotFound_after_the_cap() = runTest {
        val harness = ClassesTestHarness(
            this,
            wrapEvaluations = { real ->
                object : EvaluationRepository by real {
                    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> = flow { awaitCancellation() }
                }
            },
        ).apply { seed() }

        val result = async { harness.deleteClass(unused.id) }
        advanceTimeBy(ReadCap.TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()

        assertEquals(Either.Left(DeleteClassError.NotFound), result.await())
        assertEquals(unused, harness.schoolClass(unused.id))
        assertTrue(harness.state.writes.isEmpty())
    }
}
