package de.felixlf.gradingscale2.network.sync

class FakeSyncDeviceContractTest : SyncDeviceContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
