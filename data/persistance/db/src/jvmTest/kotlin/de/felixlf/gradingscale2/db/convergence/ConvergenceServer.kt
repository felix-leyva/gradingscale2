package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer

/** Where the devices meet, so that the same run works against the fake and against the real rules. */
internal interface ConvergenceServer {
    /** Null where nobody can change the rules for one round. */
    val fake: FakeSyncServer?

    /** An honest line of this device. */
    fun transport(world: SyncWorld): SyncTransport

    /** Does nothing where the time is real. */
    fun advanceTime(milliseconds: Long)
}
