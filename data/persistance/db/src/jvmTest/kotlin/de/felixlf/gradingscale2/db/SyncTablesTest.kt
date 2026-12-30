package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.store
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The sync tables and triggers (#107) on a new database and after 8.sqm, 9.sqm, 11.sqm,
 * 12.sqm and 13.sqm. Android upgrades with foreign keys off, the others with them on.
 */
class SyncTablesTest {

    /** Runs [block] on a new database and on one upgraded from each earlier version that holds a teacher's data. */
    private fun syncTablesTest(block: suspend (driver: JdbcSqliteDriver, case: String) -> Unit) =
        listOf(false, true).forEach { foreignKeys ->
            runBlocking {
                SqlClassesDaosFactory.inMemoryDriver(foreignKeys).use { driver ->
                    DatabaseSchemaInitializer(driver).initSchema()
                    block(driver, "new, foreignKeys=$foreignKeys")
                }
                (1L..14L).forEach { version ->
                    OldDatabase.create(version, foreignKeys).use { driver ->
                        storeTeacherData(driver, version)
                        DatabaseSchemaInitializer(driver).initSchema()
                        block(driver, "from $version, foreignKeys=$foreignKeys")
                    }
                }
            }
        }

    @Test
    fun a_database_starts_with_capture_off_and_empty_tables() = syncTablesTest { driver, case ->
        assertEquals("15", driver.value("PRAGMA user_version"), case)
        assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty(), case)
        assertEquals(listOf(INITIAL_STATE), driver.rows("SELECT * FROM sync_state"), case)
        (SYNC_TABLES - "sync_state").forEach { table ->
            assertEquals("0", driver.value("SELECT COUNT(*) FROM $table"), "$table $case")
        }
    }

    @Test
    fun the_upgrade_changes_no_stored_row() = listOf(false, true).forEach { foreignKeys ->
        runBlocking {
            (8L..14L).forEach { version ->
                OldDatabase.create(version, foreignKeys).use { driver ->
                    storeTeacherData(driver, version)
                    if (version > 8L) storeSyncData(driver)
                    val before = driver.dump()

                    DatabaseSchemaInitializer(driver).initSchema()

                    val after = driver.dump().withoutColumnsMissingIn(before)
                    val added = SYNC_TABLES + "share_origin" + "hidden_share" + "blocked_sharer" - before.keys
                    assertEquals(before, after - added, "from $version")
                    assertEquals(before.keys + added, after.keys, "from $version")
                }
            }
        }
    }

    /** Nobody asked for the address or knows of a complete sync before: an owner of a development build has neither. */
    @Test
    fun the_upgrade_from_12_adds_no_address_and_no_finished_sync() = runBlocking {
        val withOwner = "UPDATE sync_state SET uid = 'uid-1', device_id = 'd', capture = 1, epoch = 3"
        val withoutRow = "DELETE FROM sync_state"
        listOf(withOwner to listOf(null to "0"), withoutRow to emptyList()).forEach { (statement, expected) ->
            OldDatabase.create(12L).use { driver ->
                driver.sql(statement)
                DatabaseSchemaInitializer(driver).initSchema()
                val states = driver.rows("SELECT * FROM sync_state")
                assertEquals(expected, states.map { it["account_email"] to it["first_sync_done"] }, statement)
            }
        }
    }

    /** An owner of a development build has never stored an installation id, and no full download was running. */
    @Test
    fun the_upgrade_from_13_keeps_the_owner_and_starts_no_full_download() = runBlocking {
        val owner = "UPDATE sync_state SET capture = 1, mode = 'ACCOUNT', uid = 'uid-1', device_id = 'd', next_seq = 8, epoch = 3, " +
            "cursor = 17, account_email = 'a@school.test', first_sync_done = 1"
        OldDatabase.create(13L).use { driver ->
            driver.sql(owner)
            driver.sql("INSERT INTO syncable (collection, k1, status, sent_rev, created_at) VALUES ('rubrics', 'r1', 'SENDING', 2, 5)")

            DatabaseSchemaInitializer(driver).initSchema()

            val expected = INITIAL_STATE + mapOf(
                "capture" to "1",
                "mode" to "ACCOUNT",
                "uid" to "uid-1",
                "device_id" to "d",
                "next_seq" to "8",
                "epoch" to "3",
                "cursor" to "17",
                "account_email" to "a@school.test",
                "first_sync_done" to "1",
            )
            assertEquals(listOf(expected), driver.rows("SELECT * FROM sync_state"))
            assertEquals(listOf(mapOf("sent_rev" to "2", "old_base" to null)), driver.rows("SELECT sent_rev, old_base FROM syncable"))
        }
    }

    /** 12.sqm and 13.sqm add columns to the one row of `sync_state`, and 13.sqm one to `syncable`. */
    private fun Map<String, List<Map<String, String?>>>.withoutColumnsMissingIn(before: Map<String, List<Map<String, String?>>>) =
        mapValues { (table, rows) ->
            val addedColumns = columnsAddedTo[table].orEmpty() - before[table].orEmpty().flatMap { it.keys }.toSet()
            rows.map { it - addedColumns }
        }

    /** Whole statements: a lost AUTOINCREMENT, CHECK, index condition or compared column of a trigger shows nowhere else. */
    @Test
    fun an_upgraded_database_has_the_statements_of_a_new_one() = runBlocking {
        val upgraded = (8L..14L).map { version ->
            OldDatabase.create(version).use { driver ->
                DatabaseSchemaInitializer(driver).initSchema()
                driver.syncStatements()
            }
        }
        val new = SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            driver.syncStatements()
        }

        val triggers = SyncedTable.entries.flatMap { synced -> listOf("insert", "update", "delete").map { "sync_${synced.table}_$it" } }
        assertEquals(SYNC_TABLES + SYNC_INDEXES + "sync_mark" + "sync_mark_insert" + triggers, new.keys)
        upgraded.forEach { assertEquals(new, it) }
    }

    @Test
    fun the_state_has_exactly_one_row() = syncTablesTest { driver, case ->
        listOf(1, 2).forEach { row ->
            assertFailsWith<SQLException>("row $row, $case") { driver.sql("INSERT INTO sync_state (only_row) VALUES ($row)") }
        }
        assertEquals(listOf(INITIAL_STATE), driver.rows("SELECT * FROM sync_state"), case)
    }

    @Test
    fun a_row_has_at_most_one_pending_entry() = syncTablesTest { driver, case ->
        val otherKeys = listOf(
            "'rosterRows', 'e1', 's1', ''",
            "'criterionGrades', 'e2', 's1', 'c1'",
            "'criterionGrades', 'e1', 's2', 'c1'",
            "'criterionGrades', 'e1', 's1', 'c2'",
        )
        otherKeys.forEach { driver.insertSyncable(it, SyncableStatus.PENDING) }
        driver.insertSyncable(KEY, SyncableStatus.PENDING)

        val refusal = assertFailsWith<SQLException>(case) { driver.insertSyncable(KEY, SyncableStatus.PENDING) }

        assertContains(refusal.message.orEmpty(), "UNIQUE constraint failed")
        assertEquals("5", driver.value("SELECT COUNT(*) FROM syncable"), case)
    }

    @Test
    fun every_other_status_can_stand_beside_a_pending_entry() = syncTablesTest { driver, case ->
        val otherStatuses = SyncableStatus.entries - SyncableStatus.PENDING
        driver.insertSyncable(KEY, SyncableStatus.PENDING)
        repeat(2) { otherStatuses.forEach { driver.insertSyncable(KEY, it) } }

        assertEquals(
            listOf(SyncableStatus.PENDING.name) + (otherStatuses + otherStatuses).map { it.name },
            driver.statuses(),
            case,
        )
    }

    /** What the engine (#110) must do when a batch goes back: the edit made while sending already stands for the row. */
    @Test
    fun a_sending_entry_goes_back_to_pending_only_when_there_is_none() = syncTablesTest { driver, case ->
        driver.insertSyncable(KEY, SyncableStatus.SENDING)
        driver.insertSyncable(KEY, SyncableStatus.PENDING)
        driver.insertSyncable("'students', 's1', '', ''", SyncableStatus.SENDING)

        assertFailsWith<SQLException>(case) { driver.sql(SENDING_TO_PENDING) }
        assertEquals(listOf("SENDING", "PENDING", "SENDING"), driver.statuses(), case)

        driver.sql(
            "DELETE FROM syncable WHERE status = 'SENDING' AND EXISTS (SELECT 1 FROM syncable AS edit WHERE edit.status = 'PENDING' " +
                "AND edit.collection = syncable.collection AND edit.k1 = syncable.k1 AND edit.k2 = syncable.k2 AND edit.k3 = syncable.k3)",
        )
        driver.sql(SENDING_TO_PENDING)

        assertEquals(
            listOf("2" to "criterionGrades", "3" to "students"),
            driver.rows("SELECT id, collection FROM syncable WHERE status = 'PENDING' ORDER BY id")
                .map { it.getValue("id") to it.getValue("collection") },
            case,
        )
        assertEquals("2", driver.value("SELECT COUNT(*) FROM syncable"), case)
    }

    private suspend fun storeTeacherData(driver: SqlDriver, version: Long) {
        driver.store(OldRubricWorld.scales)
        if (version >= 4L) OldRubricWorld.store(driver, version)
    }

    /** Of an account with capture on, as no released version has it yet. */
    private suspend fun storeSyncData(driver: SqlDriver) {
        driver.sql("UPDATE sync_state SET capture = 1, mode = 'ACTIVE', uid = 'uid-1', device_id = 'd'")
        driver.insertSyncable(KEY, SyncableStatus.DISCARDED)
        driver.sql("INSERT INTO sync_row (collection, k1, rev, body) VALUES ('classes', 'k1', 7, 'Ana')")
        driver.sql("INSERT INTO sync_parked VALUES ('lost:x', 0, 'Ana', 'LOST_CRITERION', '')")
    }

    private suspend fun SqlDriver.insertSyncable(key: String, status: SyncableStatus) =
        sql("INSERT INTO syncable (collection, k1, k2, k3, status, created_at) VALUES ($key, '${status.name}', 0)")

    private suspend fun SqlDriver.statuses(): List<String?> = rows("SELECT status FROM syncable ORDER BY id").map { it["status"] }

    /** Without comments and line breaks, which the migrations do not share with the .sq files; ADD COLUMN moves the last one. */
    private suspend fun SqlDriver.syncStatements(): Map<String?, String> =
        rows(
            "SELECT name, sql FROM sqlite_master WHERE (name LIKE 'sync%' OR name LIKE 'idx_sync%') AND sql IS NOT NULL",
        ).associate { row ->
            row["name"] to row.getValue("sql")!!.replace(Regex("--.*"), "").replace(Regex("\\s+"), " ").replace(Regex(" (?=[,)])"), "")
        }

    private companion object {
        const val KEY = "'criterionGrades', 'e1', 's1', 'c1'"
        const val SENDING_TO_PENDING = "UPDATE syncable SET status = 'PENDING' WHERE status = 'SENDING'"
        val SYNC_TABLES = setOf("syncable", "sync_batch", "sync_row", "sync_parked", "sync_state", "sync_notice", "sync_device")
        val SYNC_INDEXES = setOf("idx_syncable_key", "idx_syncable_status", "idx_syncable_one_pending", "idx_sync_notice_subject")
        val INITIAL_STATE = mapOf(
            "only_row" to "1",
            "capture" to "0",
            "mode" to "LOCAL_ONLY",
            "uid" to null,
            "device_id" to null,
            "next_seq" to "1",
            "epoch" to null,
            "cursor" to "0",
            "last_synced_at" to null,
            "account_email" to null,
            "first_sync_done" to "0",
            "installation_id" to null,
            "resync" to null,
            "resync_epoch" to null,
        )
        val columnsAddedTo = mapOf(
            "syncable" to setOf("old_base"),
            "sync_state" to setOf("account_email", "first_sync_done", "installation_id", "resync", "resync_epoch"),
        )
    }
}
