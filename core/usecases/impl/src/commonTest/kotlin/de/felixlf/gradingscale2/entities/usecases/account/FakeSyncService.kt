package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import kotlinx.coroutines.flow.MutableStateFlow

/** A status set by the test. It writes into [calls] when it is asked for something. */
internal class FakeSyncService(private val calls: MutableList<String>) : SyncService {
    override val status = MutableStateFlow(SyncStatus(SyncPhase.Synced, waitingChanges = 0))

    override val activity = MutableStateFlow(SyncActivity(isRunning = false, lastSynced = null))

    var onSyncNow: () -> Unit = {}

    override fun start() = Unit

    override fun syncNow() {
        calls += "syncNow"
        onSyncNow()
    }

    /** What the server says when it is asked. */
    var serverCopy = ServerCopy.Present
    var whileChecking: suspend () -> Unit = {}

    override suspend fun checkServerCopy(): ServerCopy {
        calls += "check"
        whileChecking()
        return serverCopy
    }

    override suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T {
        calls += "removeEntry"
        return try {
            signOut()
        } finally {
            calls += "entryAllowed"
        }
    }
}
