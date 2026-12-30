package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.daos.SeenCoachMarksDao
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SeenCoachMarksUseCasesTest {
    private class FakeSeenCoachMarksDao : SeenCoachMarksDao {
        val seen = MutableStateFlow(emptySet<CoachMarkScreen>())
        var shouldFail = false

        override fun getSeenCoachMarks(): Flow<ImmutableSet<CoachMarkScreen>> = seen.map { it.toImmutableSet() }

        override suspend fun addSeenCoachMark(screen: CoachMarkScreen): Option<Unit> = if (shouldFail) {
            None
        } else {
            seen.value += screen
            Some(Unit)
        }
    }

    private val dao = FakeSeenCoachMarksDao()
    private val get = GetSeenCoachMarksUseCaseImpl(dao)
    private val set = SetCoachMarksSeenUseCaseImpl(dao)

    @Test
    fun seenCoachMarks_set_isObservedThroughTheFlow() = runTest {
        get().test {
            assertEquals(emptySet(), awaitItem().toSet())

            assertEquals(Some(Unit), set(CoachMarkScreen.GradeScaleCalculator))

            assertEquals(setOf(CoachMarkScreen.GradeScaleCalculator), awaitItem().toSet())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun seenCoachMarks_failedWrite_returnsNoneAndKeepsTheValue() = runTest {
        dao.shouldFail = true

        assertEquals(None, set(CoachMarkScreen.GradeScaleList))

        assertEquals(emptySet(), dao.seen.value)
    }
}
