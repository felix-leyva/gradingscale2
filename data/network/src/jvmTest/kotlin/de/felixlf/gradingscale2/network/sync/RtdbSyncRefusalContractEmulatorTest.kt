package de.felixlf.gradingscale2.network.sync

class RtdbSyncRefusalContractEmulatorTest : SyncRefusalContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
