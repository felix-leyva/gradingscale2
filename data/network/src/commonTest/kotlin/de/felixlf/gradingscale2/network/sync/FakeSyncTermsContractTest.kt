package de.felixlf.gradingscale2.network.sync

class FakeSyncTermsContractTest : SyncTermsContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
