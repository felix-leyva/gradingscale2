package de.felixlf.gradingscale2.network.sharing

class FakeAccountSharesContractTest : AccountSharesContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
