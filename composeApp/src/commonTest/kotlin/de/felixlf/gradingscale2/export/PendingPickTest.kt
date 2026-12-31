package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PendingPickTest {
    private val lost = mutableListOf<String>()
    private val sut = PendingPick<String>(onLost = { lost += it })

    /** The one of the last dialog. */
    private var isWaiting: () -> Boolean = { false }

    /** The export window, up to the open dialog. */
    private fun TestScope.waitingWindow(): Deferred<Either<ExportSaveStop, String>> {
        val window = async { sut.await { isWaiting = it } }
        runCurrent()
        return window
    }

    @Test
    fun aPickedTarget_goesToTheWaitingWindow() = runTest {
        val window = waitingWindow()
        assertTrue(isWaiting())

        sut.answer("place")

        assertEquals("place".right(), window.await())
        assertFalse(isWaiting())
        assertEquals(emptyList(), lost)
    }

    @Test
    fun aCancelledDialog_isNoLoss() = runTest {
        val window = waitingWindow()

        sut.answer(null)

        assertEquals(ExportSaveStop.Cancelled.left(), window.await())
        assertEquals(emptyList(), lost)
    }

    @Test
    fun aTargetForAClosedWindow_isLostOnce() = runTest {
        val window = waitingWindow()
        window.cancel()
        runCurrent()
        assertFalse(isWaiting())

        sut.answer("place")
        runCurrent()

        assertEquals(listOf("place"), lost)
    }

    @Test
    fun aCancelledDialogOfAClosedWindow_saysNothing() = runTest {
        waitingWindow().cancel()
        runCurrent()

        sut.answer(null)

        assertEquals(emptyList(), lost)
    }

    @Test
    fun anAnswerAfterTheProcessEnded_isLostOnlyIfATargetWasPicked() {
        sut.answer(null)
        assertEquals(emptyList(), lost)

        sut.answer("place")
        assertEquals(listOf("place"), lost)
    }

    @Test
    fun aWindowClosedBetweenTheAnswerAndItsTurn_losesTheTargetOnce() = runTest {
        val window = waitingWindow()

        sut.answer("place")
        assertEquals(emptyList(), lost)
        window.cancel()
        runCurrent()

        assertTrue(window.isCancelled)
        assertEquals(listOf("place"), lost)
    }

    @Test
    fun aDialogThatCouldNotOpen_failsTheExport() = runTest {
        val window = waitingWindow()

        sut.fail()

        assertEquals(ExportSaveStop.Failed.left(), window.await())
        assertEquals(emptyList(), lost)
    }

    @Test
    fun aSecondAnswer_isLost_andTheFirstIsNot() = runTest {
        val window = waitingWindow()

        sut.answer("first")
        sut.answer("second")

        assertEquals("first".right(), window.await())
        assertEquals(listOf("second"), lost)
    }

    @Test
    fun theNextExport_getsItsOwnAnswer() = runTest {
        waitingWindow().cancel()
        runCurrent()
        val next = waitingWindow()

        sut.answer("place")

        assertEquals("place".right(), next.await())
        assertEquals(emptyList(), lost)
    }
}
