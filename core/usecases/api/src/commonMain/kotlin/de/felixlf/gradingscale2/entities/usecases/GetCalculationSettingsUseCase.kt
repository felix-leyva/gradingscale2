package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import kotlinx.coroutines.flow.Flow

/** What the teacher set for the calculations of this device, for the screen that shows and changes it. */
fun interface GetCalculationSettingsUseCase {
    operator fun invoke(): Flow<CalculationSettings>
}
