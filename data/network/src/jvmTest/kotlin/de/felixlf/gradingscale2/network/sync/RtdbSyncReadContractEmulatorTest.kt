package de.felixlf.gradingscale2.network.sync

class RtdbSyncReadContractEmulatorTest : SyncReadContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
