package de.felixlf.gradingscale2.network.sync

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** The accepted terms for students' data (#476). Run against the fake and against the emulator. */
abstract class SyncTermsContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private val student = SyncContractItems.student
    private val serverTime = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))
    private val refused = TransportError.Refused.left()

    private fun contract(test: suspend SyncContractSession.() -> Unit) =
        syncContract(::newServer, hasAcceptedTerms = false, test = test)

    private suspend fun SyncTestDevice.accept(version: Int = 1) = assertEquals(Unit.right(), transport.acceptTerms(version))

    private suspend fun SyncTestDevice.accepted(): Int? = transport.meta().getOrElse { error("no meta: $it") }.acceptedTerms

    private suspend fun SyncContractSession.terms(): JsonElement = server.read(path("meta/terms"))

    /** Paths and values the encoder never writes. */
    private suspend fun SyncContractSession.forge(path: String, value: JsonElement): PushOutcome =
        phone.transport.push(FrozenBatch("forged", 1, JsonObject(mapOf(path to value)).toString()))

    @Test
    fun everyDeviceSeesWhatOneHasAccepted() = contract {
        assertNull(laptop.accepted())

        phone.accept(version = 2)

        assertEquals(2, phone.accepted())
        assertEquals(2, laptop.accepted())
    }

    @Test
    fun anAcceptanceHoldsTheServersTimeAndNothingElse() = contract {
        phone.accept()

        assertEquals(setOf("meta"), server.read(path("")).jsonObject.keys)
        assertEquals(setOf("terms"), server.read(path("meta")).jsonObject.keys)
        val terms = terms().jsonObject
        assertEquals(setOf("v", "at"), terms.keys)
        phone.commit(upsert(student), createsEpoch = true)
        val pushedAt = assertNotNull(phone.ack()).at
        assertTrue(terms.getValue("at").jsonPrimitive.long in pushedAt - 60_000..pushedAt)
    }

    /** The app asks before, and the server makes sure of it also for a build that does not. */
    @Test
    fun theFirstPushNeedsTheAcceptance() = contract {
        val batch = phone.batch(upsert(student), createsEpoch = true)

        assertEquals(PushOutcome.Refused, phone.transport.push(batch))

        assertEquals(JsonNull, server.read(path("")))
        phone.accept()
        assertEquals(PushOutcome.Committed, phone.transport.push(batch))
    }

    /** What a restore or an earlier version of the rules can leave behind must not stop a sync that is running. */
    @Test
    fun anAccountThatSyncsAlreadyGoesOnWithoutIt() = contract {
        phone.accept()
        phone.commit(upsert(student), createsEpoch = true)
        server.write(path("meta/terms"), JsonNull)

        phone.commit(upsert(SyncContractItems.schoolClass))
    }

    @Test
    fun anAcceptanceWakesNobodyAndChangesNothingElse() = contract {
        storeAcceptance(version = 1)
        laptop.commit(upsert(student), createsEpoch = true)
        val before = server.read(path(""))
        val signals = Channel<DoorbellSignal>(Channel.UNLIMITED)
        coroutineScope {
            val listening = launch { laptop.transport.doorbell().collect { signals.send(it) } }
            assertEquals(DoorbellSignal.Rang, signals.receive())

            phone.accept(version = 2)

            assertNull(withTimeoutOrNull(500.milliseconds) { signals.receive() })
            listening.cancel()
        }
        storeAcceptance(version = 1)
        assertEquals(before, server.read(path("")))
    }

    @Test
    fun anAcceptedVersionOnlyRisesAndStays() = contract {
        phone.accept(version = 2)
        val before = terms()

        listOf(0, 1, 2).forEach { assertEquals(refused, laptop.transport.acceptTerms(it), "$it") }
        assertEquals(PushOutcome.Refused, forge("meta/terms", JsonNull))
        assertEquals(PushOutcome.Refused, forge("meta/terms/v", JsonPrimitive(3)))

        assertEquals(before, terms())
        laptop.accept(version = 3)
    }

    @Test
    fun theRulesBoundAnAcceptance() = contract {
        fun terms(v: JsonElement?, at: JsonElement? = serverTime, later: JsonElement? = null) =
            JsonObject(mapOf("v" to v, "at" to at, "later" to later).mapNotNull { (key, value) -> value?.let { key to it } }.toMap())
        val one = JsonPrimitive(1)
        val faults = listOf(
            terms(v = null),
            terms(v = JsonPrimitive("1")),
            terms(v = JsonPrimitive(0)),
            terms(v = JsonPrimitive(1.5)),
            terms(one, at = null),
            terms(one, at = JsonPrimitive(1)),
            terms(one, later = one),
            one,
        )

        faults.forEach { assertEquals(PushOutcome.Refused, forge("meta/terms", it), "$it") }

        assertEquals(JsonNull, server.read(path("")))
        assertEquals(PushOutcome.Committed, forge("meta/terms", terms(one)))
    }

    @Test
    fun aSessionWhichMayNotSyncAcceptsNothing() = contract {
        val sessions = listOf(
            FakeAccountService.signedIn(UID, emailVerified = false),
            FakeAccountService.signedIn(UID, provider = "anonymous"),
        )

        sessions.forEach { assertEquals(refused, device("phone", it).transport.acceptTerms(1)) }
        val requests = server.requestCount
        val wrong = device("phone", FakeAccountService.signedIn("somebody-else"))
        assertEquals(TransportError.OtherAccount.left(), wrong.transport.acceptTerms(1))
        assertEquals(requests, server.requestCount)

        assertEquals(JsonNull, terms())
        phone.accept()
    }

    @Test
    fun afterTheMarkerNothingIsAcceptedAndTheAcceptanceGoesWithTheAccount() = contract {
        phone.accept()
        val deletion = server.deletion(FakeAccountService.signedIn(UID))
        assertEquals(Unit.right(), deletion.mark(UID))

        assertEquals(refused, phone.transport.acceptTerms(2))
        assertEquals(1, phone.accepted())

        assertEquals(Unit.right(), deletion.deleteData(UID))
        assertEquals(JsonNull, server.read(path("")))
        assertEquals(refused, phone.transport.acceptTerms(2))
        assertEquals(JsonNull, server.read(path("")))
    }

    @Test
    fun anAcceptanceWithoutAnAnswerIsUnreachableWhetherOrNotItArrived() = contract {
        server.dropNextRequest()
        assertEquals(TransportError.Unreachable.left(), phone.transport.acceptTerms(1))
        assertNull(phone.accepted())

        server.loseNextAnswer()
        assertEquals(TransportError.Unreachable.left(), phone.transport.acceptTerms(1))
        assertEquals(1, phone.accepted())
    }
}
