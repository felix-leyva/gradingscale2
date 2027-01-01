package de.felixlf.gradingscale2.network.sync

class RtdbSyncTermsContractEmulatorTest : SyncTermsContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
