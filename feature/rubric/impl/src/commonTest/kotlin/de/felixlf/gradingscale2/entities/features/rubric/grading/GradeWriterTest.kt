package de.felixlf.gradingscale2.entities.features.rubric.grading

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.grade
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GradeWriterTest {
    private val store = FakeGradingStore()
    private var failures = 0
    private val writer = GradeWriter(store.set, store.clear, { store.results.value }) { failures++ }

    private val conj = GradeTarget(LENA, "conj")
    private val conjThree = grade(LENA, "conj", "de-3")
    private val conjFour = grade(LENA, "conj", "de-4")

    private fun TestScope.write(target: GradeTarget, expected: CriterionGrade?): PendingGrade =
        writer.begin(EVALUATION_ID, target, expected).also { write -> launch { writer.commit(write) } }

    private fun phaseOf(target: GradeTarget) = writer.pending.value[target]?.phase

    @Test
    fun writer_launchedWritesRunInLaunchOrder() = runTest {
        write(conj, conjThree)
        val clear = write(conj, null)
        assertEquals(clear, writer.pending.value[conj])
        runCurrent()
        assertEquals(listOf(conjThree), store.setCalls)
        assertEquals(listOf(conj), store.clearCalls)
        assertTrue(store.grades.value.none { it.studentId == LENA && it.criterionId == "conj" })
        // The clear is observed at completion: nothing is left pending.
        assertTrue(writer.pending.value.isEmpty())
    }

    @Test
    fun writer_beginPutsInFlightBeforeAnyCoroutineRuns() = runTest {
        val write = write(conj, conjThree)
        assertEquals(PendingGrade(EVALUATION_ID, conj, conjThree, PendingGradePhase.InFlight, 1), write)
        assertEquals(PendingGradePhase.InFlight, phaseOf(conj))
        assertTrue(store.setCalls.isEmpty())
        assertEquals(2, writer.begin(EVALUATION_ID, conj, conjFour).writeId)
    }

    @Test
    fun writer_written_isKeptUntilPruneSeesIt() = runTest {
        store.reflectWrites = false
        write(conj, conjThree)
        runCurrent()
        assertEquals(PendingGradePhase.Written, phaseOf(conj))
        writer.prune(store.results.value!!)
        assertEquals(PendingGradePhase.Written, phaseOf(conj))
        store.emit()
        writer.prune(store.results.value!!)
        assertNull(phaseOf(conj))
        assertEquals(0, failures)
    }

    @Test
    fun writer_noOpWrite_isRemovedAtCompletion() = runTest {
        store.reflectWrites = false
        val emitted = store.results.value
        write(GradeTarget(LENA, "range"), grade(LENA, "range", "de-1"))
        runCurrent()
        assertTrue(writer.pending.value.isEmpty())
        assertEquals(emitted, store.results.value)
    }

    @Test
    fun writer_supersededCompletion_changesNothing() = runTest {
        val first = store.gate()
        val second = store.gate()
        write(conj, conjThree)
        val newer = write(conj, conjFour)
        runCurrent()
        first.complete(None)
        runCurrent()
        assertEquals(newer, writer.pending.value[conj])
        assertEquals(0, failures)
        second.complete(Some(Unit))
        runCurrent()
        assertTrue(writer.pending.value.isEmpty())
        assertEquals(conjFour, store.grades.value.single { it.studentId == LENA && it.criterionId == "conj" })
    }

    @Test
    fun writer_supersededSetByClear_staysTheClear() = runTest {
        val first = store.gate()
        val second = store.gate()
        write(conj, conjThree)
        val clear = write(conj, null)
        runCurrent()
        first.complete(Some(Unit))
        runCurrent()
        assertEquals(clear, writer.pending.value[conj])
        second.complete(Some(Unit))
        runCurrent()
        assertTrue(writer.pending.value.isEmpty())
    }

    @Test
    fun writer_failure_reportsOncePerStreak() = runTest {
        store.outcome = None
        write(conj, conjThree)
        runCurrent()
        write(GradeTarget(LENA, "structure"), grade(LENA, "structure", "de-2"))
        runCurrent()
        assertEquals(PendingGradePhase.Failed, phaseOf(conj))
        assertEquals(1, failures)
        store.outcome = Some(Unit)
        write(GradeTarget(ANNA, "range"), grade(ANNA, "range", "de-1"))
        runCurrent()
        store.outcome = None
        write(conj, conjFour)
        runCurrent()
        assertEquals(2, failures)
    }

    @Test
    fun writer_laterSuccessOfTheStudent_clearsItsFailures() = runTest {
        store.outcome = None
        write(conj, conjThree)
        write(GradeTarget(ANNA, "range"), grade(ANNA, "range", "de-5"))
        runCurrent()
        store.outcome = Some(Unit)
        // A no-op write (Lena's Range is already de-1) clears Lena's failure too, but not Anna's.
        write(GradeTarget(LENA, "range"), grade(LENA, "range", "de-1"))
        runCurrent()
        assertNull(phaseOf(conj))
        assertEquals(PendingGradePhase.Failed, phaseOf(GradeTarget(ANNA, "range")))
    }

    @Test
    fun writer_prune_dropsDeletedLeavesAndRemovedStudents() = runTest {
        val gate = store.gate()
        write(conj, conjThree)
        store.outcome = None
        write(GradeTarget(ANNA, "range"), grade(ANNA, "range", "de-5"))
        runCurrent()
        val rubric = GradingTestFixtures.rubric
        // Grammar loses its sub-criteria: Conjugation is no longer a leaf.
        val criteria = rubric.criteria.map { if (it.id == "grammar") it.copy(subCriteria = persistentListOf()) else it }
        val withoutConj = rubric.copy(criteria = criteria.toPersistentList())
        val withoutAnna = GradingTestFixtures.evaluation.copy(students = GradingTestFixtures.evaluation.students.removingAt(0))
        writer.prune(GradingTestFixtures.results(rubric = withoutConj, evaluation = withoutAnna))
        assertTrue(writer.pending.value.isEmpty())
        gate.complete(Some(Unit))
    }

    @Test
    fun writer_reset_ignoresLateCompletions() = runTest {
        val gate = store.gate()
        store.outcome = None
        write(conj, conjThree)
        runCurrent()
        writer.reset()
        gate.complete(None)
        runCurrent()
        assertTrue(writer.pending.value.isEmpty())
        assertEquals(0, failures)
    }

    @Test
    fun writer_cancelledCaller_stillCompletes() = runTest {
        val gate = store.gate()
        val caller = CoroutineScope(coroutineContext + Job())
        val write = writer.begin(EVALUATION_ID, conj, conjThree)
        caller.launch { writer.commit(write) }
        runCurrent()
        caller.cancel()
        gate.complete(Some(Unit))
        runCurrent()
        assertEquals(conjThree, store.grades.value.single { it.studentId == LENA && it.criterionId == "conj" })
        assertTrue(writer.pending.value.isEmpty())
    }
}
