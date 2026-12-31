package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Who waits for the one open dialog. Main thread only. Generic, as `Uri` does not exist in a host test. */
internal class PendingPick<Target : Any>(
    /** A picked target that nobody gets: the caller cleans it up and tells the teacher. Once per target. */
    private val onLost: (Target) -> Unit,
) {
    private var waiting: CancellableContinuation<Either<ExportSaveStop, Target>>? = null

    /** [open] gets `isWaiting`, so that no dialog opens for a window that was closed meanwhile. */
    suspend fun await(open: (isWaiting: () -> Boolean) -> Unit): Either<ExportSaveStop, Target> =
        suspendCancellableCoroutine { continuation ->
            waiting = continuation
            open { continuation.isActive }
        }

    /** [target] null = cancelled. */
    fun answer(target: Target?) {
        val waiter = takeWaiting()
        when {
            target == null -> waiter?.resume(ExportSaveStop.Cancelled.left())
            waiter == null -> onLost(target)
            else -> waiter.deliver(target)
        }
    }

    fun fail() {
        takeWaiting()?.resume(ExportSaveStop.Failed.left())
    }

    private fun takeWaiting() = waiting?.takeIf { it.isActive }.also { waiting = null }

    /** The waiting window can still close between this answer and its turn to run. */
    private fun CancellableContinuation<Either<ExportSaveStop, Target>>.deliver(target: Target) =
        resume(target.right()) { _, _, _ -> onLost(target) }
}
