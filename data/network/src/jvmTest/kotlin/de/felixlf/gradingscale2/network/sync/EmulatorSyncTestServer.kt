package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import java.io.File
import java.util.UUID

/**
 * The real transport against the database emulator, with the committed rules in a namespace of its own, so that no
 * test sees another's users or configuration.
 */
class EmulatorSyncTestServer private constructor(private val namespace: String) : SyncTestServer {
    private val faults = EmulatorFaults()
    private val client = HttpClient {
        configureSyncClient()
        install(faults.plugin)
    }

    val databaseUrl: String get() = "$origin/?ns=$namespace"

    override fun transport(uid: String, deviceId: String, accounts: AccountService): SyncTransport =
        RtdbSyncTransport(client, databaseUrl, uid, deviceId, accounts)

    override fun deletion(accounts: AccountService): AccountDeletionServer = RtdbAccountDeletionServer(client, databaseUrl, accounts)

    override val requestCount: Int get() = faults.requestCount

    override fun loseNextAnswer() = faults.next(EmulatorFaults.Fault.LoseAnswer)

    override fun dropNextRequest() = faults.next(EmulatorFaults.Fault.Drop)

    override fun holdNextRequest() = faults.next(EmulatorFaults.Fault.Hold)

    override suspend fun deliverHeld() = faults.deliverHeld(admin)

    override suspend fun write(path: String, value: JsonElement) {
        val method = if (value is JsonNull) HttpMethod.Delete else HttpMethod.Put
        asOwner(method, "${path.trimEnd('/')}.json", value.takeUnless { it is JsonNull }?.toString())
    }

    override suspend fun read(path: String): JsonElement =
        Json.parseToJsonElement(asOwner(HttpMethod.Get, "${path.trimEnd('/')}.json", null))

    /** `Bearer owner` is the emulator's admin, past the rules. */
    private suspend fun asOwner(method: HttpMethod, path: String, body: String?): String {
        repeat(ATTEMPTS) {
            val response = admin.request("$origin/$path?ns=$namespace") {
                this.method = method
                header("Authorization", "Bearer owner")
                body?.let(::setBody)
            }
            if (response.status == HttpStatusCode.OK) return response.bodyAsText()
            // A namespace which is just being created answers 404 now and then
            check(response.status == HttpStatusCode.NotFound) { "Emulator: ${response.status} ${response.bodyAsText()}" }
            delay(RETRY_DELAY_MS)
        }
        error("The emulator kept answering 404 for $path")
    }

    companion object {
        private const val ATTEMPTS = 20
        private const val RETRY_DELAY_MS = 100L
        private val admin = HttpClient()
        private val creating = Mutex()
        private val origin = "http://" + checkNotNull(System.getenv("FIREBASE_DATABASE_EMULATOR_HOST"))

        /** One namespace at a time: the emulator can spin for ever when several are created at once. */
        suspend fun create(): EmulatorSyncTestServer = creating.withLock {
            val server = EmulatorSyncTestServer("sync-" + UUID.randomUUID().toString().take(8))
            val rules = File(checkNotNull(System.getProperty("rtdb.rules"))).readText()
            server.asOwner(HttpMethod.Put, ".settings/rules.json", rules)
            server
        }
    }
}
