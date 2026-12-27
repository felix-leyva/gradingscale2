package de.felixlf.gradingscale2.entities.sync

/** [waitingChanges]: rows of this device that the server does not confirm yet. Rows that failed are not among them. */
data class SyncStatus(val phase: SyncPhase, val waitingChanges: Int)
