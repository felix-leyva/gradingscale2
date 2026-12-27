package de.felixlf.gradingscale2.entities.sync.device

import kotlinx.coroutines.flow.Flow

/**
 * Emits when the device goes from no network to a network. A hint only: it ends a wait, and nothing relies on it, so an
 * implementation catches its own failures and then emits nothing.
 */
fun interface ConnectionReturns {
    fun signals(): Flow<Unit>
}
