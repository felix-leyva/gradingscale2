package de.felixlf.gradingscale2.network.sync

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** The entry a device writes about itself, and how the others read it. Run against the fake and against the emulator. */
abstract class SyncDeviceContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private val pixel = DeviceDescription("Pixel 8", DeviceKind.Phone)
    private val mac = DeviceDescription("Mac", DeviceKind.Computer)
    private val serverTime = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))
    private val refused = TransportError.Refused.left()

    private fun contract(test: suspend SyncContractSession.() -> Unit) = syncContract(::newServer, test = test)

    private suspend fun SyncTestDevice.write(device: DeviceDescription) =
        assertEquals(Unit.right(), transport.writeOwnDevice(device))

    private suspend fun SyncTestDevice.seen(): Map<String, AccountDevice> =
        transport.meta().getOrElse { error("no meta: $it") }.devices.associateBy { it.id }

    /** Paths and values the encoder never writes. */
    private suspend fun SyncContractSession.forge(path: String, value: JsonElement): PushOutcome =
        phone.transport.push(FrozenBatch("forged", 1, JsonObject(mapOf(path to value)).toString()))

    private fun entry(vararg fields: Pair<String, JsonElement>) = JsonObject(mapOf("lastSeen" to serverTime) + fields)

    @Test
    fun eachDeviceReadsWhatTheOthersWrote() = contract {
        assertEquals(emptyMap(), phone.seen())

        phone.write(pixel)
        laptop.write(mac)

        val devices = laptop.seen()
        assertEquals(devices, phone.seen())
        assertEquals(setOf("phone", "laptop"), devices.keys)
        assertEquals("Pixel 8" to DeviceKind.Phone, devices.getValue("phone").run { name to kind })
        assertEquals("Mac" to DeviceKind.Computer, devices.getValue("laptop").run { name to kind })
        assertTrue(devices.values.all { it.lastSeen > 0 })
    }

    @Test
    fun aNewEntryReplacesTheOldOneAsAWhole() = contract {
        phone.write(pixel)
        laptop.write(mac)
        val before = phone.seen()
        server.write(path("meta/devices/phone/later"), JsonPrimitive(1))

        phone.write(DeviceDescription(name = null, DeviceKind.Tablet))

        val after = phone.seen()
        assertNull(after.getValue("phone").name)
        assertEquals(DeviceKind.Tablet, after.getValue("phone").kind)
        assertTrue(after.getValue("phone").lastSeen >= before.getValue("phone").lastSeen)
        assertEquals(before["laptop"], after["laptop"])
        assertEquals(setOf("kind", "lastSeen"), server.read(path("meta/devices/phone")).jsonObject.keys)
    }

    @Test
    fun aLongNameIsCutInsteadOfRefused() = contract {
        val longest = "n".repeat(100)
        val phoneSign = "\uD83D\uDCF1"

        listOf(longest to longest, longest + "n" to longest, phoneSign.repeat(51) to phoneSign.repeat(50)).forEach { (name, stored) ->
            phone.write(DeviceDescription(name, DeviceKind.Phone))
            assertEquals(stored, laptop.seen().getValue("phone").name)
        }
    }

    @Test
    fun anEntryWakesNobodyAndChangesNothingElse() = contract {
        laptop.commit(upsert(SyncContractItems.student), createsEpoch = true)
        val before = server.read(path(""))
        val signals = Channel<DoorbellSignal>(Channel.UNLIMITED)
        coroutineScope {
            val listening = launch { laptop.transport.doorbell().collect { signals.send(it) } }
            assertEquals(DoorbellSignal.Rang, signals.receive())

            phone.write(pixel)

            assertNull(withTimeoutOrNull(500.milliseconds) { signals.receive() })
            listening.cancel()
        }
        server.write(path("meta/devices"), JsonNull)
        assertEquals(before, server.read(path("")))
    }

    @Test
    fun anUploadAfterTheEntryIsTheLastTimeTheDeviceWasSeen() = contract {
        phone.write(pixel)
        laptop.write(mac)
        val laptopEntry = laptop.seen().getValue("laptop")

        phone.commit(upsert(SyncContractItems.student), createsEpoch = true)

        val devices = laptop.seen()
        assertEquals(assertNotNull(phone.ack()).at, devices.getValue("phone").lastSeen)
        assertEquals(laptopEntry, devices["laptop"])
    }

    @Test
    fun aDeviceWhoseEntryIsDeletedIsGoneThoughItsAckStays() = contract {
        phone.write(pixel)
        laptop.write(mac)
        phone.commit(upsert(SyncContractItems.student), createsEpoch = true)

        assertEquals(PushOutcome.Committed, forge("meta/devices/phone", JsonNull))

        assertEquals(setOf("laptop"), laptop.seen().keys)
        assertNotNull(phone.ack())
    }

    @Test
    fun aDeviceRemovesItsOwnEntryAndNothingElse() = contract {
        phone.write(pixel)
        laptop.write(mac)
        phone.commit(upsert(SyncContractItems.student), createsEpoch = true)
        val before = server.read(path(""))

        assertEquals(Unit.right(), phone.transport.removeOwnDevice())

        assertEquals(setOf("laptop"), laptop.seen().keys)
        assertNotNull(phone.ack())
        val kept = before.jsonObject.getValue("meta").jsonObject
        val after = server.read(path("")).jsonObject.getValue("meta").jsonObject
        assertEquals(kept - "devices", after - "devices")
        assertEquals(kept.getValue("devices").jsonObject - "phone", after.getValue("devices").jsonObject)
    }

    @Test
    fun anEntryThatIsNotThereIsRemovedToo() = contract {
        laptop.write(mac)

        assertEquals(Unit.right(), phone.transport.removeOwnDevice())
        phone.write(pixel)
        assertEquals(Unit.right(), phone.transport.removeOwnDevice())
        assertEquals(Unit.right(), phone.transport.removeOwnDevice())

        assertEquals(setOf("laptop"), laptop.seen().keys)
    }

    @Test
    fun aRemovalWakesNobody() = contract {
        laptop.commit(upsert(SyncContractItems.student), createsEpoch = true)
        phone.write(pixel)
        val signals = Channel<DoorbellSignal>(Channel.UNLIMITED)
        coroutineScope {
            val listening = launch { laptop.transport.doorbell().collect { signals.send(it) } }
            assertEquals(DoorbellSignal.Rang, signals.receive())

            assertEquals(Unit.right(), phone.transport.removeOwnDevice())

            assertNull(withTimeoutOrNull(500.milliseconds) { signals.receive() })
            listening.cancel()
        }
    }

    @Test
    fun aSessionWhichMayNotSyncRemovesNoEntry() = contract {
        phone.write(pixel)
        val sessions = listOf(
            FakeAccountService.signedIn(UID, emailVerified = false),
            FakeAccountService.signedIn(UID, provider = "anonymous"),
        )

        sessions.forEach { assertEquals(refused, device("phone", it).transport.removeOwnDevice()) }
        val requests = server.requestCount
        val wrong = device("phone", FakeAccountService.signedIn("somebody-else"))
        assertEquals(TransportError.OtherAccount.left(), wrong.transport.removeOwnDevice())
        assertEquals(requests, server.requestCount)

        assertEquals(setOf("phone"), phone.seen().keys)
    }

    @Test
    fun aRemovalWithoutAnAnswerIsUnreachable() = contract {
        phone.write(pixel)

        server.dropNextRequest()
        assertEquals(TransportError.Unreachable.left(), phone.transport.removeOwnDevice())
        assertEquals(setOf("phone"), phone.seen().keys)

        server.loseNextAnswer()
        assertEquals(TransportError.Unreachable.left(), phone.transport.removeOwnDevice())
        assertEquals(emptySet(), phone.seen().keys)
    }

    @Test
    fun theEntryIsTakenWhilePushingIsSwitchedOff() = contract {
        server.write("config/sync/pushEnabled", JsonPrimitive(false))

        phone.write(pixel)

        assertEquals("Pixel 8", phone.seen().getValue("phone").name)
    }

    @Test
    fun aSessionWhichMayNotSyncWritesNoEntry() = contract {
        val sessions = listOf(
            FakeAccountService.signedIn(UID, emailVerified = false),
            FakeAccountService.signedIn(UID, provider = "anonymous"),
        )

        sessions.forEach { assertEquals(refused, device("phone", it).transport.writeOwnDevice(pixel)) }

        assertEquals(JsonNull, server.read(path("meta/devices")))
        phone.write(pixel)
    }

    @Test
    fun aDeletedAccountIsNotMadeAgain() = contract {
        server.write("accountState/$UID/deleting", JsonPrimitive(1))
        val before = server.read(path(""))

        assertEquals(refused, phone.transport.writeOwnDevice(pixel))

        assertEquals(before, server.read(path("")))
        server.write("accountState/$UID/deleting", JsonNull)
        phone.write(pixel)
    }

    @Test
    fun withoutATokenOfTheAccountNothingIsSent() = contract {
        val wrong = device("phone", FakeAccountService.signedIn("somebody-else"))

        assertEquals(TransportError.OtherAccount.left(), wrong.transport.writeOwnDevice(pixel))

        assertEquals(0, server.requestCount)
    }

    @Test
    fun aRequestWithoutAnAnswerIsUnreachableWhetherOrNotItArrived() = contract {
        server.dropNextRequest()
        assertEquals(TransportError.Unreachable.left(), phone.transport.writeOwnDevice(pixel))
        assertEquals(emptySet(), phone.seen().keys)

        server.loseNextAnswer()
        assertEquals(TransportError.Unreachable.left(), phone.transport.writeOwnDevice(pixel))
        assertEquals(setOf("phone"), phone.seen().keys)
    }

    @Test
    fun theRulesBoundAnEntry() = contract {
        val faults = listOf(
            "meta/devices/phone" to entry("name" to JsonPrimitive("n".repeat(101))),
            "meta/devices/phone" to entry("name" to JsonPrimitive(1)),
            "meta/devices/phone" to entry("kind" to JsonPrimitive("k".repeat(41))),
            "meta/devices/phone" to entry("later" to JsonPrimitive("x".repeat(1_001))),
            "meta/devices/phone" to entry("later" to buildJsonObject { put("a", 1) }),
            "meta/devices/phone" to entry("lastSeen" to JsonPrimitive(1)),
            "meta/devices/phone" to buildJsonObject { put("name", "Pixel 8") },
            "meta/devices/phone" to JsonPrimitive("Pixel 8"),
            "meta/devices/phone/name" to JsonPrimitive("Pixel 9"),
            "meta/devices/phone/lastSeen" to JsonNull,
            "meta/devices/12" to entry(),
            "meta/devices/${"a".repeat(129)}" to entry(),
            "meta/devices" to JsonNull,
        )
        phone.write(pixel)
        val before = server.read(path(""))

        faults.forEach { (path, value) -> assertEquals(PushOutcome.Refused, forge(path, value), "$path $value".take(60)) }

        assertEquals(before, server.read(path("")))
        val fullest = entry(
            "name" to JsonPrimitive("n".repeat(100)),
            "kind" to JsonPrimitive("k".repeat(40)),
            "later" to JsonPrimitive("x".repeat(1_000)),
            "laterNumber" to JsonPrimitive(1),
            "laterBoolean" to JsonPrimitive(true),
        )
        assertEquals(PushOutcome.Committed, forge("meta/devices/phone", fullest))
        assertEquals(PushOutcome.Committed, forge("meta/devices/${"a".repeat(128)}", entry()))
    }
}
