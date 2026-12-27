package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Capture is on for [block] only: what it does is a change of this device, to be sent, although a pull makes it. If it
 * throws, the savepoint or the transaction takes the switch back with everything else.
 */
internal suspend fun SyncTransaction.recorded(block: suspend SyncTransaction.() -> Unit) {
    state.setCapture(true)
    block()
    state.setCapture(false)
}
