package de.felixlf.gradingscale2.network.connection

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create

/** The monitor reports the present path right after its start. A cancelled one cannot start again, so each collector has its own. */
@OptIn(ExperimentalForeignApi::class)
internal fun networkPath(): Flow<Boolean> = callbackFlow {
    val monitor = nw_path_monitor_create()
    nw_path_monitor_set_queue(monitor, dispatch_queue_create("de.felixlf.gradingscale2.network", null))
    nw_path_monitor_set_update_handler(monitor) { path ->
        trySend(nw_path_get_status(path) == nw_path_status_satisfied)
    }
    nw_path_monitor_start(monitor)
    awaitClose { nw_path_monitor_cancel(monitor) }
}
