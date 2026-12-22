package de.felixlf.gradingscale2.entities.features.rubric.students

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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
    private val renameGates = ArrayDeque<CompletableDeferred<Unit>>()
    private var renameFails = false
    private var deleteFails = false
    private var failures = 0

    /** Like the upsert behind it, a rename that read before a delete would bring the evaluation back. */
    private val renameEvaluation = RenameEvaluationUseCase { id, name ->
        val read = stored?.takeIf { it.id == id }
        renameGates.removeFirstOrNull()?.await()
        if (renameFails || read == null) {
            log += "rename:failed"
            None
        } else {
            stored = read.copy(name = name)
            log += "rename:$name"
            Some(Unit)
        }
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

    private fun createSut() = EvaluationWriter(EVALUATION_ID, renameEvaluation, deleteEvaluation) { failures++ }

    @Test
    fun writer_deleteQueuedBehindGatedRename_staysDeleted() = runTest {
        val sut = createSut()
        val gate = CompletableDeferred<Unit>().also(renameGates::addLast)
        val rename = async { sut.rename("A") }
        runCurrent()
        val delete = async { sut.delete() }
        runCurrent()
        assertTrue(log.isEmpty(), "delete must wait for the rename's lock")

        gate.complete(Unit)
        assertTrue(rename.await())
        assertTrue(delete.await())
        assertEquals(listOf("rename:A", "delete"), log)
        assertNull(stored)
        assertEquals(0, failures)
    }

    @Test
    fun writer_renameAfterOwnDelete_writesNothingAndReportsNothing() = runTest {
        val sut = createSut()
        assertTrue(sut.delete())
        assertFalse(sut.rename("A"))
        assertEquals(listOf("delete"), log)
        assertNull(stored)
        assertEquals(0, failures)
    }

    @Test
    fun writer_queuedRenameSurvivesCancellationOfItsCaller() = runTest {
        val sut = createSut()
        val gate = CompletableDeferred<Unit>().also(renameGates::addLast)
        launch { sut.rename("A") }
        runCurrent()
        val callerScope = CoroutineScope(coroutineContext + Job())
        callerScope.launch { sut.rename("B") }
        runCurrent()
        callerScope.cancel()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("rename:A", "rename:B"), log)
        assertEquals("B", stored?.name)
    }

    @Test
    fun writer_failedRename_reportsOnce_andKeepsTheLockUsable() = runTest {
        val sut = createSut()
        renameFails = true
        assertFalse(sut.rename("A"))
        assertEquals(1, failures)
        renameFails = false
        assertTrue(sut.rename("A"))
        assertEquals(1, failures)
        assertEquals(listOf("rename:failed", "rename:A"), log)
    }

    @Test
    fun writer_failedDelete_keepsRenaming() = runTest {
        val sut = createSut()
        deleteFails = true
        assertFalse(sut.delete())
        assertTrue(sut.rename("A"))
        assertEquals(listOf("delete:failed", "rename:A"), log)
        assertEquals(0, failures)
    }
}
