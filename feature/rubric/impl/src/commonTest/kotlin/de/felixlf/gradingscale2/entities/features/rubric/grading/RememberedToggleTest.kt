package de.felixlf.gradingscale2.entities.features.rubric.grading

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RememberedToggleTest {
    private val writes = mutableListOf<Boolean>()
    private var outcome: Option<Unit> = Some(Unit)

    private fun TestScope.toggle(remembered: Flow<Boolean>, default: Boolean) = RememberedToggle(
        scope = backgroundScope,
        remembered = remembered,
        default = default,
        remember = { enabled ->
            writes += enabled
            outcome
        },
    )

    @Test
    fun rememberedToggle_beforeThePreferenceEmits_isTheDefault() = runTest {
        val sut = toggle(MutableSharedFlow(), default = true)
        sut.value.test {
            assertTrue(awaitItem())
            assertTrue(sut.current())
            cancelAndIgnoreRemainingEvents()
        }
        assertFalse(toggle(MutableSharedFlow(), default = false).current())
    }

    @Test
    fun rememberedToggle_storedPreference_applies() = runTest {
        val sut = toggle(MutableStateFlow(true), default = false)
        sut.value.test {
            runCurrent()
            assertEquals(true, expectMostRecentItem())
            assertTrue(sut.current())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rememberedToggle_set_winsAtOnceAndIsWrittenOnce() = runTest {
        val preference = MutableStateFlow(false)
        val sut = toggle(preference, default = false)
        sut.value.test {
            runCurrent()
            assertFalse(expectMostRecentItem())
            sut.set(true)
            // Read synchronously by commands, before the write has run.
            assertTrue(sut.current())
            assertTrue(writes.isEmpty())
            assertTrue(awaitItem())
            runCurrent()
            assertEquals(listOf(true), writes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rememberedToggle_laterPreferenceEmissions_doNotOverrideTheScreensChoice() = runTest {
        val preference = MutableStateFlow(true)
        val sut = toggle(preference, default = true)
        sut.value.test {
            runCurrent()
            assertTrue(expectMostRecentItem())
            sut.set(false)
            assertFalse(awaitItem())
            // Another window writes the preference: this screen keeps its own choice.
            preference.value = false
            runCurrent()
            preference.value = true
            runCurrent()
            assertFalse(sut.current())
            assertFalse(expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rememberedToggle_failedWrite_keepsTheChoiceForThisScreen() = runTest {
        outcome = None
        val sut = toggle(MutableStateFlow(false), default = false)
        sut.value.test {
            runCurrent()
            assertFalse(expectMostRecentItem())
            sut.set(true)
            runCurrent()
            assertEquals(listOf(true), writes)
            assertTrue(sut.current())
            assertTrue(expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
