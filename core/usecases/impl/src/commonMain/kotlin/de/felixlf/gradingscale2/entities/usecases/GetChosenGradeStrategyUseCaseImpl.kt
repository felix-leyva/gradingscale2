package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ChosenGradeStrategy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class GetChosenGradeStrategyUseCaseImpl(
    private val getCalculationSettings: GetCalculationSettingsUseCase,
) : GetChosenGradeStrategyUseCase {
    override fun invoke(): Flow<ChosenGradeStrategy> = getCalculationSettings().map(CalculationStrategies::chosenGrade)
}
