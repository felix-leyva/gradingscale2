package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** One page of server rows is one transaction, so no screen sees half of it. No bad row stops the others. */
internal class PageApplier(
    private val store: SyncStore,
    private val appVersion: String,
    private val onParked: ParkedRowReport,
    private val rubricArrivals: RubricArrivalReport,
) {
    /**
     * [epoch] is stored with the last page of a first or a complete download. Left: nothing of [page] was written. A page
     * that has begun is written and reported also if the pull is cancelled meanwhile, and the cancellation is thrown
     * afterwards: the next pull knows these rows and would report nothing.
     */
    suspend fun apply(basis: PullBasis, page: PullPage, epoch: Long): Either<PullProblem, AppliedPage> {
        currentCoroutineContext().ensureActive()
        val applied = withContext(NonCancellable) { applyAndReport(basis, page, epoch) }
        currentCoroutineContext().ensureActive()
        return applied
    }

    private suspend fun applyAndReport(basis: PullBasis, page: PullPage, epoch: Long) = store
        .transaction { applyIn(this, basis, page, epoch) }
        .getOrElse { PullProblem.NotStored.left() }
        .onRight {
            reportParked(it)
            reportArrivals(it)
        }

    /** Capture is the first write, so that a busy database fails here and not in a single row. */
    private suspend fun applyIn(transaction: SyncTransaction, basis: PullBasis, page: PullPage, epoch: Long) = either {
        basis.problemIn(transaction)?.let { raise(it) }
        val state = transaction.state
        val wasCapturing = state.read().isCapturing
        state.setCapture(false)
        val cursor = maxOf(basis.cursor, page.newestUpdatedAt ?: basis.cursor)
        val resyncEnd = ResyncEnd(transaction).takeIf { basis.resync != null && page.isLast }
        val watch = RubricArrivalWatch(transaction.localRows)
        val rows = takeOver(transaction, page, watch, resyncEnd, mayRowsBeMissing = page.newestUpdatedAt != null)
        state.setCursor(cursor)
        if (basis.epoch == null && page.isLast) state.setEpoch(epoch)
        state.setCapture(wasCapturing)
        AppliedPage(cursor, rows, arrivalsOf(transaction, watch))
    }

    /** In a savepoint, as the settling of notices: a throw would else undo the page, with every pull. */
    private suspend fun arrivalsOf(transaction: SyncTransaction, watch: RubricArrivalWatch) =
        if (watch.hasWrites) {
            transaction.savepoint { watch.arrivals() }.getOrElse { persistentListOf() }
        } else {
            persistentListOf()
        }

    /**
     * [resyncEnd]: only on the last page of a complete download. [mayRowsBeMissing]: not if that page is empty, whatever came
     * before it, because an empty answer proves no deletion.
     */
    private suspend fun takeOver(
        transaction: SyncTransaction,
        page: PullPage,
        watch: RubricArrivalWatch,
        resyncEnd: ResyncEnd?,
        mayRowsBeMissing: Boolean,
    ): List<RowResult> {
        val parking = RowParking(transaction, appVersion, page.isLast)
        val due = parking.dueRows(page)
        val rows = if (resyncEnd != null && mayRowsBeMissing) due + resyncEnd.missingRows(due) else due
        val madeAgain = transaction.madeAgainKeys(rows)
        val deletedElsewhere = DeletedElsewhere(transaction, rows.filterNot { it.row.key in madeAgain })
        val tombstones = TombstoneApplier(transaction, deletedElsewhere, watch, page.isLast, madeAgain)
        val shelf = GradeShelf(transaction)
        val writer = ContentWriter(transaction, LostGrades(transaction, rows, shelf, deletedElsewhere), watch, page.isLast)
        val applier = RowApplier(transaction, parking, UpsertApplier(transaction, writer, shelf), tombstones)
        val results = rows.sortedBy { place(it.row.content) }.map { applier.apply(it) }
        if (page.isLast) OldCopyEntries(transaction).settle()
        resyncEnd?.settle()
        if (page.isLast) reconcile(transaction, writer, shelf, deletedElsewhere.keys)
        return results
    }

    /**
     * The repairs that look at the stored state, not at the page. So one that is refused or interrupted is made by the next pull.
     * With an applier of its own, because the first one remembers parents that the tombstones have deleted since.
     */
    private suspend fun reconcile(
        transaction: SyncTransaction,
        writer: ContentWriter,
        shelf: GradeShelf,
        deletedInPull: Set<RowKey>,
    ) {
        WaitingRows.of(transaction, UpsertApplier(transaction, writer, shelf), shelf).settle()
        RosterRepair(transaction).settle()
        ServerOrphans(transaction).markDeleted(deletedInPull)
        transaction.setAsideGrades.removeWithoutOwner()
        // In a savepoint of its own: a throw would else undo the last page, with every pull
        transaction.savepoint { notices.settle() }
    }

    /** Only then is the pull complete, and "not here" means that the server does not have it either. */
    private val PullPage.isLast: Boolean get() = nextSince == null

    /**
     * Upserts go parents first and tombstones after them, children first: an evaluation may have moved off a rubric that is
     * deleted in the same page.
     */
    private fun place(content: RemoteContent): Int = when (content) {
        RemoteContent.Unreadable -> 0
        is RemoteContent.Upsert -> 1 + content.item.key.collection.ordinal
        is RemoteContent.Tombstone -> 1 + SyncCollectionType.entries.size + placeOfDeletion(content.key.collection)
    }

    /**
     * Rubrics go before members and classes, unlike in the order of the parents: with a rubric go its evaluations, and one of
     * those would keep a class that is deleted in the same page. Scales go before their grades, which are the levels that have
     * to be copied.
     */
    private fun placeOfDeletion(collection: SyncCollectionType): Int = when (collection) {
        SyncCollectionType.CriterionGrades -> 0
        SyncCollectionType.RosterRows -> 1
        SyncCollectionType.Evaluations -> 2
        SyncCollectionType.Rubrics -> 3
        SyncCollectionType.ClassMembers -> 4
        SyncCollectionType.Students -> 5
        SyncCollectionType.Classes -> 6
        SyncCollectionType.GradeScales -> 7
        SyncCollectionType.Grades -> 8
    }

    private fun reportParked(page: AppliedPage) = page.rows.forEach { row ->
        row.newlyParkedAs?.let { onParked(row.collection, it) }
    }

    /** The page is written, so a listener that throws must not end the pull. */
    private fun reportArrivals(page: AppliedPage) = page.rubricArrivals.forEach { arrival ->
        Either.catch { rubricArrivals.arrived(arrival) }
            .onLeft { Napier.e { "The report of a changed rubric failed: ${it::class.simpleName}" } }
    }
}
