package de.felixlf.gradingscale2.entities.features.settings

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage.Highest
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage.Lowest
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage.Middle
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsUIModelTest {
    /** Null until the storage answers. */
    private val stored = MutableStateFlow<CalculationSettings?>(null)
    private val writes = mutableListOf<ChosenGradePercentage>()
    private var canWrite = true

    private suspend fun write(option: ChosenGradePercentage): Option<Unit> {
        writes += option
        if (!canWrite) return None
        stored.value = CalculationSettings(option)
        return Some(Unit)
    }

    private fun TestScope.uiModel(): SettingsUIModel =
        SettingsUIModelImpl(backgroundScope, getSettings = { stored.filterNotNull() }, setChosenGrade = ::write)

    private fun SettingsUIState.selected() = options.filter { it.isSelected }.map { it.option }

    @Test
    fun before_the_setting_is_read_nothing_is_selected() = runTest {
        uiModel().uiState.test {
            val state = awaitItem()

            assertNull(state.chosenGrade)
            assertEquals(emptyList(), state.selected())
            assertEquals(listOf("81", "86", "91.99"), state.options.map { it.exampleText })
            expectNoEvents()

            stored.value = CalculationSettings(Middle)
            assertEquals(listOf(Middle), awaitItem().selected())
        }
    }

    @Test
    fun each_option_shows_what_the_calculators_would_fill_in() = runTest {
        stored.value = CalculationSettings(Highest)

        uiModel().uiState.test {
            skipItems(1)
            val state = awaitItem()

            assertEquals("81" to "92", state.exampleStart to state.exampleNext)
            assertEquals(Highest, state.chosenGrade)
            assertEquals(
                listOf(
                    ChosenGradeOption(Lowest, "81", isSelected = false),
                    ChosenGradeOption(Middle, "86", isSelected = false),
                    ChosenGradeOption(Highest, "91.99", isSelected = true),
                ),
                state.options.toList(),
            )
        }
    }

    @Test
    fun the_percentages_of_the_options_have_the_chosen_decimals() {
        fun percent(
            option: ChosenGradePercentage,
            decimals: ShownDecimals,
        ) = ChosenGradeExample.percentText(CalculationSettings(option, decimals))

        assertEquals(listOf("91", "91.9", "91.99"), ShownDecimals.entries.map { percent(Highest, it) })
        assertEquals(listOf("86", "86", "86"), ShownDecimals.entries.map { percent(Middle, it) })
        assertEquals(listOf("81", "81", "81"), ShownDecimals.entries.map { percent(Lowest, it) })
    }

    @Test
    fun a_choice_is_stored_and_the_selection_follows() = runTest {
        stored.value = CalculationSettings(Lowest)
        val sut = uiModel()

        sut.uiState.test {
            skipItems(1)
            assertEquals(listOf(Lowest), awaitItem().selected())

            listOf(Highest, Middle, Lowest).forEach { option ->
                sut.sendCommand(SettingsCommand.ChooseGradePercentage(option))
                val state = awaitItem()
                assertEquals(option, state.chosenGrade)
                assertEquals(listOf(option), state.selected())
            }
        }
        assertEquals(listOf(Highest, Middle, Lowest), writes)
    }

    @Test
    fun after_a_failed_write_the_old_option_stays_selected() = runTest {
        stored.value = CalculationSettings(Middle)
        canWrite = false
        val sut = uiModel()

        sut.uiState.test {
            skipItems(1)
            assertEquals(listOf(Middle), awaitItem().selected())

            sut.sendCommand(SettingsCommand.ChooseGradePercentage(Highest))
            runCurrent()

            assertEquals(listOf(Highest), writes)
            expectNoEvents()
        }
    }

    @Test
    fun a_window_that_closes_right_after_the_tap_still_stores_the_choice() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val slowStorage = CompletableDeferred<Unit>()
        val sut = SettingsUIModelImpl(
            scope,
            getSettings = { stored.filterNotNull() },
            setChosenGrade = { option ->
                slowStorage.await()
                write(option)
            },
        )
        sut.sendCommand(SettingsCommand.ChooseGradePercentage(Highest))
        runCurrent()

        scope.cancel()
        slowStorage.complete(Unit)
        runCurrent()

        assertEquals(CalculationSettings(Highest), stored.value)
    }
}
