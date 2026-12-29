package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The entry of this device at a sign-out: removed first, and not written again before the sign-out has ended. */
@OptIn(ExperimentalCoroutinesApi::class)
class OwnEntryWithdrawalTest {
    private val calls = mutableListOf<String>()
    private var removal: suspend () -> Either<TransportError, Unit> = { Unit.right() }
    private val feed = FakeSyncFeed().apply { owner.value = SyncOwner("a", "device-a") }
    private val account = SyncPermit.Run("a", "device-a")
    private val ownEntry = OwnDeviceEntry(
        device = { DeviceDescription("Pixel 8", DeviceKind.Phone) },
        clock = object : Clock {
            override fun now() = Instant.fromEpochSeconds(1_800_000_000)
        },
    )
    private val server = object : SyncServer {
        override val isConfigured = true

        override fun transport(uid: String, deviceId: String): SyncTransport =
            object : SyncTransport by OfflineSyncServer.transport(uid, deviceId) {
                override suspend fun removeOwnDevice(): Either<TransportError, Unit> {
                    calls += "remove $uid $deviceId"
                    return removal()
                }
            }
    }
    private val sut = OwnEntryWithdrawal(feed, server, ownEntry)

    private suspend fun write(duration: Int = 0) = ownEntry.writeIfDue(account) {
        calls += "write"
        delay(duration.seconds)
        calls += "written"
    }

    private suspend fun signOut() = sut.during {
        calls += "signOut"
        "result"
    }

    @Test
    fun the_entry_goes_before_the_sign_out() = runTest {
        assertEquals("result", signOut())

        assertEquals(listOf("remove a device-a", "signOut"), calls)
    }

    @Test
    fun a_write_that_is_on_its_way_arrives_before_the_removal() = runTest {
        launch { write(duration = 2) }
        runCurrent()
        launch { signOut() }
        advanceTimeBy(20.seconds)

        assertEquals(listOf("write", "written", "remove a device-a", "signOut"), calls)
    }

    /** Removed now, the entry could come back with that write. */
    @Test
    fun a_write_that_takes_too_long_keeps_the_entry_and_does_not_keep_the_sign_out_waiting() = runTest {
        launch { write(duration = 10) }
        runCurrent()

        signOut()

        assertEquals(3_000, currentTime)
        assertEquals(listOf("write", "signOut"), calls)
    }

    /** Whoever is first, the gate must not stay locked. */
    @Test
    fun a_write_that_ends_just_when_the_wait_does_leaves_the_entry_free_for_later() = runTest {
        launch { write(duration = 3) }
        runCurrent()

        signOut()
        advanceTimeBy(1.seconds)
        ownEntry.forget(account)
        calls.clear()
        write()

        assertEquals(listOf("write", "written"), calls)
    }

    @Test
    fun a_sign_out_that_is_cancelled_while_it_waits_leaves_the_entry_free_for_later() = runTest {
        launch { write(duration = 2) }
        runCurrent()
        val waiting = launch { signOut() }
        runCurrent()
        waiting.cancel()
        advanceTimeBy(10.seconds)
        ownEntry.forget(account)
        calls.clear()
        write()

        assertEquals(listOf("write", "written"), calls)
    }

    @Test
    fun nothing_is_written_while_the_sign_out_runs_and_the_entry_is_due_again_afterwards() = runTest {
        write()
        calls.clear()

        sut.during {
            write()
            calls += "signOut"
        }
        write()

        assertEquals(listOf("remove a device-a", "signOut", "write", "written"), calls)
    }

    @Test
    fun a_removal_without_an_answer_holds_the_sign_out_back_for_three_seconds() = runTest {
        removal = { awaitCancellation() }

        signOut()

        assertEquals(3_000, currentTime)
        assertEquals(listOf("remove a device-a", "signOut"), calls)
    }

    @Test
    fun a_removal_that_throws_does_not_stop_the_sign_out() = runTest {
        removal = { error("broken") }

        assertEquals("result", signOut())

        write()
        assertEquals(listOf("remove a device-a", "signOut", "write", "written"), calls)
    }

    @Test
    fun without_an_owner_there_is_no_entry() = runTest {
        listOf(SyncOwner(null, null), SyncOwner("a", null), SyncOwner(null, "device-a")).forEach {
            feed.owner.value = it
            calls.clear()

            signOut()

            assertEquals(listOf("signOut"), calls)
        }
    }
}
