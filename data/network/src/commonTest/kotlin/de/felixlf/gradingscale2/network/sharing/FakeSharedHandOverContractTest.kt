package de.felixlf.gradingscale2.network.sharing

class FakeSharedHandOverContractTest : SharedHandOverContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
