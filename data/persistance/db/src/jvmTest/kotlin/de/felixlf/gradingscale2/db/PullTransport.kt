package de.felixlf.gradingscale2.db

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** The line of one device, with small pages and a look at each request. */
internal class PullTransport(
    private val delegate: SyncTransport,
    private val limit: Int = Int.MAX_VALUE,
) : SyncTransport by delegate {
    val pulls = mutableListOf<PullRequest>()
    var metaRequests = 0
        private set

    /** While the answer to the nth page (from 1) is on its way. */
    var onPageAnswered: suspend (number: Int) -> Unit = {}

    /** Before the nth question for `meta` (from 1) arrives. */
    var onMetaAsked: suspend (number: Int) -> Unit = {}

    override suspend fun meta(): Either<TransportError, ServerMeta> {
        onMetaAsked(++metaRequests)
        return delegate.meta()
    }

    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> {
        pulls += PullRequest(since, until, limit)
        return delegate.pull(since, until, minOf(limit, this.limit)).also { onPageAnswered(pulls.size) }
    }
}
