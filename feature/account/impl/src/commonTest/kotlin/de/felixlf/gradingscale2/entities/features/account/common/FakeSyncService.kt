package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeSyncService(phase: SyncPhase = SyncPhase.Synced) : SyncService {
    override val status = MutableStateFlow(SyncStatus(phase, waitingChanges = 0))

    override val activity = MutableStateFlow(SyncActivity(isRunning = false, lastSynced = null))

    override fun start() = Unit

    var requestedRounds = 0
        private set

    override fun syncNow() {
        requestedRounds++
    }

    override suspend fun checkServerCopy(): ServerCopy = error("not used")

    override suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T = error("not used")
}
