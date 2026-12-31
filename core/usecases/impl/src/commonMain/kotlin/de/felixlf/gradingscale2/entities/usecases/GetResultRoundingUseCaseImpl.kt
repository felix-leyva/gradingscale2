package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class GetResultRoundingUseCaseImpl(
    private val getCalculationSettings: GetCalculationSettingsUseCase,
) : GetResultRoundingUseCase {
    /** The settings also change with the percentage of a chosen grade, which no text depends on. */
    override fun invoke(): Flow<ResultRounding> =
        getCalculationSettings().map(CalculationStrategies::resultRounding).distinctUntilChanged()
}
