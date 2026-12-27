package de.felixlf.gradingscale2.sync

import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One call at a time. That covers this instance; two on one database are kept apart by the batch id in every `Outbox` call:
 * the late one changes nothing and ends as [PushResult.TryLater].
 */
internal class PushChangesImpl(private val newRun: () -> PushRun) : PushChanges {
    private val mutex = Mutex()

    override suspend fun resolve(): PushResult = mutex.withLock { resultOf(newRun().resolve()) }

    override suspend fun push(): PushResult = mutex.withLock { resultOf(newRun().push()) }

    private fun resultOf(run: Either<PushResult, Unit>): PushResult = run.fold(ifLeft = { it }, ifRight = { PushResult.Done })
}
