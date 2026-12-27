package de.felixlf.gradingscale2.network.sharing

import io.ktor.client.HttpClient
import kotlinx.serialization.json.JsonElement

/** A server the contract runs against, with the network to it and an admin's view of its data. */
interface SharedTestServer {
    val client: HttpClient
    val databaseUrl: String
    val faults: SharedFaults

    /** Past the rules. */
    suspend fun write(path: String, value: JsonElement)

    suspend fun read(path: String): JsonElement
}
