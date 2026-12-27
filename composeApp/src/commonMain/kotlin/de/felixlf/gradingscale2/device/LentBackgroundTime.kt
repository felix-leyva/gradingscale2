package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch

/**
 * Gives the time back when the block has ended, or at once when it is over: iOS ends an app that is late. Without time from
 * the system the block runs too, because the app is not stopped in the same moment.
 */
internal class LentBackgroundTime(private val system: SystemTime) : BackgroundTime {
    /** The block has a job of its own, so that the end of the time cancels the block and never the caller. */
    override suspend fun during(block: suspend () -> Unit) = coroutineScope {
        val work = launch(start = CoroutineStart.LAZY) { block() }
        val lent = MutableStateFlow<ULong?>(null)
        fun giveBack() {
            lent.getAndUpdate { null }?.let(system::end)
        }
        try {
            lent.value = system.begin {
                work.cancel()
                giveBack()
            }
            work.join()
        } finally {
            giveBack()
        }
    }
}
