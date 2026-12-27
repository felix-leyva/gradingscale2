package de.felixlf.gradingscale2.network.sync

class FakeAccountDeletionContractTest : AccountDeletionContract() {
    override suspend fun newServer(): SyncTestServer = FakeSyncTestServer()
}
