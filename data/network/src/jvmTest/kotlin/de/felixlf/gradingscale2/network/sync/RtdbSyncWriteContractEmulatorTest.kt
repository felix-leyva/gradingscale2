package de.felixlf.gradingscale2.network.sync

class RtdbSyncWriteContractEmulatorTest : SyncWriteContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
