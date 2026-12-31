package de.felixlf.gradingscale2.db

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.pullChanges
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals

/** One device that pulls what [account] holds. */
internal class PullTestDevice(val world: SyncWorld, val account: ServerAccount) {
    /** `collection REASON`, as diagnostics get it. */
    val reports = mutableListOf<String>()

    /** What an open screen would have heard. */
    val arrivals = mutableListOf<RubricArrival>()

    /** Runs when an arrival is reported, after it is in [arrivals]; what it throws is the fault of a listener. */
    var onArrival: (RubricArrival) -> Unit = {}

    suspend fun pull(
        appVersion: String = "7",
        transport: PullTransport = PullTransport(world.transport),
    ): Either<PullProblem, Boolean> = pullChanges(world.uid, world.store, transport, appVersion, ::arrived) { collection, reason ->
        reports += "$collection $reason"
    }()

    private fun arrived(arrival: RubricArrival) {
        arrivals += arrival
        onArrival(arrival)
    }

    suspend fun assertPull(isNews: Boolean = true, appVersion: String = "7") = assertEquals(isNews.right(), pull(appVersion))

    /** The teacher saves [items] here; the triggers mark what changed. */
    suspend fun edit(vararg items: SyncItem) = world.inStore { items.forEach { check(rowWriter.write(it)) } }

    /** The teacher deletes it here, with everything below it. */
    suspend fun delete(vararg keys: RowKey) = world.inStore { keys.forEach { rowWriter.delete(it) } }

    /** An entry without a change of the row, as saving a rubric unchanged leaves it. */
    suspend fun mark(vararg keys: RowKey) = world.inStore { keys.forEach { changes.mark(it) } }

    /** What the teacher is told, newest first: `deleted students~ben (Ben, null): 3 grades, 1 other`. */
    suspend fun notices(): List<String> = world.notices.observe().first().map { notice ->
        val subject = ServerAccount.encoded(notice.subject)
        when (notice) {
            is SyncNotice.DeletedElsewhere -> with(notice) {
                "deleted $subject ($name, $evaluationName): $lostGrades grades, $otherLostChanges other"
            }
            is SyncNotice.GradesSetAside -> "aside $subject: ${notice.grades.map { it.percent }}"
            is SyncNotice.ClassIsBack -> with(notice) { "back $subject ($className, $evaluationName), deleted here: $wasDeletedHere" }
            is SyncNotice.RubricIsBack -> with(notice) { "back $subject ($rubricName, $evaluationName), deleted: $deleted" }
            is SyncNotice.RubricCombined -> with(notice) { "combined $subject ($rubricName): took $taken, overruled $overruled" }
            is SyncNotice.LevelsGone -> "levels $subject (${notice.rubricName}): ${notice.gradeCount}"
            is SyncNotice.ScaleGone -> "scale gone $subject (${notice.rubricName}), locked: ${notice.isScaleLocked}"
            is SyncNotice.NotAccepted -> "$notice"
        }
    }

    /** `id device` of each stored notice, oldest first. */
    suspend fun storedNotices(): List<String> =
        world.driver.rows("SELECT id, device_id FROM sync_notice ORDER BY id").map { "${it["id"]} ${it["device_id"]}" }

    /** What [action] changed in rows, `syncable`, `sync_row`, `sync_parked`, cursor and capture: all else stayed as it was. */
    suspend fun changesOf(action: suspend () -> Unit): Map<String, String> {
        val before = snapshot()
        action()
        val after = snapshot()
        return (before.keys + after.keys).filter { before[it] != after[it] }.associateWith { after[it] ?: GONE }
    }

    suspend fun snapshot(): Map<String, String> {
        val state = world.inStore { state.read() }
        return storedRows() + entries() + knownRows() + parkedRows() +
            mapOf("cursor" to "${state.cursor}", "capture" to "${state.isCapturing}", "epoch" to "${state.epoch}")
    }

    /** [snapshot] with "left or not" for the content of roster rows: the place of an added one depends on what came before it. */
    suspend fun snapshotWithoutPlaces(): Map<String, String> = snapshot() +
        world.driver.rows("SELECT evaluation_id, student_id, left_class FROM evaluation_student").associate {
            row(SyncRowSamples.key(SyncCollectionType.RosterRows, it["evaluation_id"]!!, it["student_id"]!!)) to "left ${it["left_class"]}"
        }

    private suspend fun storedRows(): Map<String, String> {
        val tables = world.driver.dump()
        val keys = SyncedTable.entries.flatMap { synced -> tables.getValue(synced.table).map(synced::keyOf) }.distinct()
        return world.inStore {
            keys.associate { key ->
                val content = when (val row = localRows.read(key)) {
                    is LocalRow.Present -> ContentHash.of(row.item)
                    else -> "$row"
                }
                row(key) to content
            }
        }
    }

    private suspend fun entries(): Map<String, String> =
        world.driver.rows("SELECT collection, k1, k2, k3, status, last_error FROM syncable ORDER BY id")
            .groupBy { "entry ${sqlKey(it)}" }
            .mapValues { (_, entries) ->
                entries.joinToString(
                    " + ",
                ) { listOfNotNull(it["status"], it["last_error"]).joinToString(" by ") }
            }

    private suspend fun knownRows(): Map<String, String> = world.driver.rows("SELECT * FROM sync_row").associate { row ->
        val state = if (row["deleted"] == "1") "deleted" else "alive"
        "known ${sqlKey(row)}" to "${row["rev"]} $state ${row["hash"]} ${row["body"]}"
    }

    private suspend fun parkedRows(): Map<String, String> = world.driver.rows("SELECT * FROM sync_parked").associate { row ->
        "parked ${row["row_key"]}" to "${row["reason"]} ${row["rev"]}"
    }

    companion object {
        const val GONE = "gone"
        const val PENDING = "PENDING"

        /** What [setAside] has in a snapshot. */
        const val SET_ASIDE = "LOST_CRITERION 0"

        /** An empty device and an account without rows. */
        fun emptyTest(block: suspend PullTestDevice.() -> Unit) = runBlocking {
            val account = ServerAccount(FakeSyncServer())
            SyncWorld.open(account.server).use { PullTestDevice(it, account).block() }
        }

        /** A device that has taken over all of [SyncRowSamples], each row at `rev` 3. */
        fun syncedTest(block: suspend PullTestDevice.() -> Unit) = emptyTest {
            seed()
            block()
        }

        suspend fun PullTestDevice.seed() {
            account.put(SyncRowSamples.all, rev = 3)
            world.takeOver()
            world.inStore {
                SyncRowSamples.all.forEach {
                    knownRows.put(KnownRow(it.key, rev = 3, isDeleted = false, hash = ContentHash.of(it), base = SyncBase.of(it)))
                }
                state.setEpoch(1)
                state.setCursor(account.now)
            }
        }

        fun row(key: RowKey) = "row ${ServerAccount.encoded(key)}"

        fun entry(key: RowKey) = "entry ${sqlKey(key)}"

        fun known(key: RowKey) = "known ${sqlKey(key)}"

        fun parked(key: RowKey) = "parked ${ServerAccount.encoded(key)}"

        /** The entry of a grade that was set aside, beside the one [parked] names. */
        fun setAside(key: RowKey) = "parked lost:${ServerAccount.encoded(key)}"

        /** `sync_row` after the server's [item] with [rev]. */
        fun alive(item: SyncItem, rev: Long) = "$rev alive ${ContentHash.of(item)} ${SyncBase.of(item)}"

        fun dead(rev: Long, base: SyncItem? = null) = "$rev deleted null ${base?.let(SyncBase::of)}"

        fun discardedBy(key: RowKey) = "DISCARDED by ${ServerAccount.encoded(key)}"

        /** An unsent change that went with the deleted [key], and the tombstone that the server still needs. */
        fun discardedAndDeletedBy(key: RowKey) = "${discardedBy(key)} + $PENDING"

        fun waits(reason: ParkReason, rev: Long?) = "$reason ${rev ?: 0}"

        private fun sqlKey(key: RowKey) = "${key.collection.wireName} ${key.components}"

        private fun sqlKey(row: Map<String, String?>): String {
            val collection = checkNotNull(row["collection"])
            val size = SyncCollectionType.entries.first { it.wireName == collection }.keySize
            return "$collection ${listOf("k1", "k2", "k3").take(size).map { row[it] }}"
        }
    }
}
