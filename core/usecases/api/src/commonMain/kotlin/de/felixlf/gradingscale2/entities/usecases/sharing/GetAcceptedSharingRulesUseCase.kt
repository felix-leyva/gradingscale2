package de.felixlf.gradingscale2.entities.usecases.sharing

import kotlinx.coroutines.flow.Flow

/** The version of the sharing rules accepted on this device; null when none was. */
fun interface GetAcceptedSharingRulesUseCase {
    operator fun invoke(): Flow<Int?>
}
