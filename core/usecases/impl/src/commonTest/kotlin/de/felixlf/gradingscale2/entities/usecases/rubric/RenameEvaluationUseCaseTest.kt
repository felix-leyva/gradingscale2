package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Fixture: distractor e0 listed first, then e1 of the same class 9b with a graded leaver (Anna). */
class RenameEvaluationUseCaseTest {

    private val e0 = evaluation("e0", "class-9b", RosterStudent(jonas))
    private val e1 = evaluation("e1", "class-9b", RosterStudent(anna, leftClass = true), RosterStudent(jonas))

    private fun TestScope.seeded() = ClassesTestHarness(this).apply {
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

        assertEquals(listOf("renameEvaluation"), harness.state.writes)
        assertEquals(before.copy(evaluations = persistentListOf(e0, e1.copy(name = "Spanish oral exam II"))), harness.state.snapshot.value)
    }

    @Test
    fun rename_to_blank_is_stored_blank() = runTest {
        val harness = seeded()
        assertEquals(Some(Unit), harness.renameEvaluation("e1", "   "))
        assertEquals("", harness.storedEvaluation("e1").name)
    }

    /** Deleted after the dialog opened: None, and the evaluation is not created again. */
    @Test
    fun deleted_or_unknown_evaluation_is_None_and_stays_gone() = runTest {
        val harness = seeded()
        assertEquals(Some(Unit), harness.evaluationRepository.deleteEvaluation("e1"))
        val afterDelete = harness.state.snapshot.value

        assertEquals(None, harness.renameEvaluation("e1", "A"))
        assertEquals(None, harness.renameEvaluation("missing", "A"))

        assertSame(afterDelete, harness.state.snapshot.value)
        assertEquals(listOf("e0"), harness.state.snapshot.value.evaluations.map { it.id })
    }

    @Test
    fun failed_write_is_None_with_nothing_applied() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value
        harness.state.shouldFail = true
        assertEquals(None, harness.renameEvaluation("e1", "A"))
        assertEquals(listOf("renameEvaluation"), harness.state.writes)
        assertSame(before, harness.state.snapshot.value)
    }
}
