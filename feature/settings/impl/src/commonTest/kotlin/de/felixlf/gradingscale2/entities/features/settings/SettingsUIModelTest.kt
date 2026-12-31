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
import kotlinx.coroutines.flow.update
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
    private val decimalWrites = mutableListOf<ShownDecimals>()
    private var canWrite = true

    private suspend fun write(option: ChosenGradePercentage): Option<Unit> {
        writes += option
        if (!canWrite) return None
        stored.update { (it ?: CalculationSettings()).copy(chosenGrade = option) }
        return Some(Unit)
    }

    private suspend fun writeDecimals(option: ShownDecimals): Option<Unit> {
        decimalWrites += option
        if (!canWrite) return None
        stored.update { (it ?: CalculationSettings()).copy(decimals = option) }
        return Some(Unit)
    }

    private fun TestScope.uiModel(): SettingsUIModel =
        SettingsUIModelImpl(backgroundScope, { stored.filterNotNull() }, setChosenGrade = ::write, setShownDecimals = ::writeDecimals)

    private fun SettingsUIState.selected() = options.filter { it.isSelected }.map { it.option }

    @Test
    fun before_the_setting_is_read_nothing_is_selected() = runTest {
        uiModel().uiState.test {
            val state = awaitItem()

            assertNull(state.chosenGrade)
            assertNull(state.decimals)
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
    fun the_chosen_decimals_change_the_example_and_the_highest_percentage_and_nothing_else() = runTest {
        stored.value = CalculationSettings(Middle)
        val sut = uiModel()

        sut.uiState.test {
            skipItems(1)
            assertEquals(RoundingExample("17", "30", "56.67", "81", "80.6"), awaitItem().roundingExample)

            listOf(
                Triple(ShownDecimals.Whole, "57", "91"),
                Triple(ShownDecimals.One, "56.7", "91.9"),
                Triple(ShownDecimals.Two, "56.67", "91.99"),
            ).forEach { (option, example, highest) ->
                sut.sendCommand(SettingsCommand.ChooseDecimals(option))
                val state = awaitItem()
                assertEquals(option, state.decimals)
                assertEquals(RoundingExample("17", "30", example, "81", "80.6"), state.roundingExample)
                assertEquals(listOf("81", "86", highest), state.options.map { it.exampleText })
                assertEquals(listOf(Middle), state.selected())
            }
        }
        assertEquals(listOf(ShownDecimals.Whole, ShownDecimals.One, ShownDecimals.Two), decimalWrites)
        assertEquals(emptyList(), writes)
    }

    @Test
    fun after_a_failed_write_the_old_decimals_stay_selected() = runTest {
        stored.value = CalculationSettings(decimals = ShownDecimals.One)
        canWrite = false
        val sut = uiModel()

        sut.uiState.test {
            skipItems(1)
            assertEquals(ShownDecimals.One, awaitItem().decimals)

            sut.sendCommand(SettingsCommand.ChooseDecimals(ShownDecimals.Whole))
            runCurrent()

            assertEquals(listOf(ShownDecimals.Whole), decimalWrites)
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
            setShownDecimals = { option ->
                slowStorage.await()
                writeDecimals(option)
            },
        )
        sut.sendCommand(SettingsCommand.ChooseGradePercentage(Highest))
        sut.sendCommand(SettingsCommand.ChooseDecimals(ShownDecimals.Whole))
        runCurrent()

        scope.cancel()
        slowStorage.complete(Unit)
        runCurrent()

        assertEquals(CalculationSettings(Highest, ShownDecimals.Whole), stored.value)
    }
}
