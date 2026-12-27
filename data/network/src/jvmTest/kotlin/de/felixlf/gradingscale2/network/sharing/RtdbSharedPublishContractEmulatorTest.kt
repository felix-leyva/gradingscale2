package de.felixlf.gradingscale2.network.sharing

class RtdbSharedPublishContractEmulatorTest : SharedPublishContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
