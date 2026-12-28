package de.felixlf.gradingscale2.network.sharing

class RtdbAccountSharesContractEmulatorTest : AccountSharesContract() {
    override suspend fun newServer(): SharedTestServer = EmulatorSharedTestServer.create()
}
