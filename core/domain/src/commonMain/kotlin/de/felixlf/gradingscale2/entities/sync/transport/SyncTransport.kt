package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import kotlinx.coroutines.flow.Flow

/**
 * The server as the sync engine sees it (architecture §5.1 and §6 in gradingscale2design), for one signed-in account
 * and one device. The plain calls never retry or refresh a token: after a refusal only the engine knows whether to ask
 * again (§4.3).
 */
interface SyncTransport {
    /** Sends [FrozenBatch.body] unchanged, so a resend is the same request. */
    suspend fun push(batch: FrozenBatch): PushOutcome

    suspend fun meta(): Either<TransportError, ServerMeta>

    /** `/config/sync`: the gates the engine reads before it pushes (§6.5). */
    suspend fun config(): Either<TransportError, ServerSyncConfig>

    /** Whether the account is marked for deletion, which stops every device (§4.3, §13.3). */
    suspend fun isAccountDeleting(): Either<TransportError, Boolean>

    /** Rows with `since <= updatedAt <= until`, oldest first, about [limit] per page. */
    suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage>

    /**
     * Replaces the entry of this device in [ServerMeta.devices]. It wakes no other device and changes no row, and a failure is
     * no reason to stop a sync.
     */
    suspend fun writeOwnDevice(device: DeviceDescription): Either<TransportError, Unit>

    /**
     * For a sign-out: the entry goes from [ServerMeta.devices], the ack stays. Best effort: without it the device stays in the
     * list of the others. An entry that is not there is Right too.
     */
    suspend fun removeOwnDevice(): Either<TransportError, Unit>

    /**
     * Stores at [ServerMeta.acceptedTerms] that the teacher accepted [version] of the terms for students' data, with the
     * server's time. It wakes no other device and changes no row. Without it the server refuses the first push of an account.
     * An accepted version is never written again or lowered: that is [TransportError.Refused].
     */
    suspend fun acceptTerms(version: Int): Either<TransportError, Unit>

    /** Cold. Reconnects with backoff until the collector is cancelled. */
    fun doorbell(): Flow<DoorbellSignal>
}
