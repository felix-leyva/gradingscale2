package de.felixlf.gradingscale2.entities.sync

import kotlinx.coroutines.flow.StateFlow

/** What the UI may know about sync, and the only way it can start it. One instance in the app. */
interface SyncService {
    val status: StateFlow<SyncStatus>

    /** Once the database may be used (web opens it late). Calling it again changes nothing. */
    fun start()

    /** "Sync now": also in a pause, because the teacher may just have solved it. */
    fun syncNow()
}
