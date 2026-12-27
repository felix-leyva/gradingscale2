package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.RowChange
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** The parts of the shared base work together, from a teacher's edit on one device to the transport of another. */
class SyncWorldTest {

    @Test
    fun a_marked_row_of_every_collection_reaches_a_second_device_unchanged() = runBlocking {
        val server = FakeSyncServer()
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                phone.storeTeacherData()
                val sent = phone.pendingItems()
                assertEquals(9, sent.map { it.key.collection }.distinct().size)

                val rows = sent.sortedBy { it.key.collection }.map { item ->
                    RowWrite.Upsert(assertNotNull(SyncRowEncoder.encode(item).getOrNull(), "$item"), rev = 1)
                }
                val batch = SyncBatchEncoder.batch("phone", "b1", seq = 1, epoch = 1, createsEpoch = true, rows.toImmutableList())
                assertEquals(PushOutcome.Committed, phone.transport.push(batch))

                val lastWrite = assertNotNull(laptop.transport.meta().getOrNull()?.lastWrite)
                val page = assertNotNull(laptop.transport.pull(since = 0, until = lastWrite, limit = 100).getOrNull())
                val received = page.rows.map { assertNotNull(it.content.getOrNull()) }
                assertEquals(sent.associate { it.key to ContentHash.of(it) }, received.associate { it.key to ContentHash.of(it) })
                assertEquals(emptyList(), laptop.driver.rows("SELECT * FROM syncable"), "the databases are separate")
            }
        }
    }

    private suspend fun SyncWorld.storeTeacherData() {
        scaleDao.upsertGradeScale(CaptureWorld.scaleA).assertWritten()
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        daos.seedClass("k1", "9b", Student("e1/s0", "Ada"), CaptureWorld.ben).assertWritten()
        daos.evaluationDao.upsertEvaluation(CaptureWorld.evaluation1).assertWritten()
        daos.gradeDao.upsertCriterionGrade(
            CriterionGrade("e1", "e1/s0", "c1a", "l1", 0.81),
        ).assertWritten()
    }

    private suspend fun SyncWorld.pendingItems(): List<SyncItem> = inStore {
        changes.pending().map { key ->
            val local = localRows.read(key)
            assertIs<RowChange.Upsert>(RowChange.between(local, knownRows.find(key)))
            assertIs<LocalRow.Present>(local).item
        }
    }
}
