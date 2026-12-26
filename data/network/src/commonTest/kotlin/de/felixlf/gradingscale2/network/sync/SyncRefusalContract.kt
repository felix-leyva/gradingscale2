package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the rules refuse. Every case also sends the batch without the fault and expects it to pass, so that nothing is
 * refused for another reason than the one the case is about.
 */
abstract class SyncRefusalContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private val scale = SyncContractItems.scale
    private val grade = SyncContractItems.grade
    private val student = SyncContractItems.student

    private fun contract(test: suspend SyncContractSession.() -> Unit) = syncContract(::newServer) {
        phone.commit(upsert(SyncContractItems.schoolClass), createsEpoch = true)
        test()
    }

    private suspend fun SyncContractSession.assertRefused(batch: FrozenBatch) {
        val before = server.read(path(""))
        assertEquals(PushOutcome.Refused, phone.transport.push(batch))
        assertEquals(before, server.read(path("")))
    }

    /** The batch a device would send, changed by hand: paths the encoder never writes. */
    private fun SyncContractSession.forged(changes: Map<String, JsonElement>): FrozenBatch {
        val valid = phone.batch(upsert(scale), seq = 2)
        val body = Json.parseToJsonElement(valid.body).jsonObject
        return FrozenBatch(valid.id, valid.seq, JsonObject(body + changes).toString())
    }

    @Test
    fun aRevWhichIsNotTheNextOne() = contract {
        phone.commit(upsert(student))

        assertRefused(phone.batch(upsert(student, rev = 1)))
        assertRefused(phone.batch(upsert(student, rev = 3)))

        phone.commit(upsert(student, rev = 2))
    }

    @Test
    fun aNumberWhichDoesNotRise() = contract {
        assertRefused(phone.batch(upsert(student), seq = 1))

        phone.commit(upsert(student))
    }

    @Test
    fun anotherEpochThanTheAccounts() = contract {
        assertRefused(phone.batch(upsert(student), epoch = 2))

        phone.commit(upsert(student))
    }

    @Test
    fun creatingTheEpochASecondTime() = contract {
        assertRefused(phone.batch(upsert(student), createsEpoch = true))

        phone.commit(upsert(student))
    }

    @Test
    fun aChildWithoutItsParentTakesTheWholeBatchWithIt() = contract {
        assertRefused(phone.batch(upsert(student), upsert(grade)))

        phone.commit(upsert(student), upsert(scale), upsert(grade))
    }

    @Test
    fun aChildOfADeletedParent() = contract {
        phone.commit(upsert(scale))
        phone.commit(tombstone(scale))

        assertRefused(phone.batch(upsert(grade)))

        phone.commit(upsert(scale, rev = 3), upsert(grade))
    }

    @Test
    fun anOlderSchemaThanTheStoredRow() = contract {
        phone.commit(upsert(student))
        server.write(path("rows/${keyOf(student)}/s"), JsonPrimitive(2))

        assertRefused(phone.batch(upsert(student, rev = 2)))

        server.write(path("rows/${keyOf(student)}/s"), JsonPrimitive(1))
        phone.commit(upsert(student, rev = 2))
    }

    @Test
    fun aSchemaBelowTheLowestOneStillWritten() = contract {
        server.write("config/sync/minWriteSchema", JsonPrimitive(2))

        assertRefused(phone.batch(upsert(student)))

        server.write("config/sync/minWriteSchema", JsonPrimitive(1))
        phone.commit(upsert(student))
    }

    @Test
    fun anythingWhilePushingIsSwitchedOff() = contract {
        server.write("config/sync/pushEnabled", JsonPrimitive(false))

        assertRefused(phone.batch(upsert(student)))

        server.write("config/sync/pushEnabled", JsonPrimitive(true))
        phone.commit(upsert(student))
    }

    @Test
    fun anythingWhileTheAccountIsBeingDeleted() = contract {
        server.write("accountState/$UID/deleting", JsonPrimitive(1))

        assertRefused(phone.batch(upsert(student)))
        assertRefused(phone.burn(epoch = 1))

        server.write("accountState/$UID/deleting", JsonNull)
        phone.commit(upsert(student))
    }

    @Test
    fun anAnonymousToken() = contract {
        val anonymous = device("tablet", FakeAccountService.signedIn(UID, provider = "anonymous"))

        assertEquals(PushOutcome.Refused, anonymous.transport.push(anonymous.batch(upsert(student))))

        val signedIn = device("tablet")
        signedIn.commit(upsert(student))
    }

    @Test
    fun aRowWithoutItsAckOrWithoutTheDoorbell() = contract {
        val valid = Json.parseToJsonElement(phone.batch(upsert(scale), seq = 2).body).jsonObject

        fun without(prefix: String) = FrozenBatch("forged", 2, JsonObject(valid.filterKeys { !it.startsWith(prefix) }).toString())

        assertRefused(without("meta/acks"))
        assertRefused(without("meta/lastWrite"))

        phone.commit(upsert(scale))
    }

    @Test
    fun removingARowTheAckOrTheDoorbell() = contract {
        phone.commit(upsert(student))
        laptop.commit(upsert(SyncContractItems.schoolClass, rev = 2))
        val nextSeq = mapOf("meta/acks/phone/seq" to JsonPrimitive(3))

        assertRefused(forged(nextSeq + ("rows/${keyOf(student)}" to JsonNull)))
        assertRefused(forged(nextSeq + ("meta/acks/laptop" to JsonNull)))
        assertRefused(forged(nextSeq + ("meta/lastWrite" to JsonNull)))

        phone.commit(upsert(scale))
    }

    @Test
    fun aPathWithoutARule() = contract {
        assertRefused(forged(mapOf("meta/owner" to JsonPrimitive("me"))))

        phone.commit(upsert(scale))
    }

    @Test
    fun aPathInsideAnotherPathOfTheSameBatch() = contract {
        val valid = phone.batch(upsert(scale), seq = 2)
        val row = "rows/${keyOf(scale)}"
        val body = Json.parseToJsonElement(valid.body).jsonObject

        assertRefused(FrozenBatch("forged", 2, JsonObject(body + (row to JsonObject(emptyMap()))).toString()))

        assertEquals(PushOutcome.Committed, phone.transport.push(valid))
    }

    @Test
    fun aDeletedRowWithoutTheTimeOfTheWrite() = contract {
        phone.commit(upsert(scale))

        val row = upsert(grade).row
        val withAnOldTime = row.copy(fields = JsonObject(row.fields + ("deletedAt" to JsonPrimitive(5))))

        assertRefused(phone.batch(RowWrite.Upsert(withAnOldTime, rev = 1)))

        phone.commit(upsert(grade))
    }
}
