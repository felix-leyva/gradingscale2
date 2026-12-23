package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

/** Knows whether code is running on it right now, so a test can tell on which dispatcher a calculation happens. */
internal class BlockTrackingDispatcher(
    private val delegate: CoroutineDispatcher,
) : CoroutineDispatcher() {
    var isRunning = false
        private set

    override fun dispatch(context: CoroutineContext, block: Runnable) = delegate.dispatch(
        context,
        Runnable {
            isRunning = true
            try {
                block.run()
            } finally {
                isRunning = false
            }
        },
    )
}
