package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

const val UID = "teacher"

/** One test: a fresh server and two devices of the same account. */
class SyncContractSession(val server: SyncTestServer) {
    val phone = device("phone")
    val laptop = device("laptop")

    fun device(deviceId: String, accounts: FakeAccountService = FakeAccountService.signedIn(UID)) =
        SyncTestDevice(server.transport(UID, deviceId, accounts), deviceId)

    fun path(node: String) = "users/$UID/$node"
}

/** On a real dispatcher: virtual time would fire timeouts and backoffs while real I/O is still under way. */
fun syncContract(server: suspend () -> SyncTestServer, test: suspend SyncContractSession.() -> Unit) = runTest {
    withContext(Dispatchers.Default) {
        withTimeout(60.seconds) { SyncContractSession(server()).test() }
    }
}
