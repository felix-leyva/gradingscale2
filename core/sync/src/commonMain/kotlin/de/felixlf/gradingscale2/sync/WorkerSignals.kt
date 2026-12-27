package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What a [SyncWorker] listens to. [starts]: "Sync now", or the device has a network again. */
internal class WorkerSignals(
    val starts: Flow<Unit>,
    val doorbell: Flow<DoorbellSignal>,
    val newestEntry: StateFlow<Long>,
    val visibility: AppVisibility,
)
