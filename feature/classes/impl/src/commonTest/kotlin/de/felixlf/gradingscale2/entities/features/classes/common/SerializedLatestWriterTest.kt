package de.felixlf.gradingscale2.entities.features.classes.common

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SerializedLatestWriterTest {
    private val writes = mutableListOf<String>()
    private val gates = mutableMapOf<String, CompletableDeferred<Boolean>>()
    private var result = true

    private fun TestScope.writerScope(): CoroutineScope = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())

    private fun writerOf(scope: CoroutineScope) = SerializedLatestWriter<String>(scope) { value ->
        val isWritten = gates[value]?.await() ?: result
        writes += value
        isWritten
    }

    @Test
    fun writer_writesInOrder_conflatesToLatest() = runTest {
        gates["9"] = CompletableDeferred()
        val sut = writerOf(writerScope())

        sut.submit("9")
        runCurrent()
        sut.submit("9b")
        sut.submit("9bc")
        runCurrent()
        assertEquals(NameSaveStatus.Pending, sut.status.value)

        gates.getValue("9").complete(true)
        runCurrent()
        assertEquals(listOf("9", "9bc"), writes)
        assertEquals(NameSaveStatus.Saved, sut.status.value)
    }

    @Test
    fun writer_staleResult_doesNotOverwriteStatusOfNewerValue() = runTest {
        gates["9"] = CompletableDeferred()
        gates["9b"] = CompletableDeferred()
        val sut = writerOf(writerScope())

        sut.submit("9")
        runCurrent()
        sut.submit("9b")
        gates.getValue("9").complete(false)
        runCurrent()
        assertEquals(NameSaveStatus.Pending, sut.status.value)

        gates.getValue("9b").complete(true)
        runCurrent()
        assertEquals(NameSaveStatus.Saved, sut.status.value)
    }

    @Test
    fun writer_failure_thenSuccess() = runTest {
        val sut = writerOf(writerScope())
        result = false
        sut.submit("9")
        runCurrent()
        assertEquals(NameSaveStatus.Failed, sut.status.value)

        result = true
        sut.submit("9b")
        runCurrent()
        assertEquals(NameSaveStatus.Saved, sut.status.value)
        assertEquals(listOf("9", "9b"), writes)
    }

    @Test
    fun writer_scopeCancelledDuringWrite_writeCompletes() = runTest {
        gates["9"] = CompletableDeferred()
        val scope = writerScope()
        val sut = writerOf(scope)
        sut.submit("9")
        runCurrent()

        scope.cancel()
        gates.getValue("9").complete(true)
        runCurrent()
        assertEquals(listOf("9"), writes)
    }

    @Test
    fun writer_cancelWithQueuedValue_writesQueuedLast() = runTest {
        gates["9"] = CompletableDeferred()
        val scope = writerScope()
        val sut = writerOf(scope)
        sut.submit("9")
        runCurrent()
        sut.submit("9b")

        scope.cancel()
        gates.getValue("9").complete(true)
        runCurrent()
        assertEquals(listOf("9", "9b"), writes)
        assertEquals(NameSaveStatus.Saved, sut.status.value)
    }
}
