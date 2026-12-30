package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.BroadcastFrameClock
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
class LeaveScreensTest {
    private val controller = AppNavControllerImpl(AppNavState.Start)
    private val snackbarHostState = SnackbarHostState()

    @Test
    fun `Every message is dismissed without its Undo, also one that waited, and the last save gets its time`() = runTest {
        controller.selectTab(Destinations.RubricsAndClasses)
        controller.open(ClassRoute("c1"))
        val messages = listOf("first", "second").map {
            async { snackbarHostState.showSnackbar(it, actionLabel = "Undo", duration = SnackbarDuration.Indefinite) }
        }
        runCurrent()
        val frames = BroadcastFrameClock()

        val leaving = launch(frames) { controller.leaveScreens(snackbarHostState) }
        runCurrent()
        assertEquals(AppNavState.Start, controller.state)
        repeat(5) {
            frames.sendFrame(0)
            runCurrent()
        }

        assertNull(snackbarHostState.currentSnackbarData)
        assertEquals(listOf(SnackbarResult.Dismissed, SnackbarResult.Dismissed), messages.map { it.await() })
        advanceTimeBy(499)
        assertFalse(leaving.isCompleted)
        advanceTimeBy(2)
        assertTrue(leaving.isCompleted)
    }

    @Test
    fun `Closing the screens keeps the tab, dismisses the messages and waits for the last save too`() = runTest {
        controller.selectTab(Destinations.RubricsAndClasses)
        controller.open(ClassRoute("c1"))
        val message = async { snackbarHostState.showSnackbar("first", actionLabel = "Undo", duration = SnackbarDuration.Indefinite) }
        runCurrent()
        val frames = BroadcastFrameClock()

        val leaving = launch(frames) { controller.closeScreensAboveLists(snackbarHostState) }
        runCurrent()
        repeat(5) {
            frames.sendFrame(0)
            runCurrent()
        }

        assertEquals(Destinations.RubricsAndClasses, controller.state.tab)
        assertEquals(RubricPart.Classes, controller.state.part)
        assertTrue(controller.state.classes.isEmpty())
        assertEquals(SnackbarResult.Dismissed, message.await())
        advanceTimeBy(499)
        assertFalse(leaving.isCompleted)
        advanceTimeBy(2)
        assertTrue(leaving.isCompleted)
    }

    @Test
    fun `From Import the screens close by way of Grades List, and Import comes back`() = runTest {
        controller.selectTab(Destinations.GradeImporter)
        val frames = BroadcastFrameClock()

        val leaving = launch(frames) { controller.closeScreensAboveLists(snackbarHostState) }
        runCurrent()
        assertEquals(Destinations.GradeScaleList, controller.state.tab)
        repeat(5) {
            frames.sendFrame(0)
            runCurrent()
        }
        assertEquals(Destinations.GradeScaleList, controller.state.tab)
        advanceTimeBy(501)

        assertTrue(leaving.isCompleted)
        assertEquals(Destinations.GradeImporter, controller.state.tab)
    }
}
