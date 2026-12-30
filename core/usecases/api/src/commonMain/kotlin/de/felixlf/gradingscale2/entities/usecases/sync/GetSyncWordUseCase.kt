package de.felixlf.gradingscale2.entities.usecases.sync

import kotlinx.coroutines.flow.Flow

/** A screen may claim "synced" only when no row of the teacher was refused, which the status alone cannot tell. */
fun interface GetSyncWordUseCase {
    operator fun invoke(): Flow<SyncWord>
}
