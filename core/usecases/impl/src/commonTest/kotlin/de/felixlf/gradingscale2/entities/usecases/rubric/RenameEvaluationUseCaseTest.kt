package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/** Fixture: distractor e0 listed first, then e1 of the same class 9b with a graded leaver (Anna). */
class RenameEvaluationUseCaseTest {

    private val e0 = evaluation("e0", "class-9b", RosterStudent(jonas))
    private val e1 = evaluation("e1", "class-9b", RosterStudent(anna, leftClass = true), RosterStudent(jonas))

    private fun TestScope.seeded(wrap: (EvaluationRepository) -> EvaluationRepository = { it }) = ClassesTestHarness(this, wrap).apply {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(anna, jonas),
            classes = persistentListOf(schoolClass("class-9b", "9b", jonas)),
            evaluations = persistentListOf(e0, e1),
            grades = persistentListOf(grade("e1", anna), grade("e1", jonas)),
        )
    }

    @Test
    fun rename_trims_and_changes_nothing_but_the_name() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value

        assertEquals(Some(Unit), harness.renameEvaluation("e1", "  Spanish oral exam II "))

        assertEquals(listOf("upsertEvaluation"), harness.state.writes)
        assertEquals(before.copy(evaluations = persistentListOf(e0, e1.copy(name = "Spanish oral exam II"))), harness.state.snapshot.value)
    }

    @Test
    fun rename_to_blank_is_stored_blank() = runTest {
        val harness = seeded()
        assertEquals(Some(Unit), harness.renameEvaluation("e1", "   "))
        assertEquals("", harness.storedEvaluation("e1").name)
    }

    @Test
    fun unchanged_name_writes_nothing() = runTest {
        val harness = seeded()
        harness.state.shouldFail = true // a write would fail: Some proves none was attempted
        assertEquals(Some(Unit), harness.renameEvaluation("e1", " Evaluation e1 "))
        assertEquals(emptyList(), harness.state.writes)
    }

    @Test
    fun missing_evaluation_or_failed_write_is_None_with_nothing_applied() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value
        assertEquals(None, harness.renameEvaluation("missing", "A"))
        assertEquals(emptyList(), harness.state.writes)

        harness.state.shouldFail = true
        assertEquals(None, harness.renameEvaluation("e1", "A"))
        assertEquals(listOf("upsertEvaluation"), harness.state.writes)
        assertSame(before, harness.state.snapshot.value)
    }

    @Test
    fun read_that_never_answers_is_None_after_the_read_limit() = runTest {
        val harness = seeded { real ->
            object : EvaluationRepository by real {
                override fun getEvaluationById(id: String): Flow<Evaluation?> = flow { awaitCancellation() }
            }
        }
        val result = async { harness.renameEvaluation("e1", "A") }
        advanceTimeBy(RenameEvaluationUseCase.READ_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(None, result.await())
        assertEquals(emptyList(), harness.state.writes)
    }

    @Test
    fun slow_write_past_the_read_limit_is_still_Some() = runTest {
        val harness = seeded { real ->
            object : EvaluationRepository by real {
                override suspend fun upsertEvaluation(evaluation: Evaluation): Option<String> {
                    delay(RenameEvaluationUseCase.READ_TIMEOUT_MILLIS * 2)
                    return real.upsertEvaluation(evaluation)
                }
            }
        }
        assertEquals(Some(Unit), harness.renameEvaluation("e1", "A"))
        assertEquals("A", harness.storedEvaluation("e1").name)
        assertEquals(RenameEvaluationUseCase.READ_TIMEOUT_MILLIS * 2, testScheduler.currentTime)
    }
}
