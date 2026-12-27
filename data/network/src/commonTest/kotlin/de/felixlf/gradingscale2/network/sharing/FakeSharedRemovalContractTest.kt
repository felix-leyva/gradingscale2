package de.felixlf.gradingscale2.network.sharing

class FakeSharedRemovalContractTest : SharedRemovalContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
