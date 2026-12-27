package de.felixlf.gradingscale2.network.sharing

class FakeSharedReportContractTest : SharedReportContract() {
    override suspend fun newServer(): SharedTestServer = FakeSharedServer()
}
