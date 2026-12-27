package de.felixlf.gradingscale2.network.sharing

class FakeSharedOwnListContractTest : SharedOwnListContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
