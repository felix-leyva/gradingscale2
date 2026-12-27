package de.felixlf.gradingscale2.network.sharing

class RtdbSharedOwnListContractEmulatorTest : SharedOwnListContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
