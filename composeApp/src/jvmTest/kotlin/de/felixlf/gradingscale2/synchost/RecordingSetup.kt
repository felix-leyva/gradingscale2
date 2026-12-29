package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup

/** Only counts its starts. */
internal class RecordingSetup : SyncSetup by SyncSetupOff {
    var starts = 0
        private set

    override fun start() {
        starts++
    }
}
