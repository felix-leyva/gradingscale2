package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.restore.FakeAccountAdmin
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer

internal class FakeConvergenceServer : ConvergenceServer {
    override val fake = FakeSyncServer()
    override val admin = FakeAccountAdmin(fake)

    override fun transport(world: SyncWorld): SyncTransport = world.transportAs(world.currentDeviceId)

    override fun advanceTime(milliseconds: Long) = fake.advanceTime(milliseconds)
}
