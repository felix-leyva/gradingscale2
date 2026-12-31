package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.settings.ChosenGradeStrategy
import kotlinx.coroutines.flow.Flow

/** What the calculators ask, so that they never see the setting. Emits again at once when it changes. */
fun interface GetChosenGradeStrategyUseCase {
    operator fun invoke(): Flow<ChosenGradeStrategy>
}
