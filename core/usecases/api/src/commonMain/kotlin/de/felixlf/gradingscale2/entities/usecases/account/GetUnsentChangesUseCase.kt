package de.felixlf.gradingscale2.entities.usecases.account

import kotlinx.coroutines.flow.Flow

/**
 * What exists only on this device, waiting and refused changes and grades set aside, for the warning of the sign-out sheet.
 * 0 while the data belongs to no account, so the sheet that warns is shown only when it has an owner.
 */
fun interface GetUnsentChangesUseCase {
    operator fun invoke(): Flow<Int>
}
