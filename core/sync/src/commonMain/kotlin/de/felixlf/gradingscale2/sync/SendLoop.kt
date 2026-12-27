package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** Sends batch after batch until nothing can be sent. Finds the rows the server refuses, so that they do not stop the others. */
internal class SendLoop(
    private val server: ServerReader,
    private val freezer: BatchFreezer,
    private val sender: BatchSender,
    private val pull: PullAfterRefusal,
    private val blameStore: BlameStore,
) {
    private var bisection = Bisection()
    private var blame = Blame()
    private var changedMeanwhile = 0

    /** [isAfterRefusal]: this call has already had a batch refused, the first one. */
    suspend fun run(isAfterRefusal: Boolean): Either<PushResult, Unit> = either {
        bisection = Bisection(hasRefusal = isAfterRefusal)
        var meta = server.meta().bind()
        server.pauseOfWriting().bind()?.let { raise(PushResult.Paused(it)) }
        while (!isStopped()) {
            val next = nextBatch(meta).bind() ?: break
            meta = send(next).bind()
        }
        blameStore.finish(blame, isStopped()).bind()
    }

    private fun isStopped(): Boolean = blame.isExhausted || changedMeanwhile > MAX_CHANGED_MEANWHILE

    private suspend fun nextBatch(meta: ServerMeta): Either<PushResult, NextBatch?> = either {
        val next = freeze(meta).bind()
        if (next != null || !bisection.hasSuspects) return@either next
        bisection = bisection.withoutSuspects()
        freeze(meta).bind()
    }

    /** Another worker on this database may have created the epoch since [meta] was read, so a difference is looked at twice. */
    private suspend fun freeze(meta: ServerMeta): Either<PushResult, NextBatch?> = either {
        val scope = BatchScope(bisection.candidates, bisection.maxRows, blame.leftOut, blame.closedGroups)
        val next = freezer.freeze(meta, scope)
        if (next.leftOrNull() != PushResult.FullResyncNeeded) return@either next.bind()
        freezer.freeze(server.meta().bind(), scope).bind()
    }

    private suspend fun send(next: NextBatch): Either<PushResult, ServerMeta> = either {
        val end = sender.send(next.batch, next.meta, asksWhy = needsFullCheck(next.rows)).bind()
        when (end) {
            is BatchEnd.Arrived -> accepted(next.rows).bind()
            is BatchEnd.GivenUp -> {
                end.reason?.let { raise(it) }
                refused(next.rows).bind()
            }
        }
        end.server
    }

    /** Before the first consequences of a refusal, and before a row is accused. The steps of a split in between do without. */
    private fun needsFullCheck(rows: List<FrozenRow>): Boolean = !bisection.hasRefusal || rows.size == 1

    private suspend fun accepted(rows: List<FrozenRow>): Either<PushResult, Unit> = either {
        bisection = bisection.accepted(rows.map { it.key })
        blame = blameStore.apply(blame.accepted(rows)).bind()
    }

    private suspend fun refused(rows: List<FrozenRow>): Either<PushResult, Unit> = either {
        val isFirst = !bisection.hasRefusal
        if (needsFullCheck(rows)) pull.pull().bind()
        if (isFirst || rows.size > 1) {
            bisection = bisection.refused(rows.map { it.key })
        } else {
            judge(rows.single()).bind()
        }
    }

    /** [row] was refused alone, and nothing else explains it. Is it still what would be sent? */
    private suspend fun judge(row: FrozenRow): Either<PushResult, Unit> = either {
        when (freezer.preview(row.key).bind()) {
            null -> {
                bisection = bisection.withoutSuspects()
            }
            row -> {
                bisection = bisection.accused()
                blame = blameStore.apply(blame.accused(row)).bind()
            }
            else -> {
                changedMeanwhile++
                bisection = bisection.refused(listOf(row.key))
            }
        }
    }

    private companion object {
        /** Each time the refused row had changed, by an edit or another device. */
        const val MAX_CHANGED_MEANWHILE = 5
    }
}
