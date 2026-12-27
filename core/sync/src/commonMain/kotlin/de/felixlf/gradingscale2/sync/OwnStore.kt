package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/**
 * The database as long as it belongs to [uid] and [deviceId], which every transaction checks again. Otherwise account B
 * would send the batch of A, and under a new device id no ack could ever name the old batch.
 */
internal class OwnStore(
    private val uid: String,
    private val deviceId: String,
    private val store: SyncStore,
) {
    suspend fun <T> transaction(block: suspend SyncTransaction.(SyncState) -> T): Either<PushResult, T> = store
        .transaction<Either<PushResult, T>> {
            val state = state.read()
            if (state.uid == uid && state.deviceId == deviceId) block(state).right() else PushResult.StateMismatch.left()
        }
        .getOrElse { PushResult.TryLater.left() }

    /** Null while the account is still the one this device has downloaded, or both are empty. */
    suspend fun reasonOfEpoch(server: ServerMeta): Either<PushResult, PushResult?> =
        transaction { state -> PushResult.FullResyncNeeded.takeIf { state.epoch != server.epoch } }
}
