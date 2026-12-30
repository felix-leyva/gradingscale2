package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The [SyncService] of a build without sync: whatever is called, nothing runs. */
internal data object SyncOff : SyncService {
    override val status: StateFlow<SyncStatus> = MutableStateFlow(SyncStatus(SyncPhase.Off, waitingChanges = 0)).asStateFlow()

    override val activity: StateFlow<SyncActivity> = MutableStateFlow(SyncActivity(isRunning = false, lastSynced = null)).asStateFlow()

    override fun start() = Unit

    override fun syncNow() = Unit

    override suspend fun checkServerCopy(): ServerCopy = ServerCopy.Unknown

    override suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T = signOut()
}
