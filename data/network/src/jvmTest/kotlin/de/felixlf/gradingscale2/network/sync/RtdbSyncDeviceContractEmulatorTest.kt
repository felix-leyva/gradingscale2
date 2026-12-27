package de.felixlf.gradingscale2.network.sync

class RtdbSyncDeviceContractEmulatorTest : SyncDeviceContract() {
    override suspend fun newServer(): SyncTestServer = EmulatorSyncTestServer.create()
}
