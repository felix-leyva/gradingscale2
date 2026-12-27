package de.felixlf.gradingscale2.network.sync

class FakeSyncReadContractTest : SyncReadContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
