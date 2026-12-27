package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.network.sync.EmulatorSyncTestServer
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.serialization.json.JsonElement

/** The database emulator with the committed rules, in a namespace of its own. */
class EmulatorSharedTestServer private constructor(private val server: EmulatorSyncTestServer) : SharedTestServer {
    override val faults = SharedFaults()
    override val client = HttpClient {
        install(HttpTimeout)
        install(faults.plugin)
    }
    override val databaseUrl: String = server.databaseUrl

    override suspend fun write(path: String, value: JsonElement) = server.write(path, value)

    override suspend fun read(path: String): JsonElement = server.read(path)

    companion object {
        suspend fun create() = EmulatorSharedTestServer(EmulatorSyncTestServer.create())
    }
}
