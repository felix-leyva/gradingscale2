package de.felixlf.gradingscale2.network.sharing

class RtdbSharedReportContractEmulatorTest : SharedReportContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
