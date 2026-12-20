package de.felixlf.gradingscale2.entities.features.rubric.students

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.rubric.EvaluationEditor
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EditEvaluationUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EvaluationWriterTest {

    /** In-memory stored evaluation behind the fake use cases. */
    private var stored: Evaluation? = evaluation
    private val log = mutableListOf<String>()
    private val editGates = ArrayDeque<CompletableDeferred<Unit>>()
    private var editDelayMillis = 0L
    private var editFails = false
    private var deleteFails = false
    private var failures = 0
    private var generated = 0

    private val editEvaluation = EditEvaluationUseCase { id, edit ->
        val current = stored?.takeIf { it.id == id }
        if (current == null) {
            log += "edit:none"
            return@EditEvaluationUseCase None
        }
        editGates.removeFirstOrNull()?.await()
        delay(editDelayMillis)
        if (editFails) {
            log += "edit:failed"
            return@EditEvaluationUseCase None
        }
        stored = EvaluationEditor.apply(current, edit) { "gen-${++generated}" }
        log += "edit:${edit::class.simpleName}"
        Some(Unit)
    }

    private val deleteEvaluation = DeleteEvaluationUseCase { id ->
        if (deleteFails || stored?.id != id) {
            log += "delete:failed"
            None
        } else {
            stored = null
            log += "delete"
            Some(Unit)
        }
    }

    private fun createSut() = EvaluationWriter(EVALUATION_ID, editEvaluation, deleteEvaluation) { failures++ }

    private val addMia = EvaluationEdit.AddStudents(persistentListOf("Mia Koch"))

    @Test
    fun writer_deleteQueuedBehindGatedEdit_staysDeleted() = runTest {
        val sut = createSut()
        val gate = CompletableDeferred<Unit>().also(editGates::addLast)
        val edit = async { sut.edit(addMia) }
        runCurrent()
        val delete = async { sut.delete() }
        runCurrent()
        assertTrue(log.isEmpty(), "delete must wait for the edit's lock")

        gate.complete(Unit)
        assertTrue(edit.await())
        assertTrue(delete.await())
        assertEquals(listOf("edit:AddStudents", "delete"), log)
        assertNull(stored)
        assertEquals(0, failures)
    }

    @Test
    fun writer_editQueuedAfterOwnDelete_writesNothingAndReportsNothing() = runTest {
        val sut = createSut()
        assertTrue(sut.delete())
        assertFalse(sut.edit(addMia))
        assertEquals(listOf("delete"), log)
        assertNull(stored)
        assertEquals(0, failures)
    }

    @Test
    fun writer_queuedEditSurvivesCancellationOfItsCaller() = runTest {
        val sut = createSut()
        val gate = CompletableDeferred<Unit>().also(editGates::addLast)
        launch { sut.edit(addMia) }
        runCurrent()
        val callerScope = CoroutineScope(coroutineContext + Job())
        callerScope.launch { sut.edit(EvaluationEdit.RenameStudent("s1", "Anna Becker-Klein")) }
        runCurrent()
        callerScope.cancel()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("edit:AddStudents", "edit:RenameStudent"), log)
        assertEquals("Anna Becker-Klein", stored?.students?.first()?.name)
        assertEquals("Mia Koch", stored?.students?.last()?.name)
    }

    @Test
    fun writer_failedEdit_reportsOnce_andKeepsTheLockUsable() = runTest {
        val sut = createSut()
        editFails = true
        assertFalse(sut.edit(addMia))
        assertEquals(1, failures)
        editFails = false
        assertTrue(sut.edit(addMia))
        assertEquals(1, failures)
        assertEquals(listOf("edit:failed", "edit:AddStudents"), log)
    }

    @Test
    fun writer_refusedBeforeWrite_writesNothingAndReportsNothing() = runTest {
        val sut = createSut()
        var checked = false
        val written = sut.edit(addMia) {
            checked = true
            false
        }
        assertFalse(written)
        assertTrue(checked)
        assertTrue(log.isEmpty())
        assertEquals(0, failures)
        assertEquals(evaluation, stored)
    }

    @Test
    fun writer_slowWritePastTheReadLimit_isStillWritten() = runTest {
        val sut = createSut()
        editDelayMillis = EvaluationWriter.READ_TIMEOUT_MILLIS * 2
        val slow = async { sut.edit(addMia) { true } }
        advanceTimeBy(EvaluationWriter.READ_TIMEOUT_MILLIS + 1)
        runCurrent()
        assertFalse(slow.isCompleted)
        assertEquals(0, failures)

        assertTrue(slow.await())
        assertEquals(listOf("edit:AddStudents"), log)
        assertEquals(0, failures)
    }

    @Test
    fun writer_hangingFreshRead_timesOutAsFailedWrite_andReleasesTheLock() = runTest {
        val sut = createSut()
        val hanging = async { sut.edit(addMia) { awaitCancellation() } }
        advanceTimeBy(EvaluationWriter.READ_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(hanging.isCompleted)
        assertEquals(0, failures)

        advanceTimeBy(2)
        runCurrent()
        assertFalse(hanging.await())
        assertEquals(1, failures)
        assertTrue(log.isEmpty())

        assertTrue(sut.edit(addMia))
        assertEquals(1, failures)
    }

    @Test
    fun writer_failedDelete_keepsEditing() = runTest {
        val sut = createSut()
        deleteFails = true
        assertFalse(sut.delete())
        assertTrue(sut.edit(addMia))
        assertEquals(listOf("delete:failed", "edit:AddStudents"), log)
        assertEquals(0, failures)
    }
}
