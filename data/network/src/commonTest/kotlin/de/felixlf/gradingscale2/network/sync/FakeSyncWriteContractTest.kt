package de.felixlf.gradingscale2.network.sync

class FakeSyncWriteContractTest : SyncWriteContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
