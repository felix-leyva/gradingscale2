package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.restore.AccountAdmin
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.network.sync.rtdbSyncTransport
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID

/**
 * The real transport against the database emulator with the committed rules. One namespace for all tests, because the
 * emulator can spin for ever when several are created at once: each run needs its own uid.
 */
internal object EmulatorConvergenceServer : ConvergenceServer {
    private const val ATTEMPTS = 20
    private const val RETRY_DELAY_MS = 100L
    private const val OK = 200
    private const val UNAUTHORIZED = 401
    private const val NOT_FOUND = 404
    private const val OWNER = "owner"
    private val http = HttpClient.newHttpClient()
    private val origin = "http://" + checkNotNull(System.getenv("FIREBASE_DATABASE_EMULATOR_HOST"))
    private val namespace = "convergence-" + UUID.randomUUID().toString().take(8)

    override val fake: FakeSyncServer? = null

    override val admin: AccountAdmin = object : AccountAdmin {
        override fun read(path: String): JsonElement =
            Json.parseToJsonElement(send("GET", "$path.json", body = null, token = OWNER).also { check(it.statusCode() == OK) }.body())

        override fun update(values: Map<String, JsonElement>) =
            check(send("PATCH", ".json", JsonObject(values).toString(), token = OWNER).statusCode() == OK) { "The restore was refused" }
    }

    init {
        uploadRules(File(checkNotNull(System.getProperty("rtdb.rules"))).readText())
        // Without rules everything is allowed, and the runs would prove nothing.
        check(put("users/nobody/meta/epoch.json", "1", token = null) == UNAUTHORIZED) { "The rules are not active" }
    }

    override fun transport(world: SyncWorld): SyncTransport =
        rtdbSyncTransport("$origin/?ns=$namespace", world.uid, world.currentDeviceId, world.accounts)

    override fun advanceTime(milliseconds: Long) = Unit

    /** A namespace that is just being created answers 404 now and then. */
    private fun uploadRules(rules: String) {
        val status = generateSequence {
            put(".settings/rules.json", rules, token = OWNER).also { if (it == NOT_FOUND) Thread.sleep(RETRY_DELAY_MS) }
        }.take(ATTEMPTS).firstOrNull { it != NOT_FOUND }
        check(status == OK) { "The emulator did not take the rules: $status" }
    }

    /** `Bearer owner` is the emulator's admin, past the rules. */
    private fun put(path: String, body: String, token: String?): Int = send("PUT", path, body, token).statusCode()

    private fun send(method: String, path: String, body: String?, token: String?): HttpResponse<String> {
        val content = body?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody()
        val request = HttpRequest.newBuilder(URI("$origin/$path?ns=$namespace")).method(method, content)
        token?.let { request.header("Authorization", "Bearer $it") }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }
}
