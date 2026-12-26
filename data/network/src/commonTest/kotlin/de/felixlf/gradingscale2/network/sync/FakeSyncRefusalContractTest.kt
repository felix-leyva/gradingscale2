package de.felixlf.gradingscale2.network.sync

class FakeSyncRefusalContractTest : SyncRefusalContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
