package de.felixlf.gradingscale2.usecases

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShowTextSnackbarUseCaseImplTest {
    private val undoLabel = UiText.Dynamic("Undo")

    @Test
    fun undo_runsOnlyAfterActionPerformed() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        var undoCount = 0

        sut(UiText.Dynamic("Mia Koch removed from 9b."), onUndo = { undoCount++ })
        runCurrent()
        assertEquals(0, undoCount)

        hostState.currentSnackbarData!!.performAction()
        runCurrent()

        assertEquals(1, undoCount)
        assertNull(hostState.currentSnackbarData)
    }

    @Test
    fun dismissed_neverRunsUndo() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        var undoCount = 0

        sut(UiText.Dynamic("9b archived."), onUndo = { undoCount++ })
        runCurrent()
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()

        assertEquals(0, undoCount)
        assertNull(hostState.currentSnackbarData)
    }

    @Test
    fun withUndo_labelGoesThroughTheResolver_andDurationIsLong() = runTest {
        val hostState = SnackbarHostState()
        val resolved = mutableListOf<UiText>()
        val sut = createSut(hostState, resolver = recordingResolver(resolved))

        sut(UiText.Dynamic("9b deleted."), onUndo = {})
        runCurrent()

        val visuals = assertNotNull(hostState.currentSnackbarData).visuals
        assertEquals("9b deleted.", visuals.message)
        assertEquals("Undo", visuals.actionLabel)
        assertEquals(SnackbarDuration.Long, visuals.duration)
        assertEquals(listOf(UiText.Dynamic("9b deleted."), ComposeUiText(Res.string.rubric_criteria_undo)), resolved)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
    }

    @Test
    fun noUndo_noAction_andDurationIsShort() = runTest {
        val hostState = SnackbarHostState()
        val resolved = mutableListOf<UiText>()
        val sut = createSut(hostState, resolver = recordingResolver(resolved))

        sut(UiText.Dynamic("Couldn't create the class."), onUndo = null)
        runCurrent()

        val visuals = assertNotNull(hostState.currentSnackbarData).visuals
        assertEquals("Couldn't create the class.", visuals.message)
        assertNull(visuals.actionLabel)
        assertEquals(SnackbarDuration.Short, visuals.duration)
        assertEquals(listOf<UiText>(UiText.Dynamic("Couldn't create the class.")), resolved)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
    }

    @Test
    fun showLong_noAction_andDurationIsLong_andReplacesTheVisibleOne() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        sut(UiText.Dynamic("File saved"), onUndo = null)
        runCurrent()

        sut.showLong(UiText.Dynamic("Download started."))
        runCurrent()

        val visuals = assertNotNull(hostState.currentSnackbarData).visuals
        assertEquals("Download started.", visuals.message)
        assertNull(visuals.actionLabel)
        assertEquals(SnackbarDuration.Long, visuals.duration)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
        assertNull(hostState.currentSnackbarData, "The replaced message must not come back")
    }

    @Test
    fun secondCall_replacesTheFirst_andTheFirstUndoNeverRuns() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        var firstUndoCount = 0
        var secondUndoCount = 0

        sut(UiText.Dynamic("first"), onUndo = { firstUndoCount++ })
        runCurrent()
        sut(UiText.Dynamic("second"), onUndo = { secondUndoCount++ })
        runCurrent()

        assertEquals("second", hostState.currentSnackbarData!!.visuals.message)
        hostState.currentSnackbarData!!.performAction()
        runCurrent()

        assertEquals(0, firstUndoCount)
        assertEquals(1, secondUndoCount)
        assertNull(hostState.currentSnackbarData)
    }

    @Test
    fun callerScopeCancelled_undoStillRuns() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        var undoCount = 0

        val callerJob = launch { sut(UiText.Dynamic("9b archived."), onUndo = { undoCount++ }) }
        runCurrent()
        callerJob.cancel()
        runCurrent()

        hostState.currentSnackbarData!!.performAction()
        runCurrent()

        assertEquals(1, undoCount)
    }

    @Test
    fun replacement_whileResolving_showsOnlySecond() = runTest {
        val hostState = SnackbarHostState()
        val firstGate = CompletableDeferred<Unit>()
        val shown = mutableListOf<String>()
        val resolver = UiTextResolver { text ->
            if (text == UiText.Dynamic("first")) firstGate.await()
            if (text is UiText.Dynamic) text.value else "Undo"
        }
        val sut = createSut(hostState, resolver = resolver)

        sut(UiText.Dynamic("first"), onUndo = {})
        runCurrent()
        assertNull(hostState.currentSnackbarData)

        sut(UiText.Dynamic("second"), onUndo = {})
        runCurrent()
        hostState.currentSnackbarData?.let { shown += it.visuals.message }
        firstGate.complete(Unit)
        runCurrent()
        hostState.currentSnackbarData?.let { shown += it.visuals.message }

        assertEquals(listOf("second", "second"), shown)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
        assertNull(hostState.currentSnackbarData, "The cancelled first message must not be queued behind the second")
    }

    @Test
    fun foreignSnackbarOnTheSameHost_isDismissed_andTheNewMessageShows() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        var foreignResult: SnackbarResult? = null
        launch {
            foreignResult = hostState.showSnackbar("other", "Undo", duration = SnackbarDuration.Indefinite)
        }
        runCurrent()
        assertEquals("other", hostState.currentSnackbarData!!.visuals.message)

        sut(UiText.Dynamic("Mia Koch removed from 9b."), onUndo = {})
        runCurrent()

        assertEquals(SnackbarResult.Dismissed, foreignResult)
        assertEquals("Mia Koch removed from 9b.", hostState.currentSnackbarData!!.visuals.message)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
        assertNull(hostState.currentSnackbarData)
    }

    @Test
    fun runningUndo_survivesAReplacement() = runTest {
        val hostState = SnackbarHostState()
        val sut = createSut(hostState)
        val undoGate = CompletableDeferred<Unit>()
        var undoStarted = false
        var undoCompleted = false

        sut(
            UiText.Dynamic("Mia Koch removed from 9b."),
            onUndo = {
                undoStarted = true
                undoGate.await()
                undoCompleted = true
            },
        )
        runCurrent()
        hostState.currentSnackbarData!!.performAction()
        runCurrent()
        assertTrue(undoStarted)

        sut(UiText.Dynamic("Couldn't undo the change."), onUndo = null)
        runCurrent()
        assertFalse(undoCompleted)
        undoGate.complete(Unit)
        runCurrent()

        assertTrue(undoCompleted)
        assertEquals("Couldn't undo the change.", hostState.currentSnackbarData!!.visuals.message)
        hostState.currentSnackbarData!!.dismiss()
        runCurrent()
    }

    private fun TestScope.createSut(
        hostState: SnackbarHostState,
        resolver: UiTextResolver = recordingResolver(mutableListOf()),
    ): ShowTextSnackbarUseCaseImpl {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatcherProvider = object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val immediate: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
        }
        return ShowTextSnackbarUseCaseImpl(hostState, dispatcherProvider, resolver)
    }

    /** Dynamic → its value, any resource-backed text → "Undo" (the only one the use case creates itself). */
    private fun recordingResolver(resolved: MutableList<UiText>) = UiTextResolver { text ->
        resolved += text
        if (text is UiText.Dynamic) text.value else undoLabel.value
    }
}
