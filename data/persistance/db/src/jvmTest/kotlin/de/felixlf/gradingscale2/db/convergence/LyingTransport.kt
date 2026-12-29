package de.felixlf.gradingscale2.db.convergence

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlinx.collections.immutable.toImmutableList

/** Never mentions [hiddenRow] in a pull, as an engine that skips a row would not see it either. */
internal class LyingTransport(private val delegate: SyncTransport, private val hiddenRow: String) : SyncTransport by delegate {
    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> =
        delegate.pull(since, until, limit).map { page ->
            PullPage(page.rows.filter { it.rowKey != hiddenRow }.toImmutableList(), page.unreadable, page.nextSince, page.newestUpdatedAt)
        }
}
