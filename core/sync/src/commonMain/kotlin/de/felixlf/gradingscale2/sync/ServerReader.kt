package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.sync.transport.syncToken

/**
 * What one call of [PushChanges], or the check in a [SyncRound], reads from the server. A refused read is explained here, so
 * that Left is always a result.
 */
internal class ServerReader(
    private val uid: String,
    private val transport: SyncTransport,
    private val accounts: AccountService,
) {
    private var mayWrite = false

    /** At most once per call: a fresh token that is refused too is refused for another reason. */
    var hasRefreshedToken = false
        private set

    suspend fun meta(): Either<PushResult, ServerMeta> = readMeta {
        if (hasRefreshedToken) whyNothingCanBeRead().left() else metaWithFreshToken()
    }

    suspend fun config(): Either<PushResult, ServerSyncConfig> = transport.config().mapLeft { it.toPushResult() }

    /** Asks until the answer was yes once. */
    suspend fun pauseOfWriting(): Either<PushResult, SyncPause?> = either {
        if (mayWrite) return@either null
        config().bind().pauseOfWriting().also { mayWrite = it == null }
    }

    /** An account that is being deleted refuses every write, but can still be read (§13.3). */
    suspend fun isAccountDeleting(): Either<PushResult, Boolean> = transport.isAccountDeleting().mapLeft {
        if (it == TransportError.Refused) PushResult.Paused(SyncPause.SIGN_IN_EXPIRED) else it.toPushResult()
    }

    /**
     * [stop], unless it is a full resync of a deleted account. Its data is gone from the server while the marker stays, so it
     * looks like another epoch, and a resync would take the empty account for the truth (§13.3). The marker comes first and
     * goes last, so asking after the epoch is early enough.
     */
    suspend fun unlessDeleted(stop: PushResult): PushResult = if (stop == PushResult.FullResyncNeeded) {
        isAccountDeleting().fold(ifLeft = { it }, ifRight = { if (it) PushResult.Paused(SyncPause.ACCOUNT_DELETED) else stop })
    } else {
        stop
    }

    private suspend fun metaWithFreshToken(): Either<PushResult, ServerMeta> = either {
        hasRefreshedToken = true
        accounts.syncToken(uid, forceRefresh = true).mapLeft { it.toPushResult() }.bind()
        readMeta { whyNothingCanBeRead().left() }.bind()
    }

    private suspend fun readMeta(ifRefused: suspend () -> Either<PushResult, ServerMeta>): Either<PushResult, ServerMeta> =
        transport.meta().fold(
            ifLeft = { if (it == TransportError.Refused) ifRefused() else it.toPushResult().left() },
            ifRight = { Either.Right(it) },
        )

    /** Any signed-in user may read the state of the own account, but the data only with a confirmed address. */
    private suspend fun whyNothingCanBeRead(): PushResult = isAccountDeleting().fold(
        ifLeft = { it },
        ifRight = { PushResult.Paused(if (it) SyncPause.ACCOUNT_DELETED else SyncPause.EMAIL_NOT_CONFIRMED) },
    )
}
