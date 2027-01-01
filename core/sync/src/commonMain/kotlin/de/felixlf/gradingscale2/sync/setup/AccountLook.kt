package de.felixlf.gradingscale2.sync.setup

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.StudentDataTerms
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.ServerReader
import de.felixlf.gradingscale2.sync.pauseOfSync
import de.felixlf.gradingscale2.sync.toPushResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Reads all rows of an account into memory and writes no row, neither here nor there. A partial answer is none: the teacher
 * may remove data because of what this says.
 */
internal class AccountLook(
    private val server: SyncServer,
    private val accounts: AccountService,
    private val newDeviceId: () -> String,
) {
    suspend fun look(uid: String): Either<SetupObstacle, AccountSnapshot> {
        // This device has no id in the account yet, and nothing is written under this one
        val transport = server.transport(uid, newDeviceId())
        val reader = ServerReader(uid, transport, accounts)
        return either { read(uid, transport, reader) }.fold(
            ifLeft = { obstacleOf(it, transport).left() },
            ifRight = { Either.Right(it) },
        )
    }

    /** Stores in the account what its teacher has just accepted. Only a [look] afterwards says that it is there. */
    suspend fun acceptTerms(uid: String): Either<SetupObstacle, Unit> {
        val transport = server.transport(uid, newDeviceId())
        return transport.acceptTerms(StudentDataTerms.VERSION).mapLeft { obstacleOf(it.toPushResult(), transport) }
    }

    /** One small read: whether an answer about this account could get through at all. */
    suspend fun canReach(uid: String): Boolean =
        server.transport(uid, newDeviceId()).config() != TransportError.Unreachable.left()

    /**
     * The marker goes first, because an account that is being deleted looks like a new or an emptied one (§13.3), and once
     * more at the end. The epoch must be the same before and after the pages, or they are of two states of the account.
     */
    private suspend fun Raise<PushResult>.read(uid: String, transport: SyncTransport, reader: ServerReader): AccountSnapshot {
        ensureAccountStays(reader)
        reader.config().bind().pauseOfSync()?.let { raise(PushResult.Paused(it)) }
        val meta = reader.meta().bind()
        val pages = allPages(transport)
        val metaAfterwards = reader.meta().bind()
        if (metaAfterwards.epoch != meta.epoch) raise(reader.unlessDeleted(PushResult.FullResyncNeeded))
        ensureAccountStays(reader)
        return AccountSnapshot(uid, AccountContent.of(pages), meta.lastWrite, meta.devices, metaAfterwards.acceptedTerms)
    }

    private suspend fun Raise<PushResult>.ensureAccountStays(reader: ServerReader) =
        ensure(!reader.isAccountDeleting().bind()) { PushResult.Paused(SyncPause.ACCOUNT_DELETED) }

    private suspend fun Raise<PushResult>.allPages(transport: SyncTransport): ImmutableList<PullPage> {
        val pages = mutableListOf<PullPage>()
        var since: Long? = 0L
        while (since != null) {
            val page = transport.pull(since, until = Long.MAX_VALUE, PAGE_SIZE).mapLeft { it.toPushResult() }.bind()
            pages += page
            since = page.nextSince
        }
        return pages.toImmutableList()
    }

    /** As after a round: "offline" only if the server cannot be reached now. */
    private suspend fun obstacleOf(result: PushResult, transport: SyncTransport): SetupObstacle = when {
        result is PushResult.Paused -> SetupObstacle.Paused(result.reason)
        transport.config() == TransportError.Unreachable.left() -> SetupObstacle.Offline
        else -> SetupObstacle.TryLater
    }

    private companion object {
        const val PAGE_SIZE = 2_000
    }
}
