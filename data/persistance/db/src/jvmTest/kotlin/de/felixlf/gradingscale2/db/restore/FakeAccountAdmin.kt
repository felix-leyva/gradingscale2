package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.JsonElement

internal class FakeAccountAdmin(private val server: FakeSyncServer) : AccountAdmin {
    override fun read(path: String): JsonElement = server.read(path)

    override fun update(values: Map<String, JsonElement>) = server.update(values)
}
