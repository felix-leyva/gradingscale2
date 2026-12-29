package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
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
        val epoch = meta().epoch
        ensure(start.knowsNoEpoch || start.isOfEpoch(epoch)) { PullProblem.EpochChanged }
        // Nobody has pushed yet, so the account has no rows.
        if (epoch == null) return@either false

        pull(PullBasis.of(uid, start), epoch).isNews
    }

    /**
     * The basis moves on with each page, so of two pulls at once the slower one stops. No upper limit: a row that another
     * device writes again meanwhile moves to a later page. With a limit it would be in none, and look as if it did not exist.
     */
    private suspend fun Raise<PullProblem>.pull(start: PullBasis, epoch: Long): PulledPages {
        var pulled = PulledPages(start, isNews = false)
        val firstSince = maxOf(0L, start.cursor - OVERLAP_MS)
        var since: Long? = firstSince
        while (since != null) {
            val page = transport.pull(since, until = Long.MAX_VALUE, PAGE_SIZE).mapLeft { PullProblem.Server(it) }.bind()
            val isExpected = start.epoch != null && since == firstSince && !hasLostRows(start, page)
            if (page.nextSince == null && !isExpected) ensureSameEpoch(epoch)
            if (page.nextSince == null && start.resync != null) {
                ensureNotDeleted()
                if (hasLostRows(pulled.basis, page)) beginAgain(pulled.basis)
            }
            val applied = pages.apply(pulled.basis, page, epoch).bind()
            pulled = PulledPages(pulled.basis.copy(cursor = applied.cursor), isNews = pulled.isNews || applied.isNews)
            since = page.nextSince
        }
        return pulled
    }

    /**
     * The epoch says "this device has everything of it", so the server must still have it after a first or a complete download.
     * A longer pull asks too: an account that was deleted between two pages answers with an empty last one. Asked before that
     * page is applied, because what waits for it must not be decided from a mix of two epochs. One page alone comes right after
     * the first question, so for that one [hasLostRows] decides.
     */
    private suspend fun Raise<PullProblem>.ensureSameEpoch(epoch: Long) =
        ensure(meta().epoch == epoch) { PullProblem.EpochChanged }

    /**
     * The last page of a complete download removes what the account no longer has, so nothing may speak for a deletion of the
     * account. The epoch went before. The caller asks for the marker again and finds the reason.
     */
    private suspend fun Raise<PullProblem>.ensureNotDeleted() =
        ensure(!transport.isAccountDeleting().mapLeft { PullProblem.Server(it) }.bind()) { PullProblem.EpochChanged }

    /**
     * The account was emptied during the download. The rows that never came are not missing, and those that came are not on the
     * server any more. From the start the account is simply empty, so everything here is sent again. It cannot go on for ever:
     * without a cursor an empty answer ends the download, so the account has to be filled and emptied again for each new start.
     */
    private suspend fun Raise<PullProblem>.beginAgain(basis: PullBasis): Nothing {
        raise(inStore { basis.problemIn(this) ?: PullProblem.EpochChanged.also { downloadFromStart() } })
    }

    /**
     * The row that set the cursor always comes again, or a newer version of it: without any row the server's data is gone. True
     * for every page, because each begins at the cursor or before it.
     */
    private fun hasLostRows(basis: PullBasis, page: PullPage): Boolean =
        basis.cursor > 0 && page.rows.isEmpty() && page.unreadable.isEmpty()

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
