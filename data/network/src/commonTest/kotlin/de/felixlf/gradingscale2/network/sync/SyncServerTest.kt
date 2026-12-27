package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.network.di.syncServerOf
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.FakeNetwork
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class SyncServerTest {
    private val accounts = FakeAccountService.signedIn("uid-1")

    @Test
    fun without_an_address_this_build_cannot_sync() = listOf("", "  ", "\n").forEach { address ->
        val server = syncServerOf(address, accounts)

        assertFalse(server.isConfigured)
        assertFailsWith<IllegalStateException> { server.transport("uid-1", "device-1") }
    }

    @Test
    fun with_an_address_each_account_and_device_gets_a_transport_of_its_own() {
        val server = syncServerOf("https://sync.invalid/", accounts)

        assertTrue(server.isConfigured)
        val transport = assertIs<RtdbSyncTransport>(server.transport("uid-1", "device-1"))
        assertNotSame(transport, server.transport("uid-2", "device-1"))
    }

    /** Spaces around the address in a properties file would end up in the host. */
    @Test
    fun the_transport_gets_the_trimmed_address_the_account_and_the_device() {
        val asked = mutableListOf<List<String>>()
        val server = RtdbSyncServer(" https://sync.invalid/ ") { databaseUrl, uid, deviceId ->
            asked += listOf(databaseUrl, uid, deviceId)
            FakeSyncTransport(FakeSyncServer(), uid, deviceId, accounts, FakeNetwork())
        }
        assertEquals(emptyList(), asked)

        server.transport("uid-1", "device-1")

        assertEquals(listOf(listOf("https://sync.invalid/", "uid-1", "device-1")), asked)
    }
}
