package de.felixlf.gradingscale2.entities.sync

import kotlinx.coroutines.flow.StateFlow

/** What the UI may know about sync, and the only way it can start it. One instance in the app. */
interface SyncService {
    val status: StateFlow<SyncStatus>

    /** Apart from [status], because it moves with every round and nothing that shows a state may flicker with it. */
    val activity: StateFlow<SyncActivity>

    /** Once the database may be used (web opens it late). Calling it again changes nothing. */
    fun start()

    /** "Sync now": also in a pause, because the teacher may just have solved it. */
    fun syncNow()

    /** Asks the server now, a few seconds at most, before somebody deletes what is on this device. Changes nothing. */
    suspend fun checkServerCopy(): ServerCopy

    /**
     * For a sign-out, which [signOut] does. First the entry of this device leaves the list of devices of the account, as far
     * as that works within a few seconds: without that it stays. Until [signOut] has ended this device writes no entry, so
     * that a removed one cannot come back. A later sync writes it again, also if [signOut] failed.
     */
    suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T
}
