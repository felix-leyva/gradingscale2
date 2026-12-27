package de.felixlf.gradingscale2.db

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.ServerRow
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.PullChanges
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.PushChanges
import de.felixlf.gradingscale2.sync.pushChanges
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** What the tests of sending share: workers on a [SyncWorld], a teacher's data, and what the server has in the end. */
internal object PushSupport {
    private val batchNumber = AtomicInteger()

    /** A new one stands for a restarted app. */
    fun SyncWorld.worker(
        transport: SyncTransport = this.transport,
        uid: String = this.uid,
        deviceId: String = this.deviceId,
        store: SyncStore = this.store,
        pull: PullChanges = this.pullRevs(),
    ): PushChanges = pushChanges(uid, deviceId, store, transport, accounts, pull) { "batch-${batchNumber.incrementAndGet()}" }

    /** Stands in for #111: only takes over what the server has into `sync_row`, and applies no content. */
    fun SyncWorld.pullRevs() = PullChanges {
        transport.pull(since = 0, until = Long.MAX_VALUE, limit = 10_000).fold(
            ifLeft = { PullProblem.Server(it).left() },
            ifRight = { page ->
                store.transaction {
                    if (outbox.batch() != null) return@transaction PullProblem.BatchInFlight.left()
                    val known = page.rows.mapNotNull(::knownRow)
                    known.filter { (knownRows.find(it.key)?.rev ?: 0) < it.rev }.onEach { knownRows.put(it) }.isNotEmpty().right()
                }.getOrElse { PullProblem.NotStored.left() }
            },
        )
    }

    private fun knownRow(row: ServerRow): KnownRow? {
        val key = RowKeyCodec.decode(row.rowKey).getOrNull() ?: return null
        val content = row.content.getOrNull()?.takeIf { row.deletedAt == null }
        return KnownRow(key, row.rev, row.deletedAt != null, content?.let(ContentHash::of), content?.let(SyncBase::of))
    }

    /** `id: code` of the failed rows, sorted. */
    suspend fun SyncWorld.failures(): List<String> =
        driver.rows("SELECT k1, last_error FROM syncable WHERE status = 'FAILED'").map { "${it["k1"]}: ${it["last_error"]}" }.sorted()

    fun studentIds(count: Int): List<String> = (1..count).map { "s$it" }

    fun List<PushOutcome>.refused(): Int = count { it == PushOutcome.Refused }

    suspend fun SyncWorld.saveStudents(ids: List<String>) =
        daos.studentDao.upsertStudents(ids.map { Student(it, "Name $it") }).assertWritten()

    /** Whether the server refuses each upsert or deletion of the students [ids]. */
    fun SyncWorld.refuseStudents(ids: Collection<String>) {
        val keys = ids.map { "students~$it" }.toSet()
        server.refusesRow = { rowKey, _ -> rowKey in keys }
    }

    fun SyncWorld.refuseNothing() {
        server.refusesRow = { _, _ -> false }
    }

    /** A row of each of the nine collections. */
    suspend fun SyncWorld.storeTeacherData() {
        scaleDao.upsertGradeScale(CaptureWorld.scaleA).assertWritten()
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        daos.seedClass("k1", "9b", Student("e1/s0", "Ada"), CaptureWorld.ben).assertWritten()
        daos.evaluationDao.upsertEvaluation(CaptureWorld.evaluation1).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c1a", "l1", 0.81)).assertWritten()
    }

    suspend fun SyncWorld.saveStudent(id: String, name: String) =
        daos.studentDao.upsertStudents(listOf(Student(id, name))).assertWritten()

    fun SyncWorld.serverRow(rowKey: String): JsonObject = assertIs<JsonObject>(server.read("users/$uid/rows/$rowKey"), rowKey)

    fun SyncWorld.serverRevs(): Map<String, Long> =
        (
            server.read(
                "users/$uid/rows",
            ) as? JsonObject
            ).orEmpty().mapValues { (_, row) -> (row as JsonObject).getValue("rev").jsonPrimitive.long }

    /** `student id: STATUS` or `collection…`, in the order of the entries. */
    suspend fun SyncWorld.entries(): List<String> = driver.rows("SELECT k1, status FROM syncable ORDER BY id").map {
        "${it["k1"]}: ${it["status"]}"
    }

    /** The server has the rows of this device and no other living ones, and nothing is left to send. */
    suspend fun SyncWorld.assertInSync(message: String = "") {
        assertEquals(emptyList(), driver.rows("SELECT * FROM syncable"), message)
        assertEquals(emptyList(), driver.rows("SELECT id FROM sync_batch"), message)
        assertEquals(localHashes(), serverHashes(), message)
    }

    private suspend fun SyncWorld.serverHashes(): Map<RowKey, String> {
        val page = assertNotNull(transport.pull(since = 0, until = Long.MAX_VALUE, limit = 10_000).getOrNull())
        assertEquals(0, page.unreadable.size)
        return page.rows.filter { it.deletedAt == null }
            .map { assertNotNull(it.content.getOrNull(), it.rowKey) }
            .associate { it.key to ContentHash.of(it) }
    }

    private suspend fun SyncWorld.localHashes(): Map<RowKey, String> {
        val keys = SyncedTable.entries.flatMap { synced -> driver.rows("SELECT * FROM ${synced.table}").map(synced::markOf) }.toSet()
        return inStore { keys.map { assertIs<LocalRow.Present>(localRows.read(keyOf(it)), it).item } }
            .associate { it.key to ContentHash.of(it) }
    }

    /** No id of these tests has a `~`. */
    private fun keyOf(mark: String): RowKey {
        val parts = mark.split("~")
        return RowKey(SyncCollectionType.entries.first { it.wireName == parts.first() }, parts.drop(1).toImmutableList())
    }
}
