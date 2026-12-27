package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.PullPage

/** One page of server rows is one transaction, so no screen sees half of it. No bad row stops the others. */
internal class PageApplier(
    private val store: SyncStore,
    private val appVersion: String,
    private val onParked: ParkedRowReport,
) {
    /** Left: nothing of [page] was written. */
    suspend fun apply(basis: PullBasis, page: PullPage): Either<PullProblem, AppliedPage> = store
        .transaction { applyIn(this, basis, page) }
        .getOrElse { PullProblem.NotStored.left() }
        .onRight(::reportParked)

    /** Capture is the first write, so that a busy database fails here and not in a single row. */
    private suspend fun applyIn(transaction: SyncTransaction, basis: PullBasis, page: PullPage) = either {
        basis.problemIn(transaction)?.let { raise(it) }
        val state = transaction.state
        val wasCapturing = state.read().isCapturing
        state.setCapture(false)
        val rows = takeOver(transaction, page)
        val cursor = maxOf(basis.cursor, page.newestUpdatedAt ?: basis.cursor)
        state.setCursor(cursor)
        state.setCapture(wasCapturing)
        AppliedPage(cursor, rows)
    }

    private suspend fun takeOver(transaction: SyncTransaction, page: PullPage): List<RowResult> {
        val parking = RowParking(transaction, appVersion)
        val rows = parking.dueRows(page)
        val deletedInPage = rows.mapNotNull { (it.row.content as? RemoteContent.Tombstone)?.key }.toSet()
        val applier = RowApplier(transaction, parking, UpsertApplier(transaction), TombstoneApplier(transaction, deletedInPage))
        return rows.sortedBy { place(it.row.content) }.map { applier.apply(it) }
    }

    /**
     * Upserts go parents first and tombstones after them, children first: an evaluation may have moved off a rubric that is
     * deleted in the same page.
     */
    private fun place(content: RemoteContent): Int = when (content) {
        RemoteContent.Unreadable -> 0
        is RemoteContent.Upsert -> 1 + content.item.key.collection.ordinal
        is RemoteContent.Tombstone -> Int.MAX_VALUE - content.key.collection.ordinal
    }

    private fun reportParked(page: AppliedPage) = page.rows.forEach { row ->
        row.newlyParkedAs?.let { onParked(row.collection, it) }
    }
}
