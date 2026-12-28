package de.felixlf.gradingscale2.network.sharing

class RtdbSharedHandOverContractEmulatorTest : SharedHandOverContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
