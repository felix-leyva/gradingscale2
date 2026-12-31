package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RubricAutoSaverTest {
    private val a = storedRubric(name = "A")
    private val b = storedRubric(name = "B")
    private val c = storedRubric(name = "C")

    private val writes = mutableListOf<Rubric>()
    private val results = ArrayDeque<Boolean>()
    private val gates = ArrayDeque<CompletableDeferred<Unit>>()
    private var running = 0
    private var maxRunning = 0

    private fun TestScope.createSut(): RubricAutoSaver = RubricAutoSaver(backgroundScope, debounceMillis = 500) { rubric ->
        running++
        maxRunning = maxOf(maxRunning, running)
        gates.removeFirstOrNull()?.await()
        writes += rubric
        running--
        results.removeFirstOrNull() ?: true
    }

    @Test
    fun saver_debounces_latestWins() = runTest {
        val sut = createSut()
        val statuses = mutableListOf<SaveStatus>()
        backgroundScope.launch { sut.status.collect { statuses += it } }
        runCurrent()
        sut.submit(a)
        advanceTimeBy(200)
        sut.submit(b)
        advanceTimeBy(200)
        sut.submit(c)
        advanceTimeBy(499)
        runCurrent()
        assertTrue(writes.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(c), writes)
        assertEquals(listOf(SaveStatus.Saved, SaveStatus.Pending, SaveStatus.Saved), statuses)
    }

    @Test
    fun saver_neverOverlaps() = runTest {
        val gate = CompletableDeferred<Unit>().also(gates::addLast)
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(1, running)
        sut.submit(b)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(1, running)
        assertEquals(SaveStatus.Pending, sut.status.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(a, b), writes)
        assertEquals(1, maxRunning)
        assertEquals(SaveStatus.Saved, sut.status.value)
    }

    @Test
    fun saver_flushWritesAtOnce_andNothingDirtyIsTrue() = runTest {
        val sut = createSut()
        assertTrue(sut.flush())
        assertTrue(writes.isEmpty())
        sut.submit(a)
        assertTrue(sut.flush())
        assertEquals(listOf(a), writes)
        assertEquals(SaveStatus.Saved, sut.status.value)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(a), writes)
    }

    @Test
    fun saver_flushDuringInFlightWrite_awaitsThenWritesNewerCopy() = runTest {
        val gate = CompletableDeferred<Unit>().also(gates::addLast)
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(501)
        runCurrent()
        sut.submit(b)
        val flushed = async { sut.flush() }
        runCurrent()
        assertFalse(flushed.isCompleted)
        gate.complete(Unit)
        runCurrent()
        assertTrue(flushed.await())
        assertEquals(listOf(a, b), writes)
    }

    @Test
    fun saver_failedCopyStaysDirty_flushRewritesItOncePerCall() = runTest {
        val sut = createSut()
        results.addAll(listOf(false, false, true))
        sut.submit(a)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(SaveStatus.Failed, sut.status.value)
        assertFalse(sut.flush())
        assertEquals(SaveStatus.Failed, sut.status.value)
        assertTrue(sut.flush())
        assertEquals(SaveStatus.Saved, sut.status.value)
        assertEquals(listOf(a, a, a), writes)
    }

    @Test
    fun saver_failedWriteThenNewerSubmit_writesTheNewerCopy() = runTest {
        val sut = createSut()
        results.addLast(false)
        sut.submit(a)
        advanceTimeBy(501)
        runCurrent()
        sut.submit(b)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(listOf(a, b), writes)
        assertEquals(SaveStatus.Saved, sut.status.value)
    }

    @Test
    fun saver_betweenWrites_waitsForAWriteInFlight_andKeepsTheNextOneOut() = runTest {
        val writeGate = CompletableDeferred<Unit>().also(gates::addLast)
        val lookGate = CompletableDeferred<Unit>()
        val steps = mutableListOf<String>()
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(501)
        val look = backgroundScope.async {
            sut.betweenWrites {
                steps += "look after ${writes.size}"
                lookGate.await()
            }
        }
        runCurrent()
        assertTrue(steps.isEmpty())

        writeGate.complete(Unit)
        sut.submit(b)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(listOf("look after 1"), steps)
        assertEquals(listOf(a), writes)

        lookGate.complete(Unit)
        look.await()
        runCurrent()
        assertEquals(listOf(a, b), writes)
    }

    @Test
    fun saver_replaceUnsaved_writesTheNewCopyInstead_atTheSameTime() = runTest {
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(300)
        sut.betweenWrites { sut.replaceUnsaved(b) }
        assertTrue(sut.hasUnsaved())

        advanceTimeBy(199)
        runCurrent()
        assertTrue(writes.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(b), writes)
        assertFalse(sut.hasUnsaved())
    }

    @Test
    fun saver_replaceUnsaved_withNothingWaiting_writesNothing() = runTest {
        val sut = createSut()

        sut.betweenWrites { sut.replaceUnsaved(b) }

        assertFalse(sut.hasUnsaved())
        assertTrue(sut.flush())
        assertTrue(writes.isEmpty())
    }

    @Test
    fun saver_replaceUnsaved_alsoReplacesACopyThatCouldNotBeSaved() = runTest {
        results.addLast(false)
        val sut = createSut()
        sut.submit(a)
        assertFalse(sut.flush())
        assertTrue(sut.hasUnsaved())

        sut.betweenWrites { sut.replaceUnsaved(b) }

        assertTrue(sut.flush())
        assertEquals(listOf(a, b), writes)
    }

    @Test
    fun saver_endWith_right_nothingIsWrittenAnyMore() = runTest {
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(200)

        assertEquals(Unit.right(), sut.endWith { Unit.right() })

        assertFalse(sut.hasUnsaved())
        assertEquals(SaveStatus.Saved, sut.status.value)
        sut.submit(b)
        assertFalse(sut.hasUnsaved())
        assertEquals(SaveStatus.Saved, sut.status.value)
        advanceTimeBy(1_000)
        assertTrue(sut.flush())
        assertEquals(emptyList(), writes)
    }

    @Test
    fun saver_endWith_waitsForTheWriteInFlight_andDropsWhatWaitsBehindIt() = runTest {
        val writeGate = CompletableDeferred<Unit>().also(gates::addLast)
        val deleteGate = CompletableDeferred<Unit>()
        var writesBefore: Int? = null
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(501)
        sut.submit(b)
        val deletion = async {
            sut.endWith {
                writesBefore = writes.size
                deleteGate.await()
                Unit.right()
            }
        }
        runCurrent()
        assertEquals(null, writesBefore)

        writeGate.complete(Unit)
        runCurrent()
        assertEquals(1, writesBefore)
        val flushed = async { sut.flush() }
        runCurrent()
        assertFalse(flushed.isCompleted)
        sut.submit(c)
        // Its pause ends while the deletion still runs.
        advanceTimeBy(501)

        deleteGate.complete(Unit)
        assertTrue(deletion.await().isRight())
        assertTrue(flushed.await())
        advanceTimeBy(1_000)
        assertEquals(listOf(a), writes)
        assertEquals(SaveStatus.Saved, sut.status.value)
    }

    @Test
    fun saver_endWith_left_theWaitingCopyIsWrittenWhenItWouldHaveBeen() = runTest {
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(300)

        assertEquals("refused".left(), sut.endWith { "refused".left() })

        assertEquals(SaveStatus.Pending, sut.status.value)
        advanceTimeBy(199)
        runCurrent()
        assertEquals(emptyList(), writes)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(a), writes)
        sut.submit(b)
        assertTrue(sut.flush())
        assertEquals(listOf(a, b), writes)
    }

    @Test
    fun saver_endWith_left_aCopyWhosePauseEndedMeanwhile_isWrittenAfterwards() = runTest {
        val gate = CompletableDeferred<Unit>()
        val sut = createSut()
        sut.submit(a)
        val deletion = async {
            sut.endWith {
                gate.await()
                "refused".left()
            }
        }
        advanceTimeBy(501)
        runCurrent()
        assertEquals(emptyList(), writes)

        gate.complete(Unit)
        deletion.await()
        runCurrent()

        assertEquals(listOf(a), writes)
        assertEquals(SaveStatus.Saved, sut.status.value)
    }

    @Test
    fun saver_endWith_left_aFailedCopyStaysUnsaved() = runTest {
        results.addLast(false)
        val sut = createSut()
        sut.submit(a)
        assertFalse(sut.flush())

        sut.endWith { "refused".left() }

        assertTrue(sut.hasUnsaved())
        assertEquals(SaveStatus.Failed, sut.status.value)
        assertTrue(sut.flush())
        assertEquals(listOf(a, a), writes)
    }

    @Test
    fun saver_endWith_finishesWhenItsScopeIsCancelled() = runTest {
        val writeGate = CompletableDeferred<Unit>().also(gates::addLast)
        val deleteGate = CompletableDeferred<Unit>()
        var isDeleted = false
        val sut = createSut()
        sut.submit(a)
        advanceTimeBy(501)
        sut.submit(b)
        val deletion = launch {
            sut.endWith {
                deleteGate.await()
                isDeleted = true
                Unit.right()
            }
        }
        runCurrent()

        // While it still waits for the write in flight.
        deletion.cancel()
        writeGate.complete(Unit)
        runCurrent()
        assertFalse(isDeleted)
        deleteGate.complete(Unit)
        advanceTimeBy(1_000)

        assertTrue(isDeleted)
        assertFalse(sut.hasUnsaved())
        assertEquals(listOf(a), writes)
    }
}
