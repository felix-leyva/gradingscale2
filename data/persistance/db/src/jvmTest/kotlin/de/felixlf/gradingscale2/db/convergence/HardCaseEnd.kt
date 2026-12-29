package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld

/** One device after a [HardCase]. [later]: the editing device that synced last, whose version wins where only one can. */
internal class HardCaseEnd(val world: SyncWorld, val ledger: TeacherLedger, val later: String) {
    suspend fun tables(): StoredTables = StoredTables.of(world)
}
