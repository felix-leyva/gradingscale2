package de.felixlf.gradingscale2.network.sync

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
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
    fun anEmailAddressWhichIsNotConfirmed() = contract {
        listOf(false, null).forEach { emailVerified ->
            val unconfirmed = device("tablet", FakeAccountService.signedIn(UID, emailVerified = emailVerified))

            assertEquals(PushOutcome.Refused, unconfirmed.transport.push(unconfirmed.batch(upsert(student))))
            assertEquals(TransportError.Refused.left(), unconfirmed.transport.meta())
            assertEquals(TransportError.Refused.left(), unconfirmed.transport.pull(since = 0, until = Long.MAX_VALUE, limit = 10))
            assertEquals(false.right(), unconfirmed.transport.isAccountDeleting(), "the account can still be deleted")
        }

        val google = device("tablet", FakeAccountService.signedIn(UID, provider = "google.com", emailVerified = null))
        google.commit(upsert(student))
        assertEquals(1, google.ack()?.seq)
    }

    @Test
    fun aRowBeforeTheAccountHasAnEpoch() = syncContract(::newServer) {
        val withEpoch = Json.parseToJsonElement(phone.batch(upsert(student), createsEpoch = true).body).jsonObject
        val withoutEpoch = JsonObject(withEpoch.filterKeys { !it.endsWith("/epoch") })

        assertRefused(FrozenBatch("forged", 1, withoutEpoch.toString()))

        phone.commit(upsert(student), createsEpoch = true)
    }

    @Test
    fun contentOfAWrongTypeOrSize() = contract {
        val content = "rows/${keyOf(scale)}/v"
        val faults = listOf(
            "$content/name" to JsonPrimitive("n".repeat(1_001)),
            "$content/id" to JsonPrimitive(1),
            "$content/totalPoints" to JsonPrimitive(0),
            "$content/sortKey" to JsonPrimitive(1.5),
            "$content/sortKey" to JsonPrimitive("1"),
            "$content/sourceShareId" to JsonPrimitive(1),
            "$content/sourceShareId" to JsonPrimitive("n".repeat(1_001)),
            "$content/body" to JsonPrimitive("{}"),
            "$content/later" to JsonPrimitive("n".repeat(1_001)),
        )

        faults.forEach { (path, value) -> assertRefused(forged(mapOf(path to value))) }
        listOf("name", "id", "totalPoints", "sortKey").forEach { assertRefused(forged(mapOf("$content/$it" to JsonNull))) }

        val longest = mapOf(
            "$content/name" to JsonPrimitive("n".repeat(1_000)),
            "$content/sourceShareId" to JsonPrimitive("n".repeat(1_000)),
        )
        assertEquals(PushOutcome.Committed, phone.transport.push(forged(longest)))
    }

    @Test
    fun aRowWithoutItsPlaceInTheList() = contract {
        val writes = SyncContractItems.all.map { upsert(it, rev = if (it == SyncContractItems.schoolClass) 2 else 1) }
        val valid = Json.parseToJsonElement(phone.batch(*writes.toTypedArray(), seq = 2).body).jsonObject
        val places = valid.keys.filter { it.endsWith("/v/sortKey") }

        assertEquals(6, places.size)
        places.forEach { assertRefused(FrozenBatch("forged", 2, JsonObject(valid + (it to JsonNull)).toString())) }

        assertEquals(PushOutcome.Committed, phone.transport.push(FrozenBatch("forged", 2, valid.toString())))
    }

    @Test
    fun aChildWhichHidesItsParent() = contract {
        val row = "rows/${keyOf(grade)}"
        val valid = Json.parseToJsonElement(phone.batch(upsert(scale), upsert(grade), seq = 2).body).jsonObject

        listOf(JsonNull, JsonPrimitive(keyOf(SyncContractItems.schoolClass)), JsonPrimitive("${keyOf(scale)}/c")).forEach { parent ->
            assertRefused(FrozenBatch("forged", 2, JsonObject(valid + ("$row/p1" to parent)).toString()))
        }

        phone.commit(upsert(scale), upsert(grade))
    }

    @Test
    fun aRowUnderTheKeyOfAnotherParent() = contract {
        val other = SyncContractItems.student.copy(id = "other")
        val member = SyncContractItems.classMember
        phone.commit(upsert(student), upsert(other))
        val valid = Json.parseToJsonElement(phone.batch(upsert(member), seq = 3).body).jsonObject

        assertRefused(FrozenBatch("forged", 3, JsonObject(valid + ("rows/${keyOf(member)}/p2" to JsonPrimitive(keyOf(other)))).toString()))

        phone.commit(upsert(member))
    }

    @Test
    fun aTombstoneWithContentExceptOfAClassOrARubric() = contract {
        phone.commit(upsert(student))
        val asOfAClass = buildJsonObject {
            put("id", student.id)
            put("name", student.name)
            put("archived", false)
            put("sortKey", student.sortKey)
        }

        val row = "rows/${keyOf(student)}"
        val valid = Json.parseToJsonElement(phone.batch(tombstone(student), seq = 3).body).jsonObject
        val withContent = JsonObject(valid.getValue(row).jsonObject + ("v" to asOfAClass))

        assertRefused(FrozenBatch("forged", 3, JsonObject(valid + (row to withContent)).toString()))
        listOf("archived", "sortKey").forEach { missing ->
            val incomplete = JsonObject(asOfAClass - missing)
            assertRefused(
                phone.batch(RowWrite.Tombstone(keyOf(SyncContractItems.schoolClass), SyncCollectionType.Classes, rev = 2, incomplete)),
            )
        }

        phone.commit(tombstone(student))
    }

    /** A rubric body has a place of its own in the rules, so its faults are sent apart from those of a class. */
    @Test
    fun aRubricTombstoneWithBadContent() = contract {
        val rubric = SyncContractItems.rubric
        val content = upsert(rubric).row.fields.getValue("v").jsonObject
        phone.commit(upsert(rubric), upsert(rubric.copy(rubric = rubric.rubric.copy(id = "bare"))))
        fun deleted(kept: Map<String, JsonElement>) =
            RowWrite.Tombstone(keyOf(rubric), SyncCollectionType.Rubrics, rev = 2, JsonObject(kept))

        listOf("id", "body", "sortKey").forEach { assertRefused(phone.batch(deleted(content - it))) }
        val badBodies = listOf(JsonPrimitive(5), JsonPrimitive("x".repeat(1_000_001)))
        badBodies.forEach { assertRefused(phone.batch(deleted(content + ("body" to it)))) }

        phone.commit(deleted(content), RowWrite.Tombstone("rubrics~bare", SyncCollectionType.Rubrics, rev = 2))
    }

    @Test
    fun aTombstoneWhoseParentIsNoKey() = contract {
        phone.commit(upsert(student))
        val row = "rows/${keyOf(student)}"
        val valid = Json.parseToJsonElement(phone.batch(tombstone(student), seq = 3).body).jsonObject

        fun naming(parents: Map<String, JsonElement>): FrozenBatch {
            val tombstone = JsonObject(valid.getValue(row).jsonObject + parents)
            return FrozenBatch("forged", 3, JsonObject(valid + (row to tombstone)).toString())
        }

        val fields = listOf("p1", "p2", "p3")
        val noKeys = listOf(JsonPrimitive("x".repeat(769)), JsonPrimitive("a/b"), JsonPrimitive(5))
        fields.forEach { field -> noKeys.forEach { assertRefused(naming(mapOf(field to it))) } }

        val longest = fields.associateWith { JsonPrimitive("x".repeat(768)) }
        assertEquals(PushOutcome.Committed, phone.transport.push(naming(longest)))
    }

    @Test
    fun aFieldWhichNeitherTheRowNorTheAckKnows() = contract {
        assertRefused(forged(mapOf("rows/${keyOf(scale)}/later" to JsonPrimitive(1))))
        assertRefused(forged(mapOf("meta/acks/phone/later" to JsonPrimitive(1))))

        phone.commit(upsert(scale))
    }

    @Test
    fun aKeyWhichIsNotOfItsCollectionOrNotEncoded() = contract {
        fun deleted(key: String, collection: SyncCollectionType = SyncCollectionType.Students) =
            phone.batch(RowWrite.Tombstone(key, collection, rev = 1), seq = 2)

        listOf("students~a!2f", "students~a~b", "students~", "teachers~a", "classes~a").forEach { assertRefused(deleted(it)) }
        assertRefused(deleted("classMembers~a", SyncCollectionType.ClassMembers))
        val member = deleted("classMembers~a~b", SyncCollectionType.ClassMembers)
        assertRefused(FrozenBatch(member.id, 2, member.body.replace("\"c\":\"classMembers\"", "\"c\":\"classMembers~a\"")))

        assertEquals(PushOutcome.Committed, phone.transport.push(member))
        phone.commit(RowWrite.Tombstone("students~a!2F", SyncCollectionType.Students, rev = 1))
    }

    @Test
    fun aSchemaWhichIsNotAPositiveWholeNumber() = contract {
        listOf(0.0, 1.5).forEach { assertRefused(forged(mapOf("rows/${keyOf(scale)}/s" to JsonPrimitive(it)))) }

        phone.commit(upsert(scale))
    }

    @Test
    fun anAckOfSomethingThatIsNoDevice() = contract {
        fun ackOf(deviceId: String, seq: Long = 1) =
            FrozenBatch(
                "forged",
                seq,
                SyncBatchEncoder.burn("phone", FrozenBatch("b", seq, "{}"), epoch = 1).body
                    .replace("meta/acks/phone", "meta/acks/$deviceId"),
            )

        assertRefused(ackOf("12"))
        assertRefused(ackOf("d".repeat(129)))
        assertRefused(ackOf("tablet", seq = 0))

        assertEquals(PushOutcome.Committed, phone.transport.push(ackOf("d".repeat(128))))
        assertEquals(PushOutcome.Committed, phone.transport.push(ackOf("tablet")))
    }

    @Test
    fun anAckOutOfBounds() = contract {
        assertRefused(forged(mapOf("meta/acks/phone/seq" to JsonPrimitive(2.5))))
        assertRefused(forged(mapOf("meta/acks/phone/batch" to JsonPrimitive("b".repeat(129)))))

        assertEquals(
            PushOutcome.Committed,
            phone.transport.push(forged(mapOf("meta/acks/phone/batch" to JsonPrimitive("b".repeat(128))))),
        )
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
