package de.felixlf.gradingscale2.network.sync

class RtdbAccountDeletionContractEmulatorTest : AccountDeletionContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
