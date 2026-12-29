package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OwnDeviceEntryTest {
    private var now = Instant.fromEpochSeconds(1_800_000_000)
    private val clock = object : Clock {
        override fun now(): Instant = this@OwnDeviceEntryTest.now
    }
    private var failuresLeft = 0
    private var described = 0
    private val sut = OwnDeviceEntry(
        device = {
            described++
            check(failuresLeft-- <= 0)
            DeviceDescription("Pixel 8", DeviceKind.Phone)
        },
        clock = clock,
    )
    private val account = SyncPermit.Run("a", "device-a")

    @Test
    fun each_account_and_each_device_id_has_an_hour_of_its_own() {
        val accounts = listOf(account, SyncPermit.Run("b", "device-a"), SyncPermit.Run("a", "device-b"))
        assertEquals(List(3) { "Pixel 8" }, accounts.map { sut.nextFor(it)?.name })
        now += 59.minutes
        assertEquals(listOf(null, null, null), accounts.map { sut.nextFor(it) })
        assertEquals(3, described, "it is not read when it is not needed")
    }

    @Test
    fun a_write_that_throws_lets_the_next_one_through() = runTest {
        assertFailsWith<IllegalStateException> { sut.writeIfDue(account) { error("lost") } }
        now += 1.hours
        var written = 0
        sut.writeIfDue(account) { written++ }
        assertEquals(1, written)
    }

    @Test
    fun a_try_while_held_does_not_use_the_hour() = runTest {
        var written = 0
        assertTrue(sut.hold(1.seconds))
        sut.writeIfDue(account) { written++ }
        sut.release()
        assertEquals(0, written)
        sut.writeIfDue(account) { written++ }
        assertEquals(1, written)
    }

    @Test
    fun a_platform_that_throws_has_used_its_hour() {
        failuresLeft = 1
        assertFailsWith<IllegalStateException> { sut.nextFor(account) }
        assertNull(sut.nextFor(account))
        now += 1.hours
        assertEquals("Pixel 8", sut.nextFor(account)?.name)
    }
}
