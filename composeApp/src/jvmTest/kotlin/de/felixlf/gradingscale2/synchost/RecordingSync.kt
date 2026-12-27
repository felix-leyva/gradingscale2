package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.entities.sync.SyncService

/** Only counts its starts. */
internal class RecordingSync : SyncService by SyncOff {
    var starts = 0
        private set

    override fun start() {
        starts++
    }
}
