package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.DEVICE
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.syncRound
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The devices of the account in a round (#119): when this one writes its entry, and that nothing about it matters to the round. */
class DeviceEntryTest {
    private val logs = RecordingAntilog()
    private var now = Instant.fromEpochSeconds(1_800_000_000)
    private val clock = object : Clock {
        override fun now(): Instant = this@DeviceEntryTest.now
    }
    private var batchCount = 0
    private val requests = mutableListOf<String>()

    @BeforeTest
    fun recordLogs() = Napier.base(logs)

    @AfterTest
    fun stopRecording() = Napier.takeLogarithm(logs)

    /** One process of the app. [before] runs before each request with its name. */
    private inner class Process(
        private val world: SyncWorld,
        device: OwnDevice = OwnDevice { DeviceDescription(NAME, DeviceKind.Phone) },
        var before: suspend (name: String) -> Unit = {},
    ) {
        private val line = StoppableTransport(
            delegate = world.transport,
            before = {
                requests += it
                before(it)
            },
        )
        private val ownEntry = ownDeviceEntry(clock, device)

        /** A new one for each round, as after a worker that started again. */
        private fun round() = with(world) {
            requests.clear()
            syncRound(
                uid = uid,
                deviceId = deviceId,
                store = store,
                transport = line,
                accounts = accounts,
                appVersion = "7",
                onParked = { _, _ -> },
                rubricArrivals = {},
                ownEntry = ownEntry,
                installationId = marker,
                newDeviceId = ::nextDeviceId,
            ) { "$deviceId-${++batchCount}" }
        }

        suspend fun run(): RoundResult = round().run()

        suspend fun sendOnly(): RoundResult = round().sendOnly()

        /** How often the entry was sent in a round that was done. */
        suspend fun entriesOfRound(): Int {
            assertEquals(RoundResult.Done, run())
            return requests.count { it == DEVICE }
        }
    }

    private fun SyncWorld.entry(id: String = deviceId): JsonObject = assertIs(server.read("users/$uid/meta/devices/$id"))

    /** Own entry first, as the screens draw them. */
    private suspend fun SyncWorld.shown(): List<AccountDevice> =
        accountDevices.observe().first().let { listOfNotNull(it.own) + it.others }

    private suspend fun SyncWorld.shownNames(): List<String?> = shown().map { it.name }

    private fun SyncWorld.putOther(id: String, name: String, lastSeen: Long) = server.write(
        "users/$uid/meta/devices/$id",
        JsonObject(mapOf("name" to JsonPrimitive(name), "kind" to JsonPrimitive("computer"), "lastSeen" to JsonPrimitive(lastSeen))),
    )

    @Test
    fun the_entry_is_the_last_request_of_the_first_round() = syncTest {
        saveStudent("ana", "Ana")

        assertEquals(1, Process(this).entriesOfRound())

        assertEquals(DEVICE, requests.last())
        assertTrue(requests.indexOf(PUSH) in 0..<requests.indexOf(DEVICE))
        assertEquals(setOf("name", "kind", "lastSeen"), entry().keys)
        assertEquals(listOf(JsonPrimitive(NAME), JsonPrimitive("phone")), listOf(entry()["name"], entry()["kind"]))
        assertInSync()
    }

    @Test
    fun it_goes_out_once_an_hour_and_first_in_each_process() = syncTest {
        val process = Process(this)
        assertEquals(1, process.entriesOfRound())
        assertEquals(0, process.entriesOfRound())
        now += 1.hours - 1.seconds
        assertEquals(0, process.entriesOfRound())
        now += 1.seconds
        assertEquals(1, process.entriesOfRound())
        assertEquals(0, process.entriesOfRound())
        now -= 1.minutes
        assertEquals(1, process.entriesOfRound(), "the clock was set back")
        assertEquals(1, Process(this).entriesOfRound())
    }

    /** Or a server that changes names, or an entry that is deleted, would make a device write in every round. */
    @Test
    fun what_the_server_has_makes_no_entry_due() = syncTest {
        val process = Process(this)
        process.entriesOfRound()
        putOther(deviceId, "Another name", lastSeen = 1)
        assertEquals(0, process.entriesOfRound())
        server.write("users/$uid/meta/devices", JsonNull)
        assertEquals(0, process.entriesOfRound())
    }

    /** One line for each way in which it can fail. None is a reason to try again within the hour. */
    @Test
    fun an_entry_that_fails_changes_no_result() {
        val failures = mapOf<String, suspend SyncWorld.() -> Unit>(
            "lost" to { network.dropNextRequest() },
            "without an answer" to { network.loseNextAnswer() },
            "offline" to { network.setOnline(false) },
            "refused" to { server.write("accountState/$uid/deleting", JsonPrimitive(1)) },
            "a bug" to { error("no entry for $NAME") },
            "a stray cancellation" to { throw CancellationException("no entry for $NAME") },
        )
        failures.forEach { (name, fail) ->
            syncTest {
                saveStudent("ana", "Ana")
                val process = Process(this) { if (it == DEVICE) fail() }

                assertEquals(1, process.entriesOfRound(), name)

                assertInSyncAfter(name)
                assertEquals(0, process.entriesOfRound(), "$name: not again")
            }
        }
        assertLogsAreClean()
    }

    private suspend fun SyncWorld.assertInSyncAfter(name: String) {
        network.setOnline(true)
        server.write("accountState/$uid", JsonNull)
        assertInSync(name)
    }

    @Test
    fun a_platform_that_cannot_say_what_it_is_changes_no_result() = syncTest {
        var asked = 0
        val process = Process(
            this,
            device = {
                asked++
                error("$NAME is no name")
            },
        )
        repeat(3) { assertEquals(0, process.entriesOfRound()) }
        assertEquals(1, asked, "this was the try of the hour")
        assertLogsAreClean()
    }

    @Test
    fun names_that_cannot_be_stored_change_no_result_and_the_entry_still_goes_out() = syncTest {
        putOther("laptop", OTHER_NAME, lastSeen = 5)
        driver.failOn = "INSERT INTO sync_device"
        val process = Process(this)

        assertEquals(1, process.entriesOfRound())
        assertEquals(emptyList(), shownNames())

        driver.failOn = null
        process.entriesOfRound()
        assertEquals(listOf<String?>(NAME, OTHER_NAME), shownNames())
        assertLogsAreClean()
    }

    /** The names are in what was thrown, so a log that quotes it would show here. */
    private fun assertLogsAreClean() {
        Napier.i { "The log is recorded" }
        assertTrue(logs.lines.isNotEmpty())
        assertFalse(logs.lines.any { NAME in it || OTHER_NAME in it }, "${logs.lines}")
    }

    @Test
    fun the_end_of_the_app_ends_the_round_in_the_entry_too() = syncTest {
        coroutineScope {
            var stop: () -> Unit = {}
            val process = Process(this@syncTest) {
                if (it == DEVICE) {
                    stop()
                    awaitCancellation()
                }
            }
            var roundWentOn = false
            val round = async {
                process.run()
                // A cancelled `await` throws anyway: only this shows a round that swallowed the cancellation
                roundWentOn = true
            }
            stop = { round.cancel() }
            assertFailsWith<CancellationException> { round.await() }
            assertEquals(DEVICE, requests.last())
            assertFalse(roundWentOn, "the cancellation was swallowed")
        }
    }

    @Test
    fun only_a_whole_round_that_is_done_writes_an_entry() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(RoundResult.Done, Process(this).run())
        requests.clear()
        val process = Process(this)

        saveStudent("ana", "Anna")
        assertEquals(RoundResult.Done, process.sendOnly())
        assertFalse(DEVICE in requests, "the time in the background may be over")

        server.write("config/sync/pushEnabled", JsonPrimitive(false))
        assertEquals(RoundResult.Paused(SyncPause.WRITING_PAUSED), process.run())
        assertFalse(DEVICE in requests, "paused")
        server.write("config/sync/pushEnabled", JsonNull)

        process.before = { if (it == PULL) network.setOnline(false) }
        assertEquals(RoundResult.Unreachable, process.run())
        assertFalse(DEVICE in requests, "offline")
        network.setOnline(true)

        // Only here does the round get past its pull, so that the push decides
        saveStudent("ben", "Ben")
        process.before = { if (it == PUSH) network.setOnline(false) }
        assertEquals(RoundResult.Unreachable, process.run())
        assertTrue(PUSH in requests)
        assertFalse(DEVICE in requests, "offline at the push")
        network.setOnline(true)

        process.before = {}
        assertEquals(1, process.entriesOfRound(), "none of these was a try")
    }

    @Test
    fun an_account_that_was_deleted_is_not_made_again() = syncTest {
        server.write("accountState/$uid/deleting", JsonPrimitive(1))
        server.write("users/$uid", JsonNull)

        assertEquals(1, Process(this).entriesOfRound(), "a device without any data does not notice the deletion")

        assertEquals(JsonNull, server.read("users/$uid"))
    }

    @Test
    fun the_names_of_the_account_are_kept_as_the_server_has_them() = syncTest {
        putOther("laptop", OTHER_NAME, lastSeen = 5)
        putOther("tablet", "iPad", lastSeen = 6)
        val process = Process(this)
        process.entriesOfRound()
        assertEquals(listOf<String?>("iPad", OTHER_NAME), shownNames(), "the own entry was not there when they were read")
        process.entriesOfRound()
        assertEquals(listOf<String?>(NAME, "iPad", OTHER_NAME), shownNames())
        assertEquals(AccountDevice("laptop", OTHER_NAME, DeviceKind.Computer, lastSeen = 5), shown().last())

        server.write("users/$uid/meta/devices/tablet", JsonNull)
        process.entriesOfRound()
        assertEquals(listOf<String?>(NAME, OTHER_NAME), shownNames())
    }

    /** `sync_device` is read with every notice, so a write that says nothing new would wake the screens. */
    @Test
    fun only_a_difference_is_written_and_the_own_time_is_none() = syncTest {
        putOther("laptop", OTHER_NAME, lastSeen = 5)
        val process = Process(this)
        repeat(2) { process.entriesOfRound() }
        suspend fun writesOfNextRound(): Int {
            driver.writes.clear()
            process.entriesOfRound()
            return driver.writes.count { "sync_device" in it }
        }
        assertEquals(0, writesOfNextRound())
        saveStudent("ana", "Ana")
        assertEquals(RoundResult.Done, process.run())
        assertEquals(0, writesOfNextRound(), "an upload of this device")
        putOther("laptop", OTHER_NAME, lastSeen = 6)
        assertEquals(3, writesOfNextRound(), "all go, two come")
        assertEquals(listOf(6L), shown().filter { it.id == "laptop" }.map { it.lastSeen })
    }

    @Test
    fun names_cost_no_request() = syncTest {
        saveStudent("ana", "Ana")
        val process = Process(this)
        process.entriesOfRound()
        process.entriesOfRound()
        assertEquals(2, requests.count { it == META })
        assertEquals(4, requests.size)
    }

    @Test
    fun without_a_name_the_kind_is_still_sent() = syncTest {
        Process(this, device = { DeviceDescription(name = null, DeviceKind.Browser) }).entriesOfRound()
        assertEquals(setOf("kind", "lastSeen"), entry().keys)
        Process(this).entriesOfRound()
        assertEquals(listOf<String?>(null), shownNames())
    }

    /** The account panel (#121) draws this device apart: its line stands first however old its entry is. */
    @Test
    fun this_device_is_apart_and_the_others_come_newest_first() = syncTest {
        putOther("b", OTHER_NAME, lastSeen = 5)
        putOther("c", "iPad", lastSeen = 9)
        putOther("a", OTHER_NAME, lastSeen = 5)
        val process = Process(this)
        process.entriesOfRound()
        suspend fun devices() = accountDevices.observe().first()
        assertNull(devices().own, "the own entry was not there when they were read")
        assertEquals(listOf("c", "a", "b"), devices().others.map { it.id })

        putOther(deviceId, NAME, lastSeen = 1)
        process.entriesOfRound()

        assertEquals(deviceId, devices().own?.id)
        assertEquals(listOf("c", "a", "b"), devices().others.map { it.id })
    }

    /** #116 leaves an account by emptying the table; a new device id must not make the old entry its own. */
    @Test
    fun this_device_is_the_one_that_the_database_names() = syncTest {
        val process = Process(this)
        repeat(2) { process.entriesOfRound() }
        putOther("laptop", OTHER_NAME, lastSeen = Long.MAX_VALUE)
        process.entriesOfRound()
        assertEquals(listOf<String?>(NAME, OTHER_NAME), shownNames())
        driver.sql("UPDATE sync_state SET device_id = 'laptop'")
        assertEquals(listOf<String?>(OTHER_NAME, NAME), shownNames())
        assertEquals(2, driver.rows("SELECT id FROM sync_device").size)
    }

    private companion object {
        const val NAME = "Canary Phone"
        const val OTHER_NAME = "Canary Laptop"
    }
}
