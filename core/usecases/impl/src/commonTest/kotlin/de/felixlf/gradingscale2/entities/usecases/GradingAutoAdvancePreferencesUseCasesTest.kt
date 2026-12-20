package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.Some
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GradingAutoAdvancePreferencesUseCasesTest {
    private val repository = FakePreferencesRepository()
    private val get = GetGradingAutoAdvanceUseCaseImpl(repository)
    private val set = SetGradingAutoAdvanceUseCaseImpl(repository)

    @Test
    fun gradingAutoAdvance_unset_isTrue() = runTest {
        get().test {
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun gradingAutoAdvance_set_isObservedThroughTheFlow() = runTest {
        get().test {
            assertEquals(true, awaitItem())
            assertEquals(Some(Unit), set(false))
            assertEquals(false, awaitItem())
            assertEquals(Some(Unit), set(true))
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun gradingAutoAdvance_failedWrite_returnsNoneAndKeepsTheValue() = runTest {
        repository.shouldFail = true
        assertTrue(set(false).isNone())
        get().test {
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
