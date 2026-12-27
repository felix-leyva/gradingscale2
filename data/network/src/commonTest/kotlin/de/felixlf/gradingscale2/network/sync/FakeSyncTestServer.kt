package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.fake.FakeAccountDeletionServer
import de.felixlf.gradingscale2.sync.fake.FakeNetwork
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import kotlinx.serialization.json.JsonElement

class FakeSyncTestServer : SyncTestServer {
    private val server = FakeSyncServer()
    private val network = FakeNetwork()

    override fun transport(uid: String, deviceId: String, accounts: AccountService): SyncTransport =
        FakeSyncTransport(server, uid, deviceId, accounts, network)

    override fun deletion(accounts: AccountService): AccountDeletionServer = FakeAccountDeletionServer(server, accounts, network)

    override val requestCount: Int get() = network.requestCount

    override fun loseNextAnswer() = network.loseNextAnswer()

    override fun dropNextRequest() = network.dropNextRequest()

    override fun holdNextRequest() = network.holdNextRequest()

    override suspend fun deliverHeld() = network.deliverHeld()

    override suspend fun write(path: String, value: JsonElement) = server.write(path.trimEnd('/'), value)

    override suspend fun read(path: String): JsonElement = server.read(path.trimEnd('/'))
}
