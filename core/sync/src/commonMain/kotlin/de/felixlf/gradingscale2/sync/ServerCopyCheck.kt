package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.merge
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** For all requests together. A sign-out waits for it. */
private val LONGEST_WAIT = 5.seconds

/**
 * Whether the account of the stored owner still has what this device has sent or received. The status cannot tell: it is as old
 * as the last round, and a missing epoch looks like "syncing" there. Whatever goes wrong is [ServerCopy.Unknown].
 */
internal class ServerCopyCheck(private val parts: SyncParts) {
    suspend fun ask(): ServerCopy =
        attempt("Looking for the data on the server") { withTimeoutOrNull(LONGEST_WAIT) { look() } }.getOrNull() ?: ServerCopy.Unknown

    private suspend fun look(): ServerCopy {
        val owner = parts.feed.owner().first()
        val uid = owner.uid ?: return ServerCopy.Unknown
        val deviceId = owner.deviceId ?: return ServerCopy.Unknown
        val reader = ServerReader(uid, parts.server.transport(uid, deviceId), parts.accounts)
        return compare(reader, OwnStore(uid, deviceId, parts.store))
    }

    /** The marker comes before the data goes, so a missing epoch asks for it once more. */
    private suspend fun compare(reader: ServerReader, store: OwnStore): ServerCopy = either<ServerCopy, ServerCopy> {
        ensure(!reader.isAccountDeleting().orCopy().bind()) { ServerCopy.AccountDeleted }
        // Before the server's, so that an epoch which is made just now is not taken for another one
        val known = store.transaction { it }.orCopy().bind()
        val copy = copyOf(known, reader.meta().orCopy().bind())
        if (copy == ServerCopy.Missing && reader.isAccountDeleting().getOrElse { false }) ServerCopy.AccountDeleted else copy
    }.merge()

    /**
     * A device without an epoch has not finished its first sync, so nobody can say what of its rows the account had. Except in
     * an account without rows, where this device has sent nothing either: all it has counts as unsent. A full download that
     * still runs is the same: only its last page tells which rows the account no longer has.
     */
    private fun copyOf(known: SyncState, server: ServerMeta): ServerCopy = when {
        !known.isOfEpoch(server.epoch) -> if (known.knowsNoEpoch) ServerCopy.Unknown else ServerCopy.Missing
        known.resync != null -> ServerCopy.Unknown
        known.knowsNoEpoch && !known.isFirstSyncDone -> ServerCopy.Unknown
        else -> ServerCopy.Present
    }

    private fun <T> Either<PushResult, T>.orCopy(): Either<ServerCopy, T> = fold(
        ifLeft = { (if (it == PushResult.Paused(SyncPause.ACCOUNT_DELETED)) ServerCopy.AccountDeleted else ServerCopy.Unknown).left() },
        ifRight = { it.right() },
    )
}
