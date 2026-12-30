package de.felixlf.gradingscale2.coachmark

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.coachmark.CoachMarkCommand.Close
import de.felixlf.gradingscale2.coachmark.CoachMarkCommand.Next
import de.felixlf.gradingscale2.coachmark.CoachMarkCommand.Replay
import de.felixlf.gradingscale2.coachmark.CoachMarkCommand.ShowScreen
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen.GradeScaleCalculator
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen.GradeScaleList
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class CoachMarkTourTest {
    /** Nothing is known until the first value, as with the real file. */
    private val seen = MutableSharedFlow<Set<CoachMarkScreen>>(replay = 1)
    private val stored = mutableListOf<CoachMarkScreen>()
    private val stepCount = coachMarksOf(GradeScaleList).size

    private fun TestScope.tour(
        seenScreens: Flow<Set<CoachMarkScreen>> = seen,
        store: (CoachMarkScreen) -> Option<Unit> = { screen ->
            seen.tryEmit(seen.replayCache.single() + screen)
            Some(Unit)
        },
    ) = CoachMarkTour(
        scope = backgroundScope,
        getSeenCoachMarks = { seenScreens.map { it.toImmutableSet() } },
        setCoachMarksSeen = { screen ->
            stored += screen
            store(screen)
        },
    )

    private fun tourTest(
        seenAtStart: Set<CoachMarkScreen>? = emptySet(),
        createTour: TestScope.() -> CoachMarkTour = { tour() },
        block: suspend TourSteps.() -> Unit,
    ) = runTest {
        seenAtStart?.let { seen.emit(it) }
        val sut = createTour()
        backgroundScope.launch { sut.uiState.collect() }
        TourSteps(this, sut).block()
    }

    private class TourSteps(private val scope: TestScope, private val sut: CoachMarkTour) {
        /** What shows after the last of [commands]. */
        fun send(vararg commands: CoachMarkCommand): ActiveCoachMark? {
            commands.forEach {
                sut.sendCommand(it)
                scope.runCurrent()
            }
            return active()
        }

        fun active(): ActiveCoachMark? {
            scope.runCurrent()
            return sut.uiState.value.active
        }
    }

    @Test
    fun theFirstVisit_startsAtTheFirstMark() = tourTest {
        assertNull(active())
        assertEquals(ActiveCoachMark(GradeScaleList, 0, stepCount), send(ShowScreen(GradeScaleList)))
    }

    @Test
    fun nothingShows_beforeItIsKnownWhatWasSeen() = tourTest(seenAtStart = null) {
        assertNull(send(ShowScreen(GradeScaleList)))

        seen.emit(setOf(GradeScaleCalculator))

        assertEquals(GradeScaleList, active()?.screen)
    }

    @Test
    fun aSeenScreen_staysQuiet_andTheOtherOneStarts() = tourTest(seenAtStart = setOf(GradeScaleList)) {
        assertNull(send(ShowScreen(GradeScaleList)))
        assertEquals(GradeScaleCalculator, send(ShowScreen(GradeScaleCalculator))?.screen)
    }

    @Test
    fun next_goesThroughAllMarks_andTheLastOneIsStored() = tourTest {
        send(ShowScreen(GradeScaleList))
        (1 until stepCount).forEach { step -> assertEquals(step, send(Next(step - 1))?.step) }
        assertEquals(true, active()?.isLast)
        assertEquals(emptyList(), stored)

        assertNull(send(Next(stepCount - 1)))

        assertEquals(listOf(GradeScaleList), stored)
        assertNull(send(Next(stepCount - 1), Close))
        assertEquals(listOf(GradeScaleList), stored)
    }

    /** The second tap of a double tap comes from the mark that was already left. */
    @Test
    fun next_ofAnotherStep_isIgnored() = tourTest {
        send(ShowScreen(GradeScaleList))

        assertEquals(1, send(Next(0), Next(0))?.step)
        assertEquals(1, send(Next(2))?.step)
        assertEquals(2, send(Next(1), Next(1))?.step)
        assertEquals(emptyList(), stored)
    }

    @Test
    fun close_storesOnlyThisScreen() = tourTest {
        assertNull(send(ShowScreen(GradeScaleList), Next(0), Close))

        assertEquals(listOf(GradeScaleList), stored)
        assertNull(send(ShowScreen(null), ShowScreen(GradeScaleList)))
        assertEquals(GradeScaleCalculator, send(ShowScreen(GradeScaleCalculator))?.screen)
    }

    /** While the window changes its layout, the marked elements are gone for a moment. */
    @Test
    fun aMomentWithoutElements_keepsTheStep_andAnotherScreenDoesNot() = tourTest {
        send(ShowScreen(GradeScaleList), Next(0))

        assertNull(send(ShowScreen(null)))
        assertEquals(1, send(ShowScreen(GradeScaleList))?.step)

        assertEquals(0, send(ShowScreen(GradeScaleCalculator))?.step)
        assertEquals(0, send(ShowScreen(GradeScaleList))?.step)
        assertEquals(emptyList(), stored)
    }

    @Test
    fun withoutAMark_nextAndCloseDoNothing() = tourTest {
        assertNull(send(Next(0), Close))
        assertEquals(emptyList(), stored)
        assertEquals(0, send(ShowScreen(GradeScaleList))?.step)
    }

    @Test
    fun replay_startsASeenScreenAgain_andStoresNothing() = tourTest(seenAtStart = setOf(GradeScaleList)) {
        send(ShowScreen(GradeScaleList))

        assertEquals(ActiveCoachMark(GradeScaleList, 0, stepCount), send(Replay(GradeScaleList)))
        assertNull(send(Next(0), Close))
        assertEquals(0, send(Replay(GradeScaleList))?.step)
        assertNull(send(Close))

        assertEquals(emptyList(), stored)
    }

    @Test
    fun replay_isOnlyForTheScreenOnTop_andEndsWithIt() = tourTest(seenAtStart = CoachMarkScreen.entries.toSet()) {
        send(ShowScreen(GradeScaleList))
        assertNull(send(Replay(GradeScaleCalculator)))
        assertNull(send(ShowScreen(GradeScaleCalculator)))

        send(Replay(GradeScaleCalculator))
        assertNull(send(ShowScreen(GradeScaleList)))
        assertNull(send(ShowScreen(GradeScaleCalculator)))
    }

    @Test
    fun aFailedWrite_doesNotBringTheMarksBackInThisRun() = tourTest(createTour = { tour(store = { None }) }) {
        assertNull(send(ShowScreen(GradeScaleList), Close))
        assertEquals(listOf(GradeScaleList), stored)
        assertNull(send(ShowScreen(GradeScaleCalculator), Close, ShowScreen(GradeScaleList)))
    }

    @Test
    fun aFailedRead_showsNothingByItself_butTheHelpButtonWorks() = tourTest(
        createTour = { tour(seenScreens = flow { error("unreadable") }) },
    ) {
        assertNull(send(ShowScreen(GradeScaleList)))
        assertEquals(GradeScaleList, send(Replay(GradeScaleList))?.screen)
        assertNull(send(Close))
        assertEquals(emptyList(), stored)
    }
}
