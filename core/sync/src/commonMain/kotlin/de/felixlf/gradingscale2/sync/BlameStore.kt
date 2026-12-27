package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Writes what a [Blame] proves. A row counts as refused only while it still has the content and the rev that were refused. */
internal class BlameStore(private val store: OwnStore) {
    /** Ends the proven rows, and gives rows that failed in an earlier run a second chance now that their group is accepted. */
    suspend fun apply(blame: Blame): Either<PushResult, Blame> = store.transaction { retryProvisional(failProven(blame)) }

    /**
     * Right: every accused row is `FAILED`. Without an accepted row of its group that needs at most two of them, those of
     * earlier runs included. Otherwise they go to the end of the queue, out of the way of the next run. [isStopped]: there
     * was more to send, so nothing can be concluded.
     */
    suspend fun finish(blame: Blame, isStopped: Boolean): Either<PushResult, Unit> = either {
        val areAllFailed = store.transaction {
            blame.open.groupBy(RowGroup::of).map { (group, rows) -> finish(group, rows, isStopped) }.all { it }
        }.bind()
        ensure(areAllFailed && !isStopped) { PushResult.TryLater }
    }

    private suspend fun SyncTransaction.failProven(blame: Blame): Blame = blame.proven.fold(blame) { current, row ->
        if (isStillRefused(row)) {
            changes.settle(row.key, SyncableStatus.FAILED, blame.codeOf(row))
            current.settled(row)
        } else {
            current.acquitted(row)
        }
    }

    private suspend fun SyncTransaction.retryProvisional(blame: Blame): Blame =
        blame.acceptedGroups.fold(blame) { current, group ->
            val keys = changes.failed(group.provisionalCode, group.collection)
                .filter { it !in current.leftOut }
                .take(current.retriesLeft(group))
            keys.forEach { changes.mark(it) }
            current.retried(keys, group)
        }

    /** Whether all of [rows] are `FAILED` now. */
    private suspend fun SyncTransaction.finish(group: RowGroup, rows: List<FrozenRow>, isStopped: Boolean): Boolean {
        val refused = rows.filter { isStillRefused(it) }
        val failedBefore = changes.failed(group.provisionalCode, group.collection).size
        val canFail = !isStopped && !Blame.isGeneralFault(refused.size + failedBefore)
        refused.forEach {
            if (canFail) changes.settle(it.key, SyncableStatus.FAILED, group.provisionalCode) else moveToEnd(it.key)
        }
        return canFail && refused.size == rows.size
    }

    private suspend fun SyncTransaction.moveToEnd(key: RowKey) {
        changes.drop(key)
        changes.mark(key)
    }

    private suspend fun SyncTransaction.isStillRefused(row: FrozenRow): Boolean {
        val known = knownRows.find(row.key)
        val hasSameContent = when (val change = RowChange.between(localRows.read(row.key), known)) {
            is RowChange.Upsert -> change.hash == row.hash
            RowChange.Delete -> row.hash == null
            RowChange.Nothing, RowChange.Damaged -> false
        }
        return hasSameContent && known.nextRev() == row.rev
    }
}
