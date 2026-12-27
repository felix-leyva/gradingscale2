package de.felixlf.gradingscale2.network.sharing

class RtdbSharedRemovalContractEmulatorTest : SharedRemovalContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
