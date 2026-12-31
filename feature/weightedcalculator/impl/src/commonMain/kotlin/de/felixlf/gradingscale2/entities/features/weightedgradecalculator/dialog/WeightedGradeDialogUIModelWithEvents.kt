package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ChosenGradeStrategy
import de.felixlf.gradingscale2.entities.uimodel.MoleculeUIModelWithEvents
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.uimodel.asState
import de.felixlf.gradingscale2.entities.usecases.GetChosenGradeStrategyUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow

internal class WeightedGradeDialogUIModelWithEvents(
    override val stateProducer: StateProducer,
    private val getChosenGradeStrategyUseCase: GetChosenGradeStrategyUseCase,
    private val getResultRoundingUseCase: GetResultRoundingUseCase,
) : MoleculeUIModelWithEvents<WeightedGradeDialogUIState, WeightedGradeDialogCommand, WeightedGradeDialogEvent> {
    override val events: Channel<WeightedGradeDialogEvent> = Channel()
    private var gradeScale: GradeScale? by mutableStateOf(null)
    private var percentage: Double? by mutableStateOf(null)
    private var weight: Double? by mutableStateOf(null)

    // Not observed state: a changed setting must not touch what is on screen, it counts from the next choice on.
    private var chosenGrade: ChosenGradeStrategy = CalculationStrategies.default

    override val uiState: StateFlow<WeightedGradeDialogUIState> by stateProducer {
        LaunchedEffect(Unit) { getChosenGradeStrategyUseCase().collect { chosenGrade = it } }
        val rounding = remember { getResultRoundingUseCase() }.asState(CalculationStrategies.defaultRounding)

        WeightedGradeDialogUIState(
            gradeScale = gradeScale,
            percentage = percentage,
            weight = weight,
            rounding = rounding,
        )
    }

    override fun sendCommand(command: WeightedGradeDialogCommand) {
        when (command) {
            is WeightedGradeDialogCommand.Init -> {
                gradeScale = command.gradeScale
                percentage = command.weightedGrade.percentage
                weight = command.weightedGrade.weight
            }

            is WeightedGradeDialogCommand.SelectGradeName -> {
                val currentScale = gradeScale ?: return
                percentage = chosenGrade.percentageOrNull(currentScale, command.name) ?: return
            }

            is WeightedGradeDialogCommand.SetPercentage -> {
                val newPercentage = acceptedPercent(command.percentage) ?: return
                percentage = newPercentage / 100
            }

            is WeightedGradeDialogCommand.SetRelativeWeight -> {
                val relativeWeight = acceptedAmount(command.relativeWeight) ?: return
                val currentWeight = weight ?: return

                when {
                    relativeWeight > currentWeight -> {
                        this.weight = relativeWeight
                        percentage = 1.0
                    }

                    else -> percentage = (relativeWeight / currentWeight).coerceIn(0.0, 1.0)
                }
            }

            is WeightedGradeDialogCommand.SetWeight -> {
                weight = acceptedAmount(command.weight) ?: return
            }
        }
    }
}
