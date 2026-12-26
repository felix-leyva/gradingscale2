package de.felixlf.gradingscale2.network.sync

import kotlinx.coroutines.flow.Flow

/** One connection to the event stream: it completes or fails when the connection ends. */
internal fun interface DoorbellStream {
    fun connect(forceRefresh: Boolean): Flow<StreamEvent>
}
