package de.felixlf.gradingscale2.entities.usecases.account

import kotlinx.coroutines.flow.Flow

/**
 * Finds out while it is collected that the account was deleted on another device. Emits after each question that was stored
 * since then ([UnfinishedDeletion.LocalData]), not for one from an earlier start. Never ends, because another account can follow
 * on this device.
 */
fun interface WatchAccountDeletedElsewhereUseCase {
    operator fun invoke(): Flow<Unit>
}
