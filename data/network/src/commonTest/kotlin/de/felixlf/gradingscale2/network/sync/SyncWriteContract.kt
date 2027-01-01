package de.felixlf.gradingscale2.network.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck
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

/** What a batch does, and how it is read back. Run against the fake and against the emulator. */
abstract class SyncWriteContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private fun contract(test: suspend SyncContractSession.() -> Unit) = syncContract(::newServer, test = test)

    private suspend fun SyncContractSession.everything(): PullPage =
        phone.transport.pull(since = 0, until = Long.MAX_VALUE, limit = 100).getOrElse { error("pull failed: $it") }

    @Test
    fun theFirstBatchCreatesTheEpochAndOnlyItsDeviceSeesTheAck() = contract {
        val before = phone.transport.meta().getOrElse { error("$it") }
        assertNull(before.epoch)
        assertNull(before.ack)

        phone.commit(upsert(SyncContractItems.schoolClass), createsEpoch = true)

        val meta = phone.transport.meta().getOrElse { error("$it") }
        val at = assertNotNull(meta.lastWrite)
        assertEquals(1, meta.epoch)
        assertEquals(SyncAck(seq = 1, batch = "phone-1", at = at, epoch = 1), meta.ack)
        assertNull(laptop.ack())
        laptop.commit(upsert(SyncContractItems.student))
        assertEquals("laptop-1", laptop.ack()?.batch)
        assertEquals("phone-1", phone.ack()?.batch)
    }

    @Test
    fun parentsAndChildrenOfOneBatchComeBackAsTheyWereSent() = contract {
        phone.commit(*SyncContractItems.all.map { upsert(it) }.toTypedArray(), createsEpoch = true)

        val page = everything()

        val stamp = phone.ack()?.at
        assertEquals(SyncContractItems.all.associateBy(::keyOf), page.rows.associate { it.rowKey to it.content.getOrNull() })
        assertEquals(List(page.rows.size) { stamp }, page.rows.map { it.updatedAt })
        assertEquals(setOf(1L to "phone"), page.rows.map { it.rev to it.by }.toSet())
        assertEquals(emptyList(), page.unreadable)
        assertNull(page.nextSince)
    }

    @Test
    fun aTombstoneLeavesNoContentExceptForAClassAndARubric() = contract {
        val student = SyncContractItems.student
        val schoolClass = SyncContractItems.schoolClass
        val rubric = SyncContractItems.rubric
        phone.commit(upsert(student), upsert(schoolClass), upsert(rubric), createsEpoch = true)
        val keptRubric = upsert(rubric).row.fields["v"] as JsonObject
        val kept = buildJsonObject {
            put("id", schoolClass.id)
            put("name", schoolClass.name)
            put("archived", schoolClass.archived)
            put("sortKey", schoolClass.sortKey)
        }

        phone.commit(
            tombstone(student),
            RowWrite.Tombstone(keyOf(schoolClass), SyncCollectionType.Classes, rev = 2, kept),
            RowWrite.Tombstone(keyOf(rubric), SyncCollectionType.Rubrics, rev = 2, keptRubric),
        )

        val rows = everything().rows.associateBy { it.rowKey }
        val deletedStudent = rows.getValue(keyOf(student))
        assertNotNull(deletedStudent.deletedAt)
        assertEquals(2, deletedStudent.rev)
        assertNull(deletedStudent.content.getOrNull())
        assertEquals(JsonNull, server.read(path("rows/${keyOf(student)}/v")))
        assertEquals(schoolClass, rows.getValue(keyOf(schoolClass)).content.getOrNull())
        assertNotNull(rows.getValue(keyOf(rubric)).deletedAt)
        assertEquals(rubric, rows.getValue(keyOf(rubric)).content.getOrNull())
    }

    @Test
    fun anUpsertKeepsFieldsOnlyANewerAppKnowsAndRevivesATombstone() = contract {
        val student = SyncContractItems.student
        phone.commit(upsert(student), createsEpoch = true)
        server.write(path("rows/${keyOf(student)}/v/nickname"), JsonPrimitive("Z"))

        phone.commit(upsert(student.copy(name = "Renamed"), rev = 2))

        assertEquals(JsonPrimitive("Z"), server.read(path("rows/${keyOf(student)}/v/nickname")))
        phone.commit(tombstone(student, rev = 3))
        phone.commit(upsert(student, rev = 4))
        val row = everything().rows.single()
        assertNull(row.deletedAt)
        assertEquals(student, row.content.getOrNull())
        assertEquals(JsonNull, server.read(path("rows/${keyOf(student)}/v/nickname")))
    }

    @Test
    fun aNewerAppCanAddASmallField() = contract {
        val row = upsert(SyncContractItems.student).row
        val content =
            JsonObject(row.fields.getValue("v").jsonObject + ("later" to JsonPrimitive(7)) + ("laterText" to JsonPrimitive("text")))

        phone.commit(RowWrite.Upsert(row.copy(fields = JsonObject(row.fields + ("v" to content))), rev = 1), createsEpoch = true)

        assertEquals(JsonPrimitive(7), server.read(path("rows/${row.key}/v/later")))
        assertEquals(SyncContractItems.student, everything().rows.single().content.getOrNull())
    }

    @Test
    fun aBurnSpendsTheNumberAndNamesItself() = contract {
        phone.commit(upsert(SyncContractItems.schoolClass), createsEpoch = true)
        val late = phone.batch(upsert(SyncContractItems.student))

        assertEquals(PushOutcome.Committed, phone.transport.push(phone.burn(epoch = 1, late)))

        assertEquals(PushOutcome.Refused, phone.transport.push(late))
        assertEquals(2, phone.ack()?.seq)
        assertEquals("burn-phone-2", phone.ack()?.batch)
        assertEquals(1, everything().rows.size)
    }

    @Test
    fun theFirstBatchCanBeBurntWhileTheAccountHasNoEpoch() = contract {
        server.holdNextRequest()
        val late = phone.batch(upsert(SyncContractItems.student), createsEpoch = true)
        assertEquals(PushOutcome.Unclear, phone.transport.push(late))

        assertEquals(PushOutcome.Committed, phone.transport.push(phone.burn(epoch = null, late)))
        server.deliverHeld()

        val ack = assertNotNull(phone.ack())
        assertEquals(1, ack.seq)
        assertEquals("burn-phone-1", ack.batch)
        assertNull(ack.epoch)
        assertEquals(0, everything().rows.size)
        phone.commit(upsert(SyncContractItems.student), createsEpoch = true)
        assertEquals(1, everything().rows.size)
    }

    @Test
    fun theConfigAndTheDeletionMarkerAreReadAsTheRulesReadThem() = contract {
        val open = ServerSyncConfig(pushEnabled = true, minWriteSchema = null, minReadSchema = null)
        assertEquals(open, phone.transport.config().getOrNull())
        assertEquals(false, phone.transport.isAccountDeleting().getOrNull())

        server.write("config/sync/pushEnabled", JsonPrimitive(false))
        server.write("config/sync/minWriteSchema", JsonPrimitive(2))
        server.write("config/sync/minReadSchema", JsonPrimitive(1))
        server.write("accountState/$UID/deleting", JsonPrimitive(1))

        assertEquals(ServerSyncConfig(false, 2, 1), phone.transport.config().getOrNull())
        assertEquals(true, phone.transport.isAccountDeleting().getOrNull())
    }

    @Test
    fun aWrittenRowHasTheEnvelopeOfTheDesign() = contract {
        phone.commit(upsert(SyncContractItems.scale), createsEpoch = true)
        phone.commit(upsert(SyncContractItems.grade))

        val row = server.read(path("rows/${keyOf(SyncContractItems.grade)}")).jsonObject

        assertEquals(setOf("c", "s", "rev", "updatedAt", "by", "p1", "v"), row.keys)
        assertEquals(JsonPrimitive(keyOf(SyncContractItems.scale)), row["p1"])
    }
}
