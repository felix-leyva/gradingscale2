package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Only the real stream answers a refusal with a 401, which the mock engine cannot: it has no server-sent events. */
class RtdbDoorbellEmulatorTest {
    @Test
    fun aRefusedStreamIsOpenedAgainWithAFreshToken() = syncContract({ EmulatorSyncTestServer.create() }) {
        val accounts = FakeAccountService.signedIn(UID, provider = "anonymous")

        val signals = device("tablet", accounts).transport.doorbell().take(2).toList()

        assertEquals(listOf(DoorbellSignal.Lost, DoorbellSignal.Lost), signals)
        assertEquals(1, accounts.forcedRefreshes)
    }
}
