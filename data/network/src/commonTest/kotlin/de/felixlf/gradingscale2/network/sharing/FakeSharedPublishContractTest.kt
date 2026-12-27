package de.felixlf.gradingscale2.network.sharing

class FakeSharedPublishContractTest : SharedPublishContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
