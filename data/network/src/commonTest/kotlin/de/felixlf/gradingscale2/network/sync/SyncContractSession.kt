package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.StudentDataTerms
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.seconds

const val UID = "teacher"

/** One test: a fresh server and two devices of the same account. */
class SyncContractSession(val server: SyncTestServer) {
    val phone = device("phone")
    val laptop = device("laptop")

    fun device(deviceId: String, accounts: FakeAccountService = FakeAccountService.signedIn(UID)) =
        SyncTestDevice(server.transport(UID, deviceId, accounts), deviceId)

    fun path(node: String) = "users/$UID/$node"

    /** Past the rules, as if the teacher had accepted the terms for students' data long ago. */
    suspend fun storeAcceptance(uid: String = UID, version: Int = StudentDataTerms.VERSION) = server.write(
        "users/$uid/meta/terms",
        buildJsonObject {
            put("v", version)
            put("at", 1)
        },
    )
}

/**
 * On a real dispatcher: virtual time would fire timeouts and backoffs while real I/O is still under way. Without
 * [hasAcceptedTerms] the server refuses the first push of the account.
 */
fun syncContract(
    server: suspend () -> SyncTestServer,
    hasAcceptedTerms: Boolean = true,
    test: suspend SyncContractSession.() -> Unit,
) = runTest {
    withContext(Dispatchers.Default) {
        withTimeout(60.seconds) {
            val session = SyncContractSession(server())
            if (hasAcceptedTerms) session.storeAcceptance()
            session.test()
        }
    }
}
