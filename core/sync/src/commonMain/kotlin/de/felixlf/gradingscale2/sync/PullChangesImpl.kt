package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Each page moves the cursor, so an interrupted download goes on where it stopped (§6.5). */
internal class PullChangesImpl(
    private val uid: String,
    private val store: SyncStore,
    private val transport: SyncTransport,
    private val pages: PageApplier,
) : PullChanges {
    override suspend fun invoke(): Either<PullProblem, Boolean> = either {
        val start = inStore { state.read() }
        ensure(start.uid == uid) { PullProblem.Server(TransportError.OtherAccount) }
        val meta = meta()
        val epoch = meta.epoch
        // Nobody has pushed yet, so the account has no rows.
        if (start.epoch == null && epoch == null) return@either false
        ensure(epoch != null && (start.epoch == null || start.epoch == epoch)) { PullProblem.EpochChanged }

        val pulled = pull(PullBasis(uid, start.epoch, start.cursor), until = meta.lastWrite ?: start.cursor)
        if (start.epoch == null) finishFirstDownload(pulled.basis, epoch)
        pulled.isNews
    }

    /** The basis moves on with each page, so of two pulls at once the slower one stops. */
    private suspend fun Raise<PullProblem>.pull(start: PullBasis, until: Long): PulledPages {
        var pulled = PulledPages(start, isNews = false)
        var since: Long? = maxOf(0L, start.cursor - OVERLAP_MS)
        while (since != null) {
            val page = transport.pull(since, until, PAGE_SIZE).mapLeft { PullProblem.Server(it) }.bind()
            val applied = pages.apply(pulled.basis, page).bind()
            pulled = PulledPages(pulled.basis.copy(cursor = applied.cursor), isNews = pulled.isNews || applied.isNews)
            since = page.nextSince
        }
        return pulled
    }

    /** The epoch says "this device has everything of it", so the server must still have it after the last page. */
    private suspend fun Raise<PullProblem>.finishFirstDownload(basis: PullBasis, epoch: Long) {
        ensure(meta().epoch == epoch) { PullProblem.EpochChanged }
        val problem = inStore { basis.problemIn(this).also { if (it == null) state.setEpoch(epoch) } }
        if (problem != null) raise(problem)
    }

    private suspend fun Raise<PullProblem>.meta(): ServerMeta = transport.meta().mapLeft { PullProblem.Server(it) }.bind()

    private suspend fun <T> Raise<PullProblem>.inStore(block: suspend SyncTransaction.() -> T): T =
        store.transaction(block).getOrElse { raise(PullProblem.NotStored) }

    private companion object {
        /** For timestamps out of commit order. Rows that are known already are skipped. */
        const val OVERLAP_MS = 10_000L

        /** Four times a push batch, whose rows share one time: with less, a page would often have to be asked for twice. */
        const val PAGE_SIZE = 2_000
    }
}
