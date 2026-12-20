package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.Some
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GradingAxesSwappedPreferencesUseCasesTest {
    private val repository = FakePreferencesRepository()
    private val get = GetGradingAxesSwappedUseCaseImpl(repository)
    private val set = SetGradingAxesSwappedUseCaseImpl(repository)

    @Test
    fun gradingAxesSwapped_unset_isFalse() = runTest {
        get().test {
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun gradingAxesSwapped_set_isObservedThroughTheFlow() = runTest {
        get().test {
            assertEquals(false, awaitItem())
            assertEquals(Some(Unit), set(true))
            assertEquals(true, awaitItem())
            assertEquals(Some(Unit), set(false))
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun gradingAxesSwapped_write_leavesAutoAdvanceUntouched() = runTest {
        repository.autoAdvance.value = false
        assertEquals(Some(Unit), set(true))
        assertEquals(true, repository.axesSwapped.value)
        assertEquals(false, repository.autoAdvance.value)
    }

    @Test
    fun gradingAxesSwapped_failedWrite_returnsNoneAndKeepsTheValue() = runTest {
        repository.shouldFail = true
        assertTrue(set(true).isNone())
        get().test {
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
