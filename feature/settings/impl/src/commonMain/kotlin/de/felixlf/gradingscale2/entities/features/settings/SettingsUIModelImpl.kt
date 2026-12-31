package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The selection comes from the storage only, so after a write that failed the option that still counts stays selected. */
internal class SettingsUIModelImpl(
    override val scope: CoroutineScope,
    getSettings: GetCalculationSettingsUseCase,
    private val setChosenGrade: SetChosenGradePercentageUseCase,
    private val setShownDecimals: SetShownDecimalsUseCase,
) : SettingsUIModel {
    override val uiState: StateFlow<SettingsUIState> = getSettings()
        .map(::stateOf)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = stateOf(stored = null))

    override fun sendCommand(command: SettingsCommand) {
        when (command) {
            is SettingsCommand.ChooseGradePercentage -> store { setChosenGrade(command.option) }
            is SettingsCommand.ChooseDecimals -> store { setShownDecimals(command.option) }
        }
    }

    /** Whoever taps an option and closes the window at once has chosen it all the same. */
    private fun store(write: suspend () -> Unit) {
        scope.launch { withContext(NonCancellable) { write() } }
    }

    private fun stateOf(stored: CalculationSettings?): SettingsUIState {
        val settings = stored ?: CalculationSettings()
        return SettingsUIState(
            chosenGrade = stored?.chosenGrade,
            exampleStart = ChosenGradeExample.startText,
            exampleNext = ChosenGradeExample.nextText,
            options = ChosenGradePercentage.entries.map { option ->
                ChosenGradeOption(
                    option = option,
                    exampleText = ChosenGradeExample.percentText(settings.copy(chosenGrade = option)),
                    isSelected = option == stored?.chosenGrade,
                )
            }.toImmutableList(),
            decimals = stored?.decimals,
            roundingExample = RoundingExample.of(settings),
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
